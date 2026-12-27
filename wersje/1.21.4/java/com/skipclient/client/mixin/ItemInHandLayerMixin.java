package com.skipclient.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.skipclient.client.cosmetic.Look;
import com.skipclient.client.cosmetic.Weapons;
import com.skipclient.client.mc.SubmitNodeCollector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Skorka broni w widoku z trzeciej osoby: Twoja i innych graczy ze Skip Client. */
@Mixin(ItemInHandLayer.class)
public class ItemInHandLayerMixin {
    @WrapOperation(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V"))
    private void skip$skin(ItemStackRenderState item, PoseStack pose, MultiBufferSource buffers, int light, int overlay, Operation<Void> original,
                           @Local(argsOnly = true) ArmedEntityRenderState state, @Local(argsOnly = true) HumanoidArm arm) {
        if (state instanceof PlayerRenderState a) {
            Look look = Look.of(a.id);
            if (look != null && Minecraft.getInstance().level.getEntity(a.id) instanceof AbstractClientPlayer who
                    && Weapons.drawHeld(look, pose, new SubmitNodeCollector(buffers), light, arm == who.getMainArm() ? who.getMainHandItem() : who.getOffhandItem(), false, arm == HumanoidArm.LEFT)) return;
        }
        original.call(item, pose, buffers, light, overlay);
    }
}
