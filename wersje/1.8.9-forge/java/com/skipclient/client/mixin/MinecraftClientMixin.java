package com.skipclient.client.mixin;

import com.skipclient.client.SkipClientClient;
import com.skipclient.client.mc.Hooks;
import com.skipclient.client.mc.Opts;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    @Shadow public ClientWorld world;

    @Inject(method = "initializeGame", at = @At("HEAD"))
    private void skip$load(CallbackInfo ci) { new SkipClientClient().onInitializeClient(); }

    @Inject(method = "initializeGame", at = @At("RETURN"))
    private void skip$started(CallbackInfo ci) { Hooks.started.run(); }

    @Inject(method = "stop", at = @At("HEAD"))
    private void skip$stopping(CallbackInfo ci) { Hooks.stopping.run(); }

    @Inject(method = "tick", at = @At("RETURN"))
    private void skip$tick(CallbackInfo ci) {
        if (Opts.hideLightning && world != null) world.setLightningTicksLeft(0);
        Hooks.tick.run();
    }
}
