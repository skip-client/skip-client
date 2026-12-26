package com.skipclient.client.mixin;

import com.skipclient.client.module.impl.Extras;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatHud.class)
public class ChatHudMixin {
    @ModifyVariable(method = "addMessage(Lnet/minecraft/text/Text;I)V", at = @At("HEAD"), argsOnly = true)
    private Text skip$time(Text message) {
        String time = Extras.chatTime();
        return time == null || message == null ? message : new LiteralText("").append(new LiteralText(time + " ").setStyle(new Style().setFormatting(skip$nearest(Extras.chatTimeColor())))).append(message);
    }

    /** Czat 1.8.9 zna tylko 16 kolorow. */
    @Unique
    private static Formatting skip$nearest(int rgb) {
        int best = 7, distance = Integer.MAX_VALUE;
        for (int i = 1; i < 16; i++) {
            int bright = i >> 3 & 1, r = (i >> 2 & 1) * 170 + bright * 85 + (i == 6 ? 85 : 0), g = (i >> 1 & 1) * 170 + bright * 85, b = (i & 1) * 170 + bright * 85;
            int d = Math.abs(r - (rgb >> 16 & 255)) + Math.abs(g - (rgb >> 8 & 255)) + Math.abs(b - (rgb & 255));
            if (d < distance) {
                distance = d;
                best = i;
            }
        }
        return Formatting.values()[best];
    }
}
