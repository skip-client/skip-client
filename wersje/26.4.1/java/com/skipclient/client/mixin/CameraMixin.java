package com.skipclient.client.mixin;

import com.skipclient.client.module.impl.Effects;
import com.skipclient.client.module.impl.ZoomModule;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom i wlasne pole widzenia. Pole widzenia reki (calculateHudFov) zostaje zwykle. */
@Mixin(Camera.class)
public class CameraMixin {
    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void skip$zoom(float partial, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(Effects.lastFov = Effects.fov(cir.getReturnValue()) / ZoomModule.factor());
    }
}
