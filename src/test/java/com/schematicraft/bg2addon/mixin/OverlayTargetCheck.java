package com.schematicraft.bg2addon.mixin;

import com.schematicraft.Checks;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

public final class OverlayTargetCheck {
    private static final Checks CHECKS = new Checks("OverlayTargetCheck");

    public static void main(String[] args) throws Exception {
        Class<?> overlays = Class.forName(
                "com.direwolf20.buildinggadgets2.client.events.RenderLevelLast",
                false, OverlayTargetCheck.class.getClassLoader());
        Method draw = overlays.getDeclaredMethod(
                "renderWorldLastEvent", RenderLevelStageEvent.class);
        CHECKS.eq("BG2 still draws from a static handler", true,
                Modifier.isStatic(draw.getModifiers()));
        CHECKS.eq("the handler returns nothing", void.class, draw.getReturnType());
        CHECKS.finish();
    }
}
