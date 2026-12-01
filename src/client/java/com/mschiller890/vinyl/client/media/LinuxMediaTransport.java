package com.mschiller890.vinyl.client.media;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

final class LinuxMediaTransport implements MediaTransport {
    private static final String FIELD = "\u001f";
    private static final String RECORD = "\u001e";
    private static final String FORMAT = RECORD + String.join(FIELD,
            "{{playerInstance}}", "{{status}}", "{{title}}", "{{artist}}", "{{album}}");

    private final Runnable onMissingPlayerctl;
    private boolean missingPlayerctlReported;
    private String selectedPlayer = "";
    private long retryAt;

    LinuxMediaTransport(Runnable onMissingPlayerctl) {
        this.onMissingPlayerctl = onMissingPlayerctl;
    }

    @Override
    public MediaMetadata query() throws InterruptedException {
        String output = run("--all-players", "--format", FORMAT, "metadata");
        MediaMetadata best = NO_SESSION;
        for (String line : output.split(RECORD)) {
            String[] fields = line.replaceFirst("\\r?\\n$", "").split(FIELD, -1);
            if (fields.length != 5 || fields[0].isBlank()) {
                continue;
            }

            MediaMetadata.PlaybackState state = switch (fields[1].toLowerCase(Locale.ROOT)) {
                case "playing" -> MediaMetadata.PlaybackState.PLAYING;
                case "paused" -> MediaMetadata.PlaybackState.PAUSED;
                case "stopped" -> MediaMetadata.PlaybackState.STOPPED;
                default -> MediaMetadata.PlaybackState.UNKNOWN;
            };
            MediaMetadata candidate = new MediaMetadata(fields[2], fields[3], fields[4], state, fields[0]);
            if (priority(candidate) > priority(best)) {
                best = candidate;
            }
        }
        selectedPlayer = best.sourceAppId();
        return best;
    }

    private int priority(MediaMetadata metadata) {
        if (metadata.sourceAppId().isEmpty()) {
            return -1;
        }
        int playing = metadata.playbackState() == MediaMetadata.PlaybackState.PLAYING ? 4 : 0;
        int titled = metadata.hasContent() ? 2 : 0;
        return playing + titled + (metadata.sourceAppId().equals(selectedPlayer) ? 1 : 0);
    }

    @Override
    public void control(Command command) throws InterruptedException {
        if (selectedPlayer.isEmpty()) {
            return;
        }
        run("--player=" + selectedPlayer, switch (command) {
            case PREVIOUS -> "previous";
            case PLAY_PAUSE -> "play-pause";
            case NEXT -> "next";
        });
    }

    private String run(String... arguments) throws InterruptedException {
        if (retryAt != 0 && System.nanoTime() - retryAt < 0) {
            return "";
        }

        Process process;
        String[] command = new String[arguments.length + 2];
        command[0] = "playerctl";
        command[1] = "--no-messages";
        System.arraycopy(arguments, 0, command, 2, arguments.length);
        try {
            process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        } catch (IOException e) {
            retryAt = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            if (!missingPlayerctlReported && !hasPlayerctlOnPath()) {
                missingPlayerctlReported = true;
                onMissingPlayerctl.run();
            }
            return "";
        }

        FutureTask<byte[]> output = new FutureTask<>(() -> process.getInputStream().readNBytes(1024 * 1024));
        Thread.ofVirtual().start(output);
        try {
            if (process.waitFor(1, TimeUnit.SECONDS) && process.exitValue() == 0) {
                return new String(output.get(1, TimeUnit.SECONDS), StandardCharsets.UTF_8);
            }
        } catch (ExecutionException | TimeoutException ignored) {
            // The next poll can recover when the media session responds again.
        } finally {
            process.destroyForcibly();
            output.cancel(true);
        }
        return "";
    }

    private static boolean hasPlayerctlOnPath() {
        String searchPath = System.getenv().getOrDefault("PATH", ":/bin:/usr/bin");
        for (String directory : searchPath.split(":", -1)) {
            Path executable = Path.of(directory).resolve("playerctl");
            if (Files.isRegularFile(executable) && Files.isExecutable(executable)) {
                return true;
            }
        }
        return false;
    }
}
