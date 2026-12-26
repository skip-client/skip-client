package com.skipclient.client.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.skipclient.client.util.Tex;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Obrazek z pikseli zamieniony na bryle, tak jak gra robi to z mieczami.
 * Srodek w (0, 0, 0), bok 1, os Y w gore. Bron lezy po skosie: rekojesc w lewym dolnym rogu.
 */
class SpriteModel {
    private static final Map<String, SpriteModel> CACHE = new HashMap<>();
    final Identifier texture;
    /** Krawedzie pikseli: x0, y0, x1, y1, u, v, jasnosc. */
    private final List<float[]> edges = new ArrayList<>();

    static SpriteModel get(String name) {
        return CACHE.computeIfAbsent(name.toLowerCase(Locale.ROOT).replace(' ', '_'), SpriteModel::new);
    }

    private SpriteModel(String file) {
        String path = "textures/cosmetic/item/" + file + ".png";
        texture = Tex.id(path);
        try (InputStream in = SpriteModel.class.getResourceAsStream("/assets/skip-client/" + path)) {
            read(ImageIO.read(in));
        } catch (Exception e) {
            System.out.println("[Skip Client] Brak modelu " + file + ": " + e);
        }
    }

    /** Model z gotowego obrazka, tekstura musi juz byc wgrana. */
    SpriteModel(Identifier texture, BufferedImage img) {
        this.texture = texture;
        read(img);
    }

    private void read(BufferedImage img) {
        int n = img.getWidth();
        for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
            if (!solid(img, x, y)) continue;
            float x0 = x / (float) n - 0.5f, x1 = (x + 1) / (float) n - 0.5f, y0 = 0.5f - y / (float) n, y1 = 0.5f - (y + 1) / (float) n;
            float u = (x + 0.5f) / n, v = (y + 0.5f) / n;
            if (!solid(img, x - 1, y)) edges.add(new float[]{x0, y0, x0, y1, u, v, 0.8f});
            if (!solid(img, x + 1, y)) edges.add(new float[]{x1, y0, x1, y1, u, v, 0.65f});
            if (!solid(img, x, y - 1)) edges.add(new float[]{x0, y0, x1, y0, u, v, 0.95f});
            if (!solid(img, x, y + 1)) edges.add(new float[]{x0, y1, x1, y1, u, v, 0.55f});
        }
    }

    private static boolean solid(BufferedImage img, int x, int y) {
        return x >= 0 && y >= 0 && x < img.getWidth() && y < img.getHeight() && img.getRGB(x, y) >>> 24 > 127;
    }

    void submit(PoseStack pose, SubmitNodeCollector out, int light, boolean glow, float depth) {
        int l = glow ? LightTexture.FULL_BRIGHT : light;
        out.order(glow ? 1 : 0).submitCustomGeometry(pose, glow ? RenderTypes.entityTranslucentEmissive(texture) : RenderTypes.entityCutoutNoCull(texture),
                (p, c) -> build(c, p, l, depth / 2, glow));
    }

    void build(VertexConsumer c, PoseStack.Pose p, int light, float z, boolean glow) {
        for (float s : new float[]{z, -z}) {
            v(c, p, -0.5f, 0.5f, s, 0, 0, 1, light);
            v(c, p, -0.5f, -0.5f, s, 0, 1, 1, light);
            v(c, p, 0.5f, -0.5f, s, 1, 1, 1, light);
            v(c, p, 0.5f, 0.5f, s, 1, 0, 1, light);
        }
        for (float[] e : edges) {
            float b = glow ? 0.5f + e[6] / 2 : e[6];
            v(c, p, e[0], e[1], z, e[4], e[5], b, light);
            v(c, p, e[2], e[3], z, e[4], e[5], b, light);
            v(c, p, e[2], e[3], -z, e[4], e[5], b, light);
            v(c, p, e[0], e[1], -z, e[4], e[5], b, light);
        }
    }

    private static void v(VertexConsumer c, PoseStack.Pose p, float x, float y, float z, float u, float v, float bright, int light) {
        int b = Math.round(255 * bright);
        // normalna zawsze w gore: cieniowanie jest juz w kolorach, wiec bron nie miga przy machnieciu
        c.addVertex(p, x, y, z).setColor(0xFF000000 | b << 16 | b << 8 | b).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
    }
}
