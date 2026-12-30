package com.schematicraft.bg2addon.integration;

import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.common.items.GadgetCopyPaste;
import com.direwolf20.buildinggadgets2.common.items.GadgetCutPaste;
import com.direwolf20.buildinggadgets2.common.worlddata.BG2Data;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.schematicraft.bg2addon.SchematiCraftBG2;
import com.schematicraft.bg2addon.network.SyncClipboardDataPayload;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ClipboardTracker {

    private static final Map<UUID, UUID> LAST_SEEN_BY_PLAYER = new ConcurrentHashMap<>();

    public static void checkForNewCopy(Player player) {
        try {
            ItemStack gadget = BaseGadget.getGadget(player);
            if (gadget.isEmpty()) return;
            if (!(gadget.getItem() instanceof GadgetCopyPaste)
                    && !(gadget.getItem() instanceof GadgetCutPaste)) return;

            if (!GadgetNBT.hasCopyUUID(gadget)) return;

            UUID copyUuid = GadgetNBT.getCopyUUID(gadget);
            UUID playerId = player.getUUID();
            if (copyUuid.equals(LAST_SEEN_BY_PLAYER.get(playerId))) return;

            LAST_SEEN_BY_PLAYER.put(playerId, copyUuid);

            UUID gadgetUuid = GadgetNBT.getUUID(gadget);
            if (player.level() instanceof ServerLevel serverLevel) {
                BG2Data bg2Data = BG2Data.get(
                        Objects.requireNonNull(serverLevel.getServer()).overworld());
                ArrayList<StatePos> list = bg2Data.getCopyPasteList(gadgetUuid, false);
                int blockCount = list != null ? list.size() : 0;

                if (blockCount == 0) return;

                UUID clipboardUuid = UUID.randomUUID();
                bg2Data.addToCopyPaste(clipboardUuid, new ArrayList<>(list));

                ServerClipboardRegistry.record(playerId, clipboardUuid, serverLevel.getServer().overworld());

                if (player instanceof ServerPlayer serverPlayer) {
                    CompoundTag nbtMap = BG2Data.statePosListToNBTMapArray(new ArrayList<>(list));
                    serverPlayer.connection.send(
                            new SyncClipboardDataPayload(clipboardUuid, copyUuid, nbtMap));
                }

                SchematiCraftBG2.LOGGER.info("Added copy to clipboard: {} blocks (snapshot {})",
                        blockCount, clipboardUuid.toString().substring(0, 8));
            }
        } catch (Exception e) {
            SchematiCraftBG2.LOGGER.debug("Clipboard check error: {}", e.getMessage());
        }
    }

    public static void forgetPlayer(UUID playerId) {
        if (playerId != null) {
            LAST_SEEN_BY_PLAYER.remove(playerId);
        }
    }
}
