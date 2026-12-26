package com.skipclient.client.mixin;

import com.skipclient.client.module.impl.Effects;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Pogoda tylko na ekranie: swiat gry jednoosobowej (ServerLevel) zostaje bez zmian. */
@Mixin(Level.class)
public class LevelMixin {
    @Inject(method = "getRainLevel(F)F", at = @At("HEAD"), cancellable = true)
    private void skip$rain(float partial, CallbackInfoReturnable<Float> cir) {
        float v = Effects.rain();
        if (v >= 0 && (Object) this instanceof ClientLevel) cir.setReturnValue(v);
    }

    @Inject(method = "getThunderLevel(F)F", at = @At("HEAD"), cancellable = true)
    private void skip$thunder(float partial, CallbackInfoReturnable<Float> cir) {
        float v = Effects.thunder();
        if (v >= 0 && (Object) this instanceof ClientLevel) cir.setReturnValue(v);
    }
}
