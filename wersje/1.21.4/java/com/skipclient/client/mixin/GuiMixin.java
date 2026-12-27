package com.skipclient.client.mixin;

import com.skipclient.client.mc.Hooks;
import com.skipclient.client.mc.Opts;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** HUD gry: co schowac i miejsce pod spodem na nasze rzeczy. */
@Mixin(Gui.class)
public class GuiMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void skip$under(GuiGraphics g, DeltaTracker tick, CallbackInfo ci) { Hooks.under(g); }

    @Inject(method = "renderTitle", at = @At("HEAD"), cancellable = true)
    private void skip$title(GuiGraphics g, DeltaTracker tick, CallbackInfo ci) { if (Hooks.hidden("Hide Titles")) ci.cancel(); }

    @Inject(method = "renderOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void skip$message(GuiGraphics g, DeltaTracker tick, CallbackInfo ci) { if (Hooks.hidden("Hide Action Bar")) ci.cancel(); }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void skip$crosshair(GuiGraphics g, DeltaTracker tick, CallbackInfo ci) { if (Hooks.hidden("Crosshair")) ci.cancel(); }

    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void skip$scoreboard(GuiGraphics g, Objective o, CallbackInfo ci) { if (Hooks.hidden("Hide Scoreboard")) ci.cancel(); }

    @Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
    private void skip$effects(GuiGraphics g, DeltaTracker tick, CallbackInfo ci) { if (Hooks.hidden("Hide Effects")) ci.cancel(); }

    @Inject(method = "renderSelectedItemName", at = @At("HEAD"), cancellable = true)
    private void skip$itemName(GuiGraphics g, CallbackInfo ci) { if (Hooks.hidden("Hide Item Name")) ci.cancel(); }

    @Inject(method = "renderItemHotbar", at = @At("HEAD"), cancellable = true)
    private void skip$hotbar(GuiGraphics g, DeltaTracker tick, CallbackInfo ci) { if (Hooks.hidden("Hide Hotbar")) ci.cancel(); }

    @Inject(method = "renderTextureOverlay", at = @At("HEAD"), cancellable = true)
    private void skip$pumpkin(GuiGraphics g, ResourceLocation tex, float alpha, CallbackInfo ci) { if (Hooks.hidden("Hide Pumpkin And Portal")) ci.cancel(); }

    @Inject(method = "renderPortalOverlay", at = @At("HEAD"), cancellable = true)
    private void skip$portal(GuiGraphics g, float alpha, CallbackInfo ci) { if (Hooks.hidden("Hide Pumpkin And Portal")) ci.cancel(); }

    @Inject(method = "renderVignette", at = @At("HEAD"), cancellable = true)
    private void skip$vignette(GuiGraphics g, Entity e, CallbackInfo ci) { if (!Opts.vignette) ci.cancel(); }
}
