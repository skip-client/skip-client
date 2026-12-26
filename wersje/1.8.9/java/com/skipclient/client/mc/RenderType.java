package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

/** Ustawienia OpenGL dla jednego rodzaju ksztaltow. Bez cieniowania: nasze kolory maja juz cienie w sobie. */
public record RenderType(Identifier texture, boolean blend, boolean depth, boolean lit) {
    public static RenderType entityTranslucent(Identifier t) { return new RenderType(t, true, true, true); }
    public static RenderType entityCutoutNoCull(Identifier t) { return new RenderType(t, false, true, true); }
    /** Swieci w ciemnosci i nie zaslania tego, co za nim. */
    public static RenderType entityTranslucentEmissive(Identifier t) { return new RenderType(t, true, false, true); }
    static final RenderType BOXES = new RenderType(null, true, false, false);

    VertexFormat format() { return texture == null ? VertexFormats.POSITION_COLOR : lit ? VertexFormats.PARTICLE : VertexFormats.POSITION_TEXTURE_COLOR; }

    void on() {
        if (texture == null) GlStateManager.disableTexture();
        else {
            GlStateManager.enableTexture();
            MinecraftClient.getInstance().getTextureManager().bindTexture(texture);
        }
        if (blend) {
            GlStateManager.enableBlend();
            GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        } else GlStateManager.disableBlend();
        GlStateManager.enableAlphaTest();
        GlStateManager.alphaFunc(GL11.GL_GREATER, blend ? 0.004f : 0.1f);
        GlStateManager.depthMask(depth);
        GlStateManager.color(1, 1, 1, 1);
    }

    /** Ustawienia, ktorych gra spodziewa sie po kazdym rysowaniu. */
    static void off() {
        GlStateManager.enableTexture();
        GlStateManager.disableBlend();
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f);
        GlStateManager.depthMask(true);
        GlStateManager.color(1, 1, 1, 1);
    }
}
