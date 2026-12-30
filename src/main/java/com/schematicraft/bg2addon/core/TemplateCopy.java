package com.schematicraft.bg2addon.core;

import javax.annotation.Nullable;
import java.util.UUID;

public record TemplateCopy(UUID template, UUID copy) {
    private static final String SEPARATOR = ":";

    public String id() {
        return template + SEPARATOR + copy;
    }

    @Nullable
    public static TemplateCopy parse(String id) {
        String[] parts = id.split(SEPARATOR);
        if (parts.length != 2) return null;
        try {
            return new TemplateCopy(UUID.fromString(parts[0]), UUID.fromString(parts[1]));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public boolean isUploadable(@Nullable UUID cachedCopy, boolean managerOpen,
                                @Nullable TemplateCopy inSlot) {
        return copy.equals(cachedCopy) && (!managerOpen || equals(inSlot));
    }
}
