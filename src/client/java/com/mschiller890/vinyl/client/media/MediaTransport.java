package com.mschiller890.vinyl.client.media;

interface MediaTransport extends AutoCloseable {
    enum Command {
        PREVIOUS, PLAY_PAUSE, NEXT
    }

    MediaMetadata NO_SESSION = new MediaMetadata("", "", "", MediaMetadata.PlaybackState.CLOSED, "");

    MediaMetadata query() throws InterruptedException;

    void control(Command command) throws InterruptedException;

    @Override
    default void close() {
    }
}
