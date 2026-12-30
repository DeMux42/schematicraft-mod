package com.schematicraft.upload;

import com.mojang.logging.LogUtils;
import com.schematicraft.lib.client.Screenshots;
import com.schematicraft.lib.client.gui.Words;
import com.schematicraft.lib.core.TempFiles;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.Supplier;

public final class Parcel {
    public record Contents(Path build, List<Path> images) {}

    @FunctionalInterface
    public interface Packer {
        Contents pack(Parcel parcel) throws Exception;
    }

    @FunctionalInterface
    public interface BuildWriter {
        void write(Path target) throws Exception;
    }

    private static final Logger LOGGER = LogUtils.getLogger();

    private final List<Path> temporary = new ArrayList<>();

    private Parcel() {}

    public static Packer existingFile(Supplier<Path> finder, List<Path> screenshots) {
        return parcel -> {
            Path build = finder.get();
            if (build == null) throw new IllegalStateException(Words.BUILD_UNAVAILABLE);
            screenshots.forEach(Screenshots::read);
            return new Contents(build, screenshots);
        };
    }

    public static Packer writtenFile(BuildWriter build, String suffix, List<Path> screenshots) {
        return parcel -> {
            List<Path> jpegs = new ArrayList<>();
            for (Path screenshot : screenshots) {
                var image = Screenshots.read(screenshot);
                Path jpeg = parcel.newFile("sc_img_", ".jpg");
                Screenshots.writeJpeg(image, jpeg);
                jpegs.add(jpeg);
            }
            Path file = parcel.newFile("schematicraft_upload_", suffix);
            build.write(file);
            return new Contents(file, jpegs);
        };
    }

    static <T> CompletableFuture<T> send(Packer packer, Executor worker, Executor clientThread,
                                         Function<Contents, CompletableFuture<T>> sender) {
        Parcel parcel = new Parcel();
        return CompletableFuture.supplyAsync(() -> parcel.pack(packer), worker)
                .thenComposeAsync(sender, clientThread)
                .whenComplete((sent, failure) -> parcel.discard());
    }

    private Contents pack(Packer packer) {
        try {
            return packer.pack(this);
        } catch (Exception e) {
            throw new CompletionException(e);
        }
    }

    private Path newFile(String prefix, String suffix) throws IOException {
        Path file = Files.createTempFile(prefix, suffix);
        temporary.add(file);
        return file;
    }

    private void discard() {
        for (Path file : temporary) {
            try {
                TempFiles.delete(file);
            } catch (RuntimeException e) {
                LOGGER.warn("Temporary upload file could not be deleted", e);
            }
        }
    }
}
