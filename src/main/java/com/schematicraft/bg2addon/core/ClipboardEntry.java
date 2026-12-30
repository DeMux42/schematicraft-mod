package com.schematicraft.bg2addon.core;

import java.util.UUID;

public class ClipboardEntry {
    private final UUID gadgetUuid;
    private final UUID copyUuid;
    private final long timestamp;
    private final int blockCount;

    public ClipboardEntry(UUID gadgetUuid, UUID copyUuid, int blockCount) {
        this.gadgetUuid = gadgetUuid;
        this.copyUuid = copyUuid;
        this.timestamp = System.currentTimeMillis();
        this.blockCount = blockCount;
    }

    public UUID getGadgetUuid() { return gadgetUuid; }
    public UUID getCopyUuid() { return copyUuid; }

    public String getDisplayName() {
        return "Copy (" + blockCount + " blocks)";
    }

    public String getTimeAgo() {
        long seconds = (System.currentTimeMillis() - timestamp) / 1000;
        if (seconds < 60) return seconds + "s ago";
        if (seconds < 3600) return (seconds / 60) + "m ago";
        return (seconds / 3600) + "h ago";
    }
}
