package com.mschiller890.vinyl.client.hud;

import com.mschiller890.vinyl.Vinyl;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class VinylHud {
    static final int TEXT_X = 10;
    private static final int TEXT_Y = 10;
    private static final int TEXT_PADDING = 3;
    private static final float ARTIST_SCALE = 0.5f;

    private static String currentSong = "No song playing";
    private static String currentArtist = "Start playback in a supported media app.";

    private VinylHud() {
    }

    public static void initialize() {
        HudElementRegistry.addLast(Vinyl.id("music_hud"), VinylHud::render);
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return;
        }

        Font font = client.font;
        graphics.text(font, currentSong, TEXT_X, TEXT_Y, 0xFFFFFFFF, true);
        graphics.pose().pushMatrix();
        graphics.pose().scale(ARTIST_SCALE, ARTIST_SCALE);
        graphics.text(font, currentArtist, (int) (TEXT_X / ARTIST_SCALE),
                (int) (artistY(font) / ARTIST_SCALE), 0xFFAAAAAA, true);
        graphics.pose().popMatrix();
    }

    private static int artistY(Font font) {
        return TEXT_Y + font.lineHeight + TEXT_PADDING;
    }

    static int textBottom(Font font) {
        return artistY(font) + (int) (font.lineHeight * ARTIST_SCALE) + TEXT_PADDING;
    }

    public static void setSong(String song, String artist) {
        currentSong = song;
        currentArtist = artist;
    }
}
