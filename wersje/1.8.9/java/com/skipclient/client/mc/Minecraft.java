package com.skipclient.client.mc;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.util.Session;
import net.minecraft.client.world.ClientWorld;

import java.util.IdentityHashMap;
import java.util.Map;

/** Gra 1.8.9 pod nazwami z nowych wersji. Dzieki temu caly pozostaly kod klienta jest ten sam. */
public final class Minecraft {
    private static final Minecraft ME = new Minecraft();

    /** Czcionka gry. GuiGraphics i tak bierze ja z gry, tu jest tylko dla zgodnosci nazw. */
    public final Object font = null;
    public final Keyboard keyboardHandler = new Keyboard();
    private Options options;
    private Level level;
    /** To samo konto to zawsze ten sam obiekt. */
    private final Map<Session, User> users = new IdentityHashMap<>();
    private final Window window = new Window();

    private Minecraft() {}

    public static Minecraft getInstance() { return ME; }
    static MinecraftClient game() { return MinecraftClient.getInstance(); }

    public static final class Keyboard {
        public void setClipboard(String s) { Screen.setClipboard(s); }
        public String getClipboard() { return Screen.getClipboard(); }
    }

    public static final class Window {
        private net.minecraft.client.util.Window now;
        private int w, h, scale;

        private net.minecraft.client.util.Window get() {
            MinecraftClient g = game();
            if (now == null || g.width != w || g.height != h || g.options.guiScale != scale) {
                w = g.width;
                h = g.height;
                scale = g.options.guiScale;
                now = new net.minecraft.client.util.Window(g);
            }
            return now;
        }

        public int getWidth() { return game().width; }
        public int getHeight() { return game().height; }
        public int getGuiScaledWidth() { return get().getWidth(); }
        public int getGuiScaledHeight() { return get().getHeight(); }
        public double getGuiScale() { return get().getScaleFactor(); }
    }

    /** Polaczenie z serwerem, w grze jednoosobowej tez jest. */
    public static final class Connection {
        public void sendChat(String s) { game().player.sendChatMessage(s); }
        public void sendCommand(String s) { game().player.sendChatMessage("/" + s); }
    }

    private static final Connection CONNECTION = new Connection();

    public AbstractClientPlayer player() { return (AbstractClientPlayer) Entity.of(game().player); }

    public Level level() {
        ClientWorld w = game().world;
        if (w == null) return level = null;
        if (level == null || level.raw != w) level = new Level(w);
        return level;
    }

    public Options options() {
        if (options == null && game().options != null) options = new Options(game().options);
        return options;
    }

    public User getUser() { return users.computeIfAbsent(game().getSession(), User::new); }

    public int getFps() { return MinecraftClient.getCurrentFps(); }
    public void stop() { game().scheduleStop(); }
    public Window getWindow() { return window; }
    public boolean isPaused() { return game().isPaused(); }
    public boolean isSameThread() { return game().isOnThread(); }
    public void execute(Runnable r) { game().submit(r); }

    public Connection getConnection() {
        ClientPlayNetworkHandler h = game().getNetworkHandler();
        return h == null || game().player == null ? null : CONNECTION;
    }
}
