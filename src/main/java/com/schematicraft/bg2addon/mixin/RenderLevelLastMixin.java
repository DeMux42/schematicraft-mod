package com.schematicraft.bg2addon.mixin;

import com.schematicraft.lib.client.CameraMode;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.direwolf20.buildinggadgets2.client.events.RenderLevelLast")
public abstract class RenderLevelLastMixin {
    @Inject(
            method = "renderWorldLastEvent(Lnet/neoforged/neoforge/client/event/RenderLevelStageEvent;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private static void schematicraft$hideDuringCamera(RenderLevelStageEvent event,
                                                       CallbackInfo ci) {
        if (CameraMode.isActive()) ci.cancel();
    }
}
