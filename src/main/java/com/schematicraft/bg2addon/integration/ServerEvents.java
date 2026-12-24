package com.schematicraft.bg2addon.integration;

import com.schematicraft.bg2addon.network.ServerOperationLimits;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public class ServerEvents {

    private static int tickCounter = 0;
    private static final int CHECK_INTERVAL_TICKS = 20;

    public static void onServerTick(ServerTickEvent.Post event) {
        tickCounter++;
        if (tickCounter < CHECK_INTERVAL_TICKS) return;
        tickCounter = 0;

        if (!BG2Integration.isBG2Loaded()) return;

        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;

        for (var player : server.getPlayerList().getPlayers()) {
            ClipboardTracker.checkForNewCopy(player);
        }
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        var playerId = player.getUUID();
        ClipboardTracker.forgetPlayer(playerId);
        ServerOperationLimits.forget(playerId);

        var server = player.getServer();
        if (server != null) {
            ServerClipboardRegistry.forgetPlayer(playerId, server.overworld());
        }
    }
}
