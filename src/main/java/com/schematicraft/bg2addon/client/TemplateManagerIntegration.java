package com.schematicraft.bg2addon.client;

import com.direwolf20.buildinggadgets2.client.screen.TemplateManagerGUI;
import com.schematicraft.lib.client.gui.LibraryScreen;
import com.schematicraft.lib.client.gui.SchematicraftButton;
import com.schematicraft.lib.config.ModConfig;
import com.schematicraft.lib.client.screen.ApiKeyScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;

public class TemplateManagerIntegration {

    private static final int PANEL_TOP_ABOVE_GUI_TOP = 12;
    private static final int PANEL_BOTTOM_BELOW_GUI_TOP = 179;

    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof TemplateManagerGUI gui)) return;

        int btnX = SchematicraftButton.centeredX(gui.width);
        int btnY = buttonY(gui.height, gui.getGuiTop());

        if (!ModConfig.hasApiKey()) {
            event.addListener(Button.builder(
                    SchematicraftButton.label(false),
                    b -> Minecraft.getInstance().setScreen(new ApiKeyScreen(gui))
            ).bounds(btnX, btnY, SchematicraftButton.WIDTH, SchematicraftButton.HEIGHT)
                    .tooltip(Tooltip.create(SchematicraftButton.setupTooltip()))
                    .build());
            return;
        }

        event.addListener(Button.builder(
                SchematicraftButton.label(true),
                b -> Minecraft.getInstance().setScreen(
                        new LibraryScreen(ClientSetup.templateJourney(gui)))
        ).bounds(btnX, btnY, SchematicraftButton.WIDTH, SchematicraftButton.HEIGHT)
                .tooltip(Tooltip.create(Component.literal(
                        "Browse your cloud library.\n"
                        + "Loads into the template slot, so put paper there first. "
                        + "No gadget needed.")))
                .build());
    }

    static int buttonY(int screenHeight, int guiTop) {
        return SchematicraftButton.outsideY(screenHeight, guiTop - PANEL_TOP_ABOVE_GUI_TOP,
                guiTop + PANEL_BOTTOM_BELOW_GUI_TOP);
    }
}
