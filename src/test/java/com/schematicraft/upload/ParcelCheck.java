package com.schematicraft.upload;

import com.schematicraft.Checks;
import com.schematicraft.lib.client.gui.Words;
import com.schematicraft.lib.core.ApiFailure;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

public final class ParcelCheck {
    private static final Checks CHECKS = new Checks("ParcelCheck");
    private static final String BUILD = "{\"name\":\"build\"}";

    private static Path folder;
    private static Path good;
    private static long leftBefore;

    public static void main(String[] args) throws Exception {
        folder = Files.createTempDirectory("parcel_check_");
        try {
            good = png("good.png");
            leftBefore = temporaryFiles();
            packsReadableScreenshots();
            refusesBadScreenshots();
            refusesABuildThatCannotBeWritten();
            cleansUpWhenTheServerRefuses();
            keepsSuccessWhenCleanupFails();
        } finally {
            deleteAll(folder);
        }
        CHECKS.finish();
    }

    private static final class Outbox {
        Parcel.Contents sent;
        List<String> formats;
        CompletableFuture<String> answer = CompletableFuture.completedFuture("saved");

        CompletableFuture<String> send(Parcel.Contents contents) {
            sent = contents;
            formats = contents.images().stream().map(ParcelCheck::format).toList();
            return answer;
        }
    }

    private static CompletableFuture<String> send(Parcel.Packer packer, Outbox outbox) {
        return Parcel.send(packer, Runnable::run, Runnable::run, outbox::send);
    }

    private static Parcel.Packer written(List<Path> screenshots) {
        return Parcel.writtenFile(target -> Files.writeString(target, BUILD),
                ".json", screenshots);
    }

    private static void packsReadableScreenshots() throws Exception {
        Outbox outbox = new Outbox();
        CHECKS.eq("written build sent", "saved", send(written(List.of(good, good)), outbox).join());
        CHECKS.eq("screenshots sent as JPEG", List.of("jpeg", "jpeg"), outbox.formats);
        CHECKS.eq("temporary files gone", 0L, temporaryFiles());
        CHECKS.eq("original kept", true, Files.exists(good));

        Path existing = Files.writeString(folder.resolve("house.nbt"), BUILD);
        CHECKS.eq("existing build sent", "saved",
                send(Parcel.existingFile(() -> existing, List.of(good)), outbox).join());
        CHECKS.eq("existing files sent as they are",
                new Parcel.Contents(existing, List.of(good)), outbox.sent);
        CHECKS.eq("existing build kept", true, Files.exists(existing));
        CHECKS.eq("original still kept", true, Files.exists(good));

        Outbox untouched = new Outbox();
        CHECKS.eq("a build gone since it was chosen", Words.BUILD_UNAVAILABLE,
                ApiFailure.uploadRefusal(failureOf(
                        send(Parcel.existingFile(() -> null, List.of(good)), untouched))));
        CHECKS.eq("a build gone: nothing sent", null, untouched.sent);
    }

    private static void refusesBadScreenshots() throws Exception {
        Path missing = folder.resolve("missing.png");
        Path text = Files.writeString(folder.resolve("text.png"), "not an image");
        byte[] bytes = Files.readAllBytes(good);
        Path cutShort = Files.write(folder.resolve("cut.png"),
                Arrays.copyOf(bytes, bytes.length / 2));
        byte[] scrambled = bytes.clone();
        Arrays.fill(scrambled, 8, bytes.length - 12, (byte) 7);
        Path corrupt = Files.write(folder.resolve("corrupt.png"), scrambled);
        Path existing = Files.writeString(folder.resolve("tower.nbt"), BUILD);

        for (Path bad : List.of(missing, text, cutShort, corrupt)) {
            List<Path> screenshots = List.of(good, bad);
            refuses("written build, " + bad.getFileName(), written(screenshots));
            refuses("existing build, " + bad.getFileName(),
                    Parcel.existingFile(() -> existing, screenshots));
        }
        CHECKS.eq("bad original kept", true, Files.exists(corrupt));
        CHECKS.eq("good original kept", true, Files.exists(good));
    }

