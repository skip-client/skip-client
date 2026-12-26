package com.skipclient.client.mixin;

import com.skipclient.client.mc.Hooks;
import com.skipclient.client.sky.SkyboxManager;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
    @Shadow private ClientWorld world;

    @Inject(method = "renderSky(FI)V", at = @At("HEAD"), cancellable = true)
    private void skip$sky(float partial, int eye, CallbackInfo ci) {
        if (world == null || !world.dimension.canPlayersSleep() || !SkyboxManager.active()) return; // tylko tam, gdzie jest zwykle niebo
        SkyboxManager.render();
        ci.cancel();
    }

    @Inject(method = "drawBlockOutline", at = @At("HEAD"), cancellable = true)
    private void skip$outline(PlayerEntity player, BlockHitResult hit, int mode, float partial, CallbackInfo ci) {
        if (mode == 0 && hit.type == BlockHitResult.Type.BLOCK && Hooks.drawOutline(hit.getBlockPos())) ci.cancel();
    }
}
