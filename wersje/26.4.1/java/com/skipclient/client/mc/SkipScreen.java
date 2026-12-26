package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.InputConstants;
import com.skipclient.client.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Podstawa naszych ekranow. Tylko tutaj widac, jak dana wersja gry rysuje ekran i oddaje mysz i klawisze. */
public abstract class SkipScreen extends Screen {
    protected SkipScreen(String title) { super(Component.literal(title)); }

    protected abstract void draw(GuiGraphicsExtractor g, int mouseX, int mouseY);
    /** Wlasne tlo. false = takie jak w kazdym ekranie gry. */
    protected boolean backdrop(GuiGraphicsExtractor g) { return false; }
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

    @Override
    protected final void init() {
        opened();
        Minecraft.getInstance().textInputManager().startTextInput(this); // SDL bez tego nie oddaje wpisanych liter
    }

    @Override
    public void removed() {
        Minecraft.getInstance().textInputManager().stopTextInput(this);
        Config.save();
    }

    @Override public final void extractRenderState(GuiGraphicsExtractor g) { draw(g, g.mouseX(), g.mouseY()); }
    @Override public final void extractBackground(GuiGraphicsExtractor g) { if (!backdrop(g)) super.extractBackground(g); }
    @Override public final boolean mouseClicked(MouseButtonEvent e, boolean twice) { return press(e.x(), e.y(), e.isLeftMouse() ? 0 : e.isRightMouse() ? 1 : 2) || super.mouseClicked(e, twice); }
    @Override public final boolean mouseDragged(MouseButtonEvent e, double dx, double dy) { return drag(e.x(), e.y()) || super.mouseDragged(e, dx, dy); }
    @Override public final boolean mouseReleased(MouseButtonEvent e) { return release() || super.mouseReleased(e); }
    @Override public final boolean mouseScrolled(double x, double y, double sx, double sy) { return wheel(x, y, sy) || super.mouseScrolled(x, y, sx, sy); }
    @Override public final boolean charTyped(CharacterEvent e) { return typed(e.codepoint()) || super.charTyped(e); }
    @Override public final boolean keyPressed(KeyEvent e) { return key(e.key(), (e.modifiers() & (InputConstants.MOD_CONTROL | InputConstants.MOD_SUPER)) != 0) || super.keyPressed(e); }

    @Override public void onClose() { Game.open(back()); }
    @Override public boolean shouldCloseOnEsc() { return escapes(); }
    @Override public boolean isPauseScreen() { return false; }
}
