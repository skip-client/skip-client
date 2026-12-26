package com.skipclient.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.skipclient.client.cosmetic.Look;
import com.skipclient.client.cosmetic.Weapons;
import com.skipclient.client.module.impl.Effects;
import com.skipclient.client.module.impl.ViewModelModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public class ItemInHandRendererMixin {
    /** Skorka broni w widoku z pierwszej osoby. */
    @WrapOperation(method = "submitArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void skip$skin(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector out, int light, int overlay, int outline, Operation<Void> original,
                           @Local(argsOnly = true) InteractionHand hand, @Local(argsOnly = true) ItemStack stack) {
        var me = Minecraft.getInstance().player;
        if (me != null) {
            HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? me.getMainArm() : me.getMainArm().getOpposite();
            if (Weapons.drawHeld(Look.MINE, pose, out, light, stack, true, arm == HumanoidArm.LEFT)) return;
        }
        original.call(item, pose, out, light, overlay, outline);
    }

    /** Trzeci float to zamach, czwarty to opuszczenie reki. */
    @ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private float skip$swing(float swing, @Local(argsOnly = true) InteractionHand hand) { return Effects.vanillaSwing(hand, swing); }

    @ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float skip$raise(float equip) { return Effects.vanillaRaise(equip); }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"))
    private void skip$push(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partial, float pitch, InteractionHand hand, float swing, ItemStack stack,
                           float equip, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.pushPose();
        ViewModelModule.apply(pose, hand, stack.isEmpty());
        Effects.hand(pose, hand, swing, stack);
    }

    @Inject(method = "submitArmWithItem", at = @At("RETURN"))
    private void skip$pop(PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partial, float pitch, InteractionHand hand, float swing, ItemStack stack,
                          float equip, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.popPose();
    }
}
