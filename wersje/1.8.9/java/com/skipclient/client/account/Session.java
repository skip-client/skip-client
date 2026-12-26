package com.skipclient.client.account;

import com.skipclient.client.mc.Minecraft;
import com.skipclient.client.mc.User;
import net.minecraft.client.MinecraftClient;

import java.util.UUID;

/** Podmienia konto w dzialajacej grze. To, z czym gra wystartowala, zostaje odlozone na bok i wraca bez zmian. */
final class Session {
    private static User original;

    private Session() {}

    static User original() { return original == null ? Minecraft.getInstance().getUser() : original; }

    /** Bez tokenu (null) konto jest offline. */
    static void use(String name, UUID id, String token) {
        if (original == null) original = Minecraft.getInstance().getUser();
        MinecraftClient.getInstance().session = new net.minecraft.client.util.Session(name, id.toString().replace("-", ""), token == null ? "0" : token, token == null ? "legacy" : "mojang");
    }

    static void restore() {
        if (original != null) MinecraftClient.getInstance().session = original.raw();
        original = null;
    }
}
