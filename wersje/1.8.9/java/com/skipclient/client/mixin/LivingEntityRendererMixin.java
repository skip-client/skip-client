package com.skipclient.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.skipclient.client.mc.Entity;
import com.skipclient.client.module.impl.Extras;
import com.skipclient.client.online.Names;
import com.skipclient.client.online.Online;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
    @Inject(method = "hasLabel(Lnet/minecraft/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void skip$own(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof AbstractClientPlayerEntity && Extras.ownName((com.skipclient.client.mc.LivingEntity) Entity.of(entity))) cir.setReturnValue(true);
    }

    /** Rysowanie podpisu nad glowa. */
    @ModifyExpressionValue(method = "method_10256(Lnet/minecraft/entity/LivingEntity;DDD)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/text/Text;asFormattedString()Ljava/lang/String;"))
    private String skip$icon(String name, @Local(argsOnly = true) LivingEntity entity) {
        return Online.aboveHead() && entity instanceof AbstractClientPlayerEntity ? Names.with(name, entity.getUuid(), entity.getName().asUnformattedString()) : name;
    }
}
