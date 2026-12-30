package com.schematicraft.bg2addon.integration;

import com.direwolf20.buildinggadgets2.util.datatypes.StatePos;
import com.schematicraft.bg2addon.core.SnapshotCache;

import java.util.ArrayList;

public final class CopiedBlocks {
    public static final SnapshotCache<ArrayList<StatePos>> SNAPSHOTS = new SnapshotCache<>();

    private CopiedBlocks() {}
}
