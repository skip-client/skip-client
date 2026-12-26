package com.skipclient.client.mixin;

import com.skipclient.client.mc.Opts;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Pelne liscie z modulu Fast Leaves, niezaleznie od ustawienia grafiki. */
@Mixin(ItemBlockRenderTypes.class)
public class ItemBlockRenderTypesMixin {
    @ModifyVariable(method = "setFancy", at = @At("HEAD"), argsOnly = true)
    private static boolean skip$leaves(boolean fancy) { return fancy && Opts.cutoutLeaves; }
}
