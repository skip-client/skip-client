package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.GLX;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.render.Tessellator;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Zbiera, co narysowac, a flush() rysuje wszystko po kolei: najpierw zwykle ksztalty, potem swiecace. */
public final class SubmitNodeCollector {
    public interface CustomGeometryRenderer { void render(PoseStack.Pose pose, VertexConsumer out); }

    private record Part(int order, PoseStack.Pose pose, RenderType type, CustomGeometryRenderer draw) {}

    private final List<Part> parts = new ArrayList<>();
    private int order = 0;

    public SubmitNodeCollector order(int order) {
        this.order = order;
        return this;
    }

    public void submitCustomGeometry(PoseStack pose, RenderType type, CustomGeometryRenderer draw) {
        parts.add(new Part(order, pose.last().copy(), type, draw));
        order = 0;
    }

    /** light = swiatlo, z ktorym gra rysuje dalej. */
    public void flush(int light) {
        if (parts.isEmpty()) return;
        parts.sort(Comparator.comparingInt(Part::order));
        boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING), cull = GL11.glIsEnabled(GL11.GL_CULL_FACE), blend = GL11.glIsEnabled(GL11.GL_BLEND);
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        for (Part p : parts) {
            p.type.on();
            draw(p.type, v -> p.draw.render(p.pose, v));
        }
        parts.clear();
        RenderType.off();
        if (blend) GlStateManager.enableBlend();
        if (cull) GlStateManager.enableCull();
        if (lighting) GlStateManager.enableLighting();
        GLX.gl13MultiTexCoord2f(GLX.lightmapTextureUnit, light & 0xFFFF, light >> 16 & 0xFFFF);
    }

    interface Fill { void into(VertexConsumer v); }

    static void draw(RenderType type, Fill fill) {
        Tessellator t = Tessellator.getInstance();
        t.getBuffer().begin(GL11.GL_QUADS, type.format());
        VertexConsumer v = new VertexConsumer(t.getBuffer(), type);
        fill.into(v);
        v.end();
        t.draw();
    }
}
