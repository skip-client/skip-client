package com.skipclient.client.mixin;

import com.skipclient.client.mc.Entity;
import com.skipclient.client.module.impl.Extras;
import com.skipclient.client.online.Names;
import com.skipclient.client.online.Online;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
    @Unique private LivingEntity skip$named;

    @Inject(method = "hasLabel(Lnet/minecraft/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void skip$own(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof AbstractClientPlayerEntity && Extras.ownName((com.skipclient.client.mc.LivingEntity) Entity.of(entity))) cir.setReturnValue(true);
    }

    /** Rysowanie podpisu nad glowa. */
    @Inject(method = "method_10256(Lnet/minecraft/entity/LivingEntity;DDD)V", at = @At("HEAD"))
    private void skip$whose(LivingEntity entity, double x, double y, double z, CallbackInfo ci) { skip$named = entity; }

    @ModifyVariable(method = "method_10256(Lnet/minecraft/entity/LivingEntity;DDD)V", at = @At("STORE"), ordinal = 0)
    private String skip$icon(String name) {
        LivingEntity entity = skip$named;
        return Online.aboveHead() && entity instanceof AbstractClientPlayerEntity ? Names.with(name, entity.getUuid(), entity.getName().asUnformattedString()) : name;
    }
}
