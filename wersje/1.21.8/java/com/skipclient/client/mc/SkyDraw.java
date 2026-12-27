package com.skipclient.client.mc;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.skipclient.client.sky.SkyboxManager;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/** Kladzie skybox w miejsce nieba z gry. */
public final class SkyDraw {
    private static final Map<ResourceLocation, RenderType> TYPES = new HashMap<>();

    private SkyDraw() {}

    /** cube = 6 scian, inaczej kula. angle = obrot w stopniach, light = jasnosc 0..1. */
    public static void draw(ResourceLocation texture, boolean cube, float angle, float light) {
        int c = Math.round(255 * light);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        SkyboxManager.shape(b, cube, new Matrix4f().rotateY((float) Math.toRadians(angle)), 0xFF000000 | c << 16 | c << 8 | c);
        TYPES.computeIfAbsent(texture, t -> RenderType.create("skip_client_sky", 1536, RenderPipelines.END_SKY, RenderType.CompositeState.builder()
                .setTextureState(new RenderStateShard.TextureStateShard(t, false)).createCompositeState(false))).draw(b.buildOrThrow());
    }
}
