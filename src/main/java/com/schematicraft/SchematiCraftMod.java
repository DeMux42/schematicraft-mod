package com.schematicraft;

import com.mojang.logging.LogUtils;
import com.schematicraft.lib.SchematiCraftLib;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(SchematiCraftMod.MODID)
public class SchematiCraftMod {
    public static final String MODID = "schematicraft";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SchematiCraftMod(IEventBus modEventBus) {
        LOGGER.info("Schematicraft initializing");
        SchematiCraftLib.init();

        com.schematicraft.lib.network.SchematiCraftAPIWrapper.get()
                .setClientIdentifier("schematicraft/" + modVersion() + " (neoforge)");

        boolean hasBG2 = ModList.get().isLoaded("buildinggadgets2");
        boolean hasCreate = ModList.get().isLoaded("create");

        if (!hasBG2 && !hasCreate) {
            LOGGER.warn("No supported editor found (Building Gadgets 2 or Create). "
                    + "Schematicraft will load but has nothing to integrate with.");
        }

        if (hasBG2) {
            LOGGER.info("Building Gadgets 2 detected, activating BG2 integration");

            modEventBus.addListener(
                com.schematicraft.bg2addon.network.ModNetworking::registerPayloads);
            NeoForge.EVENT_BUS.addListener(
                com.schematicraft.bg2addon.integration.ServerEvents::onServerTick);
            NeoForge.EVENT_BUS.addListener(
                com.schematicraft.bg2addon.integration.ServerEvents::onPlayerLoggedOut);

            if (FMLEnvironment.dist.isClient()) {
                modEventBus.addListener(
                    com.schematicraft.bg2addon.client.ClientSetup::onClientSetup);

                NeoForge.EVENT_BUS.addListener(
                    com.schematicraft.bg2addon.client.ScreenInterceptor::onScreenOpen);
                NeoForge.EVENT_BUS.addListener(
                    com.schematicraft.bg2addon.client.TemplateManagerIntegration::onScreenInit);

                NeoForge.EVENT_BUS.addListener(
                    com.schematicraft.bg2addon.client.ClientEvents::onDisconnect);
                NeoForge.EVENT_BUS.addListener(
                    com.schematicraft.bg2addon.client.ClientEvents::onClientTickPre);
            }
        }

        if (hasCreate && FMLEnvironment.dist.isClient()) {
            LOGGER.info("Create detected, activating Create integration");
            modEventBus.addListener(
                com.schematicraft.create.client.CreateClientSetup::onClientSetup);
            NeoForge.EVENT_BUS.addListener(
                com.schematicraft.create.client.SchematicTableIntegration::onScreenInit);
            NeoForge.EVENT_BUS.addListener(
                com.schematicraft.create.client.SchematicTableIntegration::onKeyPressed);
        }

        if (FMLEnvironment.dist.isClient()) {
            modEventBus.addListener(
                com.schematicraft.client.ClientSetup::registerKeyMappings);
            modEventBus.addListener(
                com.schematicraft.client.ClientSetup::registerReloadListeners);
            NeoForge.EVENT_BUS.addListener(
                com.schematicraft.client.GlobalClientEvents::onKeyInput);
            NeoForge.EVENT_BUS.addListener(
                com.schematicraft.client.GlobalClientEvents::onDisconnect);
        }
    }

    private static String modVersion() {
        String version = ModList.get().getModContainerById(MODID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse(null);

        if (version == null) {
            LOGGER.warn("Could not read own mod version from the loader. "
                    + "Requests will identify as an unknown version.");
            return "unknown";
        }
        return version;
    }
}
