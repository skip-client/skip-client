package com.skipclient.client.mc;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;

import java.util.ArrayList;
import java.util.List;

public final class Level {
    final ClientWorld raw;

    Level(ClientWorld raw) { this.raw = raw; }

    public Entity getEntity(int id) { return Entity.of(raw.getEntityById(id)); }

    public List<AbstractClientPlayer> players() {
        List<AbstractClientPlayer> l = new ArrayList<>();
        for (Object p : raw.playerEntities) if (p instanceof AbstractClientPlayerEntity a) l.add((AbstractClientPlayer) Entity.of(a));
        return l;
    }

    public void addParticle(ParticleOptions p, double x, double y, double z, double vx, double vy, double vz) { p.spawn(raw, x, y, z, vx, vy, vz); }
}
