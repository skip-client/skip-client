package com.skipclient.client.mixin;

import com.skipclient.client.mc.Opts;
import net.minecraft.block.LeavesBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LeavesBlock.class)
public class LeavesBlockMixin {
    @ModifyVariable(method = "setGraphics", at = @At("HEAD"), argsOnly = true)
    private boolean skip$fast(boolean fancy) { return fancy && Opts.cutoutLeaves; }
}
