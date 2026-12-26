package com.skipclient.client.mc;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.ParticleType;

/** Czasteczki z 1.8.9, a tych z nowszych wersji (platki, dusze, swietliki...) gra nie ma, wiec rysujemy je sami. */
public final class ParticleTypes {
    public static final ParticleOptions FLAME = game(ParticleType.FIRE), HEART = game(ParticleType.HEART), NOTE = game(ParticleType.NOTE), CRIT = game(ParticleType.CRIT), ENCHANTED_HIT = game(ParticleType.CRIT_MAGIC);
    public static final ParticleOptions CHERRY_LEAVES = own(SkipParticle.Kind.PETAL), SNOWFLAKE = own(SkipParticle.Kind.SNOW), SOUL_FIRE_FLAME = own(SkipParticle.Kind.SOUL),
            FIREFLY = own(SkipParticle.Kind.FIREFLY), END_ROD = own(SkipParticle.Kind.ROD), TOTEM_OF_UNDYING = own(SkipParticle.Kind.TOTEM);

    private ParticleTypes() {}

    private static ParticleOptions game(ParticleType t) { return (w, x, y, z, vx, vy, vz) -> w.addParticle(t, x, y, z, vx, vy, vz); }

    private static ParticleOptions own(SkipParticle.Kind k) {
        return (w, x, y, z, vx, vy, vz) -> {
            MinecraftClient g = MinecraftClient.getInstance();
            // tak jak gra: przy minimum czasteczek prawie zadnej, a daleko wcale
            if (g.options.particle == 2 || g.options.particle == 1 && w.random.nextInt(3) == 0) return;
            var c = g.getCameraEntity();
            if (c != null && c.squaredDistanceTo(x, y, z) < 1024) g.particleManager.addParticle(new SkipParticle(k, w, x, y, z, vx, vy, vz));
        };
    }
}
