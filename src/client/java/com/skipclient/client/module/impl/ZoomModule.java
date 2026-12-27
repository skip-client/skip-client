package com.skipclient.client.module.impl;

import com.skipclient.client.gui.Draw;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;

public class ZoomModule extends Module {
    private static ZoomModule self;
    public static boolean held = false;
    private static float current = 1;
    private static long last = 0;

    private final Setting.Slider power = add(new Setting.Slider("Zoom", 1.5, 10, 0.5, 4, "x"));
    private final Setting.Slider speed = add(new Setting.Slider("Speed", 4, 30, 1, 14, ""));

    public ZoomModule() {
        super("Zoom", Category.GAMEPLAY, "Przytrzymaj C");
        listed = false;
        self = this;
    }

    /** Liczone co klatke, dlatego przyblizenie jest plynne. */
    public static float factor() {
        long now = com.skipclient.client.util.Zegar.ns();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        float target = self != null && self.isEnabled() && held ? self.power.getf() : 1;
        current = Draw.ease(current, target, self == null ? 14 : self.speed.getf(), dt);
        return current;
    }
}
