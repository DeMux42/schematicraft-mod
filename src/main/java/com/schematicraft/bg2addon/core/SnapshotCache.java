package com.schematicraft.bg2addon.core;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class SnapshotCache<T> {
    public static final int MAX_SNAPSHOTS = 32;

    private final Map<UUID, T> snapshots = new LinkedHashMap<>();

    public synchronized void put(UUID id, T blocks) {
        snapshots.put(id, blocks);
        if (snapshots.size() > MAX_SNAPSHOTS) {
            snapshots.remove(snapshots.keySet().iterator().next());
        }
    }

    @Nullable
    public synchronized T get(UUID id) {
        return snapshots.get(id);
    }

    public synchronized void clear() {
        snapshots.clear();
    }
}
