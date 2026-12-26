package com.skipclient.client.mc;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/** Nowa gra najpierw zbiera, co narysowac, a stara rysuje od razu. Kod kosmetykow jest wspolny. */
public final class SubmitNodeCollector {
    public interface CustomGeometryRenderer { void render(PoseStack.Pose pose, VertexConsumer out); }

    private final MultiBufferSource buffers;

    public SubmitNodeCollector(MultiBufferSource buffers) { this.buffers = buffers; }

    /** Kolejnosc: tutaj swieci i tak to, co ma tryb z przezroczystoscia, bo te bufory gra oproznia na koncu. */
    public SubmitNodeCollector order(int order) { return this; }

    public void submitCustomGeometry(PoseStack pose, RenderType type, CustomGeometryRenderer draw) {
        VertexConsumer c = new VertexConsumer(buffers.getBuffer(type), type.format());
        draw.render(pose.last(), c);
        c.end();
    }
}
