package com.schematicraft.create.core;

import com.schematicraft.lib.core.TempFiles;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.function.BooleanSupplier;

public final class SchematicFolder {
    private static final String EXTENSION = ".nbt";
    private static final int MAX_NAME_LENGTH = 60;
    private static final int MAX_COPIES = 10_000;

    private final Path root;

    public SchematicFolder(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    @Nullable
    public Path locate(@Nullable String name) {
        if (name == null || name.isBlank()) return null;
        try {
            Path file = root.resolve(name).normalize();
            return file.startsWith(root) && !file.equals(root) ? file : null;
        } catch (InvalidPathException e) {
            return null;
        }
    }

    @Nullable
    public Path find(@Nullable Path file) {
        if (file == null || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) return null;
        try {
            Path real = file.toRealPath();
            return real.startsWith(root.toRealPath()) ? real : null;
        } catch (IOException e) {
            return null;
        }
    }

    @Nullable
    public Path save(@Nullable String title, byte[] data, BooleanSupplier wanted)
            throws IOException {
        if (!wanted.getAsBoolean()) return null;
        Files.createDirectories(root);
        String name = safeName(title);
        for (int copy = 0; copy < MAX_COPIES; copy++) {
            Path file = root.resolve(name + (copy == 0 ? "" : "_" + copy) + EXTENSION);
            if (Files.exists(file, LinkOption.NOFOLLOW_LINKS)) continue;
            OutputStream out;
            try {
                out = Files.newOutputStream(file,
                        StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            } catch (FileAlreadyExistsException taken) {
                continue;
            }
            fill(file, out, data);
            return file;
        }
        throw new FileAlreadyExistsException(name + EXTENSION);
    }

    private static void fill(Path file, OutputStream created, byte[] data) throws IOException {
        boolean whole = false;
        try (OutputStream out = created) {
            out.write(data);
            whole = true;
        } finally {
            if (!whole) TempFiles.delete(file);
        }
    }

    private static String safeName(@Nullable String title) {
        String name = title == null ? ""
                : title.trim().replaceAll("[^a-zA-Z0-9._\\- ]", "_").trim();
        if (name.length() > MAX_NAME_LENGTH) name = name.substring(0, MAX_NAME_LENGTH).trim();
        if (name.isEmpty() || name.equals(".")) name = "schematic";
        return name.endsWith(EXTENSION)
                ? name.substring(0, name.length() - EXTENSION.length()) : name;
    }
}
