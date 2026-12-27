package com.skipclient.client.mixin;

import com.skipclient.client.mc.Entity;
import com.skipclient.client.mc.Opts;
import com.skipclient.client.module.impl.FreelookModule;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.entity.Entity.class)
public class EntityMixin implements Entity.Holder {
    @Unique private Entity skip$own;

    @Override public Entity skip$get() { return skip$own; }
    @Override public void skip$set(Entity e) { skip$own = e; }

    /** Freelook: mysz obraca kamere, a nie Ciebie. Ta gra liczy gore i dol odwrotnie niz nowe. */
    @Inject(method = "increaseTransforms", at = @At("HEAD"), cancellable = true)
    private void skip$freelook(float yaw, float pitch, CallbackInfo ci) {
        if ((Object) this == MinecraftClient.getInstance().player && FreelookModule.turn(yaw, -pitch)) ci.cancel();
    }

    /** Kwadrat odleglosci, z ktorej gra jeszcze rysuje moba. */
    @ModifyVariable(method = "shouldRender(D)Z", at = @At("HEAD"), argsOnly = true)
    private double skip$closer(double distance) { return distance / (Opts.entityDistance * Opts.entityDistance); }
}
