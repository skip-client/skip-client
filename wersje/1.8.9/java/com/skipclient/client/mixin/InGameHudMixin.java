package com.skipclient.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.platform.GlStateManager;
import com.skipclient.client.mc.Hooks;
import com.skipclient.client.mc.Opts;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.util.Window;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InGameHud.class)
public class InGameHudMixin {
    @Inject(method = "render(F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;setupHudMatrixMode()V", shift = At.Shift.AFTER))
    private void skip$under(float partial, CallbackInfo ci) { Hooks.drawHud(true); }

    @Inject(method = "render(F)V", at = @At("RETURN"))
    private void skip$over(float partial, CallbackInfo ci) { Hooks.drawHud(false); }

    @Inject(method = "showCrosshair", at = @At("HEAD"), cancellable = true)
    private void skip$crosshair(CallbackInfoReturnable<Boolean> cir) { if (Hooks.hidden("Crosshair")) cir.setReturnValue(false); }

    @Inject(method = "renderScoreboardObjective(Lnet/minecraft/scoreboard/ScoreboardObjective;Lnet/minecraft/client/util/Window;)V", at = @At("HEAD"), cancellable = true)
    private void skip$scoreboard(ScoreboardObjective o, Window w, CallbackInfo ci) { if (Hooks.hidden("Hide Scoreboard")) ci.cancel(); }

    @Inject(method = "renderBossBar", at = @At("HEAD"), cancellable = true)
    private void skip$boss(CallbackInfo ci) { if (Hooks.hidden("Hide Boss Bar")) ci.cancel(); }

    @Inject(method = "renderHeldItemName", at = @At("HEAD"), cancellable = true)
    private void skip$item(Window w, CallbackInfo ci) { if (Hooks.hidden("Hide Item Name")) ci.cancel(); }

    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void skip$hotbar(Window w, float partial, CallbackInfo ci) { if (Hooks.hidden("Hide Hotbar")) ci.cancel(); }

    @Inject(method = "renderPumpkinBlur", at = @At("HEAD"), cancellable = true)
    private void skip$pumpkin(Window w, CallbackInfo ci) { if (Hooks.hidden("Hide Pumpkin And Portal")) ci.cancel(); }

    @Inject(method = "renderNausea", at = @At("HEAD"), cancellable = true)
    private void skip$portal(float power, Window w, CallbackInfo ci) { if (Hooks.hidden("Hide Pumpkin And Portal")) ci.cancel(); }

    @Inject(method = "renderVignetteOverlay", at = @At("HEAD"), cancellable = true)
    private void skip$vignette(float light, Window w, CallbackInfo ci) {
        if (Opts.vignette) return;
        GlStateManager.blendFuncSeparate(770, 771, 1, 0); // tak zostawia ja sama gra
        ci.cancel();
    }

    /** Ile zostalo do znikniecia napisu. Pierwszy odczyt decyduje, czy w ogole go rysowac. */
    @ModifyExpressionValue(method = "render(F)V", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/hud/InGameHud;overlayRemaining:I", ordinal = 0))
    private int skip$actionBar(int left) { return Hooks.hidden("Hide Action Bar") ? 0 : left; }

    @ModifyExpressionValue(method = "render(F)V", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/hud/InGameHud;titleTotalTicks:I", ordinal = 0))
    private int skip$titles(int left) { return Hooks.hidden("Hide Titles") ? 0 : left; }
}
