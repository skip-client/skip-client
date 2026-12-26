package com.skipclient.client.mc;

import com.skipclient.client.Config;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Podstawa naszych ekranow. Tylko tutaj widac, jak dana wersja gry rysuje ekran i oddaje mysz i klawisze. */
public abstract class SkipScreen extends Screen {
    protected SkipScreen(String title) { super(Component.literal(title)); }

    protected abstract void draw(GuiGraphics g, int mouseX, int mouseY);
    /** Wlasne tlo. false = takie jak w kazdym ekranie gry. */
    protected boolean backdrop(GuiGraphics g) { return false; }
    protected void opened() {}
    /** Ekran, na ktory wracamy po zamknieciu. null = do gry. */
    protected Screen back() { return null; }
    protected boolean escapes() { return true; }

    /** Wejscie: true = zalatwione u nas. Przyciski myszy: 0 lewy, 1 prawy, 2 srodkowy. */
    protected boolean press(double x, double y, int button) { return false; }
    protected boolean drag(double x, double y) { return false; }
    protected boolean release() { return false; }
    protected boolean wheel(double x, double y, double by) { return false; }
    protected boolean typed(int codepoint) { return false; }
    protected boolean key(int key, boolean ctrl) { return false; }

    @Override protected final void init() { opened(); }
    @Override public final void render(GuiGraphics g, int mouseX, int mouseY, float delta) { draw(g, mouseX, mouseY); }
    @Override public final void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) { if (!backdrop(g)) super.renderBackground(g, mouseX, mouseY, delta); }
    @Override public final boolean mouseClicked(MouseButtonEvent e, boolean twice) { return press(e.x(), e.y(), e.button()) || super.mouseClicked(e, twice); }
    @Override public final boolean mouseDragged(MouseButtonEvent e, double dx, double dy) { return drag(e.x(), e.y()) || super.mouseDragged(e, dx, dy); }
    @Override public final boolean mouseReleased(MouseButtonEvent e) { return release() || super.mouseReleased(e); }
    @Override public final boolean mouseScrolled(double x, double y, double sx, double sy) { return wheel(x, y, sy) || super.mouseScrolled(x, y, sx, sy); }
    @Override public final boolean charTyped(CharacterEvent e) { return typed(e.codepoint()) || super.charTyped(e); }
    @Override public final boolean keyPressed(KeyEvent e) { return key(e.key(), (e.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0) || super.keyPressed(e); }

    @Override public void onClose() { Game.open(back()); }
    @Override public boolean shouldCloseOnEsc() { return escapes(); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void removed() { Config.save(); }
}
