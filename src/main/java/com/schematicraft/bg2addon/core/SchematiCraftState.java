package com.schematicraft.bg2addon.core;

import com.schematicraft.lib.core.BundleEntry;
import com.schematicraft.lib.core.LibraryState;
import com.schematicraft.lib.core.SchematicEntry;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

public class SchematiCraftState {
    private static final SchematiCraftState INSTANCE = new SchematiCraftState();
    private static final int MAX_CLIPBOARD = 50;

    private final CopyOnWriteArrayList<ClipboardEntry> clipboard = new CopyOnWriteArrayList<>();

    private SchematiCraftState() {}

    public static SchematiCraftState get() { return INSTANCE; }

    public void addToClipboard(ClipboardEntry entry) {
        if (entry == null) {
            return;
        }
        for (ClipboardEntry existing : clipboard) {
            if (existing.getGadgetUuid().equals(entry.getGadgetUuid())) {
                return;
            }
        }
        clipboard.add(0, entry);
        if (clipboard.size() > MAX_CLIPBOARD) {
            clipboard.remove(clipboard.size() - 1);
        }
    }

    public void clearClipboard() {
        clipboard.clear();
    }

    public List<ClipboardEntry> getClipboard() {
        return Collections.unmodifiableList(clipboard);
    }

    public ClipboardEntry getClipboardEntry(UUID copyUuid) {
        return clipboard.stream()
                .filter(e -> e.getCopyUuid().equals(copyUuid))
                .findFirst().orElse(null);
    }

    public List<BundleEntry> getBundles() { return LibraryState.get().getBundles(); }
    public List<SchematicEntry> getUnbundled() { return LibraryState.get().getUnbundled(); }
    public boolean isLibraryLoaded() { return LibraryState.get().isLibraryLoaded(); }
    public boolean isLibraryLoading() { return LibraryState.get().isLibraryLoading(); }
    public String getLibraryError() { return LibraryState.get().getLibraryError(); }
    public void invalidateLibrary() { LibraryState.get().invalidateLibrary(); }

    public List<LibraryState.BundleOption> getBundleOptions() {
        return LibraryState.get().getBundleOptions();
    }
}
