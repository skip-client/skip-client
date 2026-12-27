package com.skipclient.client.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.skipclient.client.Theme;
import com.skipclient.client.music.Media;
import com.skipclient.client.util.Tex;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

import java.util.Locale;

/** Rysuje kosmetyki na Twojej postaci. Uklad modelu: 1 = blok, os Y w dol, plecy w strone +Z. */
public class CosmeticsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier WHITE = Tex.id("textures/cosmetic/white.png");
    private static final Identifier CIRCLE = Tex.id("textures/cosmetic/circle.png");
    private static final int COLUMNS = 12;

    public CosmeticsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) { super(parent); }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float a, float b) {
        if (state.isInvisible) return;
        Look look = Look.of(state.id);
        if (look == null || !(Minecraft.getInstance().level.getEntity(state.id) instanceof AbstractClientPlayer who)) return;
        float t = (com.skipclient.client.util.Zegar.ms() % 3600000L) / 1000f;
        int oldA = Theme.customA, oldB = Theme.customB;
        if (look != Look.MINE) { // kosmetyki w kolorach ich wlasciciela
            Theme.customA = look.colorA();
            Theme.customB = look.colorB();
        }
        try {
            if (look.wings.isEnabled()) wings(look, pose, out, light, t);
            if (look.cape.isEnabled() || look.scarf.isEnabled()) sway(look, who);
            if (look.cape.isEnabled()) cape(look, pose, out, light, t);
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            Weapons.onBody(look, who, pose, out, light);
            pose.popPose();
            Weapons.around(look, pose, out, light, t);
            extras(look, pose, out, light, t);
            dress(look, pose, out, light, t);
            if (look.hat.isEnabled()) hat(look, pose, out, light, t);
            if (look.halo.isEnabled()) halo(look, pose, out, t);
            if (look.aura.isEnabled()) circle(look, pose, out, t);
            if (look.orbs.isEnabled()) crystals(look, pose, out, t);
        } finally {
            Theme.customA = oldA;
            Theme.customB = oldB;
        }
    }

    /** Gra rysuje dopiero po zebraniu wszystkiego, dlatego kolory wlasciciela wracaja jeszcze raz przy samym rysowaniu. */
    private static void geo(SubmitNodeCollector out, int order, PoseStack pose, RenderType type, SubmitNodeCollector.CustomGeometryRenderer draw) {
        int a = Theme.customA, b = Theme.customB;
        out.order(order).submitCustomGeometry(pose, type, (p, c) -> {
            int oldA = Theme.customA, oldB = Theme.customB;
            Theme.customA = a;
            Theme.customB = b;
            draw.render(p, c);
            Theme.customA = oldA;
            Theme.customB = oldB;
        });
    }

    /** Jak mocno peleryna i szalik unosza sie w biegu. */
    private static void sway(Look look, AbstractClientPlayer who) {
        double dx = who.getX() - who.xo, dz = who.getZ() - who.zo;
        long now = com.skipclient.client.util.Zegar.ns();
        float dt = Math.min(0.1f, (now - look.swingAt) / 1e9f), target = (float) Math.min(1, Math.sqrt(dx * dx + dz * dz) * 3.5);
        look.swingAt = now;
        look.swing += (target - look.swing) * (1 - (float) Math.exp(-6 * dt));
    }

    private void extras(Look look, PoseStack pose, SubmitNodeCollector out, int light, float t) {
        if (look.glasses.isEnabled()) {
            float s = 0.60f * look.glasses.size.getf();
            pose.pushPose();
            getParentModel().head.translateAndRotate(pose);
            pose.translate(0f, -0.225f - look.glasses.lift.getf(), -0.292f);
            pose.scale(s, -s, s);
            SpriteModel.get("glasses_" + look.glasses.style.get()).submit(pose, out, light, false, 1f / 16);
            pose.popPose();
        }
        if (look.phones.isEnabled()) {
            String c = look.phones.color.get();
            int base = c.equals("White") ? 0xF0F0F4 : c.equals("Theme") ? Theme.lerp(Theme.a(), 0, 0.25f) : 0x1B1B22;
            float beat = look == Look.MINE && look.phones.beat.value && Media.isPlaying() ? Math.min(1, Media.bass() * 1.4f) : 0;
            int light2 = Theme.lerp(Theme.lerp(Theme.a(), 0, 0.45f), Theme.b(), beat);
            pose.pushPose();
            getParentModel().head.translateAndRotate(pose);
            geo(out, 0, pose, RenderTypes.entityTranslucent(WHITE), (p, v) -> headphones(v, p, base, light));
            geo(out, 1, pose, glowing(WHITE), (p, v) -> cups(v, p, light2, 0.105f + 0.02f * beat, 0.352f, 0.356f, LightTexture.FULL_BRIGHT));
            pose.popPose();
        }
        if (look.tail.isEnabled()) {
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            geo(out, 0, pose, RenderTypes.entityTranslucent(WHITE), (p, v) -> tail(v, p, look.tail.style.get(), look.tail.color.index == 1,
                    look.tail.length.getf(), t * look.tail.speed.getf(), light));
            pose.popPose();
        }
        if (look.balloon.isEnabled()) {
            float s = 0.62f * look.balloon.size.getf(), x = 0.62f + (float) Math.sin(t * 0.9) * 0.05f, y = -1.05f + (float) Math.sin(t * 1.5) * 0.04f, z = 0.18f + (float) Math.cos(t * 0.7) * 0.05f;
            geo(out, 0, pose, RenderTypes.entityTranslucent(WHITE), (p, v) -> segment(v, p, 0.33f, 0.10f, 0.02f, 0.006f, x, y + s * 0.36f, z, 0.006f, 4, 0xE8E8F0, light));
            pose.pushPose();
            pose.translate(x, y, z);
            pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(t * 1.1) * 5));
            pose.scale(s, -s, s);
            SpriteModel.get("balloon_" + look.balloon.color.get()).submit(pose, out, light, false, 0.30f);
            pose.popPose();
        }
        if (look.rings.isEnabled()) {
            int n = look.rings.count.geti();
            float r = 0.78f * look.rings.size.getf(), sp = t * 70 * look.rings.speed.getf();
            for (int i = 0; i < n; i++) {
                float k = r * (1 + i * 0.10f);
                pose.pushPose();
                pose.translate(0f, 0.55f, 0f);
                pose.mulPose(Axis.YP.rotationDegrees((sp * (i % 2 == 0 ? 1 : -0.7f) + i * 60) % 360));
                pose.mulPose(Axis.ZP.rotationDegrees(24 + i * 38));
                geo(out, 1, pose, glowing(WHITE), (p, v) -> ring(v, p, k, 0.022f, t));
                pose.popPose();
            }
        }
    }

    private void dress(Look look, PoseStack pose, SubmitNodeCollector out, int light, float t) {
        if (look.scarf.isEnabled()) {
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            String style = look.scarf.style.get();
            float len = look.scarf.length.getf(), swing = look.swing;
            geo(out, 0, pose, RenderTypes.entityTranslucent(WHITE), (p, v) -> scarf(v, p, style, len, swing, t, light));
            pose.popPose();
        }
        if (look.backpack.isEnabled()) {
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            String style = look.backpack.style.get();
            boolean theme = look.backpack.color.index == 1;
            geo(out, 0, pose, RenderTypes.entityTranslucent(WHITE), (p, v) -> backpack(v, p, style, theme, light));
            if (style.equals("Jetpack")) geo(out, 1, pose, glowing(WHITE), (p, v) -> flames(v, p, theme, t));
            pose.popPose();
        }
        if (look.boots.isEnabled()) {
            String style = look.boots.style.get();
            for (int s = -1; s <= 1; s += 2) {
                int side = s;
                pose.pushPose();
                (s < 0 ? getParentModel().rightLeg : getParentModel().leftLeg).translateAndRotate(pose);
                boolean glow = style.equals("Glow");
                geo(out, glow ? 1 : 0, pose, glow ? glowing(WHITE) : RenderTypes.entityTranslucent(WHITE), (p, v) -> {
                    int main = glow ? Theme.a() : 0xF0B62E, sole = glow ? Theme.b() : 0xA86A12, l = glow ? LightTexture.FULL_BRIGHT : light;
                    box(v, p, -0.137f, 0.52f, -0.137f, 0.137f, 0.70f, 0.137f, main, l);
                    box(v, p, -0.145f, 0.70f, -0.16f, 0.145f, 0.758f, 0.145f, sole, l);
                });
                if (style.equals("Hermes")) geo(out, 1, pose, RenderTypes.entityTranslucent(Tex.id("textures/cosmetic/wing_angel.png")), (p, v) -> {
                    float flap = (float) Math.sin(t * 9) * 0.10f, x = 0.145f * side;
                    v(v, p, x, 0.34f, 0.02f, 0, 0, -1, light); v(v, p, x, 0.66f, 0.02f, 0, 1, -1, light);
                    v(v, p, x + (0.12f + flap) * side, 0.66f, 0.34f, 1, 1, -1, light); v(v, p, x + (0.12f + flap) * side, 0.34f, 0.34f, 1, 0, -1, light);
                });
                pose.popPose();
            }
        }
    }

    /** Prostopadloscian z cieniami na bokach. */
    static void box(VertexConsumer c, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int l) {
        float[][] f = {
                {x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 1f}, {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0.5f},
                {x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, 0.82f}, {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0.9f},
                {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0.68f}, {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, 0.68f}};
        for (float[] q : f) for (int i = 0; i < 4; i++) v(c, p, q[i * 3], q[i * 3 + 1], q[i * 3 + 2], i / 2, i % 2, 0xFF000000 | Theme.lerp(0, rgb, q[12]), l);
    }

    /** Obwarzanek wokol szyi i dwa konce, ktore w biegu leca do tylu. */
    static void scarf(VertexConsumer c, PoseStack.Pose p, String style, float len, float swing, float t, int l) {
        int one = switch (style) { case "Black" -> 0x24242C; case "Theme" -> Theme.a(); default -> 0xC9283C; };
        int two = switch (style) { case "Striped" -> 0xF2F2F6; case "Theme" -> Theme.b(); default -> Theme.lerp(one, 0, 0.18f); };
        int n = 20;
        float[] ys = {-0.05f, -0.015f, 0.05f, 0.105f, 0.12f}, out = {0.0f, 0.045f, 0.055f, 0.025f, -0.05f}, dim = {0.95f, 1f, 0.86f, 0.62f};
        for (int i = 0; i < n; i++) { // przekroj kolnierza obrocony wokol szyi, splaszczony z przodu i z tylu
            double a = 2 * Math.PI * i / n, b = 2 * Math.PI * (i + 1) / n;
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a), cb = (float) Math.cos(b), sb = (float) Math.sin(b);
            for (int j = 0; j + 1 < ys.length; j++) {
                float x0 = 0.255f + out[j], x1 = 0.255f + out[j + 1], z0 = 0.185f + out[j], z1 = 0.185f + out[j + 1];
                int col = 0xFF000000 | Theme.lerp(0, i / 2 % 2 == 0 ? one : two, dim[j]);
                v(c, p, ca * x0, ys[j], sa * z0, 0, 0, col, l); v(c, p, ca * x1, ys[j + 1], sa * z1, 0, 1, col, l);
                v(c, p, cb * x1, ys[j + 1], sb * z1, 1, 1, col, l); v(c, p, cb * x0, ys[j], sb * z0, 1, 0, col, l);
            }
        }
        for (int s = 0; s < 2; s++) {
            int k = 9;
            float x = 0.10f - s * 0.13f, y = 0.05f, z = 0.225f, w = 0.062f, step = (0.62f - s * 0.12f) * len / k;
            for (int i = 0; i < k; i++) {
                float f = (i + 1) / (float) k;
                double g = Math.toRadians(4 + swing * 74 * (0.7 + 0.3 * f) + f * (5 + swing * 16) * Math.sin(t * (2 + swing * 8) - f * 5 + s));
                float ny = y + step * (float) Math.cos(g), nz = Math.max(0.17f, z + step * (float) Math.sin(g));
                int col = 0xFF000000 | (i % 2 == 0 ? one : two), dark = 0xFF000000 | Theme.lerp(col & 0xFFFFFF, 0, 0.25f);
                for (int d = 0; d < 2; d++) {
                    float o = d * 0.022f;
                    v(c, p, x - w, y, z + o, 0, 0, d == 0 ? dark : col, l); v(c, p, x - w, ny, nz + o, 0, 1, d == 0 ? dark : col, l);
                    v(c, p, x + w, ny, nz + o, 1, 1, d == 0 ? dark : col, l); v(c, p, x + w, y, z + o, 1, 0, d == 0 ? dark : col, l);
                }
                y = ny;
                z = nz;
            }
        }
    }

    static void backpack(VertexConsumer c, PoseStack.Pose p, String style, boolean theme, int l) {
        if (style.equals("Jetpack")) {
            int body = theme ? Theme.a() : 0xC9CED8, tip = theme ? Theme.b() : 0xE0453A;
            box(c, p, -0.06f, 0.16f, 0.13f, 0.06f, 0.50f, 0.24f, 0x3A3D46, l);
            for (int s = -1; s <= 1; s += 2) {
                float x = 0.135f * s, z = 0.245f;
                tube(c, p, x, z, new float[]{0.02f, 0.10f, 0.14f, 0.56f, 0.60f}, new float[]{0.004f, 0.075f, 0.10f, 0.10f, 0.07f}, 12, body, l);
                tube(c, p, x, z, new float[]{0.015f, 0.105f}, new float[]{0.006f, 0.080f}, 12, tip, l);
                tube(c, p, x, z, new float[]{0.60f, 0.66f}, new float[]{0.055f, 0.085f}, 12, 0x2C2E36, l);
            }
            return;
        }
        boolean school = style.equals("School");
        int main = theme ? Theme.a() : school ? 0x2F6BD8 : 0x8A5A34, dark = theme ? Theme.b() : school ? 0xF0C33C : 0x5E3B20;
        box(c, p, -0.20f, 0.06f, 0.13f, 0.20f, 0.60f, 0.33f, main, l);
        box(c, p, -0.205f, 0.05f, 0.128f, 0.205f, 0.19f, 0.345f, Theme.lerp(main, 0xFFFFFF, 0.10f), l);
        box(c, p, -0.14f, 0.32f, 0.33f, 0.14f, 0.55f, 0.40f, dark, l);
        box(c, p, -0.03f, 0.15f, 0.34f, 0.03f, 0.25f, 0.36f, 0xE6C15A, l);
        if (!school) { // zrolowany koc na gorze
            box(c, p, -0.24f, -0.03f, 0.16f, 0.24f, 0.06f, 0.29f, 0xC7503A, l);
        }
        for (int s = -1; s <= 1; s += 2) box(c, p, 0.13f * s - 0.028f, -0.012f, -0.142f, 0.13f * s + 0.028f, 0.50f, -0.126f, Theme.lerp(main, 0, 0.25f), l);
    }

    static void flames(VertexConsumer c, PoseStack.Pose p, boolean theme, float t) {
        for (int s = -1; s <= 1; s += 2) {
            float h = 0.20f + 0.05f * (float) Math.sin(t * 31 + s) + 0.03f * (float) Math.sin(t * 47);
            tube(c, p, 0.135f * s, 0.245f, new float[]{0.65f, 0.65f + h * 0.4f, 0.65f + h}, new float[]{0.05f, 0.062f, 0.003f}, 8, theme ? Theme.b() : 0xFF7A1F, LightTexture.FULL_BRIGHT);
            tube(c, p, 0.135f * s, 0.245f, new float[]{0.65f, 0.65f + h * 0.3f, 0.65f + h * 0.6f}, new float[]{0.052f, 0.064f, 0.003f}, 8, theme ? Theme.a() : 0xFFD84A, LightTexture.FULL_BRIGHT);
        }
    }

    /** Palak nad glowa i nauszniki po bokach. */
    static void headphones(VertexConsumer c, PoseStack.Pose p, int rgb, int l) {
        int n = 12;
        for (int i = 0; i < n; i++) {
            double a = Math.PI * i / n, b = Math.PI * (i + 1) / n;
            segment(c, p, (float) Math.cos(a) * 0.315f, -0.27f - (float) Math.sin(a) * 0.30f, 0, 0.032f, (float) Math.cos(b) * 0.315f, -0.27f - (float) Math.sin(b) * 0.30f, 0, 0.032f, 6, rgb, l);
        }
        cups(c, p, rgb, 0.145f, 0.262f, 0.350f, l);
    }

    /** Dwa krazki na uszach: od x0 do x1, z denkiem na zewnatrz. */
    private static void cups(VertexConsumer c, PoseStack.Pose p, int rgb, float r, float x0, float x1, int l) {
        int n = 16;
        float cy = -0.24f;
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n, b = 2 * Math.PI * (i + 1) / n;
            float ya = cy + (float) Math.sin(a) * r, za = (float) Math.cos(a) * r, yb = cy + (float) Math.sin(b) * r, zb = (float) Math.cos(b) * r;
            int side = 0xFF000000 | Theme.lerp(rgb, 0, 0.25f + 0.2f * (float) Math.sin(a)), face = 0xFF000000 | rgb;
            v(c, p, s * x0, ya, za, 0, 0, side, l); v(c, p, s * x1, ya, za, 0, 1, side, l);
            v(c, p, s * x1, yb, zb, 1, 1, side, l); v(c, p, s * x0, yb, zb, 1, 0, side, l);
            v(c, p, s * x1, cy, 0, 0, 0, face, l); v(c, p, s * x1, ya, za, 0, 1, face, l);
            v(c, p, s * x1, yb, zb, 1, 1, face, l); v(c, p, s * x1, cy, 0, 1, 0, face, l);
        }
    }

    /** Ogon wyrasta z dolu plecow, opada i macha koncowka. */
    static void tail(VertexConsumer c, PoseStack.Pose p, String style, boolean theme, float len, float t, int l) {
        int n = 14, from, to;
        switch (style) {
            case "Fox" -> { from = 0xE8772E; to = 0xFFF4E6; }
            case "Devil" -> { from = 0xA81830; to = 0xFF3D4D; }
            case "Dragon" -> { from = 0x2E7D4F; to = 0x7CE38B; }
            default -> { from = 0x26262E; to = 0x3A3A46; }
        }
        if (theme) { from = Theme.a(); to = Theme.b(); }
        float x = 0, y = 0.66f, z = 0.12f, step = 1.05f * len / n;
        for (int i = 0; i < n; i++) {
            float k = i / (float) n, k1 = (i + 1) / (float) n;
            double down = Math.toRadians(30 + 35 * Math.sin(k * 3.0) - 75 * k), turn = Math.toRadians(34 * k * Math.sin(t * 2.4 - k * 2.6));
            float nx = x + step * (float) (Math.sin(turn)), ny = y + step * (float) (Math.sin(down) * Math.cos(turn)), nz = z + step * (float) (Math.cos(down) * Math.cos(turn));
            int col = style.equals("Fox") && !theme ? (k > 0.72f ? to : from) : Theme.lerp(from, to, k);
            segment(c, p, x, y, z, thick(style, k), nx, ny, nz, thick(style, k1), 8, col, l);
            x = nx;
            y = ny;
            z = nz;
        }
        if (style.equals("Devil")) { // grot na koncu
            segment(c, p, x, y + 0.02f, z, 0.075f, x, y - 0.11f, z + 0.09f, 0.002f, 4, to, l);
        }
    }

    private static float thick(String style, float k) {
        return switch (style) {
            case "Fox" -> 0.035f + 0.085f * (float) Math.sin(Math.PI * Math.min(1, k * 0.95 + 0.05));
            case "Devil" -> 0.032f * (1 - 0.35f * k);
            case "Dragon" -> 0.10f * (1 - k) + 0.006f;
            default -> 0.042f * (1 - 0.25f * k);
        };
    }

    private static RenderType glowing(Identifier tex) { return RenderTypes.entityTranslucentEmissive(tex); }

    private static void v(VertexConsumer c, PoseStack.Pose p, float x, float y, float z, float u, float v, int color, int light) {
        c.addVertex(p, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, -1, 0);
    }

    private void wings(Look look, PoseStack pose, SubmitNodeCollector out, int light, float t) {
        Cosmetics.Wings w = look.wings;
        Identifier tex = Tex.id("textures/cosmetic/wing_" + w.style.get().toLowerCase(Locale.ROOT) + ".png");
        int color = Math.round(w.opacity.getf() * 2.55f) << 24 | (w.color.get().equals("Theme") ? Theme.a() : 0xFFFFFF);
        int l = w.glow.value ? LightTexture.FULL_BRIGHT : light;
        float phase = t * 3f * w.speed.getf(), size = 1.35f * w.size.getf();
        float range = w.flap.getf(), fold = w.spread.getf();
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        pose.translate(0f, -w.lift.getf(), 0f);
        geo(out, 1, pose, w.glow.value ? glowing(tex) : RenderTypes.entityTranslucent(tex), (p, c) -> {
            wing(c, p, 1, phase, size, range, fold, color, l);
            wing(c, p, -1, phase, size, range, fold, color, l);
        });
        pose.popPose();
    }

    /** Skrzydlo to pas prostokatow, ktory wygina sie od nasady do konca, z opoznieniem na koncowce. */
    static void wing(VertexConsumer c, PoseStack.Pose p, int side, float phase, float size, float range, float fold, int color, int light) {
        float x = 0.04f * side, z = 0.15f, step = size / COLUMNS;
        float top = 0.22f - size * 0.55f, bottom = top + size;
        for (int i = 0; i < COLUMNS; i++) {
            float k = i / (float) (COLUMNS - 1);
            double angle = Math.toRadians(fold + range * (20 * Math.sin(phase) + k * 26 * Math.sin(phase - k * 1.1)));
            float nx = x + side * step * (float) Math.cos(angle), nz = z + step * (float) Math.sin(angle);
            float u0 = i / (float) COLUMNS, u1 = (i + 1) / (float) COLUMNS;
            v(c, p, x, top, z, u0, 0, color, light);
            v(c, p, x, bottom, z, u0, 1, color, light);
            v(c, p, nx, bottom, nz, u1, 1, color, light);
            v(c, p, nx, top, nz, u1, 0, color, light);
            x = nx;
            z = nz;
        }
    }

    private void cape(Look look, PoseStack pose, SubmitNodeCollector out, int light, float t) {
        Cosmetics.Cape k = look.cape;
        Identifier tex = k.style.get().equals("Custom") ? CustomCape.get() : Tex.id("textures/cosmetic/cape_" + k.style.get().toLowerCase(Locale.ROOT) + ".png");
        if (tex == null) tex = Tex.id("textures/cosmetic/cape_skip.png");
        float swing = look.swing, wind = k.wave.getf(), len = k.length.getf();
        int l = k.glow.value ? LightTexture.FULL_BRIGHT : light;
        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        geo(out, 1, pose, k.glow.value ? glowing(tex) : RenderTypes.entityTranslucent(tex), (p, c) -> cloth(c, p, t, swing, wind, len, l));
        pose.popPose();
    }

    /** Peleryna zwisa z ramion, w biegu unosi sie do tylu i faluje coraz mocniej ku dolowi. */
    static void cloth(VertexConsumer c, PoseStack.Pose p, float t, float swing, float wind, float len, int light) {
        int n = 12;
        float w = 0.32f, y = 0.0f, z = 0.145f, step = len / n;
        for (int i = 0; i < n; i++) {
            float k = (i + 1) / (float) n;
            double a = Math.toRadians(6 + swing * 58 * (0.55 + 0.45 * k) + wind * k * (3 + swing * 14) * Math.sin(t * (2 + swing * 7) - k * 4));
            float ny = y + step * (float) Math.cos(a), nz = Math.max(0.14f, z + step * (float) Math.sin(a));
            float shade = 0.82f + 0.18f * (float) Math.cos(t * (2 + swing * 7) - k * 4);
            int s = Math.round(255 * (1 - (1 - shade) * wind * 0.6f)), col = 0xFF000000 | s << 16 | s << 8 | s;
            float v0 = i / (float) n, v1 = (i + 1) / (float) n;
            v(c, p, w, y, z, 1, v0, col, light);
            v(c, p, w, ny, nz, 1, v1, col, light);
            v(c, p, -w, ny, nz, 0, v1, col, light);
            v(c, p, -w, y, z, 0, v0, col, light);
            y = ny;
            z = nz;
        }
    }

    private void hat(Look look, PoseStack pose, SubmitNodeCollector out, int light, float t) {
        String style = look.hat.style.get();
        boolean theme = look.hat.color.get().equals("Theme");
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        geo(out, 1, pose, RenderTypes.entityTranslucent(WHITE), (p, c) -> hatModel(c, p, style, theme, t, light));
        pose.popPose();
    }

    static void hatModel(VertexConsumer c, PoseStack.Pose p, String style, boolean theme, float t, int l) {
        int a = Theme.a(), b = Theme.b();
        switch (style) {
            case "Crown" -> {
                int gold = theme ? a : 0xFFC83D, gem = theme ? b : 0xFF3D6E;
                tube(c, p, 0, 0, new float[]{-0.50f, -0.60f}, new float[]{0.30f, 0.31f}, 16, gold, l);
                tube(c, p, 0, 0, new float[]{-0.60f, -0.50f}, new float[]{0.27f, 0.26f}, 16, Theme.lerp(gold, 0, 0.3f), l);
                for (int i = 0; i < 8; i++) {
                    double g = Math.PI * i / 4;
                    float x = (float) Math.cos(g) * 0.29f, z = (float) Math.sin(g) * 0.29f;
                    tube(c, p, x, z, new float[]{-0.60f, i % 2 == 0 ? -0.78f : -0.70f}, new float[]{0.055f, 0.004f}, 4, gold, l);
                    tube(c, p, x * 1.06f, z * 1.06f, new float[]{-0.525f, -0.55f, -0.575f}, new float[]{0.002f, 0.028f, 0.002f}, 4, gem, l);
                }
            }
            case "Horns" -> {
                int base = theme ? a : 0x3A1218, tip = theme ? b : 0xE8482E;
                for (int s = -1; s <= 1; s += 2) {
                    int n = 8;
                    for (int i = 0; i < n; i++) {
                        float k0 = i / (float) n, k1 = (i + 1) / (float) n;
                        // kazdy odcinek troche dalej w bok, dzieki temu rog sie wygina
                        float x0 = s * (0.15f + 0.20f * (float) Math.sin(k0 * 2.1)), x1 = s * (0.15f + 0.20f * (float) Math.sin(k1 * 2.1));
                        segment(c, p, x0, -0.47f - k0 * 0.42f, -0.12f, 0.07f * (1 - k0) + 0.003f, x1, -0.47f - k1 * 0.42f, -0.12f, 0.07f * (1 - k1) + 0.003f, 8, Theme.lerp(base, tip, k0), l);
                    }
                }
            }
            case "Cat Ears" -> {
                int fur = theme ? a : 0x2B2B33, in = theme ? b : 0xFF8FB8;
                for (int s = -1; s <= 1; s += 2) {
                    ear(c, p, s, 0.13f, 0.24f, -0.02f, 0.05f, fur, l);
                    ear(c, p, s, 0.08f, 0.155f, -0.026f, -0.021f, in, l);
                }
            }
            case "Santa" -> {
                int red = theme ? a : 0xD8263A, white = 0xF6F6FA;
                tube(c, p, 0, 0, new float[]{-0.47f, -0.47f, -0.58f, -0.58f}, new float[]{0.28f, 0.355f, 0.355f, 0.27f}, 18, white, l);
                float x = 0, y = -0.57f, z = 0, r = 0.29f;
                for (int i = 0; i < 9; i++) { // czubek opada na bok
                    double g = i * 0.27;
                    float nx = x + 0.075f * (float) Math.sin(g), ny = y - 0.075f * (float) Math.cos(g), nz = z + 0.008f * i, nr = 0.29f - 0.026f * (i + 1);
                    segment(c, p, x, y, z, r, nx, ny, nz, nr, 14, red, l);
                    x = nx; y = ny; z = nz; r = nr;
                }
                tube(c, p, x, z, new float[]{y - 0.06f, y - 0.03f, y + 0.03f, y + 0.07f}, new float[]{0.01f, 0.065f, 0.065f, 0.01f}, 10, white, l);
            }
            case "Wizard" -> {
                int cloth = theme ? Theme.lerp(a, 0, 0.35f) : 0x3A2A7A, band = theme ? b : 0xFFC83D;
                tube(c, p, 0, 0, new float[]{-0.50f, -0.50f, -0.53f, -0.55f}, new float[]{0.02f, 0.50f, 0.50f, 0.29f}, 22, cloth, l);
                tube(c, p, 0, 0, new float[]{-0.54f, -0.62f}, new float[]{0.302f, 0.276f}, 14, band, l);
                float x = 0, r = 0.285f;
                for (int i = 0; i < 9; i++) {
                    float nx = x + 0.006f * i * (float) Math.sin(i * 0.5 + Math.sin(t) * 0.15), nr = 0.285f * (1 - (i + 1) / 9f) + 0.006f;
                    segment(c, p, x, -0.55f - i * 0.085f, x * 0.4f, r, nx, -0.635f - i * 0.085f, nx * 0.4f, nr, 14, cloth, l);
                    x = nx; r = nr;
                }
            }
            case "Propeller" -> {
                int one = theme ? a : 0xE0344A, two = theme ? b : 0x2F7BFF;
                for (int i = 0; i < 6; i++) {
                    float h0 = i / 6f, h1 = (i + 1) / 6f, r0 = 0.34f * (float) Math.cos(h0 * 1.45), r1 = 0.34f * (float) Math.cos(h1 * 1.45);
                    segment(c, p, 0, -0.495f - h0 * 0.17f, 0, r0, 0, -0.495f - h1 * 0.17f, 0, r1, 16, i % 2 == 0 ? one : two, l);
                }
                tube(c, p, 0, 0, new float[]{-0.64f, -0.74f}, new float[]{0.014f, 0.014f}, 6, 0xFFD23D, l);
                float g = t * 14 % 6.2832f, cs = (float) Math.cos(g), sn = (float) Math.sin(g);
                for (int k = -1; k <= 1; k += 2) {
                    int col = 0xFF000000 | (k < 0 ? 0xFFD23D : 0x3DDC84);
                    float ax = cs * 0.27f * k, az = sn * 0.27f * k, bx = -sn * 0.045f, bz = cs * 0.045f;
                    v(c, p, 0, -0.735f, 0, 0, 0, col, l); v(c, p, ax + bx, -0.75f, az + bz, 0, 1, col, l);
                    v(c, p, ax * 1.1f, -0.735f, az * 1.1f, 1, 1, col, l); v(c, p, ax - bx, -0.72f, az - bz, 1, 0, col, l);
                }
            }
            case "Flower Crown" -> {
                int[] petals = theme ? new int[]{a, b} : new int[]{0xFF6FA8, 0xFFF4F8, 0xFFC93D, 0xB48BFF};
                tube(c, p, 0, 0, new float[]{-0.47f, -0.50f}, new float[]{0.335f, 0.335f}, 18, 0x3E8A4C, l);
                for (int i = 0; i < 12; i++) {
                    double g = Math.PI * i / 6;
                    float x = (float) Math.cos(g) * 0.34f, z = (float) Math.sin(g) * 0.34f, s = i % 3 == 0 ? 0.062f : 0.046f, y = -0.485f - (i % 2) * 0.02f;
                    tube(c, p, x, z, new float[]{y - s, y - s * 0.3f, y + s * 0.6f}, new float[]{s * 0.3f, s, s * 0.35f}, 5, petals[i % petals.length], l);
                    tube(c, p, x, z, new float[]{y - s * 1.15f, y - s * 0.7f}, new float[]{0.002f, s * 0.42f}, 5, 0xFFE27A, l);
                }
            }
            default -> {
                int hat = theme ? Theme.lerp(a, 0, 0.55f) : 0x17171D, band = theme ? b : 0xC4283C;
                tube(c, p, 0, 0, new float[]{-0.50f, -0.50f, -0.535f, -0.535f}, new float[]{0.02f, 0.43f, 0.43f, 0.24f}, 20, hat, l);
                tube(c, p, 0, 0, new float[]{-0.535f, -0.98f, -0.98f}, new float[]{0.24f, 0.26f, 0.0f}, 20, hat, l);
                tube(c, p, 0, 0, new float[]{-0.54f, -0.62f}, new float[]{0.247f, 0.250f}, 20, band, l);
            }
        }
    }

    private static void ear(VertexConsumer c, PoseStack.Pose p, int s, float half, float h, float z0, float z1, int rgb, int l) {
        float cx = 0.15f * s, base = -0.49f, tipX = cx + 0.03f * s, tip = base - h;
        int front = 0xFF000000 | rgb, side = 0xFF000000 | Theme.lerp(rgb, 0, 0.35f);
        for (float z : new float[]{z0, z1}) {
            int col = z == z0 ? front : side;
            v(c, p, cx - half, base, z, 0, 0, col, l); v(c, p, tipX, tip, z, 0, 1, col, l);
            v(c, p, tipX, tip, z, 1, 1, col, l); v(c, p, cx + half, base, z, 1, 0, col, l);
        }
        for (int d = -1; d <= 1; d += 2) {
            v(c, p, cx + half * d, base, z0, 0, 0, side, l); v(c, p, tipX, tip, z0, 0, 1, side, l);
            v(c, p, tipX, tip, z1, 1, 1, side, l); v(c, p, cx + half * d, base, z1, 1, 0, side, l);
        }
    }

    /** Bryla obrotowa wokol pionowej osi: wysokosci i promienie kolejnych pierscieni. */
    private static void tube(VertexConsumer c, PoseStack.Pose p, float x, float z, float[] ys, float[] rs, int sides, int rgb, int l) {
        for (int i = 0; i + 1 < ys.length; i++) segment(c, p, x, ys[i], z, rs[i], x, ys[i + 1], z, rs[i + 1], sides, rgb, l);
    }

    private static void segment(VertexConsumer c, PoseStack.Pose p, float x0, float y0, float z0, float r0, float x1, float y1, float z1, float r1, int sides, int rgb, int l) {
        for (int i = 0; i < sides; i++) {
            double a = 2 * Math.PI * i / sides, b = 2 * Math.PI * (i + 1) / sides;
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a), cb = (float) Math.cos(b), sb = (float) Math.sin(b);
            float d = (float) (0.5 + 0.5 * Math.cos((a + b) / 2 - 2.2)); // cien zalezny od strony, zeby bylo widac bryle
            int col = 0xFF000000 | Theme.lerp(Theme.lerp(rgb, 0, 0.42f), rgb, d);
            v(c, p, x0 + ca * r0, y0, z0 + sa * r0, 0, 0, col, l);
            v(c, p, x1 + ca * r1, y1, z1 + sa * r1, 0, 1, col, l);
            v(c, p, x1 + cb * r1, y1, z1 + sb * r1, 1, 1, col, l);
            v(c, p, x0 + cb * r0, y0, z0 + sb * r0, 1, 0, col, l);
        }
    }

    private void halo(Look look, PoseStack pose, SubmitNodeCollector out, float t) {
        float r = 0.27f * look.halo.size.getf();
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        pose.translate(0f, -0.68f + (float) Math.sin(t * 2) * 0.02f, 0f);
        pose.mulPose(Axis.ZP.rotationDegrees(8));
        geo(out, 1, pose, glowing(WHITE), (p, c) -> ring(c, p, r, 0.035f, t));
        pose.popPose();
    }

    static void ring(VertexConsumer c, PoseStack.Pose p, float r, float h, float t) {
        int n = 32;
        float in = r - h, out = r + h * 0.4f, f = LightTexture.FULL_BRIGHT;
        for (int i = 0; i < n; i++) {
            double a0 = 2 * Math.PI * i / n, a1 = 2 * Math.PI * (i + 1) / n;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            int col = 0xF0000000 | Theme.mix((float) (0.5 + 0.5 * Math.sin(a0 + t * 2)));
            int l = (int) f;
            float y0 = -h / 2, y1 = h / 2;
            v(c, p, c0 * out, y0, s0 * out, 0, 0, col, l); v(c, p, c0 * out, y1, s0 * out, 0, 1, col, l);
            v(c, p, c1 * out, y1, s1 * out, 1, 1, col, l); v(c, p, c1 * out, y0, s1 * out, 1, 0, col, l);
            v(c, p, c0 * in, y0, s0 * in, 0, 0, col, l); v(c, p, c0 * in, y1, s0 * in, 0, 1, col, l);
            v(c, p, c1 * in, y1, s1 * in, 1, 1, col, l); v(c, p, c1 * in, y0, s1 * in, 1, 0, col, l);
            for (float y : new float[]{y0, y1}) {
                v(c, p, c0 * in, y, s0 * in, 0, 0, col, l); v(c, p, c0 * out, y, s0 * out, 0, 1, col, l);
                v(c, p, c1 * out, y, s1 * out, 1, 1, col, l); v(c, p, c1 * in, y, s1 * in, 1, 0, col, l);
            }
        }
    }

    private void circle(Look look, PoseStack pose, SubmitNodeCollector out, float t) {
        float s = 0.85f * look.aura.size.getf();
        int color = 0xE6000000 | Theme.mix((float) (0.5 + 0.5 * Math.sin(t)));
        pose.pushPose();
        pose.translate(0f, 1.48f, 0f); // stopy sa na 1.5
        pose.mulPose(Axis.YP.rotationDegrees(t * 40 * look.aura.speed.getf() % 360));
        geo(out, 1, pose, glowing(CIRCLE), (p, c) -> {
            int l = LightTexture.FULL_BRIGHT;
            v(c, p, -s, 0, -s, 0, 0, color, l);
            v(c, p, -s, 0, s, 0, 1, color, l);
            v(c, p, s, 0, s, 1, 1, color, l);
            v(c, p, s, 0, -s, 1, 0, color, l);
        });
        pose.popPose();
    }

    private void crystals(Look look, PoseStack pose, SubmitNodeCollector out, float t) {
        int n = look.orbs.count.geti();
        float sp = look.orbs.speed.getf();
        for (int i = 0; i < n; i++) {
            double a = t * 1.4 * sp + 2 * Math.PI * i / n;
            int color = 0xDC000000 | Theme.mix(n == 1 ? 0.5f : i / (float) (n - 1));
            pose.pushPose();
            pose.translate((float) Math.cos(a) * 0.85f, 0.45f + (float) Math.sin(t * 2 + i) * 0.18f, (float) Math.sin(a) * 0.85f);
            pose.mulPose(Axis.YP.rotationDegrees(t * 90 % 360));
            geo(out, 1, pose, glowing(WHITE), (p, c) -> crystal(c, p, color));
            pose.popPose();
        }
    }

    static void crystal(VertexConsumer c, PoseStack.Pose p, int color) {
        float r = 0.055f, h = 0.12f;
        int l = LightTexture.FULL_BRIGHT, dark = 0xDC000000 | Theme.lerp(color & 0xFFFFFF, 0, 0.35f), bright = 0xDC000000 | Theme.lerp(color & 0xFFFFFF, 0xFFFFFF, 0.45f);
        float[][] e = {{r, 0}, {0, r}, {-r, 0}, {0, -r}};
        for (int i = 0; i < 4; i++) {
            float[] a = e[i], b = e[(i + 1) % 4];
            int up = i % 2 == 0 ? bright : color, down = i % 2 == 0 ? color : dark;
            for (int s = -1; s <= 1; s += 2) {
                int col = s < 0 ? up : down;
                v(c, p, a[0], 0, a[1], 0, 0, col, l);
                v(c, p, 0, h * s, 0, 0, 1, col, l);
                v(c, p, 0, h * s, 0, 1, 1, col, l);
                v(c, p, b[0], 0, b[1], 1, 0, col, l);
            }
        }
    }
}
