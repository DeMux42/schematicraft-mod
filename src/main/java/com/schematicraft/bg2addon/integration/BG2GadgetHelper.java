package com.schematicraft.bg2addon.integration;

import com.direwolf20.buildinggadgets2.common.containers.TemplateManagerContainer;
import com.direwolf20.buildinggadgets2.common.items.GadgetCopyPaste;
import com.direwolf20.buildinggadgets2.common.items.GadgetCutPaste;
import com.direwolf20.buildinggadgets2.common.items.TemplateItem;
import com.direwolf20.buildinggadgets2.common.network.data.SendPastePayload;
import net.minecraft.world.item.Items;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.schematicraft.bg2addon.network.LoadTemplatePayload;
import com.schematicraft.lib.network.ServerMode;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.UUID;

public class BG2GadgetHelper {
    private static final Logger LOGGER = LogUtils.getLogger();

    public enum Destination {
        TEMPLATE,
        GADGET
    }

    private static final int NBT_PACKET_LIMIT_BYTES = 2 * 1024 * 1024;
    private static final int NBT_SAFETY_MARGIN_BYTES = 16 * 1024;
    static final int MAX_TEMPLATE_NBT_BYTES = NBT_PACKET_LIMIT_BYTES - NBT_SAFETY_MARGIN_BYTES;

    private static final int TEMPLATE_SLOT = 1;

    public static boolean isHoldingCopyPaste(Player player) {
        try {
            ItemStack mainHand = player.getItemInHand(InteractionHand.MAIN_HAND);
            ItemStack offHand = player.getItemInHand(InteractionHand.OFF_HAND);
            return isCopyPasteItem(mainHand) || isCopyPasteItem(offHand);
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isCopyPasteItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return stack.getItem() instanceof GadgetCopyPaste
                || stack.getItem() instanceof GadgetCutPaste;
    }

    public static String loadTemplate(Player player, byte[] templateData,
                                      Destination destination) {
        CompoundTag nbtData = parseBG2Json(templateData);
        if (nbtData == null) {
            return "This schematic could not be read as a Building Gadgets template";
        }

        int size = nbtData.sizeInBytes();
        if (size > MAX_TEMPLATE_NBT_BYTES) {
            LOGGER.warn("Template too large for Building Gadgets: {} bytes NBT, limit {}",
                    size, MAX_TEMPLATE_NBT_BYTES);
            return "Too big for Building Gadgets: " + formatSize(size)
                    + " (limit " + formatSize(MAX_TEMPLATE_NBT_BYTES) + ")";
        }

        String blocker = destination == Destination.TEMPLATE
                ? templateSlotBlocker(player)
                : gadgetBlocker();
        if (blocker != null) {
            return blocker;
        }

        try {
            if (destination == Destination.TEMPLATE) {
                PacketDistributor.sendToServer(new SendPastePayload(UUID.randomUUID(), nbtData));
                LOGGER.info("Sent template to the Template Manager slot ({} bytes NBT)", size);
            } else {
                PacketDistributor.sendToServer(new LoadTemplatePayload(nbtData));
                LOGGER.info("Sent template to the held gadget ({} bytes NBT)", size);
            }
            return null;
        } catch (Exception e) {
            LOGGER.error("Template load failed: {}", e.getMessage());
            return "Could not send the template to the server";
        }
    }

    public static ItemStack templateSlotContents(@Nullable Player player) {
        if (player == null
                || !(player.containerMenu instanceof TemplateManagerContainer container)) {
            return ItemStack.EMPTY;
        }
        return container.getSlot(TEMPLATE_SLOT).getItem();
    }

    private static String templateSlotBlocker(Player player) {
        if (!(player.containerMenu instanceof TemplateManagerContainer)) {
            return "Open a Template Manager to load into a template";
        }

        ItemStack slot = templateSlotContents(player);
        if (slot.isEmpty()) {
            // #736: the owner's words (2026-10-20), shown on the library screen
            // the player is looking at when the load is refused.
            return "Put a piece of paper in the Template Manager, then load again.";
        }
        if (!slot.is(Items.PAPER) && !(slot.getItem() instanceof TemplateItem)) {
            return "That slot needs paper or a template, not "
                    + slot.getHoverName().getString();
        }
        return null;
    }

    private static String gadgetBlocker() {
        if (!ServerMode.isDirectModeAvailable()) {
            return "This server does not have Schematicraft. "
                    + "Load into a Template Manager instead.";
        }
        return null;
    }

    private static String formatSize(int bytes) {
        if (bytes >= 1024 * 1024) {
            return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
        }
        return Math.max(1, bytes / 1024) + " KB";
    }

    static CompoundTag parseBG2Json(byte[] templateData) {
        try {
            String json = new String(templateData);
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();

            CompoundTag nbtData;
            if (root.has("statePosArrayList")) {
                nbtData = TagParser.parseTag(root.get("statePosArrayList").getAsString());
            } else {
                LOGGER.warn("Unsupported template format");
                return null;
            }

            if (!nbtData.contains("blockstatemap") || !nbtData.contains("statelist")) {
                LOGGER.warn("Template NBT missing required fields");
                return null;
            }

            return nbtData;
        } catch (Exception e) {
            LOGGER.error("Failed to parse BG2 JSON: {}", e.getMessage());
            return null;
        }
    }
}