    private static void refuses(String what, Parcel.Packer packer) throws IOException {
        Outbox outbox = new Outbox();
        CHECKS.eq(what + ": reason", Words.UNREADABLE_SCREENSHOT,
                ApiFailure.uploadRefusal(failureOf(send(packer, outbox))));
        CHECKS.eq(what + ": nothing sent", null, outbox.sent);
        CHECKS.eq(what + ": temporary files gone", 0L, temporaryFiles());
    }

    private static void refusesABuildThatCannotBeWritten() throws Exception {
        Outbox outbox = new Outbox();
        Parcel.Packer packer = Parcel.writtenFile(target -> {
            throw new IOException("disk full");
        }, ".json", List.of(good));
        CHECKS.eq("build not written", "disk full",
                ApiFailure.rootMessage(failureOf(send(packer, outbox))));
        CHECKS.eq("build not written: nothing sent", null, outbox.sent);
        CHECKS.eq("build not written: temporary files gone", 0L, temporaryFiles());
    }

    private static void cleansUpWhenTheServerRefuses() throws Exception {
        Outbox outbox = new Outbox();
        outbox.answer = new CompletableFuture<>();
        CompletableFuture<String> sending = send(written(List.of(good)), outbox);
        CHECKS.eq("files stay while sending", 2L, temporaryFiles());
        outbox.answer.completeExceptionally(new IOException("refused"));
        CHECKS.eq("server's reason kept", "refused", ApiFailure.rootMessage(failureOf(sending)));
        CHECKS.eq("temporary files gone after a refusal", 0L, temporaryFiles());

        CompletableFuture<String> broken = Parcel.send(written(List.of(good)),
                Runnable::run, Runnable::run, contents -> {
                    throw new IllegalStateException("no sender");
                });
        CHECKS.eq("sender's reason kept", "no sender", ApiFailure.rootMessage(failureOf(broken)));
        CHECKS.eq("temporary files gone after a throw", 0L, temporaryFiles());
    }

    private static void keepsSuccessWhenCleanupFails() throws Exception {
        Outbox outbox = new Outbox();
        outbox.answer = new CompletableFuture<>();
        CompletableFuture<String> sending = send(written(List.of(good)), outbox);
        Path stuck = outbox.sent.images().get(0);
        Files.delete(stuck);
        Files.createDirectory(stuck);
        Files.writeString(stuck.resolve("inside"), "x");
        outbox.answer.complete("saved");
        CHECKS.eq("still a success", null, failureOf(sending));
        CHECKS.eq("other files still deleted", false, Files.exists(outbox.sent.build()));
        CHECKS.eq("stuck file left behind", true, Files.exists(stuck));
        deleteAll(stuck);
    }

    private static Throwable failureOf(CompletableFuture<?> future) {
        return future.isCompletedExceptionally() ? future.exceptionNow() : null;
    }

    private static Path png(String name) throws IOException {
        BufferedImage image = new BufferedImage(64, 48, BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < 64; x++) image.setRGB(x, x % 48, 0xFF000000 | x * 4096);
        Path file = folder.resolve(name);
        ImageIO.write(image, "png", file.toFile());
        return file;
    }

    private static String format(Path image) {
        try (var in = ImageIO.createImageInputStream(image.toFile())) {
            var reader = ImageIO.getImageReaders(in).next();
            reader.setInput(in);
            reader.read(0);
            return reader.getFormatName().toLowerCase();
        } catch (IOException e) {
            return e.toString();
        }
    }

    private static long temporaryFiles() throws IOException {
        try (Stream<Path> files = Files.list(folder.getParent())) {
            return files.map(file -> file.getFileName().toString())
                    .filter(name -> name.startsWith("sc_img_")
                            || name.startsWith("schematicraft_upload_")).count() - leftBefore;
        }
    }

    private static void deleteAll(Path root) throws IOException {
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.sorted(java.util.Comparator.reverseOrder()).toList()) {
                Files.delete(file);
            }
        }
    }
}
