package com.skipclient.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.skipclient.client.module.impl.FreelookModule;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Freelook: kamera patrzy tam, gdzie ja obrociles, a nie tam, gdzie postac. */
@Mixin(Camera.class)
public class CameraMixin {
    @ModifyExpressionValue(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
    private float skip$yaw(float yaw) { return FreelookModule.yaw(yaw); }

    @ModifyExpressionValue(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
    private float skip$pitch(float pitch) { return FreelookModule.pitch(pitch); }
}
