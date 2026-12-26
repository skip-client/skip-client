package com.skipclient.client.module;

import com.skipclient.client.mc.Game;
import com.skipclient.client.mc.Keys;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

public class ModuleManager {
    private final List<Module> modules = new ArrayList<>();

    public <T extends Module> T register(T module) {
        if (!Game.MISSING.contains(module.name)) modules.add(module);
        return module;
    }

    public List<Module> getModules() { return modules; }

    /** Modul, ktory sie wywalil, sam sie wylacza, zamiast zamykac cala gre. */
    private static void guard(Module m, Runnable run) {
        try {
            run.run();
        } catch (RuntimeException | LinkageError e) {
            System.out.println("[Skip Client] Modul " + m.name + " wylaczony przez blad: " + e);
            e.printStackTrace();
            try {
                m.setEnabled(false);
            } catch (RuntimeException | LinkageError again) {
                System.out.println("[Skip Client] " + again);
            }
        }
    }

    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (Game.screen() == null && mc.player != null) {
            for (Module m : modules) if (m.key > 0) m.pollKey(Keys.down(m.key));
        }
        for (Module m : modules) if (m.isEnabled()) guard(m, m::onTick);
    }

    public <T extends Module> T get(Class<T> type) {
        for (Module m : modules) if (type.isInstance(m)) return type.cast(m);
        throw new IllegalArgumentException(type.getName());
    }

    public void renderUnder(GuiGraphics g) {
        for (Module m : modules) if (m.isEnabled()) guard(m, () -> m.onRenderUnder(g));
    }

    public void render(GuiGraphics g) {
        for (Module m : modules) if (m.isEnabled()) guard(m, () -> m.onRender(g));
    }
}
