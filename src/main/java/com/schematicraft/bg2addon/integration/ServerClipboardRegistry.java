package com.schematicraft.bg2addon.integration;

import com.direwolf20.buildinggadgets2.common.worlddata.BG2Data;
import com.schematicraft.bg2addon.SchematiCraftBG2;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class ServerClipboardRegistry {

    private static final int MAX_PER_PLAYER = 20;

    private static final Map<UUID, Deque<UUID>> BY_PLAYER = new ConcurrentHashMap<>();

    private static final Map<UUID, UUID> OWNERS = new ConcurrentHashMap<>();

    private ServerClipboardRegistry() {}

    public static void record(UUID playerId, UUID clipboardUuid, ServerLevel overworld) {
        if (playerId == null || clipboardUuid == null) {
            return;
        }

        OWNERS.put(clipboardUuid, playerId);
        Deque<UUID> owned = BY_PLAYER.computeIfAbsent(playerId, id -> new ArrayDeque<>());

        List<UUID> evicted = new ArrayList<>();
        synchronized (owned) {
            owned.addLast(clipboardUuid);
            while (owned.size() > MAX_PER_PLAYER) {
                UUID oldest = owned.pollFirst();
                if (oldest != null) {
                    evicted.add(oldest);
                }
            }
        }

        for (UUID oldest : evicted) {
            OWNERS.remove(oldest);
            deleteSnapshot(oldest, overworld);
        }
    }

    public static boolean isOwner(UUID playerId, UUID clipboardUuid) {
        if (playerId == null || clipboardUuid == null) {
            return false;
        }
        return playerId.equals(OWNERS.get(clipboardUuid));
    }

    public static void forgetPlayer(UUID playerId, ServerLevel overworld) {
        if (playerId == null) {
            return;
        }

        Deque<UUID> owned = BY_PLAYER.remove(playerId);
        if (owned == null) {
            return;
        }

        List<UUID> toDelete;
        synchronized (owned) {
            toDelete = new ArrayList<>(owned);
            owned.clear();
        }

        for (UUID clipboardUuid : toDelete) {
            OWNERS.remove(clipboardUuid);
            deleteSnapshot(clipboardUuid, overworld);
        }

        if (!toDelete.isEmpty()) {
            SchematiCraftBG2.LOGGER.debug("Released {} clipboard snapshots on disconnect", toDelete.size());
        }
    }

    private static void deleteSnapshot(UUID clipboardUuid, ServerLevel overworld) {
        if (overworld == null) {
            return;
        }
        try {
            BG2Data.get(overworld).getCopyPasteList(clipboardUuid, true);
        } catch (Exception e) {
            SchematiCraftBG2.LOGGER.debug("Failed to delete clipboard snapshot: {}", e.getMessage());
        }
    }
}
