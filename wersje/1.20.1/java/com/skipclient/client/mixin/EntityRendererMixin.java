package com.skipclient.client.mixin;

import com.skipclient.client.online.Names;
import com.skipclient.client.online.Online;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import com.llamalad7.mixinextras.sugar.Local;

/** Ikona przed nickiem nad glowa. */
@Mixin(PlayerRenderer.class)
public class EntityRendererMixin {
    @ModifyVariable(method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD"), argsOnly = true)
    private Component skip$icon(Component name, @Local(argsOnly = true) AbstractClientPlayer p) {
        return Online.aboveHead() ? Names.with(name, p.getUUID(), p.getName().getString()) : name;
    }
}
