package com.skipclient.client.mc;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.skipclient.client.sky.SkyboxManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Kladzie skybox w miejsce nieba z gry. Od 26.x bryla lezy gotowa na karcie, a co klatke zmienia sie tylko jej obrot i kolor. */
public final class SkyDraw {
    /** Przebieg renderu, w ktorym gra rysuje teraz niebo. */
    public static RenderPass target;
    private static final GpuBuffer[] MESH = new GpuBuffer[2];
    private static final int[] INDICES = new int[2];

    private SkyDraw() {}

    /** Bryly trzeba wyslac na karte, zanim ruszy przebieg nieba. */
    public static void prepare() {
        for (int i = 0; i < 2; i++) if (MESH[i] == null) {
            try (ByteBufferBuilder bytes = new ByteBufferBuilder(1 << 16)) {
                BufferBuilder b = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                SkyboxManager.shape(b, i == 1, new Matrix4f(), 0xFFFFFFFF);
                try (MeshData mesh = b.buildOrThrow()) {
                    INDICES[i] = mesh.drawState().indexCount();
                    MESH[i] = RenderSystem.getDevice().createBuffer(() -> "Skip Client sky", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, mesh.vertexBuffer());
                }
            }
        }
        RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).getBuffer(Math.max(INDICES[0], INDICES[1]));
    }

    /** cube = 6 scian, inaczej kula. angle = obrot w stopniach, light = jasnosc 0..1. */
    public static void draw(Identifier texture, boolean cube, float angle, float light) {
        int i = cube ? 1 : 0;
        if (target == null || MESH[i] == null) return;
        TextureHandle tex = Minecraft.getInstance().getTextureManager().getTexture(texture);
        var quads = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        var transform = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy().rotateY((float) Math.toRadians(angle)), new Vector4f(light, light, light, 1));
        target.pushDebugGroup(() -> "Skip Client sky");
        target.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.sky(new RenderPipelines.SkyParameters(SkyRenderer.SkyElement.END_SKY)), target.activeSubpass()));
        RenderSystem.bindDefaultUniforms(target);
        target.setUniform("DynamicTransforms", transform);
        target.setUniform("Sampler0", tex.textureView(), tex.sampler());
        target.setVertexBuffer(0, MESH[i].slice());
        target.setIndexBuffer(quads.getBuffer(INDICES[i]), quads.type());
        target.drawIndexed(INDICES[i], 1, 0, 0, 0);
        target.popDebugGroup();
    }
}
