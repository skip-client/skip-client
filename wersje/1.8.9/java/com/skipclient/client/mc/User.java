package com.skipclient.client.mc;

import net.minecraft.client.util.Session;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Konto, na ktorym gra dziala. */
public record User(Session raw) {
    public String getName() { return raw.getUsername(); }

    /** Bez prawdziwego konta gra podaje byle co zamiast UUID, wtedy liczy sie taki, jaki da serwer offline. */
    public UUID getProfileId() {
        String s = raw.getUuid() == null ? "" : raw.getUuid().replace("-", "");
        return s.matches("[0-9a-fA-F]{32}") ? UUID.fromString(s.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5"))
                : UUID.nameUUIDFromBytes(("OfflinePlayer:" + getName()).getBytes(StandardCharsets.UTF_8));
    }
}
