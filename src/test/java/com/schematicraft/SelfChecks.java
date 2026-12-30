package com.schematicraft;

import com.schematicraft.bg2addon.core.EditorSourceCheck;
import com.schematicraft.bg2addon.mixin.OverlayTargetCheck;
import com.schematicraft.upload.ParcelCheck;

public final class SelfChecks {
    public static void main(String[] args) throws Exception {
        EditorSourceCheck.main(args);
        ParcelCheck.main(args);
        OverlayTargetCheck.main(args);
    }
}
