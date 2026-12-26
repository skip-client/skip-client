package com.skipclient.client.online;

import com.skipclient.client.cosmetic.Look;
import com.skipclient.client.util.Tex;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;

import java.util.UUID;

/** Ikona Skip Client przed nickiem. Ikony to znaki z wlasnej czcionki, wiec dzialaja wszedzie, gdzie gra pisze tekst. */
public class Names {
    private static final FontDescription FONT = new FontDescription.Resource(Tex.id("icons"));

    /** Nazwa z ikona albo bez zmian, gdy gracz nie ma Skip Client. */
    public static Component with(Component name, UUID id, String plain) {
        var me = Minecraft.getInstance().player;
        Look l = me != null && me.getUUID() != null && me.getUUID().equals(id) ? Look.MINE : Online.look(id, plain);
        if (l == null || name == null) return name;
        return Component.empty().append(Component.literal(String.valueOf((char) (0xE000 + l.icon.index()))).withStyle(s -> s.withFont(FONT).withColor(0xFFFFFF)))
                .append(Component.literal(" ")).append(name);
    }
}
