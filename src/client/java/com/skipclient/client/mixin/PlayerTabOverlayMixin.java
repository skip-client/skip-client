package com.skipclient.client.mixin;

import com.skipclient.client.online.Names;
import com.skipclient.client.online.Online;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ikona na liscie graczy pod TAB. */
@Mixin(PlayerTabOverlay.class)
public class PlayerTabOverlayMixin {
    @Inject(method = "getNameForDisplay", require = 0, at = @At("RETURN"), cancellable = true)
    private void skip$icon(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        if (Online.inTab()) cir.setReturnValue(Names.with(cir.getReturnValue(), info.getProfile().id(), info.getProfile().name()));
    }
}
