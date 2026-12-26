package com.skipclient.client.mc;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.skipclient.client.sky.SkyboxManager;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Kladzie skybox w miejsce nieba z gry. */
public final class SkyDraw {
    /** Obrot kamery w tej klatce, ustawia go mixin nieba. */
    public static Matrix4f camera;

    private SkyDraw() {}

    /** cube = 6 scian, inaczej kula. angle = obrot w stopniach, light = jasnosc 0..1. */
    public static void draw(ResourceLocation texture, boolean cube, float angle, float light) {
        if (camera == null) return;
        int c = Math.round(255 * light);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        VertexConsumer v = new VertexConsumer(b, DefaultVertexFormat.POSITION_TEX_COLOR);
        SkyboxManager.shape(v, cube, new Matrix4f(camera).rotateY((float) Math.toRadians(angle)), 0xFF000000 | c << 16 | c << 8 | c);
        v.end();
        BufferUploader.drawWithShader(b.end());
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
    }
}
