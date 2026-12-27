package com.skipclient.client.module.impl;

import com.skipclient.client.mc.Hooks;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Co dzieje sie w walce: trafienie, zabojstwo, obrazenia, totem. Korzystaja z tego dzwieki, efekty i liczniki. */
public class Combat {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final byte DEATH = 3, TOTEM = 35;

    static final List<Consumer<Entity>> HIT = new ArrayList<>(), KILL = new ArrayList<>();
    static final List<Runnable> HURT = new ArrayList<>();

    static int hits = 0, kills = 0, pops = 0;
    static long lastHurt = 0, lastPop = 0;
    /** Miejsce ostatniej smierci albo null. */
    static int[] death = null;
    private static Entity target;
    private static long targetAt = 0;
    private static int hurtBefore = 0;
    private static boolean dead = false;

    static void init() {
        Hooks.attack(entity -> {
            hits++;
            target = entity;
            targetAt = com.skipclient.client.util.Zegar.ms();
            HIT.forEach(h -> h.accept(entity));
        });
    }

    static void tick() {
        var me = MC.player;
        if (me == null) return;
        if (me.hurtTime > hurtBefore) {
            lastHurt = com.skipclient.client.util.Zegar.ms();
            HURT.forEach(Runnable::run);
        }
        hurtBefore = me.hurtTime;
        boolean now = me.getHealth() <= 0;
        if (now && !dead) death = new int[]{(int) Math.floor(me.getX()), (int) Math.floor(me.getY()), (int) Math.floor(me.getZ())};
        dead = now;
        if (target instanceof LivingEntity l && l.isDeadOrDying()) killed(target);
    }

    /** Liczy sie tylko to, co uderzyles w ciagu ostatnich 6 sekund. */
    private static void killed(Entity e) {
        if (e != target) return;
        target = null;
        if (com.skipclient.client.util.Zegar.ms() - targetAt > 6000) return;
        kills++;
        KILL.forEach(k -> k.accept(e));
    }

    /** true = zajelismy sie tym sami, gra ma juz nic nie robic. */
    public static boolean entityEvent(Entity e, byte event) {
        if (MC.player == null || e == null) return false;
        if (event == DEATH) killed(e);
        if (event != TOTEM || e != MC.player) return false;
        pops++;
        lastPop = com.skipclient.client.util.Zegar.ms();
        return Effects.totemPop();
    }

    /** true = dzwiek gry zastapiony naszym. */
    public static boolean sound(String id, double atX, double atY, double atZ) {
        if (MC.player == null || !id.startsWith("entity.player.attack.")) return false;
        double x = atX - MC.player.getX(), y = atY - MC.player.getY(), z = atZ - MC.player.getZ();
        return x * x + y * y + z * z < 6 && com.skipclient.client.util.Zegar.ms() - targetAt < 1500 && Sounds.attack(id.substring(21));
    }
}
