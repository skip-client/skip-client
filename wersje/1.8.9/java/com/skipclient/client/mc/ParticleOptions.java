package com.skipclient.client.mc;

import net.minecraft.client.world.ClientWorld;

/** Rodzaj czasteczki. */
public interface ParticleOptions {
    void spawn(ClientWorld w, double x, double y, double z, double vx, double vy, double vz);
}
