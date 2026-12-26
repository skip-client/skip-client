package com.skipclient.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.platform.GlStateManager;
import com.skipclient.client.mc.HeldSkin;
import com.skipclient.client.mc.InteractionHand;
import com.skipclient.client.module.impl.Effects;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformation;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public class HeldItemRendererMixin {
    @Shadow private ItemStack mainHand;

    /** Skorka broni zamiast przedmiotu, w rece i na postaci. */
    @Inject(method = "renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformation$Mode;)V", at = @At("HEAD"), cancellable = true)
    private void skip$skin(LivingEntity who, ItemStack stack, ModelTransformation.Mode mode, CallbackInfo ci) { if (HeldSkin.draw(who, stack, mode)) ci.cancel(); }

    @ModifyExpressionValue(method = "renderArmHoldingItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/AbstractClientPlayerEntity;getHandSwingProgress(F)F"))
    private float skip$swing(float swing) { return Effects.vanillaSwing(InteractionHand.MAIN_HAND, swing); }

    /** Zmienna 2 to opuszczenie reki. */
    @ModifyVariable(method = "renderArmHoldingItem", at = @At("STORE"), index = 2)
    private float skip$raise(float equip) { return Effects.vanillaRaise(equip); }

    @Inject(method = "renderArmHoldingItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/GlStateManager;pushMatrix()V", shift = At.Shift.AFTER))
    private void skip$move(float partial, CallbackInfo ci) { HeldSkin.move(mainHand); }

    @Inject(method = "renderFireOverlay", at = @At("HEAD"))
    private void skip$lower(float partial, CallbackInfo ci) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, -Effects.fireOffset(), 0f);
    }

    @Inject(method = "renderFireOverlay", at = @At("RETURN"))
    private void skip$back(float partial, CallbackInfo ci) { GlStateManager.popMatrix(); }
}
