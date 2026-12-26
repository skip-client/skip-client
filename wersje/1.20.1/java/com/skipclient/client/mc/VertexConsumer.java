package com.skipclient.client.mc;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

/** Zapis wierzcholkow po nowemu: kolejnosc skladnikow dowolna, a wierzcholek konczy sie sam. Stara gra chce ich dokladnie po kolei. */
public final class VertexConsumer {
    private final com.mojang.blaze3d.vertex.VertexConsumer to;
    private final VertexFormat format;
    private boolean open = false;
    private Matrix3f turn;
    private float x, y, z, u, v, nx, ny, nz;
    private int argb, overlay, light;

    public VertexConsumer(com.mojang.blaze3d.vertex.VertexConsumer to, VertexFormat format) {
        this.to = to;
        this.format = format;
    }

    public VertexConsumer addVertex(Matrix4f m, float x, float y, float z) {
        end();
        Vector4f p = m.transform(new Vector4f(x, y, z, 1));
        this.x = p.x;
        this.y = p.y;
        this.z = p.z;
        turn = null;
        argb = -1;
        open = true;
        return this;
    }

    public VertexConsumer addVertex(PoseStack.Pose p, float x, float y, float z) {
        addVertex(p.pose(), x, y, z);
        turn = p.normal();
        return this;
    }

    public VertexConsumer setColor(int argb) { this.argb = argb; return this; }
    public VertexConsumer setUv(float u, float v) { this.u = u; this.v = v; return this; }
    public VertexConsumer setOverlay(int overlay) { this.overlay = overlay; return this; }
    public VertexConsumer setLight(int light) { this.light = light; return this; }
    public VertexConsumer setNormal(float x, float y, float z) { nx = x; ny = y; nz = z; return this; }

    public VertexConsumer setNormal(PoseStack.Pose p, float x, float y, float z) {
        Vector3f n = p.normal().transform(new Vector3f(x, y, z));
        return setNormal(n.x, n.y, n.z);
    }

    /** Po ostatnim wierzcholku. */
    public void end() {
        if (!open) return;
        open = false;
        for (VertexFormatElement e : format.getElements()) switch (e.getUsage()) {
            case POSITION -> to.vertex(x, y, z);
            case COLOR -> to.color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24);
            case NORMAL -> to.normal(nx, ny, nz);
            case UV -> {
                if (e.getIndex() == 0) to.uv(u, v);
                else if (e.getIndex() == 1) to.overlayCoords(overlay);
                else to.uv2(light);
            }
            default -> { }
        }
        to.endVertex();
    }
}
