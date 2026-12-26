package com.skipclient.client.mixin;

import net.minecraft.client.font.TextRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ikony przy nickach to nowe znaki od U+E000: mowimy grze, ze sa szerokie na cale pole. */
@Mixin(TextRenderer.class)
public class TextRendererMixin {
    @Shadow private byte[] glyphWidths;

    @Inject(method = "readGlyphSizes", at = @At("RETURN"))
    private void skip$icons(CallbackInfo ci) { for (int i = 0; i < 16; i++) glyphWidths[0xE000 + i] = 0x0F; }
}
