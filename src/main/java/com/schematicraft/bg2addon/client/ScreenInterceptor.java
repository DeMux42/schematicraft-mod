package com.schematicraft.bg2addon.client;

import com.direwolf20.buildinggadgets2.client.screen.ModeRadialMenu;
import com.direwolf20.buildinggadgets2.common.items.BaseGadget;
import com.direwolf20.buildinggadgets2.common.items.GadgetCopyPaste;
import com.direwolf20.buildinggadgets2.common.items.GadgetCutPaste;
import com.schematicraft.lib.client.gui.LibraryScreen;
import com.schematicraft.lib.client.gui.SchematicraftButton;
import com.schematicraft.lib.client.screen.ApiKeyScreen;
import com.schematicraft.lib.config.ModConfig;
import com.schematicraft.lib.network.ServerMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;

public class ScreenInterceptor {

    private static final int MODE_WHEEL_DIAMETER = 160;

    public static void onScreenOpen(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof ModeRadialMenu screen)) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        var gadget = BaseGadget.getGadget(mc.player);
        if (gadget.isEmpty()) return;
        if (!(gadget.getItem() instanceof GadgetCopyPaste)
                && !(gadget.getItem() instanceof GadgetCutPaste)) return;

        int x = SchematicraftButton.centeredX(screen.width);
        int y = SchematicraftButton.standardY(screen.height, MODE_WHEEL_DIAMETER);

        if (!ModConfig.hasApiKey()) {
            event.addListener(Button.builder(
                    SchematicraftButton.label(false),
                    b -> mc.setScreen(new ApiKeyScreen(null))
            ).bounds(x, y, SchematicraftButton.WIDTH, SchematicraftButton.HEIGHT)
                    .tooltip(Tooltip.create(SchematicraftButton.setupTooltip()))
                    .build());
            return;
        }

        event.addListener(Button.builder(
                SchematicraftButton.label(true),
                b -> {
                    var journey = ClientSetup.resolveHeldJourney(mc.player);
                    mc.setScreen(new LibraryScreen(
                            journey != null ? journey
                                    : com.schematicraft.lib.client.gui.EditorJourney.browse()));
                }
        ).bounds(x, y, SchematicraftButton.WIDTH, SchematicraftButton.HEIGHT)
                .tooltip(Tooltip.create(Component.literal(
                        "Browse your cloud library.\n"
                        + (ServerMode.isDirectModeAvailable()
                                ? "Loads into the gadget you are holding."
                                : LoadBlockers.SERVER_LACKS_MOD))))
                .build());
    }
}
