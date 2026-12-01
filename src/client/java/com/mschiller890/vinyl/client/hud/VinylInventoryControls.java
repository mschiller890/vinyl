package com.mschiller890.vinyl.client.hud;

import com.mschiller890.vinyl.client.media.MusicController;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Adds playback controls to the survival and creative inventories. */
public final class VinylInventoryControls {

    private static final int BUTTON_SIZE = 18;
    private static final int BUTTON_GAP = 2;
    private static final int BUTTONS_TOP_MARGIN = 4;

    private VinylInventoryControls() {
    }

    public static void initialize() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof InventoryScreen)
                    && !(screen instanceof CreativeModeInventoryScreen)) {
                return;
            }

            int x = VinylHud.TEXT_X;
            int y = VinylHud.textBottom(client.font) + BUTTONS_TOP_MARGIN;
            int step = BUTTON_SIZE + BUTTON_GAP;
            MusicController controller = MusicController.getInstance();
            List<Button> buttons = List.of(
                    Button.builder(Component.literal("\u23EE"), button -> controller.previous())
                            .bounds(x, y, BUTTON_SIZE, BUTTON_SIZE)
                            .tooltip(Tooltip.create(Component.literal("Previous")))
                            .build(),
                    Button.builder(Component.literal("\u23EF"), button -> controller.playPause())
                            .bounds(x + step, y, BUTTON_SIZE, BUTTON_SIZE)
                            .tooltip(Tooltip.create(Component.literal("Play / Pause")))
                            .build(),
                    Button.builder(Component.literal("\u23ED"), button -> controller.next())
                            .bounds(x + 2 * step, y, BUTTON_SIZE, BUTTON_SIZE)
                            .tooltip(Tooltip.create(Component.literal("Next")))
                            .build()
            );
            ScreenEvents.afterExtract(screen).register((scr, graphics, mouseX, mouseY, partialTick) -> {
                for (Button button : buttons) {
                    button.extractRenderState(graphics, mouseX, mouseY, partialTick);
                }
            });
            ScreenMouseEvents.allowMouseClick(screen).register((scr, event) -> {
                for (Button button : buttons) {
                    if (button.mouseClicked(event, false)) {
                        return false;
                    }
                }
                return true;
            });
        });
    }
}
