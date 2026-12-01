package com.mschiller890.vinyl.client;

import com.mschiller890.vinyl.client.hud.VinylHud;
import com.mschiller890.vinyl.client.hud.VinylInventoryControls;
import com.mschiller890.vinyl.client.media.MusicController;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;

public class VinylClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        VinylHud.initialize();
        VinylInventoryControls.initialize();

        ClientLifecycleEvents.CLIENT_STARTED.register(client ->
                MusicController.getInstance().initialize());

        ClientLifecycleEvents.CLIENT_STOPPING.register(client ->
                MusicController.getInstance().shutdown());
    }
}
