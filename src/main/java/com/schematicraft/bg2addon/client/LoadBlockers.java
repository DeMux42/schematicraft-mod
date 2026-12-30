package com.schematicraft.bg2addon.client;

import com.direwolf20.buildinggadgets2.common.items.TemplateItem;
import com.schematicraft.bg2addon.core.LoadReceiver;
import com.schematicraft.bg2addon.integration.BG2GadgetHelper;
import com.schematicraft.lib.client.gui.Words;
import com.schematicraft.lib.network.ServerMode;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.Supplier;

final class LoadBlockers {
    static final String SERVER_LACKS_MOD =
            "This server does not have Schematicraft. "
                    + "Load into a Template Manager instead.";
    static final String DIRECT_LOADING_UNAVAILABLE =
            "Use a Template Manager. Direct loading is unavailable here.";

    private LoadBlockers() {}

    static Supplier<String> template(AbstractContainerMenu manager) {
        LoadReceiver opened = BG2GadgetHelper.receiver(
                BG2GadgetHelper.templateSlotContents(Minecraft.getInstance().player));
        return () -> {
            Player player = Minecraft.getInstance().player;
            if (!BG2GadgetHelper.isOpen(manager, player)) return Words.TARGET_CHANGED;

            ItemStack slot = BG2GadgetHelper.templateSlotContents(player);
            if (slot.isEmpty()) {
                return "Put a piece of paper in the Template Manager, then load again.";
            }
            if (!slot.is(Items.PAPER) && !(slot.getItem() instanceof TemplateItem)) {
                return "That slot needs paper or a template, not "
                        + slot.getHoverName().getString();
            }
            return changedSince(opened, slot);
        };
    }

    static Supplier<String> gadget(ItemStack gadget) {
        LoadReceiver opened = BG2GadgetHelper.receiver(gadget);
        return () -> ServerMode.isDirectModeAvailable()
                ? changedSince(opened,
                        BG2GadgetHelper.heldGadget(Minecraft.getInstance().player))
                : DIRECT_LOADING_UNAVAILABLE;
    }

    private static String changedSince(LoadReceiver opened, ItemStack now) {
        return opened.isSameAs(BG2GadgetHelper.receiver(now)) ? null : Words.TARGET_CHANGED;
    }
}
