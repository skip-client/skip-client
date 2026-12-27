package com.skipclient.client.mixin;

import com.skipclient.client.mc.Hooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Forge rysuje HUD wlasna klasa. Nie ma jej w kodzie samej gry, wiec nazwy sa tu od razu takie jak w Forge: func_175180_a = render, func_78478_c = setupHudMatrixMode. */
@Pseudo
@Mixin(targets = "net.minecraftforge.client.GuiIngameForge", remap = false)
public class GuiIngameForgeMixin {
    @Inject(method = "func_175180_a(F)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/EntityRenderer;func_78478_c()V", shift = At.Shift.AFTER))
    private void skip$under(float partial, CallbackInfo ci) { Hooks.drawHud(true); }

    @Inject(method = "func_175180_a(F)V", at = @At("TAIL"))
    private void skip$over(float partial, CallbackInfo ci) { Hooks.drawHud(false); }

    @Inject(method = "renderToolHightlight", at = @At("HEAD"), cancellable = true)
    private void skip$item(CallbackInfo ci) { if (Hooks.hidden("Hide Item Name")) ci.cancel(); }

    @Inject(method = "renderRecordOverlay(IIF)V", at = @At("HEAD"), cancellable = true)
    private void skip$actionBar(int w, int h, float partial, CallbackInfo ci) { if (Hooks.hidden("Hide Action Bar")) ci.cancel(); }

    @Inject(method = "renderTitle(IIF)V", at = @At("HEAD"), cancellable = true)
    private void skip$titles(int w, int h, float partial, CallbackInfo ci) { if (Hooks.hidden("Hide Titles")) ci.cancel(); }
}
