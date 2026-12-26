package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.GLX;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.JsonGlProgram;
import net.minecraft.client.gl.PostProcessShader;
import net.minecraft.client.gl.ShaderEffect;
import net.minecraft.util.Identifier;

/** Efekt na calym obrazie dla Motion Blura: wlaczenie, wylaczenie i 8 liczb dla shadera. */
public final class BlurFx {
    private static final Identifier ID = new Identifier("shaders/post/skip_motion_blur.json"); // stara gra szuka shaderow tylko w "minecraft"

    private BlurFx() {}

    private static MinecraftClient game() { return MinecraftClient.getInstance(); }

    public static boolean on() {
        ShaderEffect e = game().gameRenderer.getShader();
        return e != null && e.getName().equals(ID.toString());
    }

    /** Wlacza, jesli gra nie uzywa akurat innego efektu (np. widok oczami pajaka). true = wlaczony teraz. */
    public static boolean start() {
        if (game().gameRenderer.getShader() != null) return false;
        if (!GLX.shadersSupported) throw new IllegalStateException("karta albo ustawienia nie pozwalaja na shadery");
        game().gameRenderer.loadShader(ID);
        return true;
    }

    public static void stop() { if (on()) game().gameRenderer.disableShader(); }

    public static void write(float x, float y, float z, float keep, float samples, float center, float aspect) {
        JsonGlProgram p = ((PostProcessShader) game().gameRenderer.getShader().passes.get(0)).getProgram();
        p.getUniformByNameOrDummy("Motion").set(x, y, z, keep);
        p.getUniformByNameOrDummy("Look").set(samples, center, aspect, 0f);
    }
}
