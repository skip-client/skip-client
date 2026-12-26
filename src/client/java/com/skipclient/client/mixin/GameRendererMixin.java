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
    @Inject(method = "getFov(Lnet/minecraft/client/Camera;FZ)F", at = @At("RETURN"), cancellable = true)
    private void skip$zoom(Camera camera, float partial, boolean useSetting, CallbackInfoReturnable<Float> cir) {
        float z = ZoomModule.factor();
        if (useSetting) cir.setReturnValue(Effects.lastFov = Effects.fov(cir.getReturnValue()) / z);
    }
}
