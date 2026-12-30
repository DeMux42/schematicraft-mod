package com.schematicraft.client;

import com.schematicraft.lib.client.preview.SchematicPreviewRenderer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

public final class ClientSetup {
    private ClientSetup() {}

    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ModKeyBindings.OPEN_SCHEMATICRAFT);
        event.register(ModKeyBindings.OPEN_API_KEY_SCREEN);
    }

    public static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources ->
                SchematicPreviewRenderer.get().releaseMesh());
    }
}
