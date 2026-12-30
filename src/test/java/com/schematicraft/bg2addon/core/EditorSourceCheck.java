package com.schematicraft.bg2addon.core;

import com.schematicraft.Checks;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class EditorSourceCheck {
    private static final Checks CHECKS = new Checks("EditorSourceCheck");

    public static void main(String[] args) {
        heldCopyIsPickedWhateverTheOrder();
        unknownCopyIsNeverPicked();
        copiesWithoutBlocksAreLeftOut();
        templateDraftOutlivesItsManager();
        replacedTemplateIsRefused();
        templateIdsSurviveTheTrip();
        onlyTheSameReceiverIsLoadedInto();
        CHECKS.finish();
    }

    private static final class Clipboard {
        final SnapshotCache<String> blocks = new SnapshotCache<>();
        final List<ClipboardEntry> newestFirst = new ArrayList<>();

        UUID copied(UUID copy) {
            UUID snapshot = UUID.randomUUID();
            blocks.put(snapshot, "blocks");
            newestFirst.add(0, new ClipboardEntry(snapshot, copy, 1));
            return snapshot;
        }

        boolean hasBlocks(UUID snapshot) {
            return blocks.get(snapshot) != null;
        }

        UUID held(UUID copy) {
            return UploadableCopies.snapshotOf(copy, newestFirst, this::hasBlocks);
        }

        List<ClipboardEntry> listed() {
            return UploadableCopies.among(newestFirst, this::hasBlocks);
        }
    }

    private static void heldCopyIsPickedWhateverTheOrder() {
        Clipboard clipboard = new Clipboard();
        UUID copyA = UUID.randomUUID();
        UUID copyB = UUID.randomUUID();
        UUID snapshotA = clipboard.copied(copyA);
        UUID snapshotB = clipboard.copied(copyB);
        CHECKS.eq("older copy in hand", snapshotA, clipboard.held(copyA));
        CHECKS.eq("newer copy in hand", snapshotB, clipboard.held(copyB));

        UUID snapshotAgain = clipboard.copied(copyA);
        CHECKS.eq("newest snapshot of one copy", snapshotAgain, clipboard.held(copyA));
    }

    private static void unknownCopyIsNeverPicked() {
        Clipboard clipboard = new Clipboard();
        CHECKS.eq("empty clipboard", null, clipboard.held(UUID.randomUUID()));
        UUID only = clipboard.copied(UUID.randomUUID());
        CHECKS.eq("gadget without a copy", null, clipboard.held(null));
        CHECKS.eq("copy never listed", null, clipboard.held(UUID.randomUUID()));
        CHECKS.eq("snapshot is not a copy", null, clipboard.held(only));
        CHECKS.eq("still offered as a choice", 1, clipboard.listed().size());
    }

    private static void copiesWithoutBlocksAreLeftOut() {
        Clipboard clipboard = new Clipboard();
        UUID firstCopy = UUID.randomUUID();
        UUID secondCopy = UUID.randomUUID();
        UUID first = clipboard.copied(firstCopy);
        UUID second = clipboard.copied(secondCopy);
        for (int i = 2; i < SnapshotCache.MAX_SNAPSHOTS; i++) clipboard.copied(UUID.randomUUID());
        CHECKS.eq("all 32 listed", 32, clipboard.listed().size());
        CHECKS.eq("oldest of 32 in hand", first, clipboard.held(firstCopy));

        clipboard.copied(UUID.randomUUID());
        CHECKS.eq("33 remembered", 33, clipboard.newestFirst.size());
        CHECKS.eq("32 listed", 32, clipboard.listed().size());
        CHECKS.eq("evicted blocks", null, clipboard.blocks.get(first));
        CHECKS.eq("evicted copy in hand", null, clipboard.held(firstCopy));
        CHECKS.eq("next oldest stays", second, clipboard.held(secondCopy));

        clipboard.blocks.put(second, "blocks");
        CHECKS.eq("same snapshot again evicts nothing", 32, clipboard.listed().size());
        clipboard.blocks.clear();
        CHECKS.eq("cleared", 0, clipboard.listed().size());
    }

    private static void templateDraftOutlivesItsManager() {
        TemplateCopy drafted = new TemplateCopy(UUID.randomUUID(), UUID.randomUUID());
        CHECKS.eq("in the open slot", true,
                drafted.isUploadable(drafted.copy(), true, drafted));
        CHECKS.eq("manager closed", true,
                drafted.isUploadable(drafted.copy(), false, null));
        CHECKS.eq("manager closed, blocks gone", false,
                drafted.isUploadable(null, false, null));
    }

    private static void replacedTemplateIsRefused() {
        TemplateCopy drafted = new TemplateCopy(UUID.randomUUID(), UUID.randomUUID());
        TemplateCopy other = new TemplateCopy(UUID.randomUUID(), UUID.randomUUID());
        TemplateCopy rewritten = new TemplateCopy(drafted.template(), UUID.randomUUID());
        CHECKS.eq("removed from the open slot", false,
                drafted.isUploadable(drafted.copy(), true, null));
        CHECKS.eq("another template in the slot", false,
                drafted.isUploadable(drafted.copy(), true, other));
        CHECKS.eq("same template, new build in the slot", false,
                drafted.isUploadable(rewritten.copy(), true, rewritten));
        CHECKS.eq("same template, new build, manager closed", false,
                drafted.isUploadable(rewritten.copy(), false, null));
    }

    private static void templateIdsSurviveTheTrip() {
        TemplateCopy copy = new TemplateCopy(UUID.randomUUID(), UUID.randomUUID());
        CHECKS.eq("round trip", copy, TemplateCopy.parse(copy.id()));
        CHECKS.eq("one ID only", null, TemplateCopy.parse(copy.template().toString()));
        CHECKS.eq("not IDs", null, TemplateCopy.parse("a:b"));
    }

    private static void onlyTheSameReceiverIsLoadedInto() {
        UUID id = UUID.randomUUID();
        UUID copy = UUID.randomUUID();
        LoadReceiver opened = new LoadReceiver("gadget", id, copy);
        CHECKS.eq("same gadget, new copy", true,
                opened.isSameAs(new LoadReceiver("gadget", id, UUID.randomUUID())));
        CHECKS.eq("same gadget, copy spent", true,
                opened.isSameAs(new LoadReceiver("gadget", id, null)));
        CHECKS.eq("another gadget", false,
                opened.isSameAs(new LoadReceiver("gadget", UUID.randomUUID(), copy)));
        CHECKS.eq("empty hand", false, opened.isSameAs(new LoadReceiver("air", null, null)));

        LoadReceiver paper = new LoadReceiver("paper", UUID.randomUUID(), null);
        CHECKS.eq("paper the screen has marked", true,
                paper.isSameAs(new LoadReceiver("paper", null, null)));
        CHECKS.eq("template where paper was", false, paper.isSameAs(opened));
        CHECKS.eq("no IDs is no match", false, new LoadReceiver("gadget", null, copy)
                .isSameAs(new LoadReceiver("gadget", null, UUID.randomUUID())));
    }
}
