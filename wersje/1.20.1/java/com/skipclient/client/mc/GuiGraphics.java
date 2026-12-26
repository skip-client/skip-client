package com.skipclient.client.mc;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/** Rysowanie HUD-u i menu tak, jak robi to nowa gra: plasko, co pozniej, to na wierzchu, a nozyczki ida za przesunieciem. */
public final class GuiGraphics {
    /** Uklad 2D na stosie macierzy z gry. */
    public static final class Pose {
        private final PoseStack stack;

        private Pose(PoseStack stack) { this.stack = stack; }

        public void pushMatrix() { stack.pushPose(); }
        public void popMatrix() { stack.popPose(); }
        public void translate(float x, float y) { stack.translate(x, y, 0); }
        public void scale(float x, float y) { stack.scale(x, y, 1); }
        public void rotate(float radians) { stack.mulPose(Axis.ZP.rotation(radians)); }
    }

    public final net.minecraft.client.gui.GuiGraphics game;
    private final Pose pose;

    public GuiGraphics(net.minecraft.client.gui.GuiGraphics game) {
        this.game = game;
        this.pose = new Pose(game.pose());
    }

    public Pose pose() { return pose; }
    public int guiWidth() { return game.guiWidth(); }
    public int guiHeight() { return game.guiHeight(); }
    public void fill(int x0, int y0, int x1, int y1, int argb) { game.fill(x0, y0, x1, y1, argb); }
    public void fillGradient(int x0, int y0, int x1, int y1, int top, int bottom) { game.fillGradient(x0, y0, x1, y1, top, bottom); }
    public void drawString(Font f, String s, int x, int y, int argb, boolean shadow) { if (argb >>> 26 != 0) game.drawString(f, s, x, y, argb, shadow); }
    public void drawString(Font f, Component s, int x, int y, int argb, boolean shadow) { if (argb >>> 26 != 0) game.drawString(f, s, x, y, argb, shadow); }

    public void enableScissor(int x0, int y0, int x1, int y1) {
        Matrix4f m = game.pose().last().pose();
        Vector3f a = m.transformPosition(new Vector3f(x0, y0, 0)), b = m.transformPosition(new Vector3f(x1, y1, 0));
        game.enableScissor((int) Math.floor(Math.min(a.x, b.x)), (int) Math.floor(Math.min(a.y, b.y)), (int) Math.ceil(Math.max(a.x, b.x)), (int) Math.ceil(Math.max(a.y, b.y)));
    }

    public void disableScissor() { game.disableScissor(); }

    /** Wycinek tekstury (u, v, uw, vh w pikselach obrazka tw x th) zabarwiony kolorem ARGB. */
    public void blit(ResourceLocation tex, int x, int y, float u, float v, int w, int h, int uw, int vh, int tw, int th, int argb) {
        game.flush();
        RenderSystem.setShaderTexture(0, tex);
        RenderSystem.setShader(GameRenderer::getPositionTexShader); // ten z kolorem wycina wszystko, co prawie przezroczyste, a kolor i tak robi setShaderColor
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        Matrix4f m = game.pose().last().pose();
        RenderSystem.setShaderColor((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
        float u0 = u / tw, u1 = (u + uw) / tw, v0 = v / th, v1 = (v + vh) / th;
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buf.vertex(m, x, y, 0).uv(u0, v0).endVertex();
        buf.vertex(m, x, y + h, 0).uv(u0, v1).endVertex();
        buf.vertex(m, x + w, y + h, 0).uv(u1, v1).endVertex();
        buf.vertex(m, x + w, y, 0).uv(u1, v0).endVertex();
        BufferUploader.drawWithShader(buf.end());
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    /** Przedmioty maja tu glebie i zaslanialyby to, co rysujemy po nich, dlatego po kazdym glebia idzie od nowa. */
    public void renderItem(ItemStack s, int x, int y) {
        game.renderItem(s, x, y);
        flat();
    }

    public void renderItemDecorations(Font f, ItemStack s, int x, int y) {
        game.renderItemDecorations(f, s, x, y);
        flat();
    }

    /** Od tej chwili wszystko laduje na wierzchu. */
    public void flat() {
        game.flush();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, false);
    }
}
