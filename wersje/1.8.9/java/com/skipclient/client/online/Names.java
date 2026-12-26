package com.skipclient.client.online;

import com.skipclient.client.cosmetic.Look;
import com.skipclient.client.mc.Minecraft;

import java.util.UUID;

/** Ikona Skip Client przed nickiem. Ikony to znaki dopisane do czcionki gry (unicode_page_e0.png), wiec dzialaja wszedzie, gdzie gra pisze tekst. */
public class Names {
    /** Nazwa z ikona albo bez zmian, gdy gracz nie ma Skip Client. */
    public static String with(String name, UUID id, String plain) {
        var me = Minecraft.getInstance().player();
        Look l = me != null && me.getUUID() != null && me.getUUID().equals(id) ? Look.MINE : Online.look(id, plain);
        if (l == null || name == null) return name;
        return "\u00a7f" + (char) (0xE000 + l.icon.index()) + "\u00a7r " + name;
    }
}
