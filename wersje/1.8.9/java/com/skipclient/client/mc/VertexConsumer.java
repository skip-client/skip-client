package com.skipclient.client.mc;

import net.minecraft.client.render.BufferBuilder;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Zapis wierzcholkow po nowemu: kolejnosc skladnikow dowolna, a wierzcholek konczy sie sam. Stara gra chce ich dokladnie po kolei. */
public final class VertexConsumer {
    private final BufferBuilder to;
    private final RenderType type;
    private boolean open = false;
    private float x, y, z, u, v;
    private int argb, light;

    VertexConsumer(BufferBuilder to, RenderType type) {
        this.to = to;
        this.type = type;
    }

    public VertexConsumer addVertex(Matrix4f m, float x, float y, float z) {
        end();
        Vector4f p = m.transform(new Vector4f(x, y, z, 1));
        this.x = p.x;
        this.y = p.y;
        this.z = p.z;
        argb = -1;
        open = true;
        return this;
    }

    public VertexConsumer addVertex(PoseStack.Pose p, float x, float y, float z) { return addVertex(p.pose(), x, y, z); }
    public VertexConsumer setColor(int argb) { this.argb = argb; return this; }
    public VertexConsumer setUv(float u, float v) { this.u = u; this.v = v; return this; }
    public VertexConsumer setLight(int light) { this.light = light; return this; }
    public VertexConsumer setOverlay(int overlay) { return this; }
    public VertexConsumer setNormal(float x, float y, float z) { return this; }
    public VertexConsumer setNormal(PoseStack.Pose p, float x, float y, float z) { return this; }

    /** Po ostatnim wierzcholku. */
    void end() {
        if (!open) return;
        open = false;
        to.vertex(x, y, z);
        if (type.texture() != null) to.texture(u, v);
        to.color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24);
        if (type.texture() != null && type.lit()) to.texture2(light >> 16 & 0xFFFF, light & 0xFFFF); // gra chce najpierw swiatlo nieba
        to.next();
    }
}
