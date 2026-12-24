package com.schematicraft.bg2addon.network;

import com.mojang.logging.LogUtils;
import com.schematicraft.bg2addon.SchematiCraftBG2;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;

public class ModNetworking {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(SchematiCraftBG2.MODID)
                .versioned("1")
                .optional();

        registrar.playToServer(
                LoadTemplatePayload.TYPE,
                LoadTemplatePayload.STREAM_CODEC,
                LoadTemplateHandler.INSTANCE::handle
        );

        registrar.playToServer(
                LoadClipboardPayload.TYPE,
                LoadClipboardPayload.STREAM_CODEC,
                LoadClipboardHandler.INSTANCE::handle
        );

        registrar.playToClient(
                SyncClipboardDataPayload.TYPE,
                SyncClipboardDataPayload.STREAM_CODEC,
                SyncClipboardDataHandler.INSTANCE::handle
        );

        LOGGER.debug("Registered Schematicraft network payloads (optional)");
    }
}
