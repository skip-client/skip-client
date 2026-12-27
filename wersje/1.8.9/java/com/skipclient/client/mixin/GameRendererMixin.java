package com.skipclient.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.skipclient.client.mc.Look360;
import com.skipclient.client.mc.Opts;
import com.skipclient.client.module.impl.Effects;
import com.skipclient.client.module.impl.ZoomModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Shadow private float movementFovMultiplier;

    @Inject(method = "getFov(FZ)F", at = @At("RETURN"), cancellable = true)
    private void skip$zoom(float partial, boolean useSetting, CallbackInfoReturnable<Float> cir) {
        float z = ZoomModule.factor();
        if (useSetting) cir.setReturnValue(Effects.lastFov = Effects.fov(cir.getReturnValue()) / z);
    }

    @Inject(method = "updateMovementFovMultiplier", at = @At("RETURN"))
    private void skip$speedFov(CallbackInfo ci) { movementFovMultiplier = 1 + (movementFovMultiplier - 1) * (float) Opts.fovEffects; }

    @Inject(method = "bobViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void skip$hurt(float partial, CallbackInfo ci) { if (Opts.hurtTilt == 0) ci.cancel(); }

    /** Falowanie obrazu w portalu i przy nudnosciach. */
    @ModifyExpressionValue(method = "setupCamera", at = {@At(value = "FIELD", target = "Lnet/minecraft/entity/player/ClientPlayerEntity;lastTimeInPortal:F"),
            @At(value = "FIELD", target = "Lnet/minecraft/entity/player/ClientPlayerEntity;timeInPortal:F")})
    private float skip$nausea(float v) { return v * (float) Opts.screenEffects; }

    /** Zmienna 17 w renderWeather to promien deszczu: 5 albo 10 przy ladnej grafice. */
    @ModifyVariable(method = "renderWeather", at = @At("STORE"), index = 17)
    private int skip$rain(int radius) { return Math.min(radius, Opts.weatherRadius); }

    @Inject(method = "transformCamera", at = @At("HEAD"))
    private void skip$freelookOn(float partial, CallbackInfo ci) { Look360.on(MinecraftClient.getInstance().getCameraEntity()); }

    @Inject(method = "transformCamera", at = @At("RETURN"))
    private void skip$freelookOff(float partial, CallbackInfo ci) { Look360.off(); }
}
