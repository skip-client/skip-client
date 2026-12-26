package com.skipclient.client;

import com.skipclient.client.module.Module;
import com.skipclient.client.util.Json;
import net.minecraft.client.Minecraft;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

/**
 * Jezyki klienta. W kodzie napisy sa po angielsku, a opisy modulow po polsku. Reszta lezy w assets/skip-client/i18n.
 * Nazwy modulow sa wszedzie takie same, dzieki temu configi i kody pasuja do siebie miedzy jezykami.
 */
public class Lang {
    public static final String[] CODES = {"auto", "en", "pl", "de", "es"};
    public static final String[] NAMES = {"Auto", "English (US)", "Polski", "Deutsch", "Español"};
    public static int index = 0;
    private static String loaded = "";
    private static Map<?, ?> texts = Map.of(), descriptions = Map.of();
    private static long checked = 0;
    private static String game = "en";

    /** "auto" bierze jezyk ustawiony w Minecrafcie. */
    public static String code() {
        if (index > 0) return CODES[index];
        long now = System.currentTimeMillis();
        if (now - checked > 1000) {
            checked = now;
            try {
                game = Minecraft.getInstance().getLanguageManager().getSelected().toLowerCase(Locale.ROOT).split("_")[0];
            } catch (Exception ignored) {
            }
        }
        for (String c : CODES) if (c.equals(game)) return c;
        return "en";
    }

    private static void load() {
        String c = code();
        if (c.equals(loaded)) return;
        loaded = c;
        texts = descriptions = Map.of();
        try (InputStream in = Lang.class.getResourceAsStream("/assets/skip-client/i18n/" + c + ".json")) {
            Map<String, Object> all = Json.object(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            if (all.get("text") instanceof Map<?, ?> m) texts = m;
            if (all.get("desc") instanceof Map<?, ?> m) descriptions = m;
        } catch (Exception e) {
            System.out.println("[Skip Client] Jezyk " + c + ": " + e);
        }
    }

    public static String t(String english) {
        load();
        return texts.get(english) instanceof String s ? s : english;
    }

    /** Tekst z miejscem na wartosci, np. "%s saved". */
    public static String t(String english, Object... values) { return String.format(Locale.ROOT, t(english), values); }

    public static String describe(Module m) {
        load();
        return descriptions.get(m.name) instanceof String s ? s : m.description;
    }
}
