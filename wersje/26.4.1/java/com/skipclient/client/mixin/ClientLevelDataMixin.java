package com.skipclient.client.mixin;

import com.skipclient.client.module.impl.Visuals;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pora dnia tylko u Ciebie na ekranie, serwer i jego czas zostaja bez zmian. */
@Mixin(targets = "net.minecraft.client.ClientClockManager$ClientClockInstance")
public class ClientLevelDataMixin {
    @Inject(method = "totalTicks", at = @At("HEAD"), cancellable = true)
    private void skip$time(CallbackInfoReturnable<Long> cir) {
        if (Visuals.forcedTime >= 0) cir.setReturnValue(Visuals.forcedTime);
    }
}
