package com.schematicraft.bg2addon.client;

import com.schematicraft.Checks;
import com.schematicraft.bg2addon.integration.BG2GadgetHelper;
import com.schematicraft.bg2addon.network.ServerOperationLimits;
import com.schematicraft.lib.client.gui.SchematicraftButton;
import net.minecraft.nbt.CompoundTag;

public final class ClientSetupCheck {
    private static final Checks CHECKS = new Checks("ClientSetupCheck");

    public static void main(String[] args) {
        onlyBoxesThatCannotLoadAreRefused();
        theButtonStaysOffThePanel();
        CHECKS.finish();
    }

    private static void theButtonStaysOffThePanel() {
        int wrong = 0;
        for (int height = 240; height <= 1440; height++) {
            int guiTop = (height - 166) / 2;
            int top = TemplateManagerIntegration.buttonY(height, guiTop);
            int bottom = top + SchematicraftButton.HEIGHT;
            boolean above = bottom <= guiTop - 12;
            boolean below = top >= guiTop + 166 + 13;
            if (top < 0 || bottom > height || !above && !below) wrong++;
        }
        CHECKS.eq("1080p at GUI scale 4 puts it 4 below the panel", 235,
                TemplateManagerIntegration.buttonY(270, 52));
        CHECKS.eq("the button is on screen and clear of the panel at every height", 0, wrong);
    }

    private static boolean isRefused(int boxCells, boolean gadget) {
        return (gadget ? ClientSetup.GADGET_LIMITS : ClientSetup.TEMPLATE_LIMITS)
                .refusal(1_024, boxCells, "Table") != null;
    }

    private static int smallestTemplateBytes(int boxCells) {
        CompoundTag template = new CompoundTag();
        template.putIntArray("statelist", new int[boxCells]);
        return template.sizeInBytes();
    }

    private static void onlyBoxesThatCannotLoadAreRefused() {
        int gadgetMost = ServerOperationLimits.MAX_BLOCKS;
        CHECKS.eq("the most the server takes", false, isRefused(gadgetMost, true));
        CHECKS.eq("one cell more than the server takes", true, isRefused(gadgetMost + 1, true));

        int templateMost = BG2GadgetHelper.MAX_TEMPLATE_NBT_BYTES / 4;
        CHECKS.eq("a box that may still fit", false, isRefused(templateMost, false));
        CHECKS.eq("the first box refused", true, isRefused(templateMost + 1, false));
        CHECKS.eq("is one no template can carry", true,
                smallestTemplateBytes(templateMost + 1) > BG2GadgetHelper.MAX_TEMPLATE_NBT_BYTES);
    }
}
