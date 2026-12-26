package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.GlStateManager;
import com.skipclient.client.util.Tex;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

/** Czasteczki, ktorych 1.8.9 jeszcze nie ma. Obrazki sa nasze, a ruch taki, jak w nowych wersjach. */
final class SkipParticle extends Particle {
    enum Kind { PETAL, SNOW, SOUL, FIREFLY, ROD, TOTEM }

    private static final Identifier SPRITES = Tex.id("textures/particle/skip.png");
    private final Kind kind;
    private final float size, spin;
    private final double sway;

    SkipParticle(Kind kind, ClientWorld world, double x, double y, double z, double vx, double vy, double vz) {
        super(world, x, y, z);
        this.kind = kind;
        velocityX = vx;
        velocityY = vy;
        velocityZ = vz;
        spin = (random.nextFloat() - 0.5f) * 0.25f;
        sway = random.nextDouble() * Math.PI * 2;
        red = green = blue = 1;
        size = switch (kind) { case PETAL -> 0.09f; case SNOW -> 0.07f; case SOUL -> 0.13f; case FIREFLY -> 0.09f; case ROD -> 0.12f; case TOTEM -> 0.11f; };
        maxAge = switch (kind) { case PETAL -> 120; case SNOW -> 70; case SOUL -> 24; case FIREFLY -> 90; case ROD -> 60; case TOTEM -> 60; } + random.nextInt(12);
        if (kind == Kind.TOTEM) {
            boolean gold = random.nextInt(4) == 0;
            setColor(gold ? 0.6f + random.nextFloat() * 0.2f : 0.1f + random.nextFloat() * 0.2f, gold ? 0.6f + random.nextFloat() * 0.3f : 0.4f + random.nextFloat() * 0.3f, random.nextFloat() * 0.2f);
        }
    }

    @Override
    public void tick() {
        prevX = x;
        prevY = y;
        prevZ = z;
        if (++age >= maxAge) {
            remove();
            return;
        }
        double slow = switch (kind) { case SNOW -> 0.94; case SOUL -> 0.96; case ROD -> 0.91; case TOTEM -> 0.8; default -> 0.95; };
        switch (kind) {
            case PETAL -> {
                velocityY = Math.max(-0.045, velocityY - 0.0022);
                velocityX += Math.cos(sway + age * 0.08) * 0.0012;
                velocityZ += Math.sin(sway + age * 0.08) * 0.0012;
            }
            case SNOW -> velocityY -= 0.0025;
            case FIREFLY -> {
                velocityX += (random.nextDouble() - 0.5) * 0.006;
                velocityY += (random.nextDouble() - 0.5) * 0.006;
                velocityZ += (random.nextDouble() - 0.5) * 0.006;
            }
            case ROD -> velocityY -= 0.0005;
            case TOTEM -> velocityY -= 0.03;
            default -> { }
        }
        move(velocityX, velocityY, velocityZ);
        velocityX *= slow;
        velocityY *= slow;
        velocityZ *= slow;
        if (onGround) {
            velocityX *= 0.7;
            velocityZ *= 0.7;
        }
    }

    /** 3 = czasteczka rysuje sie sama, z wlasna tekstura. */
    @Override public int getLayer() { return 3; }

    /** Kierunki na ekranie: w prawo (rightX, 0, rightZ), w gore (upX, upY, upZ). */
    @Override
    public void draw(BufferBuilder b, Entity camera, float partial, float rightX, float upY, float rightZ, float upX, float upZ) {
        float t = (age + partial) / maxAge, s = size, a = 1;
        switch (kind) {
            case SOUL -> s *= 1 - t * t * 0.5f;
            case FIREFLY -> a = (float) Math.max(0, Math.sin(t * Math.PI) * (0.55 + 0.45 * Math.sin((age + partial) * 0.35 + sway)));
            case ROD, TOTEM -> a = t < 0.5f ? 1 : 2 - 2 * t;
            default -> a = Math.min(1, (1 - t) * 6);
        }
        float px = (float) (prevX + (x - prevX) * partial - field_1722), py = (float) (prevY + (y - prevY) * partial - field_1723), pz = (float) (prevZ + (z - prevZ) * partial - field_1724);
        float turn = kind == Kind.PETAL ? (float) sway + (age + partial) * spin : 0, cos = (float) Math.cos(turn) * s, sin = (float) Math.sin(turn) * s;
        int light = kind == Kind.PETAL || kind == Kind.SNOW ? getLightmapCoordinates(partial) : LightTexture.FULL_BRIGHT;
        float u0 = kind.ordinal() / 6f, u1 = (kind.ordinal() + 1) / 6f;

        MinecraftClient.getInstance().getTextureManager().bindTexture(SPRITES);
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.004f);
        GlStateManager.depthMask(false);
        b.begin(GL11.GL_QUADS, VertexFormats.PARTICLE);
        for (int i = 0; i < 4; i++) {
            float r = i < 2 ? -1 : 1, u = i == 1 || i == 2 ? 1 : -1, right = r * cos - u * sin, up = r * sin + u * cos;
            b.vertex(px + rightX * right + upX * up, py + upY * up, pz + rightZ * right + upZ * up).texture(r < 0 ? u0 : u1, u < 0 ? 1 : 0)
                    .color(red, green, blue, a).texture2(light >> 16 & 0xFFFF, light & 0xFFFF).next();
        }
        Tessellator.getInstance().draw();
        GlStateManager.depthMask(true);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f);
        GlStateManager.disableBlend();
    }
}
