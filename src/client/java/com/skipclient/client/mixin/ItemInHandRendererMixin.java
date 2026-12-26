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
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
    /** Skorka broni w widoku z pierwszej osoby. */
    @WrapOperation(method = "renderItem", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void skip$skin(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector out, int light, int overlay, int outline, Operation<Void> original,
                           @Local(argsOnly = true) LivingEntity holder, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) ItemDisplayContext place) {
        boolean left = place == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        if (holder == Minecraft.getInstance().player && (left || place == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                && Weapons.drawHeld(Look.MINE, pose, out, light, stack, true, left)) return;
        original.call(item, pose, out, light, overlay, outline);
    }

    /** Trzeci float to zamach, czwarty to opuszczenie reki. */
    @ModifyVariable(method = "renderArmWithItem", require = 0, at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private float skip$swing(float swing, @Local(argsOnly = true) InteractionHand hand) { return Effects.vanillaSwing(hand, swing); }

    @ModifyVariable(method = "renderArmWithItem", require = 0, at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float skip$raise(float equip) { return Effects.vanillaRaise(equip); }

    @Inject(method = "renderArmWithItem", at = @At("HEAD"))
    private void skip$push(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand, float swing, ItemStack stack,
                           float equip, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.pushPose();
        ViewModelModule.apply(pose, hand, stack.isEmpty());
        Effects.hand(pose, hand, swing, stack);
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void skip$pop(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand, float swing, ItemStack stack,
                          float equip, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.popPose();
    }
}
