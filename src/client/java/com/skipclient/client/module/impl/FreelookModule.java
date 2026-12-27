package com.skipclient.client.module.impl;

import com.skipclient.client.mc.Game;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Notifier;
import com.skipclient.client.module.Setting;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

import java.util.List;
import java.util.Locale;

/** Kamera kreci sie wokol Ciebie, a postac dalej patrzy i biegnie tam, gdzie wczesniej. Serwer niczego nie widzi, bo obrot postaci sie nie zmienia. */
public class FreelookModule extends Module {
    /** Serwery, ktore zabraniaja freelooka w regulaminie. Lunar tez go tam wylacza. */
    private static final List<String> FORBIDDEN = List.of("hypixel.net", "hypixel.io");

    private static FreelookModule self;
    private static boolean active = false;
    private static float yaw, pitch;
    private static CameraType before;

    private final Setting.Bool click = add(new Setting.Bool("Toggle On Click", false));
    private final Setting.Bool invert = add(new Setting.Bool("Invert Up And Down", false));
    private final Setting.Slider speed = add(new Setting.Slider("Sensitivity", 0.2, 3, 0.1, 1, "x"));
    private boolean wasDown = false;

    public FreelookModule() {
        super("Freelook", Category.GAMEPLAY, "Przytrzymaj lewy Alt i rozglądaj się bez obracania postaci");
        listed = false;
        self = this;
    }

    public static boolean forbidden(String server) {
        if (server == null) return false;
        String s = server.toLowerCase(Locale.ROOT).replaceAll(":\\d+$", "").replaceAll("\\.$", "");
        for (String f : FORBIDDEN) if (s.equals(f) || s.endsWith("." + f)) return true;
        return false;
    }

    /** Co tick: czy klawisz jest wcisniety. */
    public static void key(boolean down) {
        FreelookModule m = self;
        if (m == null) return;
        boolean pressed = down && !m.wasDown;
        m.wasDown = down;
        boolean want = m.click.value ? active != pressed : down;
        if (!m.isEnabled() || Minecraft.getInstance().player == null) want = false;
        if (want && !active && forbidden(Game.server())) {
            if (pressed) Notifier.push("Freelook is not allowed on this server", false);
            return;
        }
        if (want != active) if (want) start(); else stop();
    }

    private static void start() {
        Minecraft mc = Minecraft.getInstance();
        yaw = mc.player.getYRot();
        pitch = mc.player.getXRot();
        before = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        active = true;
    }

    private static void stop() {
        active = false;
        if (before != null) Minecraft.getInstance().options.setCameraType(before);
        before = null;
    }

    @Override
    protected void onDisable() { if (active) stop(); }

    public static boolean active() { return active; }

    /** Ruch myszy zamiast postaci obraca kamere. true = postac ma sie nie ruszyc. */
    public static boolean turn(double dx, double dy) {
        if (!active) return false;
        float k = 0.15f * self.speed.getf();
        yaw += (float) dx * k;
        pitch = Math.max(-90, Math.min(90, pitch + (float) dy * k * (self.invert.value ? -1 : 1)));
        return true;
    }

    /** Kierunek kamery: nasz albo ten z gry. */
    public static float yaw(float game) { return active ? yaw : game; }
    public static float pitch(float game) { return active ? pitch : game; }
}
