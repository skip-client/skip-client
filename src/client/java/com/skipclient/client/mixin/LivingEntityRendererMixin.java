package com.skipclient.client.mixin;

import com.skipclient.client.module.impl.Extras;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Wlasny nick w widoku z trzeciej osoby. */
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", require = 0, at = @At("HEAD"), cancellable = true)
    private void skip$own(LivingEntity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
        if (Extras.ownName(entity)) cir.setReturnValue(true);
    }
}
