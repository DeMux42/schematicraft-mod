package com.schematicraft.bg2addon.network;

import com.direwolf20.buildinggadgets2.common.worlddata.BG2Data;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.schematicraft.bg2addon.SchematiCraftBG2;
import com.schematicraft.bg2addon.integration.CopiedBlocks;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;

public class SyncClipboardDataHandler {
    public static final SyncClipboardDataHandler INSTANCE = new SyncClipboardDataHandler();

    public void handle(final SyncClipboardDataPayload payload, final IPayloadContext context) {
        context.enqueueWork(() -> {
            try {
                ArrayList<StatePos> statePosList = BG2Data.statePosListFromNBTMapArray(payload.statePosNbt());
                CopiedBlocks.SNAPSHOTS.put(payload.clipboardUuid(), statePosList);

                com.schematicraft.bg2addon.core.SchematiCraftState.get().addToClipboard(
                        new com.schematicraft.bg2addon.core.ClipboardEntry(
                                payload.clipboardUuid(), payload.copyUuid(),
                                CopiedBlocks.countWithoutAir(statePosList)));
                SchematiCraftBG2.LOGGER.debug("Cached copied blocks: {} ({} blocks)",
                        payload.clipboardUuid().toString().substring(0, 8), statePosList.size());
            } catch (Exception e) {
                SchematiCraftBG2.LOGGER.error("Failed to parse clipboard sync data: {}", e.getMessage());
            }
        });
    }
}
