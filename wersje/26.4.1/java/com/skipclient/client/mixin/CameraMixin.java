package com.skipclient.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.skipclient.client.module.impl.Effects;
import com.skipclient.client.module.impl.FreelookModule;
import com.skipclient.client.module.impl.ZoomModule;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom, wlasne pole widzenia i Freelook. Pole widzenia reki (calculateHudFov) zostaje zwykle. */
@Mixin(Camera.class)
public class CameraMixin {
    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void skip$zoom(float partial, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(Effects.lastFov = Effects.fov(cir.getReturnValue()) / ZoomModule.factor());
    }

    @ModifyExpressionValue(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
    private float skip$yaw(float yaw) { return FreelookModule.yaw(yaw); }

    @ModifyExpressionValue(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
    private float skip$pitch(float pitch) { return FreelookModule.pitch(pitch); }
}
