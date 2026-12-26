package com.skipclient.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.skipclient.client.sky.SkyboxManager;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.world.level.MoonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
public class SkyRendererMixin {
    @Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true)
    private void skip$sky(int color, CallbackInfo ci) {
        if (SkyboxManager.active()) {
            SkyboxManager.render();
            ci.cancel();
        }
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("HEAD"), cancellable = true)
    private void skip$sun(PoseStack pose, float a, float b, float c, MoonPhase phase, float d, float e, CallbackInfo ci) {
        if (SkyboxManager.active()) ci.cancel();
    }

    @Inject(method = "renderSunriseAndSunset", at = @At("HEAD"), cancellable = true)
    private void skip$sunrise(PoseStack pose, float a, int color, CallbackInfo ci) {
        if (SkyboxManager.active()) ci.cancel();
    }

    @Inject(method = "renderDarkDisc", at = @At("HEAD"), cancellable = true)
    private void skip$void(CallbackInfo ci) {
        if (SkyboxManager.active()) ci.cancel();
    }
}
