package com.schematicraft.lib.client.gui;

import com.schematicraft.Checks;
import com.schematicraft.lib.client.CameraMode;
import com.schematicraft.lib.client.gui.ScreenStage.Draw;
import com.schematicraft.lib.client.screen.ApiKeyScreen;
import com.schematicraft.lib.config.ModConfig;
import com.schematicraft.lib.core.ApiFailure;
import com.schematicraft.lib.core.BundleEntry;
import com.schematicraft.lib.core.DiscoverState;
import com.schematicraft.lib.core.LibraryState;
import com.schematicraft.lib.core.SchematicEntry;
import com.schematicraft.lib.core.UploadOutcome;
import com.schematicraft.lib.core.UploadRequest;
import com.sun.net.httpserver.HttpServer;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.LoadingModList;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

public final class LibraryScreenCheck {
    private static final Checks CHECKS = new Checks("LibraryScreenCheck");
    static final TargetDevice.Type TABLE = TargetDevice.Type.of("test:table");
    private static final String NEEDS_PAPER = "Put paper in the table";
    private static ItemStack slot;
    @Nullable private static String blocker;
    private static boolean uploadable = true;

    static final UploadSource SOURCE = new UploadSource() {
        @Override public String displayName() { return "Template Manager"; }
        @Override public ItemStack icon() { return TargetCatalog.get(TABLE).icon(); }
        @Override public List<Candidate> listCandidates() {
            return uploadable ? List.of(new Candidate("1", "Hut", null)) : List.of();
        }
        @Override public String emptyHint() { return "Save a template first"; }
        @Override public CompletableFuture<UploadOutcome> submit(UploadRequest request) {
            throw new AssertionError("nothing is uploaded here");
        }
    };

    public static void main(String[] args) throws Exception {
        prepare();
        tabFollowsTheScreen();
        tabSkipsWhatCannotBeUsed();
        focusIsRead();
        enterDoesWhatIsFocused();
        escapeStepsBack();
        paletteShortcut();
        cameraShortcutIsForOwnBuilds();
        uploadIgnoresTheSelection();
        myLibraryStartsOnItsFirstBuild();
        resultsShowInTheFrameTheyArrive();
        theSearchBoxSaysWhatItSearches();
        anEmptyFieldKeepsItsHint();
        clicksLandWhereButtonsAreDrawn();
        uploadAndLoadEndAtTheirBorders();
        theBlockerIsOnTheButton();
        aBoxThatCannotLoadIsSaidBeforeTheDownload();
        hiddenBundlesOpenFromTheKeyboard();
        thePreviewOnlyPromisesWhatItCanDo();
        refusedScreenshotsAreSaidOnce();
        theKeyButtonOpensTheKeyScreen();
        cancelReturnsToTheSameTab();
        connectReturnsToTheSameTabWithoutTheOldBuilds();
        CHECKS.finish();
    }

