package com.skipclient.client.module.impl;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Monkey = rozmycie w kierunku ruchu kamery, Lunar = smuga z poprzednich klatek, Hybrid = oba naraz. */
public class MotionBlurModule extends Module {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("skip-client", "motion_blur");
    private static final int SIZE = 32;

    private final Setting.Mode mode = add(new Setting.Mode("Mode", 0, "Monkey", "Lunar", "Hybrid"));
    private final Setting.Slider strength = add(new Setting.Slider("Strength", 0.1, 5, 0.1, 1, "x"));
    private final Setting.Slider quality = add(new Setting.Slider("Quality", 4, 48, 1, 14, " samples"));
    private final Setting.Slider ghosting = add(new Setting.Slider("Ghosting", 0, 0.9, 0.05, 0.6, ""));
    private final Setting.Slider horizontal = add(new Setting.Slider("Horizontal", 0, 2, 0.1, 1, "x"));
    private final Setting.Slider vertical = add(new Setting.Slider("Vertical", 0, 2, 0.1, 1, "x"));
    private final Setting.Slider rush = add(new Setting.Slider("Speed Rush", 0, 3, 0.1, 0, "x"));
    private final Setting.Slider smooth = add(new Setting.Slider("Smoothing", 0, 0.9, 0.05, 0.4, ""));
    private final Setting.Slider center = add(new Setting.Slider("Clear Center", 0, 0.8, 0.05, 0, ""));
    private final Setting.Slider max = add(new Setting.Slider("Max Length", 2, 40, 1, 14, "%"));
    private final Setting.Slider minFps = add(new Setting.Slider("Auto Off Below", 0, 144, 5, 0, " FPS"));
    private final Setting.Bool menus = add(new Setting.Bool("In Menus", false));
    private final Setting.Bool third = add(new Setting.Bool("In Third Person", true));

    private final ByteBuffer data = ByteBuffer.allocateDirect(SIZE).order(ByteOrder.nativeOrder());
    private GpuBuffer buffer;
    private PostPass pass;
    private float lastYaw, lastPitch, vx, vy, vz;
    private long last = 0;
    private int slow = 0;
    private boolean failed;

    public MotionBlurModule() {
        super("Motion Blur", Category.VISUAL, "Trzy tryby i pełna regulacja");
        listed = false;
        add(new Setting.Action("Preset: Light", () -> preset("Monkey", 0.6, 10, 0.3, 0)));
        add(new Setting.Action("Preset: Monkey", () -> preset("Monkey", 1.2, 16, 0.6, 0)));
        add(new Setting.Action("Preset: Lunar", () -> preset("Lunar", 1, 14, 0.65, 0)));
        add(new Setting.Action("Preset: Insane", () -> preset("Hybrid", 3, 28, 0.7, 1.5)));
    }

    private void preset(String m, double s, double q, double g, double r) {
        mode.load(m);
        strength.set(s);
        quality.set(q);
        ghosting.set(g);
        rush.set(r);
    }

    @Override
    protected void onEnable() {
        failed = false;
        last = 0;
        slow = 0;
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getInstance();
        if (failed || mc.level == null) return;
        // za malo FPS przez 2 s: wylaczamy efekt calkiem, wraca z zapasem 15 FPS
        int limit = minFps.geti();
        if (limit > 0 && mc.getFps() < limit) slow = Math.min(100, slow + 1);
        else if (limit == 0 || mc.getFps() > limit + 15) slow = Math.max(0, slow - 1);
        if (slow >= 40) onDisable();
        else if (slow == 0 && mc.gameRenderer.currentPostEffect() == null) {
            mc.gameRenderer.setPostEffect(ID);
            last = 0;
        }
    }

    @Override
    protected void onDisable() {
        Minecraft mc = Minecraft.getInstance();
        if (ID.equals(mc.gameRenderer.currentPostEffect())) mc.gameRenderer.clearPostEffect();
    }

    @Override
    public void onRender(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (failed || mc.player == null || !ID.equals(mc.gameRenderer.currentPostEffect())) return;
        float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
        long now = System.nanoTime();
        float dt = (now - last) / 1e9f;
        boolean fresh = last == 0 || dt > 0.25f;
        last = now;
        float dyaw = yaw - lastYaw, dpitch = pitch - lastPitch, keep = 0;
        lastYaw = yaw;
        lastPitch = pitch;
        boolean on = (menus.value || mc.screen == null) && (third.value || mc.options.getCameraType().isFirstPerson());
        float aspect = (float) mc.getWindow().getWidth() / Math.max(1, mc.getWindow().getHeight());
        if (fresh || !on || Math.abs(dyaw) > 120) {
            vx = vy = vz = 0;
        } else {
            float tx = 0, ty = 0, tz = 0;
            if (!mode.get().equals("Lunar")) {
                double half = Math.toRadians(mc.options.fov().get()) / 2;
                double hfov = 2 * Math.toDegrees(Math.atan(Math.tan(half) * aspect)), vfov = 2 * Math.toDegrees(half);
                // przeliczone na stale 1/60 s, wiec sila nie zalezy od liczby FPS
                float k = strength.getf() / 60f / Math.max(0.0005f, dt), lim = max.getf() / 100;
                tx = clamp((float) (dyaw / hfov) * k * horizontal.getf(), lim);
                ty = clamp((float) (dpitch / vfov) * k * vertical.getf(), lim);
                double rad = Math.toRadians(yaw), mx = mc.player.getX() - mc.player.xo, mz = mc.player.getZ() - mc.player.zo;
                double forward = (-Math.sin(rad) * mx + Math.cos(rad) * mz) * 20; // kratki na sekunde
                tz = clamp((float) forward * 0.008f * rush.getf() * strength.getf(), lim * 2);
            }
            float f = 1 - (float) Math.pow(smooth.value, dt * 60);
            vx += (tx - vx) * f;
            vy += (ty - vy) * f;
            vz += (tz - vz) * Math.min(1, dt * 8);
            if (!mode.get().equals("Monkey")) keep = Math.min(0.95f, (float) Math.pow(ghosting.value, dt * 60));
        }
        try {
            write(mc, keep, aspect);
        } catch (Throwable t) {
            failed = true;
            onDisable();
            System.out.println("[Skip Client] Motion blur wylaczony: " + t);
            t.printStackTrace();
        }
    }

    private static float clamp(float v, float lim) { return Math.max(-lim, Math.min(lim, v)); }

    private void write(Minecraft mc, float keep, float aspect) {
        PostChain chain = mc.getShaderManager().getPostChain(ID, Set.of(PostChain.MAIN_TARGET_ID));
        if (chain == null) throw new IllegalStateException("efekt sie nie zaladowal");
        PostPass first = chain.passes.get(0);
        if (first != pass) {
            // bufor z gry jest tylko do odczytu, wiec wstawiamy w jego miejsce wlasny (takze po przeladowaniu zasobow)
            buffer = RenderSystem.getDevice().createBuffer(() -> "Skip Client motion blur",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, SIZE);
            Map<String, GpuBuffer> map = new HashMap<>(first.customUniforms);
            GpuBuffer old = map.put("BlurConfig", buffer);
            first.customUniforms = map;
            if (old != null) old.close();
            pass = first;
        }
        data.clear();
        Std140Builder.intoBuffer(data).putVec4(vx, vy, vz, keep).putVec4(quality.getf(), center.getf(), aspect, 0);
        data.rewind();
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), data);
    }
}
