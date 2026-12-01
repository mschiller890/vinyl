package com.mschiller890.vinyl.client.media;

import com.mschiller890.vinyl.client.hud.VinylHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class MusicController implements MediaButtonHandler {
    private static final SystemToast.SystemToastId MISSING_PLAYERCTL_TOAST = new SystemToast.SystemToastId(8000);
    private static final MusicController INSTANCE = new MusicController();

    private final CopyOnWriteArrayList<MediaSessionListener> listeners = new CopyOnWriteArrayList<>();
    private final MediaTransport transport = createTransport();
    private volatile ScheduledExecutorService worker;
    private MediaMetadata lastMetadata;

    private MusicController() {
    }

    private static MediaTransport createTransport() {
        String os = System.getProperty("os.name", "");
        if (os.startsWith("Windows")) {
            return new WindowsMediaTransport();
        }
        return os.equals("Linux") ? new LinuxMediaTransport(MusicController::showMissingPlayerctl) : null;
    }

    private static void showMissingPlayerctl() {
        Minecraft client = Minecraft.getInstance();
        client.execute(() -> SystemToast.add(client.gui.toastManager(), MISSING_PLAYERCTL_TOAST,
                Component.literal("Vinyl: playerctl missing"),
                Component.literal("Install playerctl, then restart Minecraft.")));
    }

    public static MusicController getInstance() {
        return INSTANCE;
    }

    public synchronized void initialize() {
        if (worker != null || transport == null) {
            return;
        }
        worker = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "Vinyl-Media");
            thread.setDaemon(true);
            return thread;
        });
        worker.scheduleWithFixedDelay(this::poll, 0, 500, TimeUnit.MILLISECONDS);
    }

    public synchronized void shutdown() {
        ScheduledExecutorService executor = worker;
        worker = null;
        if (executor != null) {
            executor.shutdownNow();
            transport.close();
        }
    }

    public void addListener(MediaSessionListener listener) {
        listeners.addIfAbsent(listener);
    }

    public void removeListener(MediaSessionListener listener) {
        listeners.remove(listener);
    }

    @Override
    public void previous() {
        submit(MediaTransport.Command.PREVIOUS);
    }

    @Override
    public void playPause() {
        submit(MediaTransport.Command.PLAY_PAUSE);
    }

    @Override
    public void next() {
        submit(MediaTransport.Command.NEXT);
    }

    private void submit(MediaTransport.Command command) {
        ScheduledExecutorService executor = worker;
        if (executor == null) {
            return;
        }
        try {
            executor.execute(() -> {
                try {
                    transport.control(command);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        } catch (RejectedExecutionException ignored) {
            // The client is shutting down.
        }
    }

    private void poll() {
        try {
            MediaMetadata metadata = transport.query();
            if (metadata.equals(lastMetadata)) {
                return;
            }
            lastMetadata = metadata;
            for (MediaSessionListener listener : listeners) {
                try {
                    listener.onSessionChanged(metadata);
                } catch (RuntimeException e) {
                    System.err.println("[Vinyl] Media listener failed: " + e);
                }
            }
            updateHud(metadata);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void updateHud(MediaMetadata metadata) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return;
        }
        mc.execute(() -> {
            if (worker == null) {
                return;
            }
            if (!metadata.hasContent()) {
                if (metadata.playbackState() == MediaMetadata.PlaybackState.CLOSED) {
                    VinylHud.setSong("No song playing", "Start playback in a supported media app.");
                } else {
                    VinylHud.setSong("", "");
                }
                return;
            }
            String artist = metadata.artist().isBlank() ? metadata.sourceAppId() : metadata.artist();
            VinylHud.setSong(metadata.title(), artist);
        });
    }
}
