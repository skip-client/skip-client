package com.skipclient.client.module;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

public class ModuleManager {
    private final List<Module> modules = new ArrayList<>();

    public <T extends Module> T register(T module) {
        modules.add(module);
        return module;
    }

    public List<Module> getModules() { return modules; }

    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null && mc.player != null) {
            for (Module m : modules) if (m.key > 0) m.pollKey(InputConstants.isKeyDown(mc.getWindow(), m.key));
        }
        for (Module m : modules) if (m.isEnabled()) m.onTick();
    }

    public <T extends Module> T get(Class<T> type) {
        for (Module m : modules) if (type.isInstance(m)) return type.cast(m);
        throw new IllegalArgumentException(type.getName());
    }

    public void renderUnder(GuiGraphics g) {
        for (Module m : modules) if (m.isEnabled()) m.onRenderUnder(g);
    }

    public void render(GuiGraphics g) {
        for (Module m : modules) if (m.isEnabled()) m.onRender(g);
    }
}
