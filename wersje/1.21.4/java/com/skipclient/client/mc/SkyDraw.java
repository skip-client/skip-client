package com.skipclient.client.mc;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.skipclient.client.sky.SkyboxManager;
import net.minecraft.client.renderer.CoreShaders;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Kladzie skybox w miejsce nieba z gry. */
public final class SkyDraw {
    private SkyDraw() {}

    /** cube = 6 scian, inaczej kula. angle = obrot w stopniach, light = jasnosc 0..1. */
    public static void draw(ResourceLocation texture, boolean cube, float angle, float light) {
        int c = Math.round(255 * light);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(CoreShaders.POSITION_TEX_COLOR);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        SkyboxManager.shape(b, cube, new Matrix4f().rotateY((float) Math.toRadians(angle)), 0xFF000000 | c << 16 | c << 8 | c);
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
    }
}
