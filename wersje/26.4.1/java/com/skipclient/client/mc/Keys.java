package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.InputConstants;
import com.skipclient.client.util.Tex;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

/** Klawisze. Od 26.3 gra uzywa SDL, wiec kody sa inne niz w starszych wersjach. */
public final class Keys {
    /** Skad numery klawiszy, zeby config z innej wersji gry ich nie pomylil. */
    public static final String KIND = "sdl";
    public static final int ESCAPE = InputConstants.KEY_ESCAPE, BACKSPACE = InputConstants.KEY_BACKSPACE, ENTER = InputConstants.KEY_RETURN, V = InputConstants.KEY_V, C = InputConstants.KEY_C,
            RIGHT_SHIFT = InputConstants.KEY_RSHIFT, RIGHT_CONTROL = InputConstants.KEY_RCONTROL, LEFT_ALT = InputConstants.KEY_LALT,
            LEFT_BRACKET = InputConstants.KEY_LBRACKET, RIGHT_BRACKET = InputConstants.KEY_RBRACKET, BACKSLASH = InputConstants.KEY_BACKSLASH;

    private static KeyMapping.Category group;

    private Keys() {}

    /** Skrot widoczny w Opcje > Sterowanie. */
    public record Bind(KeyMapping key) {
        public boolean pressed() { return key.consumeClick(); }
        public boolean held() { return key.isDown(); }
    }

    public static Bind bind(String name, int key) {
        if (group == null) group = KeyMapping.Category.register(Tex.id("main"));
        return new Bind(KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skipclient." + name, InputConstants.Type.KEYBOARD, key, group)));
    }

    public static boolean down(int key) { return InputConstants.isKeyDown(key); }
    public static String name(int key) { return InputConstants.Type.KEYBOARD.getOrCreate(key).getDisplayName().getString(); }
}
