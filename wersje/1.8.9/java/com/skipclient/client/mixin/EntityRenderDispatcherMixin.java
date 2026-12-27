package com.skipclient.client.mixin;

import com.skipclient.client.mc.Look360;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freelook: w te strone odwracaja sie nicki nad glowami. */
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
    private static final String CAMERA = "updateCamera(Lnet/minecraft/world/World;Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/Entity;Lnet/minecraft/client/option/GameOptions;F)V";

    @Inject(method = CAMERA, at = @At("HEAD"))
    private void skip$on(World world, TextRenderer font, Entity eyes, Entity target, GameOptions options, float partial, CallbackInfo ci) { Look360.on(eyes); }

    @Inject(method = CAMERA, at = @At("RETURN"))
    private void skip$off(World world, TextRenderer font, Entity eyes, Entity target, GameOptions options, float partial, CallbackInfo ci) { Look360.off(); }
}
