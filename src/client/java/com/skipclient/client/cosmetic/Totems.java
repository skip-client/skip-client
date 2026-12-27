package com.skipclient.client.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.skipclient.client.gui.Draw;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import com.skipclient.client.util.Files2;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Skorki totemu: gotowe, wlasny PNG albo skin gracza zamieniony w figurke. Dziala tak samo jak zwykly totem. */
public class Totems extends Module {
    static final Map<String, Integer> ALL = new java.util.LinkedHashMap<>();

    static {
        ALL.put("Diamond", 0x4FE0DC);
        ALL.put("Ruby", 0xFF3D5E);
        ALL.put("Emerald", 0x3DDC6A);
        ALL.put("Void", 0x8A4DFF);
        ALL.put("Skull", 0xF0EAD8);
        ALL.put("Heart", 0xFF3D5E);
        ALL.put("Star", 0xFFC93D);
        ALL.put("Trophy", 0xFFB020);
        ALL.put("Cookie", 0xE0AA68);
        ALL.put("Angel", 0xFFF0B0);
        ALL.put("Devil", 0xFF2B3D);
    }

    private final Setting.Choice skin = add(new Setting.Choice("Skin", "Diamond", Totems::choices));
    private final Setting.Slider size = add(new Setting.Slider("Size", 0.5, 1.8, 0.05, 1, "x"));
    private final Setting.Slider thick = add(new Setting.Slider("Thickness", 0.5, 4, 0.1, 1.5, "x"));
    private final Setting.Slider low = add(new Setting.Slider("Lower By", 0, 0.5, 0.05, 0, ""));
    private final Setting.Mode idle = add(new Setting.Mode("Idle Animation", 0, "Off", "Spin", "Float"));
    private final Setting.Bool glow = add(new Setting.Bool("Glow", false));

    public Totems() {
        super("Totem Skin", Category.COSMETIC, "Inny totem w ręce, także z Twojego PNG lub skina");
        listed = false;
        add(new Setting.Action("Open Totems Folder", () -> Files2.open(CustomSprite.dir("totems"))));
    }

    private static List<String> choices() {
        List<String> l = new ArrayList<>(ALL.keySet());
        l.addAll(CustomSprite.files("totems"));
        return l;
    }

    private SpriteModel model() {
        if (!isEnabled()) return null;
        String s = skin.value;
        return CustomSprite.isFile(s) ? CustomSprite.get("totems", s) : SpriteModel.get("totem_" + (ALL.containsKey(s) ? s : "Diamond"));
    }

    /** Kolor efektow przy pekaniu, dobrany do skorki. */
    public static int color() {
        Totems self = Look.MINE.totem;
        if (!self.isEnabled()) return 0xFFE27A;
        return CustomSprite.isFile(self.skin.value) ? CustomSprite.color("totems", self.skin.value, 0xFFE27A) : ALL.getOrDefault(self.skin.value, 0xFFE27A);
    }

    boolean drawHeld(PoseStack pose, SubmitNodeCollector out, int light, ItemStack stack, boolean firstPerson, boolean left) {
        if (!stack.is(Items.TOTEM_OF_UNDYING)) return false;
        SpriteModel m = model();
        if (m == null) return false;
        float side = left ? -1 : 1, t = com.skipclient.client.util.Zegar.ms() % 3600000L / 1000f, s = (firstPerson ? 0.68f : 0.55f) * size.getf();
        pose.pushPose();
        // te same ustawienia, ktorych gra uzywa dla zwyklych przedmiotow
        if (firstPerson) {
            pose.translate(side * 1.13f / 16, 3.2f / 16 - low.getf(), 1.13f / 16);
            pose.mulPose(Axis.YP.rotationDegrees(-90 * side));
            pose.mulPose(Axis.ZP.rotationDegrees(25 * side));
        } else pose.translate(0f, 3f / 16, 1f / 16);
        if (idle.index == 1) pose.mulPose(Axis.YP.rotationDegrees(t * 90 % 360));
        if (idle.index == 2) pose.translate(0f, (float) Math.sin(t * 2.4f) * 0.04f, 0f);
        pose.scale(s, s, s);
        m.submit(pose, out, light, glow.value, thick.getf() / 16);
        pose.popPose();
        return true;
    }

    /** Totem na srodku ekranu, srodek w (0, 0). */
    public static void icon(GuiGraphics g, int size, float alpha) {
        SpriteModel m = Look.MINE.totem.model();
        if (m != null) {
            Draw.tex(g, m.texture, -size / 2, -size / 2, size, size, Draw.alpha(0xFFFFFF, alpha));
            return;
        }
        if (alpha < 0.05f) return;
        g.pose().scale(size / 16f, size / 16f);
        g.renderItem(new ItemStack(Items.TOTEM_OF_UNDYING), -8, -8);
    }
}
