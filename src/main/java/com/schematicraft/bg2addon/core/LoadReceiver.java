package com.schematicraft.bg2addon.core;

import javax.annotation.Nullable;
import java.util.UUID;

public record LoadReceiver(Object item, @Nullable UUID id, @Nullable UUID copy) {
    public boolean isSameAs(LoadReceiver other) {
        if (!item.equals(other.item)) return false;
        boolean bothWithoutCopy = copy == null && other.copy == null;
        return bothWithoutCopy || id != null && id.equals(other.id);
    }
}
