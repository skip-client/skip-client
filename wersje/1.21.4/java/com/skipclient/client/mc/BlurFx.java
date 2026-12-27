package com.skipclient.client.mc;

import com.mojang.blaze3d.framegraph.FramePass;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.resource.ResourceHandle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.CompiledShaderProgram;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL30;

import java.util.Map;
import java.util.Set;

/** Efekt na calym obrazie dla Motion Blura: wlaczenie, wylaczenie i 8 liczb dla shadera. */
public final class BlurFx {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("skip-client", "motion_blur");
    /** Tak nazywa sie w grze wynik pierwszego przejscia, patrz post_effect/motion_blur.json. */
    private static final ResourceLocation RESULT = ResourceLocation.withDefaultNamespace("swap");
    private static final Minecraft MC = Minecraft.getInstance();
    private static final float[] MOTION = new float[4], LOOK = new float[4];
    private static PostPass pass;

    private BlurFx() {}

    /** Poprzednia klatka. Efekty w tej wersji gry niczego nie pamietaja miedzy klatkami, wiec kopie trzymamy sami. */
    private static final class Previous implements PostPass.Input {
        private RenderTarget copy;

        @Override public void addToPass(FramePass p, Map<ResourceLocation, ResourceHandle<RenderTarget>> targets) {}

        @Override
        public void bindTo(CompiledShaderProgram shader, Map<ResourceLocation, ResourceHandle<RenderTarget>> targets) {
            RenderTarget main = MC.getMainRenderTarget();
            boolean fresh = copy == null || copy.width != main.width || copy.height != main.height;
            if (fresh) {
                if (copy != null) copy.destroyBuffers();
                copy = new TextureTarget(main.width, main.height, false);
            }
            shader.bindSampler("PrevSampler", copy.getColorTextureId());
            shader.safeGetUniform("Motion").set(MOTION[0], MOTION[1], MOTION[2], fresh ? 0 : MOTION[3]);
            shader.safeGetUniform("Look").set(LOOK[0], LOOK[1], LOOK[2], LOOK[3]);
        }

        @Override
        public void cleanup(Map<ResourceLocation, ResourceHandle<RenderTarget>> targets) {
            RenderTarget from = targets.get(RESULT).get();
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.frameBufferId);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copy.frameBufferId);
            GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, copy.width, copy.height, GL30.GL_COLOR_BUFFER_BIT, GL30.GL_NEAREST);
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        }
    }

    public static boolean on() { return ID.equals(MC.gameRenderer.currentPostEffect()); }

    /** Wlacza, jesli gra nie uzywa akurat innego efektu (np. widok oczami pajaka). true = wlaczony teraz. */
    public static boolean start() {
        if (MC.gameRenderer.currentPostEffect() != null) return false;
        MC.gameRenderer.setPostEffect(ID);
        return true;
    }

    public static void stop() { if (on()) MC.gameRenderer.clearPostEffect(); }

    public static void write(float x, float y, float z, float keep, float samples, float center, float aspect) {
        PostChain chain = MC.getShaderManager().getPostChain(ID, Set.of(PostChain.MAIN_TARGET_ID));
        if (chain == null) throw new IllegalStateException("efekt sie nie zaladowal");
        PostPass first = chain.passes.get(0);
        if (first != pass) { // takze po przeladowaniu zasobow
            first.addInput(new Previous());
            pass = first;
        }
        MOTION[0] = x;
        MOTION[1] = y;
        MOTION[2] = z;
        MOTION[3] = keep;
        LOOK[0] = samples;
        LOOK[1] = center;
        LOOK[2] = aspect;
    }
}
