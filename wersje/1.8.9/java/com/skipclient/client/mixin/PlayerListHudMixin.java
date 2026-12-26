package com.skipclient.client.mixin;

import com.skipclient.client.online.Names;
import com.skipclient.client.online.Online;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerListHud.class)
public class PlayerListHudMixin {
    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void skip$icon(PlayerListEntry who, CallbackInfoReturnable<String> cir) {
        if (Online.inTab()) cir.setReturnValue(Names.with(cir.getReturnValue(), who.getProfile().getId(), who.getProfile().getName()));
    }
}
