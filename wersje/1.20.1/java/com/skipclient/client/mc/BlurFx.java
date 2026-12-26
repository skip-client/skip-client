package com.skipclient.client.mc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EffectInstance;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;

/** Efekt na calym obrazie dla Motion Blura: wlaczenie, wylaczenie i 8 liczb dla shadera. */
public final class BlurFx {
    private static final ResourceLocation ID = new ResourceLocation("shaders/post/skip_motion_blur.json"); // stara gra szuka shaderow tylko w "minecraft"
    private static final Minecraft MC = Minecraft.getInstance();

    private BlurFx() {}

    public static boolean on() {
        PostChain c = MC.gameRenderer.currentEffect();
        return c != null && c.getName().equals(ID.toString());
    }

    /** Wlacza, jesli gra nie uzywa akurat innego efektu (np. widok oczami pajaka). true = wlaczony teraz. */
    public static boolean start() {
        if (MC.gameRenderer.currentEffect() != null) return false;
        MC.gameRenderer.loadEffect(ID);
        return true;
    }

    public static void stop() { if (on()) MC.gameRenderer.shutdownEffect(); }

    public static void write(float x, float y, float z, float keep, float samples, float center, float aspect) {
        EffectInstance e = MC.gameRenderer.currentEffect().passes.get(0).getEffect();
        e.safeGetUniform("Motion").set(x, y, z, keep);
        e.safeGetUniform("Look").set(samples, center, aspect, 0f);
    }
}
