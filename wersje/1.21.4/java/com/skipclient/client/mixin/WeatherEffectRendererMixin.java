package com.skipclient.client.mixin;

import com.skipclient.client.mc.Opts;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Promien deszczu i sniegu: 5 albo 10 blokow z gry, chyba ze ustawia go modul Weather Radius. */
@Mixin(WeatherEffectRenderer.class)
public class WeatherEffectRendererMixin {
    @ModifyConstant(method = "render(Lnet/minecraft/world/level/Level;Lnet/minecraft/client/renderer/MultiBufferSource;IFLnet/minecraft/world/phys/Vec3;)V", constant = {@Constant(intValue = 5), @Constant(intValue = 10)})
    private int skip$weather(int radius) { return Opts.weatherRadius > 0 ? Opts.weatherRadius : radius; }
}
