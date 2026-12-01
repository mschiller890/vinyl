package com.mschiller890.vinyl.client.media;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Hosts the Windows GSMTC session manager in Windows PowerShell. */
final class WindowsMediaTransport implements MediaTransport {
    private static final Gson GSON = new Gson();
    private static final String READY = "__VINYL_READY__";
    private static final String EOF = "__VINYL_EOF__";
    private static final String SCRIPT = """
            $ErrorActionPreference = 'Stop'
            [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false
            [Console]::InputEncoding = New-Object System.Text.UTF8Encoding $false
            Add-Type -AssemblyName System.Runtime.WindowsRuntime
            $asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
                $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and
                    $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
            })[0]
            function Await($operation, $resultType) {
                $task = $asTaskGeneric.MakeGenericMethod($resultType).Invoke($null, @($operation))
                $task.GetAwaiter().GetResult()
            }
            [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime] | Out-Null
            [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties,Windows.Media.Control,ContentType=WindowsRuntime] | Out-Null
            $manager = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
            [Console]::WriteLine('__VINYL_READY__')
            while ($line = [Console]::ReadLine()) {
                try {
                    $session = $manager.GetCurrentSession()
                    if ($line -eq 'GET') {
                        if ($null -eq $session) {
                            [Console]::WriteLine('{}')
                            continue
                        }
                        $props = Await ($session.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
                        $state = $session.GetPlaybackInfo().PlaybackStatus.ToString().ToUpperInvariant()
                        $result = @{
                            title = $props.Title
                            artist = $props.Artist
                            album = $props.AlbumTitle
                            playbackState = $state
                            sourceAppId = $session.SourceAppUserModelId
                        } | ConvertTo-Json -Compress
                        [Console]::WriteLine($result)
                        continue
                    }
                    $handled = $false
                    if ($null -ne $session) {
                        $operation = switch ($line) {
                            'PREVIOUS' { $session.TrySkipPreviousAsync() }
                            'PLAY_PAUSE' { $session.TryTogglePlayPauseAsync() }
                            'NEXT' { $session.TrySkipNextAsync() }
                        }
                        if ($null -ne $operation) {
                            $handled = Await $operation ([bool])
                        }
                    }
                    [Console]::WriteLine($handled.ToString())
                } catch {
                    [Console]::WriteLine('ERROR')
                }
            }
            """;

    private record Host(Process process, Writer input, LinkedBlockingQueue<String> responses) {
    }

    private volatile Host host;
    private long retryAt;

    @Override
    public MediaMetadata query() throws InterruptedException {
        Host current = host;
        if (current == null || !current.process().isAlive()) {
            close();
            current = start();
        }
        if (current == null) {
            return NO_SESSION;
        }
        String response = exchange(current, "GET");
        if (response == null || "ERROR".equals(response) || "{}".equals(response)) {
            return NO_SESSION;
        }
        try {
            MediaMetadata metadata = GSON.fromJson(response, MediaMetadata.class);
            return metadata == null ? NO_SESSION : new MediaMetadata(
                    metadata.title(), metadata.artist(), metadata.album(),
                    metadata.playbackState(), metadata.sourceAppId());
        } catch (JsonParseException ignored) {
            return NO_SESSION;
        }
    }

    @Override
    public void control(Command command) throws InterruptedException {
        Host current = host;
        if (current == null || !current.process().isAlive()
                || "False".equals(exchange(current, command.name()))) {
            switch (command) {
                case PREVIOUS -> MediaKeySender.sendPrevious();
                case PLAY_PAUSE -> MediaKeySender.sendPlayPause();
                case NEXT -> MediaKeySender.sendNext();
            }
        }
    }

    private Host start() throws InterruptedException {
        if (retryAt != 0 && System.nanoTime() - retryAt < 0) {
            return null;
        }

        Host current;
        try {
            synchronized (this) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new InterruptedException();
                }
                String encoded = Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
                Process process = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                        "-EncodedCommand", encoded).redirectError(ProcessBuilder.Redirect.DISCARD).start();
                current = new Host(process, new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8),
                        new LinkedBlockingQueue<>());
                host = current;
                Thread.ofVirtual().start(() -> readResponses(current));
            }
            if (READY.equals(current.responses().poll(10, TimeUnit.SECONDS))) {
                return current;
            }
        } catch (IOException ignored) {
            // Media keys can still be used while the session manager is unavailable.
        }
        backOff();
        return null;
    }

    private static void readResponses(Host host) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(host.process().getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                host.responses().add(line);
            }
        } catch (IOException ignored) {
            // Report the closed pipe to the waiting worker.
        } finally {
            host.responses().add(EOF);
        }
    }

    private String exchange(Host current, String command) throws InterruptedException {
        try {
            current.input().write(command + "\n");
            current.input().flush();
            String response = current.responses().poll(2, TimeUnit.SECONDS);
            if (response != null && !EOF.equals(response)) {
                return response;
            }
        } catch (IOException ignored) {
            // Restart the host on a later poll.
        }
        backOff();
        return null;
    }

    private void backOff() {
        close();
        retryAt = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    }

    @Override
    public synchronized void close() {
        Host current = host;
        host = null;
        if (current != null) {
            current.process().destroyForcibly();
        }
    }
}
