package com.schematicraft.create.core;

import com.schematicraft.Checks;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

public final class SchematicFolderCheck {
    private static final Checks CHECKS = new Checks("SchematicFolderCheck");
    private static final byte[] DATA = "blocks".getBytes();
    private static final int WRITERS = 8;
    private static final int ROUNDS = 25;

    private static Path base;

    public static void main(String[] args) throws Exception {
        base = Files.createTempDirectory("folder_check_");
        try {
            takenNamesAreKept();
            writersAtTheSameMomentShareNothing();
            anUnwantedBuildWritesNothing();
            aFailedWriteLeavesNoFile();
            namesStayInsideTheFolder();
            onlyRealFilesAreFound();
        } finally {
            try (Stream<Path> files = Files.walk(base)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(file);
                }
            }
        }
        CHECKS.finish();
    }

    private static List<String> names(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(file -> file.getFileName().toString()).sorted().toList();
        }
    }

    private static String saved(SchematicFolder folder, String title) throws IOException {
        return folder.save(title, DATA, () -> true).getFileName().toString();
    }

    private static void takenNamesAreKept() throws IOException {
        Path root = Files.createDirectory(base.resolve("taken"));
        Files.writeString(root.resolve("House.nbt"), "mine");
        Files.createDirectory(root.resolve("House_1.nbt"));
        SchematicFolder folder = new SchematicFolder(root);
        CHECKS.eq("the next free name", "House_2.nbt", saved(folder, "House"));
        CHECKS.eq("and the one after", "House_3.nbt", saved(folder, "House"));
        CHECKS.eq("the player's file is untouched", "mine",
                Files.readString(root.resolve("House.nbt")));
        CHECKS.eq("the bytes are written", "blocks",
                Files.readString(root.resolve("House_2.nbt")));
    }

    private static void writersAtTheSameMomentShareNothing() throws Exception {
        Path root = base.resolve("together");
        SchematicFolder folder = new SchematicFolder(root);
        ExecutorService writers = Executors.newFixedThreadPool(WRITERS);
        Set<Path> files = new TreeSet<>();
        int overwritten = 0;
        try {
            for (int round = 0; round < ROUNDS; round++) {
                CyclicBarrier together = new CyclicBarrier(WRITERS);
                List<CompletableFuture<Path>> saves = new ArrayList<>();
                for (int writer = 0; writer < WRITERS; writer++) {
                    byte[] own = ("writer " + round + "/" + writer).getBytes();
                    saves.add(CompletableFuture.supplyAsync(() -> {
                        try {
                            together.await();
                            return folder.save("Castle", own, () -> true);
                        } catch (Exception e) {
                            throw new IllegalStateException(e);
                        }
                    }, writers));
                }
                for (int writer = 0; writer < WRITERS; writer++) {
                    Path file = saves.get(writer).join();
                    files.add(file);
                    if (!Files.readString(file).equals("writer " + round + "/" + writer)) {
                        overwritten++;
                    }
                }
            }
        } finally {
            writers.shutdown();
        }
        CHECKS.eq("every save has its own file", WRITERS * ROUNDS, files.size());
        CHECKS.eq("no save is overwritten", 0, overwritten);
    }

    private static void anUnwantedBuildWritesNothing() throws IOException {
        Path root = base.resolve("unwanted");
        SchematicFolder folder = new SchematicFolder(root);
        CHECKS.eq("a stale target gets no file", null, folder.save("House", DATA, () -> false));
        CHECKS.eq("not even a folder", false, Files.exists(root));
    }

    private static void aFailedWriteLeavesNoFile() throws IOException {
        Path root = base.resolve("failed");
        SchematicFolder folder = new SchematicFolder(root);
        CHECKS.fails("the failure comes through", () -> {
            try {
                folder.save("House", null, () -> true);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
        CHECKS.eq("no half file", List.of(), names(root));
        CHECKS.eq("the name is free again", "House.nbt", saved(folder, "House"));
    }

    private static void namesStayInsideTheFolder() throws IOException {
        Path root = base.resolve("names");
        SchematicFolder folder = new SchematicFolder(root);
        CHECKS.eq("no title", "schematic.nbt", saved(folder, null));
        CHECKS.eq("a blank title", "schematic_1.nbt", saved(folder, "  "));
        CHECKS.eq("an extension is not doubled", "Tower.nbt", saved(folder, "Tower.nbt"));
        CHECKS.eq("a path is only a name", ".._.._evil.nbt", saved(folder, "../../evil"));
        CHECKS.eq("a long title is cut", "a".repeat(60) + ".nbt", saved(folder, "a".repeat(90)));
        CHECKS.eq("all in the folder", 5, names(root).size());
        CHECKS.eq("nothing beside it", false, Files.exists(base.resolve("evil.nbt")));
    }

    private static void onlyRealFilesAreFound() throws IOException {
        Path root = base.resolve("find");
        SchematicFolder folder = new SchematicFolder(root);
        CHECKS.eq("no folder yet", null, folder.find(folder.locate("House.nbt")));
        saved(folder, "House");
        Files.writeString(base.resolve("outside.nbt"), "x");
        CHECKS.eq("a saved file", root.resolve("House.nbt").toRealPath(),
                folder.find(folder.locate("House.nbt")));
        CHECKS.eq("a missing file", null, folder.find(folder.locate("Gone.nbt")));
        CHECKS.eq("nothing selected", null, folder.locate(null));
        CHECKS.eq("the folder itself", null, folder.locate("."));
        CHECKS.eq("a file outside", null, folder.locate("../outside.nbt"));
        CHECKS.eq("a file outside, already located", null,
                folder.find(base.resolve("outside.nbt")));
        CHECKS.eq("not a name", null, folder.locate("a\0b"));
        CHECKS.eq("a folder is not a schematic", null,
                folder.find(Files.createDirectory(root.resolve("sub"))));
    }
}
