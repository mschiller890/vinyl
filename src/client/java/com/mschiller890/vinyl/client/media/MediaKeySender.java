package com.mschiller890.vinyl.client.media;

import com.sun.jna.Native;
import com.sun.jna.platform.win32.BaseTSD.ULONG_PTR;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;

/** Sends global media keys through Windows user32. */
final class MediaKeySender {

    /** Virtual key codes for media keys. */
    private static final int VK_MEDIA_PLAY_PAUSE = 0xB3;
    private static final int VK_MEDIA_PREV_TRACK = 0xB1;
    private static final int VK_MEDIA_NEXT_TRACK = 0xB0;

    private interface ExtendedUser32 extends StdCallLibrary {
        ExtendedUser32 INSTANCE = Native.load("user32", ExtendedUser32.class, W32APIOptions.DEFAULT_OPTIONS);

        void keybd_event(byte bVk, byte bScan, int dwFlags, ULONG_PTR dwExtraInfo);
    }

    private static final int KEYEVENTF_KEYUP = 0x0002;

    private MediaKeySender() {
    }

    static void sendPlayPause() {
        sendKey(VK_MEDIA_PLAY_PAUSE);
    }

    static void sendPrevious() {
        sendKey(VK_MEDIA_PREV_TRACK);
    }

    static void sendNext() {
        sendKey(VK_MEDIA_NEXT_TRACK);
    }

    private static void sendKey(int vk) {
        try {
            ExtendedUser32.INSTANCE.keybd_event((byte) vk, (byte) 0, 0, new ULONG_PTR(0));
            ExtendedUser32.INSTANCE.keybd_event((byte) vk, (byte) 0, KEYEVENTF_KEYUP, new ULONG_PTR(0));
        } catch (RuntimeException | LinkageError t) {
            System.err.println("[Vinyl] Failed to send media key: " + t.getMessage());
        }
    }
}
