package com.skipclient.client.mc;

import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.List;

/** Klawisze. Kody i spis skrotow sa inne w kazdej wersji gry. */
public final class Keys {
    /** Skad numery klawiszy, zeby config z innej wersji gry ich nie pomylil. */
    public static final String KIND = "lwjgl2";
    public static final int ESCAPE = Keyboard.KEY_ESCAPE, BACKSPACE = Keyboard.KEY_BACK, ENTER = Keyboard.KEY_RETURN, V = Keyboard.KEY_V, C = Keyboard.KEY_C,
            RIGHT_SHIFT = Keyboard.KEY_RSHIFT, RIGHT_CONTROL = Keyboard.KEY_RCONTROL, LEFT_ALT = Keyboard.KEY_LMENU,
            LEFT_BRACKET = Keyboard.KEY_LBRACKET, RIGHT_BRACKET = Keyboard.KEY_RBRACKET, BACKSLASH = Keyboard.KEY_BACKSLASH;
    /** Dopisuje je do opcji gry GameOptionsMixin, zanim gra wczyta zapisane ustawienia. */
    public static final List<KeyBinding> ALL = new ArrayList<>();

    private Keys() {}

    /** Skrot widoczny w Opcje > Sterowanie. */
    public record Bind(KeyMapping key) {
        public boolean pressed() { return key.consumeClick(); }
        public boolean held() { return key.isDown(); }
    }

    public static Bind bind(String name, int key) {
        KeyBinding k = new KeyBinding("key.skipclient." + name, key, "key.category.skip-client.main");
        ALL.add(k);
        return new Bind(new KeyMapping(k));
    }

    public static boolean down(int key) { return key > 0 && key < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(key); }
    public static String name(int key) { return GameOptions.getFormattedNameForKeyCode(key); }
}
