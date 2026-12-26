package com.skipclient.client.mc;

import net.minecraft.client.network.AbstractClientPlayerEntity;

import java.util.UUID;

/** Istota z gry. Kazda ma jedno takie opakowanie, wiec dwa rowne to ta sama istota. */
public class Entity {
    /** Doklejone do kazdej istoty przez EntityMixin. */
    public interface Holder {
        Entity skip$get();
        void skip$set(Entity e);
    }

    public final net.minecraft.entity.Entity raw;

    Entity(net.minecraft.entity.Entity raw) { this.raw = raw; }

    public static Entity of(net.minecraft.entity.Entity raw) {
        if (raw == null) return null;
        Holder h = (Holder) raw;
        if (h.skip$get() == null) h.skip$set(raw instanceof AbstractClientPlayerEntity p ? new AbstractClientPlayer(p) : raw instanceof net.minecraft.entity.LivingEntity l ? new LivingEntity(l) : new Entity(raw));
        return h.skip$get();
    }

    public int getId() { return raw.getEntityId(); }
    public UUID getUUID() { return raw.getUuid(); }
    public Component getName() { return new Component(raw.getName().asUnformattedString()); }
    public double getX() { return raw.x; }
    public double getY() { return raw.y; }
    public double getZ() { return raw.z; }
    public float getBbHeight() { return raw.height; }
    public double xo() { return raw.prevX; }
    public double yo() { return raw.prevY; }
    public double zo() { return raw.prevZ; }
    public float getYRot() { return raw.yaw; }
    public float getXRot() { return raw.pitch; }
    public void setYRot(float v) { raw.yaw = v; }
    public Vec3 getDeltaMovement() { return new Vec3(raw.velocityX, raw.velocityY, raw.velocityZ); }
    public double fallDistance() { return raw.fallDistance; }
    public boolean onGround() { return raw.onGround; }
    public boolean isSprinting() { return raw.isSprinting(); }
    public boolean isInvisible() { return raw.isInvisible(); }
    public int getAirSupply() { return raw.getAir(); }
    public double distanceToSqr(Entity e) { return raw.squaredDistanceTo(e.raw); }
}
