package com.skipclient.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.skipclient.client.module.impl.Effects;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
public class ScreenEffectRendererMixin {
    @Inject(method = "renderFire", at = @At("HEAD"))
    private static void skip$lower(PoseStack pose, MultiBufferSource out, CallbackInfo ci) {
        pose.pushPose();
        pose.translate(0f, -Effects.fireOffset(), 0f);
    }

    @Inject(method = "renderFire", at = @At("RETURN"))
    private static void skip$back(PoseStack pose, MultiBufferSource out, CallbackInfo ci) {
        pose.popPose();
    }
}
