package com.schematicraft.bg2addon.core;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

public final class UploadableCopies {
    private UploadableCopies() {}

    public static List<ClipboardEntry> among(List<ClipboardEntry> newestFirst,
                                             Predicate<UUID> hasBlocks) {
        return newestFirst.stream()
                .filter(copy -> hasBlocks.test(copy.getGadgetUuid())).toList();
    }

    @Nullable
    public static UUID snapshotOf(@Nullable UUID heldCopy, List<ClipboardEntry> newestFirst,
                                  Predicate<UUID> hasBlocks) {
        return among(newestFirst, hasBlocks).stream()
                .filter(copy -> copy.getCopyUuid().equals(heldCopy))
                .findFirst().map(ClipboardEntry::getGadgetUuid).orElse(null);
    }
}
