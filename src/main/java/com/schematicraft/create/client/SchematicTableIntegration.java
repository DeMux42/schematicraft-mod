package com.schematicraft.create.client;

import com.mojang.logging.LogUtils;
import com.simibubi.create.content.schematics.table.SchematicTableScreen;
import com.schematicraft.lib.client.gui.LibraryScreen;
import com.schematicraft.lib.client.gui.SchematicraftButton;
import com.schematicraft.lib.client.screen.ApiKeyScreen;
import com.schematicraft.lib.config.ModConfig;
import com.schematicraft.client.ModKeyBindings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.slf4j.Logger;

import java.util.List;

public class SchematicTableIntegration {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int WINDOW_GAP = 4;

    private static String pendingSelection = null;

    public static void selectAfterRefresh(String fileName) {
        pendingSelection = fileName;
    }

    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof SchematicTableScreen screen)) return;

        applyPendingSelection(screen);

        int btnX = SchematicraftButton.centeredX(screen.width);
        int btnY = buttonY(screen);
        boolean configured = ModConfig.hasApiKey();
        event.addListener(Button.builder(
                SchematicraftButton.label(configured),
                b -> open(screen)
        ).bounds(btnX, btnY, SchematicraftButton.WIDTH, SchematicraftButton.HEIGHT)
                .tooltip(Tooltip.create(configured
                        ? Component.literal(
                                "Browse your cloud library.\n"
                                + "Downloads are written to Create's schematics folder "
                                + "and selected here automatically.")
                        : SchematicraftButton.setupTooltip()))
                .build());
    }

    private static int buttonY(SchematicTableScreen screen) {
        int below = screen.getGuiTop() + screen.getYSize() + WINDOW_GAP;
        if (below + SchematicraftButton.HEIGHT <= screen.height) return below;
        int above = screen.getGuiTop() - WINDOW_GAP - SchematicraftButton.HEIGHT;
        if (above >= 0) return above;
        return Math.max(0, screen.height - SchematicraftButton.HEIGHT);
    }

    private static void open(SchematicTableScreen screen) {
        Minecraft.getInstance().setScreen(ModConfig.hasApiKey()
                ? new LibraryScreen(CreateClientSetup.tableJourney(
                        screen, selectedSchematicFile(screen)))
                : new ApiKeyScreen(screen));
    }

    public static void onKeyPressed(ScreenEvent.KeyPressed.Pre event) {
        if (!(event.getScreen() instanceof SchematicTableScreen screen)) return;
        if (!ModKeyBindings.OPEN_SCHEMATICRAFT.matches(event.getKeyCode(), event.getScanCode())) return;
        open(screen);
        event.setCanceled(true);
    }

    private static String selectedSchematicFile(SchematicTableScreen screen) {
        try {
            Object picker = findFilePicker(screen);
            if (picker == null) return null;
            int index = (int) picker.getClass().getMethod("getState").invoke(picker);

            Class<?> createClient = Class.forName("com.simibubi.create.CreateClient");
            Object sender = createClient.getField("SCHEMATIC_SENDER").get(null);
            Object listed = sender.getClass().getMethod("getAvailableSchematics").invoke(sender);
            if (!(listed instanceof List<?> available)
                    || index < 0 || index >= available.size()) return null;
            Object selected = available.get(index);
            return selected instanceof Component component
                    ? component.getString() : null;
        } catch (Throwable t) {
            LOGGER.debug("Could not read Create's selected schematic: {}",
                    t.getClass().getSimpleName());
            return null;
        }
    }

    private static void applyPendingSelection(SchematicTableScreen screen) {
        applyPendingSelection(screen, true);
    }

    private static void applyPendingSelection(SchematicTableScreen screen,
                                              boolean allowDeferredRetry) {
        String wanted = pendingSelection;
        if (wanted == null) return;

        try {
            int index = indexOfSchematic(wanted);
            if (index < 0) {
                if (allowDeferredRetry) {
                    CreateClientSetup.isSaved(wanted).thenAcceptAsync(
                            saved -> retrySelection(screen, wanted, saved),
                            Minecraft.getInstance());
                } else {
                    LOGGER.debug("Downloaded schematic {} is not in Create's list yet", wanted);
                }
                return;
            }

            Object picker = findFilePicker(screen);
            if (picker == null) return;

            picker.getClass().getMethod("setState", int.class).invoke(picker, index);
            pendingSelection = null;
            LOGGER.info("Preselected {} in the Schematic Table (index {})", wanted, index);
        } catch (Throwable t) {
            LOGGER.debug("Could not preselect the downloaded schematic: {}",
                    t.getClass().getSimpleName());
        }
    }

    private static void retrySelection(SchematicTableScreen screen, String wanted,
                                       boolean saved) {
        if (!wanted.equals(pendingSelection)) return;
        if (!saved) {
            pendingSelection = null;
            LOGGER.debug("Downloaded schematic {} is no longer available", wanted);
        } else if (Minecraft.getInstance().screen == screen) {
            applyPendingSelection(screen, false);
        }
    }

    private static int indexOfSchematic(String fileName) throws Exception {
        Class<?> createClient = Class.forName("com.simibubi.create.CreateClient");
        Object sender = createClient.getField("SCHEMATIC_SENDER").get(null);
        Object listed = sender.getClass().getMethod("getAvailableSchematics").invoke(sender);
        if (!(listed instanceof List<?> available)) return -1;

        for (int i = 0; i < available.size(); i++) {
            if (available.get(i) instanceof Component entry
                    && entry.getString().equals(fileName)) {
                return i;
            }
        }
        return -1;
    }

    private static Object findFilePicker(SchematicTableScreen screen) {
        Object found = null;
        for (GuiEventListener child : screen.children()) {
            if (!isScrollInput(child.getClass())) continue;
            if (found != null) {
                LOGGER.debug("Schematic Table has more than one scroll input, "
                        + "skipping preselection");
                return null;
            }
            found = child;
        }
        return found;
    }

    private static boolean isScrollInput(Class<?> type) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            if (c.getSimpleName().equals("ScrollInput")) return true;
        }
        return false;
    }
}
