package com.skipclient.client.mc;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Efekt na calym obrazie dla Motion Blura: wlaczenie, wylaczenie i 8 liczb dla shadera. */
public final class BlurFx {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("skip-client", "motion_blur");
    private static final int SIZE = 32;
    private static final ByteBuffer DATA = ByteBuffer.allocateDirect(SIZE).order(ByteOrder.nativeOrder());
    private static final Minecraft MC = Minecraft.getInstance();
    private static GpuBuffer buffer;
    private static PostPass pass;

    private BlurFx() {}

    public static boolean on() { return ID.equals(MC.gameRenderer.currentPostEffect()); }

    /** Wlacza, jesli gra nie uzywa akurat innego efektu (np. widok oczami pajaka). true = wlaczony teraz. */
    public static boolean start() {
        if (MC.gameRenderer.currentPostEffect() != null) return false;
        MC.gameRenderer.setPostEffect(ID);
        return true;
    }

    public static void stop() { if (on()) MC.gameRenderer.clearPostEffect(); }

    public static void write(float x, float y, float z, float keep, float samples, float center, float aspect) {
        PostChain chain = MC.getShaderManager().getPostChain(ID, Set.of(PostChain.MAIN_TARGET_ID));
        if (chain == null) throw new IllegalStateException("efekt sie nie zaladowal");
        PostPass first = chain.passes.get(0);
        if (first != pass) {
            // bufor z gry jest tylko do odczytu, wiec wstawiamy w jego miejsce wlasny (takze po przeladowaniu zasobow)
            buffer = RenderSystem.getDevice().createBuffer(() -> "Skip Client motion blur", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, SIZE);
            Map<String, GpuBuffer> map = new HashMap<>(first.customUniforms);
            GpuBuffer old = map.put("BlurConfig", buffer);
            first.customUniforms = map;
            if (old != null) old.close();
            pass = first;
        }
        DATA.clear();
        Std140Builder.intoBuffer(DATA).putVec4(x, y, z, keep).putVec4(samples, center, aspect, 0);
        DATA.rewind();
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), DATA);
    }
}
