package com.schematicraft.bg2addon.core;

import java.util.Collections;
import java.util.List;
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
}
