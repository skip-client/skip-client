package com.skipclient.client.mc;

import com.skipclient.client.module.impl.FreelookModule;
import net.minecraft.entity.Entity;

/** Freelook w 1.8.9. Ta gra bierze kierunek kamery prosto z postaci, w kilku miejscach, wiec na ten czas podstawiamy jej obrot kamery. */
public final class Look360 {
    private static float yaw, prevYaw, pitch, prevPitch;
    private static Entity who;

    private Look360() {}

    public static void on(Entity e) {
        if (!FreelookModule.active() || e == null || who != null) return;
        who = e;
        yaw = e.yaw;
        prevYaw = e.prevYaw;
        pitch = e.pitch;
        prevPitch = e.prevPitch;
        e.yaw = e.prevYaw = FreelookModule.yaw(yaw);
        e.pitch = e.prevPitch = FreelookModule.pitch(pitch);
    }

    public static void off() {
        if (who == null) return;
        who.yaw = yaw;
        who.prevYaw = prevYaw;
        who.pitch = pitch;
        who.prevPitch = prevPitch;
        who = null;
    }
}
