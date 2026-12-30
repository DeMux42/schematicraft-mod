package com.schematicraft.create.client;

import com.mojang.logging.LogUtils;
import com.simibubi.create.foundation.utility.CreatePaths;
import com.schematicraft.create.core.SchematicFolder;
import com.schematicraft.create.core.WatchedFile;
import com.schematicraft.lib.client.gui.EditorJourney;
import com.schematicraft.lib.client.gui.LibraryScreen;
import com.schematicraft.lib.client.gui.LoadLimits;
import com.schematicraft.lib.client.gui.TargetCatalog;
import com.schematicraft.lib.client.gui.TargetDevice;
import com.schematicraft.lib.client.gui.UploadSource;
import com.schematicraft.lib.client.gui.Words;
import com.schematicraft.lib.core.BackgroundWork;
import com.schematicraft.lib.core.UploadOutcome;
import com.schematicraft.lib.core.UploadRequest;
import com.schematicraft.upload.EditorUpload;
import com.schematicraft.upload.Parcel;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.BooleanSupplier;

public final class CreateClientSetup {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final TargetDevice.Type TARGET =
            TargetDevice.Type.of("create:schematic_table");

    private static final String TABLE_DEVICE = "Schematic Table";
    private static final SchematicFolder FOLDER = new SchematicFolder(CreatePaths.SCHEMATICS_DIR);

    private CreateClientSetup() {}

    public static void onClientSetup(FMLClientSetupEvent event) {
        LibraryScreen.setLoadHandler(TARGET,
                (target, download, title, wanted) ->
                        loadIntoCreate(download.data(), title, wanted));
        LibraryScreen.setLoadLimits(TARGET, new LoadLimits(0, 0, 64 * 1024 * 1024));

        TargetCatalog.register(new TargetCatalog.Entry(
                TARGET, TABLE_DEVICE, "create:schematic_table",
                "Open a Schematic Table", "Add to Create",
                "Written to Create's schematics folder", "Create",
                "nbt", "Create"));

        LOGGER.info("Schematicraft Create client setup complete");
    }

    public static EditorJourney tableJourney(Screen table,
                                               @Nullable String selectedFile) {
        Path file = FOLDER.locate(selectedFile);
        UploadSource source = file == null ? null : new CreateFileUploadSource(file);
        return new EditorJourney(
                TargetDevice.of(TARGET, TargetDevice.Mode.CLIENT_ONLY),
                source, table, null);
    }

    static CompletableFuture<Boolean> isSaved(String name) {
        return CompletableFuture.supplyAsync(
                () -> FOLDER.find(FOLDER.locate(name)) != null, BackgroundWork.FILES);
    }

    private static CompletableFuture<LibraryScreen.LoadResult> loadIntoCreate(
            byte[] data, String title, BooleanSupplier wanted) {
        return CompletableFuture.supplyAsync(() -> save(title, data, wanted), BackgroundWork.FILES)
                .thenApplyAsync(saved -> showInCreate(saved, wanted), Minecraft.getInstance())
                .exceptionally(failure -> {
                    LOGGER.error("Failed to save schematic", failure);
                    return LibraryScreen.LoadResult.failure(
                            "Could not write to Create's schematics folder");
                });
    }

    @Nullable
    private static Path save(String title, byte[] data, BooleanSupplier wanted) {
        try {
            return FOLDER.save(title, data, wanted);
        } catch (IOException e) {
            throw new CompletionException(e);
        }
    }

    private static LibraryScreen.LoadResult showInCreate(@Nullable Path saved,
                                                         BooleanSupplier wanted) {
        if (saved == null) return LibraryScreen.LoadResult.failure(Words.TARGET_CHANGED);
        String name = saved.getFileName().toString();
        LOGGER.info("Loaded schematic into Create: {}", name);
        refreshCreateFileList();
        if (wanted.getAsBoolean()) SchematicTableIntegration.selectAfterRefresh(name);
        return LibraryScreen.LoadResult.saved();
    }

    private static void refreshCreateFileList() {
        try {
            Class<?> createClient = Class.forName("com.simibubi.create.CreateClient");
            Object sender = createClient.getField("SCHEMATIC_SENDER").get(null);
            sender.getClass().getMethod("refresh").invoke(sender);
        } catch (Throwable t) {
            LOGGER.debug("Could not refresh Create's schematic list ({}). "
                    + "The file is saved; reopen the Schematic Table to see it.",
                    t.getClass().getSimpleName());
        }
    }

    private static final class CreateFileUploadSource implements UploadSource {
        private final Path file;
        private final WatchedFile watched;

        private CreateFileUploadSource(Path file) {
            this.file = file;
            this.watched = new WatchedFile(() -> FOLDER.find(file) != null,
                    BackgroundWork.FILES, Minecraft.getInstance(), Util::getMillis);
        }

        @Override
        public String displayName() {
            return TABLE_DEVICE;
        }

        @Override
        public ItemStack icon() {
            var item = BuiltInRegistries.ITEM.get(
                    ResourceLocation.fromNamespaceAndPath("create", "schematic"));
            return item == null ? ItemStack.EMPTY : new ItemStack(item);
        }

        @Override public boolean isReady() {
            return watched.isPresent();
        }

        @Override
        public List<Candidate> listCandidates() {
            return isReady()
                    ? List.of(new Candidate(file.toString(),
                            file.getFileName().toString(), "Create file"))
                    : List.of();
        }

        @Override
        public String emptyHint() {
            return "Select a schematic file in Create first";
        }

        @Nullable
        @Override
        public String preferredCandidateId() {
            return isReady() ? file.toString() : null;
        }

        @Override
        public boolean stillUploadable(String candidateId) {
            return candidateId.equals(preferredCandidateId());
        }

        @Override
        public CompletableFuture<UploadOutcome> submit(UploadRequest request) {
            return request.buildId().equals(file.toString())
                    ? EditorUpload.send(Parcel.existingFile(
                            () -> FOLDER.find(file), request.images()), request)
                    : EditorUpload.refused(Words.BUILD_UNAVAILABLE);
        }
    }
}
