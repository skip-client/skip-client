package com.skipclient.client.mixin;

import com.skipclient.client.mc.Entity;
import com.skipclient.client.mc.Opts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(net.minecraft.entity.Entity.class)
public class EntityMixin implements Entity.Holder {
    @Unique private Entity skip$own;

    @Override public Entity skip$get() { return skip$own; }
    @Override public void skip$set(Entity e) { skip$own = e; }

    /** Kwadrat odleglosci, z ktorej gra jeszcze rysuje moba. */
    @ModifyVariable(method = "shouldRender(D)Z", at = @At("HEAD"), argsOnly = true)
    private double skip$closer(double distance) { return distance / (Opts.entityDistance * Opts.entityDistance); }
}
