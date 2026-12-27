package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.InputConstants;
import com.skipclient.client.util.Tex;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Klawisze. Kody i spis skrotow sa inne w kazdej wersji gry. */
public final class Keys {
    /** Skad numery klawiszy, zeby config z innej wersji gry ich nie pomylil. */
    public static final String KIND = "glfw";
    public static final int ESCAPE = GLFW.GLFW_KEY_ESCAPE, BACKSPACE = GLFW.GLFW_KEY_BACKSPACE, ENTER = GLFW.GLFW_KEY_ENTER, V = GLFW.GLFW_KEY_V, C = GLFW.GLFW_KEY_C,
            RIGHT_SHIFT = GLFW.GLFW_KEY_RIGHT_SHIFT, RIGHT_CONTROL = GLFW.GLFW_KEY_RIGHT_CONTROL, LEFT_ALT = GLFW.GLFW_KEY_LEFT_ALT,
            LEFT_BRACKET = GLFW.GLFW_KEY_LEFT_BRACKET, RIGHT_BRACKET = GLFW.GLFW_KEY_RIGHT_BRACKET, BACKSLASH = GLFW.GLFW_KEY_BACKSLASH;

    private static KeyMapping.Category group;

    private Keys() {}

    /** Skrot widoczny w Opcje > Sterowanie. */
    public record Bind(KeyMapping key) {
        public boolean pressed() { return key.consumeClick(); }
        public boolean held() { return key.isDown(); }
    }

    public static Bind bind(String name, int key) {
        if (group == null) group = KeyMapping.Category.register(Tex.id("main"));
        return new Bind(KeyBindingHelper.registerKeyBinding(new KeyMapping("key.skipclient." + name, InputConstants.Type.KEYSYM, key, group)));
    }

    public static boolean down(int key) { return InputConstants.isKeyDown(Minecraft.getInstance().getWindow(), key); }
    public static String name(int key) { return InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString(); }
}
