package com.skipclient.client.mixin;

import com.skipclient.client.mc.Opts;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Winieta z modulu Vignette Off: ta gra nie ma jeszcze takiej opcji. Reszte HUD-u chowa Fabric API. */
@Mixin(Gui.class)
public class GuiMixin {
    @Inject(method = "renderVignette", at = @At("HEAD"), cancellable = true)
    private void skip$vignette(GuiGraphics g, Entity e, CallbackInfo ci) { if (!Opts.vignette) ci.cancel(); }
}
