package com.skipclient.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.skipclient.client.module.impl.Effects;
import com.skipclient.client.module.impl.Visuals;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Swiat w grze jednoosobowej jest tu dwa razy: u nas i na wbudowanym serwerze. Zmieniamy tylko nasz obraz. */
@Mixin(World.class)
public class WorldMixin {
    @ModifyExpressionValue(method = {"getSkyAngle(F)F", "getMoonPhase()I"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/LevelProperties;getTimeOfDay()J"))
    private long skip$time(long time) { return Visuals.forcedTime >= 0 && (Object) this instanceof ClientWorld ? Visuals.forcedTime : time; }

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
