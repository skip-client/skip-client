package com.skipclient.client.module.impl;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import net.minecraft.world.InteractionHand;

public class ViewModelModule extends Module {
    private static ViewModelModule self;

    private final Setting.Slider x = add(new Setting.Slider("X", -1, 1, 0.02, 0, ""));
    private final Setting.Slider y = add(new Setting.Slider("Y", -1, 1, 0.02, 0, ""));
    private final Setting.Slider z = add(new Setting.Slider("Z", -1, 1, 0.02, -0.1, ""));
    private final Setting.Slider scale = add(new Setting.Slider("Scale", 0.3, 1.5, 0.02, 0.8, "x"));
    private final Setting.Slider tilt = add(new Setting.Slider("Tilt", -45, 45, 1, 0, " deg"));
    private final Setting.Mode idle = add(new Setting.Mode("Idle Animation", 1, "Off", "Float", "Sway", "Breathe"));

    public ViewModelModule() {
        super("Hand Animations", Category.VISUAL, "Pozycja, rozmiar i ruch itemu w ręce");
        self = this;
    }

    public static void apply(PoseStack p, InteractionHand hand, boolean empty) {
        ViewModelModule m = self;
        if (m == null || !m.isEnabled() || empty) return;
        float side = hand == InteractionHand.MAIN_HAND ? 1 : -1;
        float t = (com.skipclient.client.util.Zegar.ms() % 100000L) / 1000f, s = m.scale.getf();
        // punkt, w ktorym gra trzyma przedmiot: wokol niego skalujemy i obracamy
        float px = 0.56f * side, py = -0.52f, pz = -0.72f;
        boolean lewa = hand == InteractionHand.OFF_HAND; // tylko do filmu: tarcza zostaje z boku
        p.translate(px + (lewa ? -0.17f : m.x.getf()) * side, py + (lewa ? 0.27f : m.y.getf()), pz + m.z.getf());
        switch (m.idle.get()) {
            case "Float" -> p.translate(0f, (float) Math.sin(t * 2.2f) * 0.025f, 0f);
            case "Sway" -> p.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(t * 1.8f) * 4f * side));
            case "Breathe" -> s *= 1 + (float) Math.sin(t * 2f) * 0.03f;
            default -> { }
        }
        p.mulPose(Axis.ZP.rotationDegrees(-m.tilt.getf() * side));
        p.scale(s, s, s);
        p.translate(-px, -py, -pz);
    }
}
