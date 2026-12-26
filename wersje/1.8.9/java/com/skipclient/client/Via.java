package com.skipclient.client;

import net.minecraft.client.gui.screen.Screen;

/** Na 1.8.9 nie ma dzialajacego moda do innych wersji (ViaFabric wywala tu gre), wiec tych przyciskow nie pokazujemy. */
public class Via {
    public static final boolean EXISTS = false;

    public static boolean installed() { return false; }
    public static String version() { return ""; }
    public static void open(Screen parent) {}
}
