package com.schematicraft.bg2addon.integration;

import com.direwolf20.buildinggadgets2.common.containers.TemplateManagerContainer;
import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.common.items.GadgetCopyPaste;
import com.direwolf20.buildinggadgets2.common.items.GadgetCutPaste;
import com.direwolf20.buildinggadgets2.common.network.data.SendPastePayload;
import com.direwolf20.buildinggadgets2.common.worlddata.BG2Data;
import com.direwolf20.buildinggadgets2.setup.BG2DataComponents;
import com.direwolf20.buildinggadgets2.util.GadgetNBT;
import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.schematicraft.bg2addon.core.LoadReceiver;
import com.schematicraft.bg2addon.network.LoadTemplatePayload;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.UUID;
import java.util.function.Function;

public class BG2GadgetHelper {
    private static final Logger LOGGER = LogUtils.getLogger();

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

    public static String loadTemplate(byte[] templateData,
                                      Function<CompoundTag, CustomPacketPayload> payload) {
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

        try {
            PacketDistributor.sendToServer(payload.apply(nbtData));
            LOGGER.info("Sent template to Building Gadgets ({} bytes NBT)", size);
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

    public static CustomPacketPayload sendToTemplate(CompoundTag blocks) {
        return new SendPastePayload(UUID.randomUUID(), blocks);
    }

    public static CustomPacketPayload sendToGadget(CompoundTag blocks) {
        return new LoadTemplatePayload(blocks);
    }

    public static boolean isOpen(AbstractContainerMenu menu, @Nullable Player player) {
        return player != null && player.containerMenu == menu;
    }

    public static ItemStack heldGadget(@Nullable Player player) {
        ItemStack held = player == null ? ItemStack.EMPTY : BaseGadget.getGadget(player);
        return isCopyPasteItem(held) ? held : ItemStack.EMPTY;
    }

    public static LoadReceiver receiver(ItemStack stack) {
        return new LoadReceiver(stack.getItem(),
                stack.get(BG2DataComponents.GADGET_UUID), copyOf(stack));
    }

    @Nullable
    public static UUID copyOf(ItemStack stack) {
        return GadgetNBT.hasCopyUUID(stack) ? GadgetNBT.getCopyUUID(stack) : null;
    }

    public static void writeBG2Json(ArrayList<StatePos> blocks, Path target)
            throws IOException {
        JsonObject json = new JsonObject();
        json.addProperty("name", "Schematicraft Export");
        json.add("requiredItems", new JsonObject());
        json.addProperty("statePosArrayList",
                BG2Data.statePosListToNBTMapArray(blocks).toString());
        Files.writeString(target, json.toString());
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
