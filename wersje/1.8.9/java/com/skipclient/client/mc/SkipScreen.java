package com.skipclient.client.mc;

import com.skipclient.client.Config;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Podstawa naszych ekranow. Tylko tutaj widac, jak dana wersja gry rysuje ekran i oddaje mysz i klawisze. */
public abstract class SkipScreen extends Screen {
    protected final Minecraft minecraft = Minecraft.getInstance();
    private boolean dragging = false;

    protected SkipScreen(String title) {}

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

    @Override
    public final void init() {
        Keyboard.enableRepeatEvents(true);
        opened();
    }

    @Override
    public final void render(int mouseX, int mouseY, float delta) {
        GuiGraphics g = GuiGraphics.start();
        if (!backdrop(g)) renderBackground();
        draw(g, mouseX, mouseY);
        g.finish();
    }

    @Override
    public final void handleMouse() {
        double x = Mouse.getEventX() * (double) width / client.width, y = height - Mouse.getEventY() * (double) height / client.height - 1;
        int button = Mouse.getEventButton(), by = Mouse.getEventDWheel();
        if (by != 0) wheel(x, y, by / 120.0);
        if (button >= 0) {
            if (dragging = Mouse.getEventButtonState()) press(x, y, button); else release();
        } else if (dragging && by == 0) drag(x, y);
    }

    @Override
    public final void handleKeyboard() {
        if (Keyboard.getEventKeyState()) {
            int k = Keyboard.getEventKey();
            char c = Keyboard.getEventCharacter();
            boolean ctrl = hasControlDown();
            if (!key(k, ctrl)) {
                if (k == Keys.ESCAPE && escapes()) onClose();
                else if (c >= 32 && c != 127 && (!ctrl || hasAltDown())) typed(c); // Alt Gr daje polskie litery, a Windows widzi go jako Ctrl + Alt
            }
        }
        client.handleKeyInput(); // F11, zrzut ekranu
    }

    public void onClose() {
        Game.open(back());
        if (client.currentScreen == null) client.closeScreen();
    }

    @Override public final boolean shouldPauseGame() { return false; }

    @Override
    public final void removed() {
        Keyboard.enableRepeatEvents(false);
        Config.save();
    }
}
