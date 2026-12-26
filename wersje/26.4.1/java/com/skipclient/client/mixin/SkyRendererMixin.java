package com.skipclient.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.skipclient.client.mc.SkyDraw;
import com.skipclient.client.sky.SkyboxManager;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.MoonPhase;
import org.joml.Vector3fc;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
public class SkyRendererMixin {
    @Inject(method = "prepare", at = @At("HEAD"))
    private void skip$prepare(SkyRenderState state, CallbackInfo ci) {
        if (SkyboxManager.active()) SkyDraw.prepare();
    }

    @Inject(method = "renderSkyDisc", at = @At("HEAD"), cancellable = true)
    private void skip$sky(RenderPass pass, Vector3fc color, CallbackInfo ci) {
        if (SkyboxManager.active()) {
            SkyDraw.target = pass;
            SkyboxManager.render();
            SkyDraw.target = null;
            ci.cancel();
        }
    }

    @Inject(method = "renderSunMoonAndStars", at = @At("HEAD"), cancellable = true)
    private void skip$sun(RenderPass pass, PoseStack pose, float a, float b, float c, MoonPhase phase, float d, float e, CallbackInfo ci) {
        if (SkyboxManager.active()) ci.cancel();
    }

    @Inject(method = "renderSunriseAndSunset", at = @At("HEAD"), cancellable = true)
    private void skip$sunrise(RenderPass pass, PoseStack pose, float a, Vector4fc color, CallbackInfo ci) {
        if (SkyboxManager.active()) ci.cancel();
    }

    @Inject(method = "renderSkyOccluder", at = @At("HEAD"), cancellable = true)
    private void skip$void(RenderPass pass, Vector4f color, CallbackInfo ci) {
        if (SkyboxManager.active()) ci.cancel();
    }
}
