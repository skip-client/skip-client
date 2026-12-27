package com.skipclient.client.forge;

import net.minecraft.client.MinecraftClient;

import java.nio.file.Path;

/** To, o co na Fabricu pytamy FabricLoader. */
public final class Loader {
    public static final String VERSION = "@WERSJA@";

    private Loader() {}

    public static Path getGameDir() { return MinecraftClient.getInstance().runDirectory.toPath().toAbsolutePath().normalize(); }
    public static Path getConfigDir() { return getGameDir().resolve("config"); }
    public static boolean isModLoaded(String id) { return false; }
}
