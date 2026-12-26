package com.skipclient.client.mixin;

import com.skipclient.client.module.impl.Effects;
import com.skipclient.client.module.impl.ZoomModule;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void skip$zoom(Camera camera, float partial, boolean useSetting, CallbackInfoReturnable<Double> cir) {
        if (useSetting) cir.setReturnValue((double) (Effects.lastFov = Effects.fov(cir.getReturnValue().floatValue()) / ZoomModule.factor()));
    }
}