    static void prepare() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ScreenStage.open(glyph -> glyph == ' ' ? 4 : 6);
        TargetCatalog.register(new TargetCatalog.Entry(TABLE, "Template Manager",
                "minecraft:crafting_table", "Open one", "Load into Template", "Slot 1",
                "template", "json", "Test", new TargetCatalog.Receiver(() -> slot, "Needs paper")));
    }

    static LibraryScreen screen(int width, int height, boolean own, EditorJourney journey,
                                String... bundles) {
        GridState.forgetAccount();
        UploadScreen.clearDraft();
        ScreenStage.OPENED.clear();
        ScreenStage.SPOKEN.clear();
        List<SchematicEntry> builds = new ArrayList<>();
        for (int i = 0; i < 24; i++) builds.add(build("b" + i, own));
        List<BundleEntry> entries = new ArrayList<>();
        for (String name : bundles) {
            entries.add(new BundleEntry(name, name, null, List.of(build("in " + name, own))));
        }
        LibraryState library = LibraryState.get();
        library.completeLoad(library.beginLoad(), entries, builds);
        DiscoverState discover = DiscoverState.get();
        discover.reset();
        discover.addPage(discover.beginFetch("", 1), builds, 1, false, 24);
        LibraryScreen screen = new LibraryScreen(journey);
        screen.init(Minecraft.getInstance(), width, height);
        screen.tick();
        return screen;
    }

    private static SchematicEntry build(String id, boolean own) {
        return new SchematicEntry(id, "Build " + id, null, "Someone", null, 0, true,
                4210, 24, 31, 19, own);
    }

    static EditorJourney table() {
        return new EditorJourney(TargetDevice.of(TABLE, TargetDevice.Mode.SERVER, () -> blocker),
                SOURCE, null, null);
    }

    private static LibraryScreen ready(boolean own) {
        slot = new ItemStack(Items.PAPER);
        blocker = null;
        uploadable = true;
        return screen(480, 270, own, table());
    }

    private static LibraryScreen blocked(boolean own) {
        slot = ItemStack.EMPTY;
        blocker = NEEDS_PAPER;
        uploadable = true;
        return screen(480, 270, own, table());
    }

    private static void press(LibraryScreen screen, int key, int modifiers) {
        screen.keyPressed(key, 0, modifiers);
    }

    private static void press(LibraryScreen screen, int key) {
        press(screen, key, 0);
    }

    private static List<String> tabRound(LibraryScreen screen, int modifiers) {
        ScreenStage.SPOKEN.clear();
        for (int i = 0; i < 8; i++) {
            press(screen, GLFW.GLFW_KEY_TAB, modifiers);
            if (ScreenStage.SPOKEN.getLast().equals(Words.SEARCH_HINT)) break;
        }
        return List.copyOf(ScreenStage.SPOKEN);
    }

    private static void tabFollowsTheScreen() {
        List<String> forward = List.of("Upload from Template Manager button",
                "Load into Template, Template Manager button", "Palette button",
                "Add screenshots button", "Discover tab", "API key button", Words.SEARCH_HINT);
        LibraryScreen screen = ready(true);
        CHECKS.eq("Tab goes from the search box through the screen", forward,
                tabRound(screen, 0));
        List<String> backward = new ArrayList<>(forward.subList(0, forward.size() - 1).reversed());
        backward.add(Words.SEARCH_HINT);
        CHECKS.eq("Shift+Tab goes back", backward, tabRound(screen, GLFW.GLFW_MOD_SHIFT));
    }

    private static void tabSkipsWhatCannotBeUsed() {
        CHECKS.eq("someone else's build takes no screenshots", false,
                tabRound(ready(false), 0).contains("Add screenshots button"));
        blocked(true);
        uploadable = false;
        CHECKS.eq("a blocked load and an empty source are skipped",
                List.of("Palette button", "Add screenshots button", "Discover tab",
                        "API key button", Words.SEARCH_HINT),
                tabRound(screen(480, 270, true, table()), 0));
        uploadable = true;
    }

    private static void focusIsRead() {
        LibraryScreen screen = ready(true);
        press(screen, GLFW.GLFW_KEY_DOWN);
        CHECKS.eq("the selected build is read", "Build b6, 7 of 24",
                ScreenStage.SPOKEN.getLast());
        for (int i = 0; i < 5; i++) press(screen, GLFW.GLFW_KEY_TAB);
        press(screen, GLFW.GLFW_KEY_RIGHT);
        CHECKS.eq("the other tab is read", "My Library tab", ScreenStage.SPOKEN.getLast());
    }

    private static void enterDoesWhatIsFocused() {
        LibraryScreen screen = blocked(true);
        press(screen, GLFW.GLFW_KEY_ENTER);
        CHECKS.eq("Enter loads the selected build", true, says(screen, NEEDS_PAPER));
        CHECKS.eq("Enter opens nothing else", 0, ScreenStage.OPENED.size());

        LibraryScreen palette = blocked(false);
        press(palette, GLFW.GLFW_KEY_TAB);
        press(palette, GLFW.GLFW_KEY_TAB);
        press(palette, GLFW.GLFW_KEY_ENTER);
        CHECKS.eq("Enter on Palette opens it", true,
                ScreenStage.OPENED.getLast() instanceof PaletteScreen);

        LibraryScreen scope = ready(false);
        press(scope, GLFW.GLFW_KEY_TAB, GLFW.GLFW_MOD_SHIFT);
        press(scope, GLFW.GLFW_KEY_TAB, GLFW.GLFW_MOD_SHIFT);
        press(scope, GLFW.GLFW_KEY_RIGHT);
        press(scope, GLFW.GLFW_KEY_ENTER);
        CHECKS.eq("Enter on a tab opens it", true, says(scope, Words.LIBRARY_SEARCH_HINT));
    }

    private static void escapeStepsBack() {
        LibraryScreen screen = ready(false);
        screen.charTyped('b', 0);
        press(screen, GLFW.GLFW_KEY_TAB);
        press(screen, GLFW.GLFW_KEY_ESCAPE);
        CHECKS.eq("Esc leaves the button first", 0, ScreenStage.OPENED.size());
        CHECKS.eq("the text stays", true, says(screen, "b"));
        DiscoverState discover = DiscoverState.get();
        long before = discover.revision();
        press(screen, GLFW.GLFW_KEY_RIGHT);
        CHECKS.eq("the arrows move in the grid again", "Build b1, 2 of 24",
                ScreenStage.SPOKEN.getLast());
        CHECKS.eq("nothing was searched", before, discover.revision());

        LibraryScreen library = ready(false);
        press(library, GLFW.GLFW_KEY_ESCAPE);
        CHECKS.eq("Esc then closes the library", 1, ScreenStage.OPENED.size());
    }

    private static void paletteShortcut() {
        LibraryScreen screen = ready(false);
        press(screen, GLFW.GLFW_KEY_P, GLFW.GLFW_MOD_CONTROL);
        CHECKS.eq("Ctrl+P opens the palette", true,
                ScreenStage.OPENED.getLast() instanceof PaletteScreen);
    }

    private static void cameraShortcutIsForOwnBuilds() {
        LibraryScreen theirs = ready(false);
        press(theirs, GLFW.GLFW_KEY_K, GLFW.GLFW_MOD_CONTROL);
        CHECKS.eq("Ctrl+K does nothing on another member's build", false, CameraMode.isActive());
        CHECKS.eq("and says nothing", false, texts(theirs).stream()
                .anyMatch(text -> text.equals(Words.SELECT_FIRST)
                        || text.contains("screenshots")));

        LibraryScreen own = ready(true);
        press(own, GLFW.GLFW_KEY_K, GLFW.GLFW_MOD_CONTROL);
        CHECKS.eq("Ctrl+K opens the camera on an own build", true, CameraMode.isActive());
        CameraMode.cancel();
    }

    private static void uploadIgnoresTheSelection() {
        slot = ItemStack.EMPTY;
        blocker = null;
        LibraryScreen screen = screen(480, 270, true, table());
        DiscoverState discover = DiscoverState.get();
        discover.addPage(discover.beginFetch("", 1), List.of(), 1, false, 0);
        screen.tick();
        List<String> texts = texts(screen);
        CHECKS.eq("an empty bar says what to do", true, texts.contains(Words.SELECT_FIRST));
        CHECKS.eq("it has no buttons", false, texts.contains("Palette")
                || texts.contains("Load into Template"));
        CHECKS.eq("Upload still works", List.of("Upload from Template Manager button",
                "Discover tab", "API key button", Words.SEARCH_HINT), tabRound(screen, 0));

        LibraryScreen nowhere = screen(480, 270, false, EditorJourney.browse());
        CHECKS.eq("without a tool nothing is named", true,
                texts(nowhere).containsAll(List.of("Upload", "No target", "Browse only")));
    }

    private static void myLibraryStartsOnItsFirstBuild() {
        LibraryScreen screen = blocked(true);
        press(screen, GLFW.GLFW_KEY_TAB, GLFW.GLFW_MOD_SHIFT);
        press(screen, GLFW.GLFW_KEY_TAB, GLFW.GLFW_MOD_SHIFT);
        press(screen, GLFW.GLFW_KEY_RIGHT);
        press(screen, GLFW.GLFW_KEY_ENTER);
        CHECKS.eq("switching to My Library selects its first build", true,
                says(screen, "Build b0"));

        LibraryState library = LibraryState.get();
        library.reset();
        long ticket = library.beginLoad();
        LibraryScreen opened = new LibraryScreen(table());
        opened.init(Minecraft.getInstance(), 480, 270);
        opened.tick();
        CHECKS.eq("nothing to select while it loads", true, says(opened, Words.SELECT_FIRST));
        library.completeLoad(ticket, List.of(), List.of(build("late", true)));
        opened.tick();
        CHECKS.eq("opening on My Library selects its first build", true,
                says(opened, "Build late"));
        press(opened, GLFW.GLFW_KEY_ENTER);
        CHECKS.eq("the first Enter loads it", true, says(opened, NEEDS_PAPER));
    }

    private static void resultsShowInTheFrameTheyArrive() {
        LibraryScreen screen = ready(false);
        DiscoverState discover = DiscoverState.get();
        long ticket = discover.beginFetch("castle", 1);
        screen.tick();
        CHECKS.eq("the old results are gone", true, says(screen, Words.SELECT_FIRST));
        discover.addPage(ticket, List.of(build("castle", false)), 1, false, 1);
        CHECKS.eq("the new ones need no tick", true, says(screen, "Build castle"));
    }

    private static void theSearchBoxSaysWhatItSearches() {
        LibraryScreen screen = ready(false);
        CHECKS.eq("the hint shows in the empty box", true, says(screen, Words.SEARCH_HINT));
        screen.charTyped('b', 0);
        CHECKS.eq("typing replaces the hint", false, says(screen, Words.SEARCH_HINT));
    }

    private static void anEmptyFieldKeepsItsHint() {
        ready(false);
        UploadScreen.open(table(), null);
        Screen form = ScreenStage.OPENED.getLast();
        form.init(Minecraft.getInstance(), 480, 270);
        EditBox title = (EditBox) form.getFocused();
        CHECKS.eq("the focused title says what it is", List.of("Title (required)"),
                shownIn(title));
        title.setValue("Hut");
        CHECKS.eq("the title replaces it", List.of("Hut"), shownIn(title));
        title.setValue("");
        title.setFocused(false);
        CHECKS.eq("it is said once without focus", List.of("Title (required)"), shownIn(title));
    }

    private static List<String> shownIn(EditBox field) {
        return ScreenStage.record(graphics -> field.render(graphics, -1, -1, 0)).stream()
                .filter(draw -> draw.kind().equals("text") && !draw.text().equals("_"))
                .map(Draw::text).toList();
    }

    private static void clicksLandWhereButtonsAreDrawn() {
        for (int width : new int[] {320, 427, 480, 640, 960}) {
            slot = ItemStack.EMPTY;
            blocker = NEEDS_PAPER;
            LibraryScreen screen = screen(width, 270, false, table());
            ScreenStage.draw(screen, -1, -1);
            Draw border = drawnButton(screen, "Palette", GuiColors.BTN_BG);
            int wrong = 0;
            for (int x = 0; x < width; x++) {
                for (int y = 207; y < 256; y++) {
                    ScreenStage.OPENED.clear();
                    screen.mouseClicked(x + 0.5, y + 0.5, 0);
                    boolean opened = !ScreenStage.OPENED.isEmpty();
                    boolean inside = x >= border.x() && x < border.right()
                            && y >= border.y() && y < border.bottom();
                    if (opened != inside) wrong++;
                }
            }
            CHECKS.eq("Palette is clicked exactly where it is drawn at " + width, 0, wrong);
        }
    }

    private static void uploadAndLoadEndAtTheirBorders() {
        for (int width : new int[] {320, 427, 480, 640, 960}) {
            blocker = NEEDS_PAPER;
            LibraryScreen probe = screen(width, 270, true, table());
            Draw upload = drawnButton(probe, "Upload from",
                    GuiColors.BTN_UPLOAD_BG);
            Draw load = drawnButton(probe, "Load into", GuiColors.BTN_DISABLED_BG);
            for (int side = 0; side < 8; side++) {
                boolean inside = side < 4;
                CHECKS.eq("Upload at " + width + " side " + side, inside,
                        !clicked(width, upload, side).isEmpty());
                CHECKS.eq("Load at " + width + " side " + side, inside,
                        says(clickedScreen(width, load, side), NEEDS_PAPER));
            }
        }
    }

    private static List<?> clicked(int width, Draw button, int side) {
        clickedScreen(width, button, side);
        return List.copyOf(ScreenStage.OPENED);
    }

    private static LibraryScreen clickedScreen(int width, Draw button, int side) {
        LibraryScreen screen = screen(width, 270, true, table());
        ScreenStage.draw(screen, -1, -1);
        int out = side < 4 ? 0 : 1;
        double x = side % 4 == 0 ? button.x() - out
                : side % 4 == 1 ? button.right() - 1 + out : button.x() + 5;
        double y = side % 4 == 2 ? button.y() - out
                : side % 4 == 3 ? button.bottom() - 1 + out : button.y() + 5;
        screen.mouseClicked(x, y, 0);
        return screen;
    }

    private static Draw drawnButton(LibraryScreen screen, String label, int fill) {
        List<Draw> draws = ScreenStage.draw(screen, -1, -1);
        Draw text = draws.stream().filter(draw -> draw.text().startsWith(label)).findFirst()
                .orElseThrow();
        return draws.stream().filter(draw -> draw.kind().equals("fill")
                        && draw.color() == fill
                        && draw.x() <= text.x() && draw.right() >= text.right()
                        && draw.y() <= text.y() && draw.bottom() >= text.bottom())
                .findFirst().orElseThrow();
    }

    private static void theBlockerIsOnTheButton() {
        LibraryScreen screen = blocked(false);
        CHECKS.eq("an empty slot asks for paper", GuiColors.WARNING,
                colorOf(screen, "Needs paper"));
        slot = new ItemStack(Items.PAPER);
        blocker = Words.TARGET_CHANGED;
        LibraryScreen gone = screen(480, 270, false, table());
        CHECKS.eq("any other blocker is unavailable", GuiColors.WARNING,
                colorOf(gone, Words.UNAVAILABLE));
        LibraryScreen open = ready(false);
        CHECKS.eq("a ready button names the tool", GuiColors.TEXT_PRIMARY,
                colorOf(open, "Template Manager"));
        CHECKS.eq("both icons are drawn", List.of("minecraft:crafting_table",
                        "minecraft:crafting_table", "minecraft:paper"),
                ScreenStage.draw(open, -1, -1).stream().filter(d -> d.kind().equals("item"))
                        .map(Draw::text).toList());
    }

    private static void aBoxThatCannotLoadIsSaidBeforeTheDownload() {
        slot = new ItemStack(Items.PAPER);
        blocker = null;
        LibraryScreen.setLoadLimits(TABLE, new LoadLimits(0, 0, 8 * 1024, 1024));
        LibraryScreen screen = screen(960, 540, false, table());
        String refusal = "Too big for Template Manager: 55 KB (limit 8 KB)";
        CHECKS.eq("the load button is off", false,
                tabRound(screen, 0).contains("Load into Template, Template Manager button"));
        Draw button = drawnButton(screen, "Load into", GuiColors.BTN_DISABLED_BG);
        CHECKS.eq("the button says why", true,
                ScreenStage.draw(screen, button.x() + 1, button.y() + 1).stream()
                        .filter(draw -> draw.kind().equals("tooltip")).map(Draw::text)
                        .collect(Collectors.joining(" ")).contains(refusal));
        press(screen, GLFW.GLFW_KEY_ENTER);
        CHECKS.eq("Enter says why and downloads nothing", true, says(screen, refusal));
        LibraryScreen.setLoadLimits(TABLE, LoadLimits.UNLIMITED);
    }

    private static void hiddenBundlesOpenFromTheKeyboard() {
        slot = new ItemStack(Items.PAPER);
        blocker = null;
        LibraryScreen screen = screen(320, 240, false, table(),
                "Medieval", "Redstone", "Farms", "Starter base", "Spawn");
        ScreenStage.draw(screen, -1, -1);
        press(screen, GLFW.GLFW_KEY_TAB, GLFW.GLFW_MOD_SHIFT);
        CHECKS.eq("the key button is last", "API key button", ScreenStage.SPOKEN.getLast());
        press(screen, GLFW.GLFW_KEY_TAB, GLFW.GLFW_MOD_SHIFT);
        CHECKS.eq("the menu is read", "More bundles button", ScreenStage.SPOKEN.getLast());
        press(screen, GLFW.GLFW_KEY_ENTER);
        press(screen, GLFW.GLFW_KEY_ESCAPE);
        CHECKS.eq("Esc closes only the menu", 0, ScreenStage.OPENED.size());
        press(screen, GLFW.GLFW_KEY_ENTER);
        press(screen, GLFW.GLFW_KEY_DOWN);
        String chosen = ScreenStage.SPOKEN.getLast();
        press(screen, GLFW.GLFW_KEY_ENTER);
        press(screen, GLFW.GLFW_KEY_HOME);
        CHECKS.eq("the chosen bundle opens", "Build in " + chosen + ", 1 of 1",
                ScreenStage.SPOKEN.getLast());
    }

    private static void thePreviewOnlyPromisesWhatItCanDo() {
        LibraryScreen screen = ready(false);
        CHECKS.eq("a picture does not offer to expand", false,
                ScreenStage.draw(screen, 40, 230).stream()
                        .anyMatch(draw -> draw.text().equals("Click to expand")));
        screen.mouseClicked(40, 230, 0);
        press(screen, GLFW.GLFW_KEY_P, GLFW.GLFW_MOD_CONTROL);
        CHECKS.eq("clicking it opens nothing over the keys", 1, ScreenStage.OPENED.size());
    }

    private static void refusedScreenshotsAreSaidOnce() {
        ready(true);
        Throwable refusal = new ApiFailure.HttpStatus(404, "");
        new BuildScreenshots().failed(refusal, false);
        LibraryScreen next = new LibraryScreen(table());
        next.init(Minecraft.getInstance(), 480, 270);
        CHECKS.eq("it is said as a status", true, says(next, Words.ADD_FAILED));
        LibraryScreen later = new LibraryScreen(table());
        later.init(Minecraft.getInstance(), 480, 270);
        CHECKS.eq("and only once", false, says(later, Words.ADD_FAILED));
        CHECKS.eq("without a Retry", false, says(next, Words.RETRY));
    }

    private static void theKeyButtonOpensTheKeyScreen() {
        for (int width : new int[] {320, 427, 480, 640, 960}) {
            LibraryScreen screen = screen(width, 270, false, table(),
                    "Medieval", "Redstone", "Farms", "Starter base", "Spawn");
            Draw button = drawnButton(screen, "API key", GuiColors.BTN_BG);
            CHECKS.eq("the key button ends the top bar at " + width, width - 6, button.right());
            CHECKS.eq("its tooltip at " + width, List.of("Change your API key"),
                    ScreenStage.draw(screen, button.x(), button.y()).stream()
                            .filter(draw -> draw.kind().equals("tooltip")).map(Draw::text).toList());
            screen.mouseClicked(button.x() - 1, button.y(), 0);
            CHECKS.eq("beside it nothing opens at " + width, 0, ScreenStage.OPENED.size());
            screen.mouseClicked(button.x(), button.y(), 0);
            CHECKS.eq("a click opens the key screen at " + width, true,
                    ScreenStage.OPENED.getLast() instanceof ApiKeyScreen);
        }
    }

    private static Screen keyScreenFromTheKeyboard(LibraryScreen screen) {
        press(screen, GLFW.GLFW_KEY_TAB, GLFW.GLFW_MOD_SHIFT);
        press(screen, GLFW.GLFW_KEY_ENTER);
        Screen opened = ScreenStage.OPENED.getLast();
        CHECKS.eq("Enter opens the key screen", true, opened instanceof ApiKeyScreen);
        opened.init(Minecraft.getInstance(), 480, 270);
        return opened;
    }

    private static void choose(Screen screen, String label) {
        screen.children().stream().filter(Button.class::isInstance).map(Button.class::cast)
                .filter(button -> button.getMessage().getString().equals(label))
                .findFirst().orElseThrow().onPress();
    }

    private static LibraryScreen returned() {
        LibraryScreen library = (LibraryScreen) ScreenStage.OPENED.getLast();
        library.init(Minecraft.getInstance(), 480, 270);
        library.tick();
        return library;
    }

    private static LibraryScreen onBundle() {
        LibraryScreen screen = screen(480, 270, true, table(), "Medieval", "Redstone");
        press(screen, GLFW.GLFW_KEY_2, GLFW.GLFW_MOD_CONTROL);
        return screen;
    }

    private static void cancelReturnsToTheSameTab() {
        choose(keyScreenFromTheKeyboard(onBundle()), "Cancel");
        LibraryScreen library = returned();
        CHECKS.eq("Cancel returns to My Library", true, says(library, Words.LIBRARY_SEARCH_HINT));
        CHECKS.eq("on the same bundle", GuiColors.BUNDLE_TAB_ACTIVE, colorOf(library, "Redstone"));
        CHECKS.eq("with its builds", true, says(library, "Build in Redstone"));

        choose(keyScreenFromTheKeyboard(ready(false)), "Cancel");
        CHECKS.eq("Cancel returns to Discover", true, says(returned(), Words.SEARCH_HINT));
    }

    private static void connectReturnsToTheSameTabWithoutTheOldBuilds() throws Exception {
        HttpServer server = HttpServer.create(
                new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            boolean status = exchange.getRequestURI().getPath().endsWith("/me/status");
            exchange.sendResponseHeaders(status ? 200 : 503, 0);
            try (var body = exchange.getResponseBody()) {
                body.write("{}".getBytes());
            }
        });
        server.start();
        Files.createDirectories(Path.of("config"));
        Files.writeString(Path.of("config/schematicraft.properties"),
                "allow_insecure_localhost=true\nserver_url=http://127.0.0.1:"
                        + server.getAddress().getPort());
        ModConfig.init();

        LibraryScreen before = onBundle();
        CHECKS.eq("the old account has builds", true, says(before, "Build in Redstone"));
        Screen form = keyScreenFromTheKeyboard(before);
        ((EditBox) form.getFocused()).setValue("sk_test_other");
        choose(form, "Connect");
        long deadline = System.currentTimeMillis() + 10_000;
        while (ScreenStage.OPENED.getLast() == form && System.currentTimeMillis() < deadline) {
            Thread.sleep(10);
        }
        CHECKS.eq("the new key is saved", "sk_test_other", ModConfig.getApiKey());
        LibraryScreen library = returned();
        List<String> texts = texts(library);
        CHECKS.eq("Connect returns to My Library", true,
                texts.contains(Words.LIBRARY_SEARCH_HINT));
        CHECKS.eq("the old builds and bundles are gone", List.of(), texts.stream()
                .filter(text -> text.startsWith("Build ") || text.equals("Redstone")).toList());
        CHECKS.eq("the next library opens there too", true,
                new GridState().getScope() == GridState.Scope.MY_LIBRARY);
        server.stop(0);
    }

    private static List<String> texts(LibraryScreen screen) {
        return ScreenStage.draw(screen, -1, -1).stream()
                .filter(draw -> draw.kind().equals("text")).map(Draw::text).toList();
    }

    private static boolean says(LibraryScreen screen, String text) {
        return texts(screen).contains(text);
    }

    private static int colorOf(LibraryScreen screen, String text) {
        return ScreenStage.draw(screen, -1, -1).stream()
                .filter(draw -> draw.text().equals(text)).findFirst().orElseThrow().color();
    }
}
