package com.skipclient.client.cosmetic;

import com.skipclient.client.Theme;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import com.skipclient.client.online.Online;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.List;
import java.util.Locale;

/** Komplet kosmetykow jednego gracza: Twoj (podpiety do menu) albo pobrany od kogos, kto tez gra na Skip Client. */
public class Look {
    public static final Look MINE = new Look();
    private static final Look DEFAULT = new Look();

    final Cosmetics.Wings wings = new Cosmetics.Wings();
    final Cosmetics.Halo halo = new Cosmetics.Halo();
    final Cosmetics.Aura aura = new Cosmetics.Aura();
    final Cosmetics.Orbs orbs = new Cosmetics.Orbs();
    final Cosmetics.Cape cape = new Cosmetics.Cape();
    final Cosmetics.Hat hat = new Cosmetics.Hat();
    final Cosmetics.Glasses glasses = new Cosmetics.Glasses();
    final Cosmetics.Headphones phones = new Cosmetics.Headphones();
    final Cosmetics.Scarf scarf = new Cosmetics.Scarf();
    final Cosmetics.Backpack backpack = new Cosmetics.Backpack();
    final Cosmetics.Boots boots = new Cosmetics.Boots();
    final Cosmetics.Tail tail = new Cosmetics.Tail();
    final Cosmetics.Balloon balloon = new Cosmetics.Balloon();
    final Cosmetics.Rings rings = new Cosmetics.Rings();
    final Cosmetics.Trail trail = new Cosmetics.Trail();
    final Weapons.Skins skins = new Weapons.Skins();
    final Weapons.Back back = new Weapons.Back();
    final Weapons.Orbit orbit = new Weapons.Orbit();
    final Weapons.Pet pet = new Weapons.Pet();
    final Totems totem = new Totems();
    public final Cosmetics.NickIcon icon = new Cosmetics.NickIcon();
    public final List<Module> all = List.of(wings, halo, aura, orbs, cape, hat, glasses, phones, scarf, backpack, boots, tail, balloon, rings, trail, skins, back, orbit, pet, totem, icon);

    /** Kolory motywu cudzego gracza. -1 = licz jak u Ciebie. */
    private int theme = -1, a = -1, b = -1;
    /** Ruch peleryny i szalika. */
    float swing = 0;
    long swingAt = 0;

    int colorA() { return a >= 0 ? a : theme >= 0 ? Theme.a(theme) : Theme.a(); }
    int colorB() { return b >= 0 ? b : theme >= 0 ? Theme.b(theme) : Theme.b(); }

    /** Wyglad postaci o tym numerze albo null, gdy to ktos bez Skip Client (albo ma nic nie pokazywac). */
    public static Look of(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        if (entityId == mc.player.getId()) return MINE;
        return mc.level.getEntity(entityId) instanceof AbstractClientPlayer p && Online.shows(p) ? Online.look(p.getUUID(), p.getName().getString()) : null;
    }

    /** Slady za innymi graczami, co tick. */
    public static void trails() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        for (AbstractClientPlayer p : mc.level.players()) {
            Look l = p == mc.player ? null : of(p.getId());
            if (l != null && l.trail.isEnabled()) l.trail.spawn(p);
        }
    }

    // ---------- wysylanie i odbieranie ----------

    /** Tylko wlaczone kosmetyki i tylko to, co rozni sie od domyslnych. Wlasne obrazki zostaja u Ciebie. */
    public String encode() {
        StringBuilder s = new StringBuilder(Theme.customA >= 0 ? String.format(Locale.ROOT, "T|a=%06X|b=%06X", Theme.customA, Math.max(0, Theme.customB)) : "T|n=" + Theme.NAMES[Theme.index]);
        for (int i = 0; i < all.size(); i++) {
            Module m = all.get(i);
            if (!m.isEnabled()) continue;
            s.append(';').append(m.name);
            for (int k = 0; k < m.getSettings().size(); k++) {
                Setting x = m.getSettings().get(k);
                String v = x.save();
                if (x instanceof Setting.Action || v.equals(DEFAULT.all.get(i).getSettings().get(k).save()) || !allowed(x, v)) continue;
                if (x instanceof Setting.Slider d) v = String.format(Locale.ROOT, "%.3f", d.value).replaceAll("\\.?0+$", "");
                s.append('|').append(x.name).append('=').append(v);
            }
        }
        return s.toString();
    }

    /** Dane przychodza od obcych, wiec liczy sie tylko to, co znamy: nazwy z list i liczby w granicach suwakow. */
    public static Look decode(String text) {
        Look l = new Look();
        l.theme = 0;
        for (String part : text.split(";")) {
            String[] f = part.split("\\|", -1);
            Module m = null;
            for (Module x : l.all) {
                x.silent = true;
                if (x.name.equals(f[0])) m = x;
            }
            for (int i = 1; i < f.length; i++) {
                int e = f[i].indexOf('=');
                if (e < 1) continue;
                String k = f[i].substring(0, e), v = f[i].substring(e + 1);
                if (m != null) {
                    for (Setting x : m.getSettings()) if (x.name.equals(k) && allowed(x, v)) x.load(v);
                } else if (f[0].equals("T")) l.color(k, v);
            }
            if (m != null) m.setEnabled(true);
        }
        return l;
    }

    private void color(String k, String v) {
        if (k.equals("n")) for (int i = 0; i < Theme.NAMES.length; i++) if (Theme.NAMES[i].equals(v)) theme = i;
        if (!v.matches("[0-9A-F]{6}")) return;
        if (k.equals("a")) a = Integer.parseInt(v, 16);
        if (k.equals("b")) b = Integer.parseInt(v, 16);
    }

    private static boolean allowed(Setting x, String v) {
        if (x instanceof Setting.Text || x instanceof Setting.Action) return false;
        if (x instanceof Setting.Choice) return v.equals("Off") || List.of(Weapons.ALL).contains(v) || Totems.ALL.containsKey(v);
        return !(x instanceof Setting.Mode && v.equals("Custom"));
    }
}
