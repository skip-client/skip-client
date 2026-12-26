package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.GlStateManager;
import com.skipclient.client.sky.SkyboxManager;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/** Kladzie skybox w miejsce nieba z gry. */
public final class SkyDraw {
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);

    private SkyDraw() {}

    /** cube = 6 scian, inaczej kula. angle = obrot w stopniach, light = jasnosc 0..1. */
    public static void draw(Identifier texture, boolean cube, float angle, float light) {
        int c = Math.round(255 * light);
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        Matrix4f m = new Matrix4f(MATRIX).setTranslation(0, 0, 0).rotateY((float) Math.toRadians(angle)); // sam obrot kamery, bez odsuniecia w widoku z tylu
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        new RenderType(texture, false, false, false).on();
        GlStateManager.disableAlphaTest();
        GlStateManager.disableFog();
        GlStateManager.disableCull();
        SubmitNodeCollector.draw(new RenderType(texture, false, false, false), v -> SkyboxManager.shape(v, cube, m, 0xFF000000 | c << 16 | c << 8 | c));
        GlStateManager.popMatrix();
        GlStateManager.enableCull();
        GlStateManager.enableFog();
        GlStateManager.enableAlphaTest();
        RenderType.off();
    }
}
