package com.skipclient.client.module;

import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    public enum Category {
        HUD("HUD"), FPS("FPS"), GAMEPLAY("Gameplay"), VISUAL("Visuals"), COSMETIC("Cosmetics"), SOUND("Sounds");

        public final String label;

        Category(String label) { this.label = label; }
    }

    public final String name, description;
    public final Category category;
    /** Czy modul pokazuje sie na liscie wlaczonych modulow (ArrayList). */
    public boolean listed = true;
    /** Kosmetyk cudzego gracza: wlaczanie go nie robi powiadomien. */
    public boolean silent = false;
    private final List<Setting> settings = new ArrayList<>();
    private boolean enabled;
    /** Wlasny klawisz (kod z Keys), 0 = brak. */
    public int key = 0;
    private boolean keyWasDown = false;

    protected Module(String name, Category category, String description) {
        this.name = name;
        this.category = category;
        this.description = description;
    }

    protected <T extends Setting> T add(T setting) {
        settings.add(setting);
        return setting;
    }

    public List<Setting> getSettings() { return settings; }
    public boolean isEnabled() { return enabled; }
    /** Wolane co tick, gdy nie jest otwarte zadne menu. */
    public void pollKey(boolean down) {
        if (down && !keyWasDown) onKey();
        keyWasDown = down;
    }

    /** Zwykly modul klawisz wlacza i wylacza. Moduly-akcje robia wtedy swoje. */
    protected void onKey() { toggle(); }

    public void toggle() { setEnabled(!enabled); }

    public void setEnabled(boolean on) {
        if (enabled == on) return;
        enabled = on;
        if (on) onEnable(); else onDisable();
        if (!silent) Notifier.push(this, on);
    }

    protected void onEnable() {}
    protected void onDisable() {}
    public void onSettingChanged() {}
    public void onTick() {}
    public void onRender(GuiGraphics g) {}
    /** Pod HUD-em, zeby efekt na caly ekran nie zaslanial paskow i tekstu. */
    public void onRenderUnder(GuiGraphics g) {}
}
