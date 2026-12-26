package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayDeque;
import java.util.Deque;

/** Rysowanie HUD-u i menu tak, jak robi to nowa gra: plasko, co pozniej, to na wierzchu, a nozyczki ida za przesunieciem. */
public final class GuiGraphics {
    /** Uklad 2D: ten sam naraz w OpenGL i u nas, bo nozyczki potrzebuja go znac. */
    public static final class Pose {
        private final Deque<Matrix3x2f> stack = new ArrayDeque<>();

        private Pose() { stack.push(new Matrix3x2f()); }

        public void pushMatrix() {
            stack.push(new Matrix3x2f(stack.peek()));
            GlStateManager.pushMatrix();
        }

        public void popMatrix() {
            stack.pop();
            GlStateManager.popMatrix();
        }

        public void translate(float x, float y) {
            stack.peek().translate(x, y);
            GlStateManager.translate(x, y, 0f);
        }

        public void scale(float x, float y) {
            stack.peek().scale(x, y);
            GlStateManager.scale(x, y, 1f);
        }

        public void rotate(float radians) {
            stack.peek().rotate(radians);
            GlStateManager.rotate((float) Math.toDegrees(radians), 0, 0, 1);
        }
    }

    private final MinecraftClient game = MinecraftClient.getInstance();
    private final Minecraft.Window window = Minecraft.getInstance().getWindow();
    private final Pose pose = new Pose();
    private final Deque<int[]> scissors = new ArrayDeque<>();

    /** Na poczatku kazdego naszego rysowania. */
    public static GuiGraphics start() {
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GuiGraphics g = new GuiGraphics();
        g.flat();
        return g;
    }

    /** Oddaje OpenGL w stanie, jakiego spodziewa sie gra. */
    public void finish() {
        flat();
        GlStateManager.enableTexture();
        GlStateManager.enableAlphaTest();
        GlStateManager.enableBlend();
        blending();
        GlStateManager.color(1, 1, 1, 1);
    }

    private static void blending() { GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO); }

    public Pose pose() { return pose; }
    public int guiWidth() { return window.getGuiScaledWidth(); }
    public int guiHeight() { return window.getGuiScaledHeight(); }

    private static void color(BufferBuilder b, int argb) { b.color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24).next(); }

    public void fill(int x0, int y0, int x1, int y1, int argb) { fillGradient(Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1), Math.max(y0, y1), argb, argb); }

    public void fillGradient(int x0, int y0, int x1, int y1, int top, int bottom) {
        if ((top | bottom) >>> 24 == 0) return;
        GlStateManager.disableTexture();
        GlStateManager.disableAlphaTest();
        GlStateManager.enableBlend();
        blending();
        if (top != bottom) GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
        color(b.vertex(x0, y0, 0), top);
        color(b.vertex(x0, y1, 0), bottom);
        color(b.vertex(x1, y1, 0), bottom);
        color(b.vertex(x1, y0, 0), top);
        t.draw();
        if (top != bottom) GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableTexture();
    }

    /** Wycinek tekstury (u, v, uw, vh w pikselach obrazka tw x th) zabarwiony kolorem ARGB. */
    public void blit(Identifier tex, int x, int y, float u, float v, int w, int h, int uw, int vh, int tw, int th, int argb) {
        game.getTextureManager().bindTexture(tex);
        begin();
        quad(x, y, x + w, y + h, u / tw, v / th, (u + uw) / tw, (v + vh) / th, argb);
        end();
    }

    // ---------- wiele obrazkow z jednej tekstury naraz (litery) ----------

    public void begin() {
        GlStateManager.enableTexture();
        GlStateManager.disableAlphaTest(); // inaczej znika wszystko, co prawie przezroczyste
        GlStateManager.enableBlend();
        blending();
        GlStateManager.color(1, 1, 1, 1);
        Tessellator.getInstance().getBuffer().begin(GL11.GL_QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
    }

    public void quad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int argb) {
        BufferBuilder b = Tessellator.getInstance().getBuffer();
        color(b.vertex(x0, y0, 0).texture(u0, v0), argb);
        color(b.vertex(x0, y1, 0).texture(u0, v1), argb);
        color(b.vertex(x1, y1, 0).texture(u1, v1), argb);
        color(b.vertex(x1, y0, 0).texture(u1, v0), argb);
    }

    public void end() { Tessellator.getInstance().draw(); }

    /** Tekst czcionka z gry. */
    public void drawString(Object font, String s, int x, int y, int argb, boolean shadow) {
        if (argb >>> 26 == 0) return;
        GlStateManager.enableTexture();
        GlStateManager.enableAlphaTest();
        GlStateManager.enableBlend();
        blending();
        game.textRenderer.draw(s, x, y, argb, shadow);
        GlStateManager.color(1, 1, 1, 1);
    }

    // ---------- nozyczki ----------

    public void enableScissor(int x0, int y0, int x1, int y1) {
        Matrix3x2f m = pose.stack.peek();
        Vector2f a = m.transformPosition(new Vector2f(x0, y0)), b = m.transformPosition(new Vector2f(x1, y1));
        int[] r = {(int) Math.floor(Math.min(a.x, b.x)), (int) Math.floor(Math.min(a.y, b.y)), (int) Math.ceil(Math.max(a.x, b.x)), (int) Math.ceil(Math.max(a.y, b.y))};
        if (!scissors.isEmpty()) {
            int[] o = scissors.peek();
            r = new int[]{Math.max(r[0], o[0]), Math.max(r[1], o[1]), Math.min(r[2], o[2]), Math.min(r[3], o[3])};
        }
        scissors.push(r);
        scissor();
    }

    public void disableScissor() {
        scissors.pop();
        scissor();
    }

    private void scissor() {
        if (scissors.isEmpty()) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            return;
        }
        int[] r = scissors.peek();
        int k = (int) window.getGuiScale();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(r[0] * k, game.height - r[3] * k, Math.max(0, r[2] - r[0]) * k, Math.max(0, r[3] - r[1]) * k);
    }

    // ---------- przedmioty ----------

    /** Przedmioty maja tu glebie i zaslanialyby to, co rysujemy po nich, dlatego po kazdym glebia idzie od nowa. */
    public void renderItem(ItemStack s, int x, int y) {
        if (s.isEmpty()) return;
        GlStateManager.enableTexture();
        GlStateManager.enableAlphaTest();
        GlStateManager.enableBlend();
        blending();
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableRescaleNormal();
        DiffuseLighting.enable();
        game.getItemRenderer().renderInGuiWithOverrides(s.raw, x, y);
        DiffuseLighting.disable();
        GlStateManager.disableRescaleNormal();
        flat();
    }

    public void renderItemDecorations(Object font, ItemStack s, int x, int y) {
        if (s.isEmpty()) return;
        game.getItemRenderer().renderGuiItemOverlay(game.textRenderer, s.raw, x, y);
        GlStateManager.disableLighting();
        flat();
    }

    /** Od tej chwili wszystko laduje na wierzchu. */
    private void flat() {
        GlStateManager.depthMask(true);
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
    }
}
