package com.skipclient.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.skipclient.client.mc.Opts;
import com.skipclient.client.mc.SkyDraw;
import com.skipclient.client.sky.SkyboxManager;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class SkyRendererMixin {
    @Shadow private ClientLevel level;

    @Inject(method = "renderSky", at = @At("HEAD"), cancellable = true)
    private void skip$sky(PoseStack pose, Matrix4f projection, float partial, Camera camera, boolean foggy, Runnable fog, CallbackInfo ci) {
        if (!SkyboxManager.active() || foggy || level.effects().skyType() != DimensionSpecialEffects.SkyType.NORMAL) return;
        SkyDraw.camera = pose.last().pose();
        SkyboxManager.render();
        SkyDraw.camera = null;
        fog.run();
        ci.cancel();
    }

    /** Promien deszczu i sniegu: 5 albo 10 blokow z gry, chyba ze ustawia go modul Weather Radius. */
    @ModifyConstant(method = "renderSnowAndRain", constant = {@Constant(intValue = 5), @Constant(intValue = 10)})
    private int skip$weather(int radius) { return Opts.weatherRadius > 0 ? Opts.weatherRadius : radius; }
}
