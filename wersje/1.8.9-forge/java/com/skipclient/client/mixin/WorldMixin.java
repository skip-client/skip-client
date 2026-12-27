package com.skipclient.client.mixin;

import com.skipclient.client.module.impl.Effects;
import com.skipclient.client.module.impl.Visuals;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Swiat w grze jednoosobowej jest tu dwa razy: u nas i na wbudowanym serwerze. Zmieniamy tylko nasz obraz. */
@Mixin(World.class)
public class WorldMixin {
    @ModifyArg(method = "getSkyAngle(F)F", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/dimension/Dimension;getSkyAngle(JF)F"), index = 0)
    private long skip$time(long time) { return Visuals.forcedTime >= 0 && (Object) this instanceof ClientWorld ? Visuals.forcedTime : time; }

    @ModifyArg(method = "getMoonPhase()I", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/dimension/Dimension;getMoonPhase(J)I"))
    private long skip$moon(long time) { return skip$time(time); }

    @Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true)
    private void skip$rain(float partial, CallbackInfoReturnable<Float> cir) {
        float v = Effects.rain();
        if (v >= 0 && (Object) this instanceof ClientWorld) cir.setReturnValue(v);
    }

    @Inject(method = "getThunderGradient", at = @At("HEAD"), cancellable = true)
    private void skip$thunder(float partial, CallbackInfoReturnable<Float> cir) {
        float v = Effects.thunder();
        if (v >= 0 && (Object) this instanceof ClientWorld) cir.setReturnValue(v);
    }
}
