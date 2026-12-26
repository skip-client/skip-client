package com.skipclient.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.skipclient.client.cosmetic.Look;
import com.skipclient.client.cosmetic.Weapons;
import com.skipclient.client.mc.SubmitNodeCollector;
import com.skipclient.client.module.impl.Effects;
import com.skipclient.client.module.impl.ViewModelModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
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
    /** Skorka broni: Twoja z pierwszej osoby, Twoja i innych graczy ze Skip Client z trzeciej. */
    @Inject(method = "renderItem", at = @At("HEAD"), cancellable = true)
    private void skip$skin(LivingEntity holder, ItemStack stack, ItemDisplayContext place, boolean leftHand, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        boolean first = place.firstPerson(), third = place == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || place == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if (!first && !third || !(holder instanceof AbstractClientPlayer)) return;
        Look look = first ? holder == Minecraft.getInstance().player ? Look.MINE : null : Look.of(holder.getId());
        boolean left = place == ItemDisplayContext.FIRST_PERSON_LEFT_HAND || place == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        if (Weapons.drawHeld(look, pose, new SubmitNodeCollector(buffers), light, stack, first, left)) ci.cancel();
    }

    /** Trzeci float to zamach, czwarty to opuszczenie reki. */
    @ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private float skip$swing(float swing, @Local(argsOnly = true) InteractionHand hand) { return Effects.vanillaSwing(hand, swing); }

    @ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float skip$raise(float equip) { return Effects.vanillaRaise(equip); }

    @Inject(method = "renderArmWithItem", at = @At("HEAD"))
    private void skip$push(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand, float swing, ItemStack stack,
                           float equip, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        pose.pushPose();
        ViewModelModule.apply(pose, hand, stack.isEmpty());
        Effects.hand(pose, hand, swing, stack);
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void skip$pop(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand, float swing, ItemStack stack,
                          float equip, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        pose.popPose();
    }
}
