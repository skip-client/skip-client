package com.skipclient.client.mixin;

import com.skipclient.client.mc.Look360;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freelook: w te strone odwracaja sie czasteczki. */
@Mixin(Camera.class)
public class CameraMixin {
    @Inject(method = "update", at = @At("HEAD"))
    private static void skip$on(PlayerEntity player, boolean front, CallbackInfo ci) { Look360.on(player); }

    @Inject(method = "update", at = @At("RETURN"))
    private static void skip$off(PlayerEntity player, boolean front, CallbackInfo ci) { Look360.off(); }
}
