package com.schematicraft;

import com.schematicraft.bg2addon.client.ClientSetupCheck;
import com.schematicraft.bg2addon.core.EditorSourceCheck;
import com.schematicraft.bg2addon.integration.TemplateCheck;
import com.schematicraft.bg2addon.mixin.OverlayTargetCheck;
import com.schematicraft.create.core.SchematicFolderCheck;
import com.schematicraft.create.core.WatchedFileCheck;
import com.schematicraft.lib.client.gui.LibraryScreenCheck;
import com.schematicraft.upload.ParcelCheck;

public final class SelfChecks {
    public static void main(String[] args) throws Exception {
        EditorSourceCheck.main(args);
        ParcelCheck.main(args);
        SchematicFolderCheck.main(args);
        WatchedFileCheck.main(args);
        TemplateCheck.main(args);
        ClientSetupCheck.main(args);
        OverlayTargetCheck.main(args);
        LibraryScreenCheck.main(args);
    }
}
