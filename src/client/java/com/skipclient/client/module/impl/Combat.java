package com.skipclient.client.module.impl;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.world.InteractionResult;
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
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClientSide() && player == MC.player) {
                hits++;
                target = entity;
                targetAt = System.currentTimeMillis();
                HIT.forEach(h -> h.accept(entity));
            }
            return InteractionResult.PASS;
        });
    }

    static void tick() {
        var me = MC.player;
        if (me == null) return;
        if (me.hurtTime > hurtBefore) {
            lastHurt = System.currentTimeMillis();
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
        if (System.currentTimeMillis() - targetAt > 6000) return;
        kills++;
        KILL.forEach(k -> k.accept(e));
    }

    /** true = zajelismy sie tym sami, gra ma juz nic nie robic. */
    public static boolean entityEvent(ClientboundEntityEventPacket p) {
        if (MC.level == null || MC.player == null || !MC.isSameThread()) return false;
        Entity e = p.getEntity(MC.level);
        if (e == null) return false;
        if (p.getEventId() == DEATH) killed(e);
        if (p.getEventId() != TOTEM || e != MC.player) return false;
        pops++;
        lastPop = System.currentTimeMillis();
        return Effects.totemPop();
    }

    /** true = dzwiek gry zastapiony naszym. */
    public static boolean sound(ClientboundSoundPacket p) {
        if (MC.player == null || !MC.isSameThread()) return false;
        String id = p.getSound().unwrapKey().map(k -> k.identifier().getPath()).orElse("");
        if (!id.startsWith("entity.player.attack.")) return false;
        double x = p.getX() - MC.player.getX(), y = p.getY() - MC.player.getY(), z = p.getZ() - MC.player.getZ();
        return x * x + y * y + z * z < 6 && System.currentTimeMillis() - targetAt < 1500 && Sounds.attack(id.substring(21));
    }
}
