package com.skipclient.proba;

import com.skipclient.client.Config;
import com.skipclient.client.Lang;
import com.skipclient.client.LauncherLink;
import com.skipclient.client.SkipClientClient;
import com.skipclient.client.Via;
import com.skipclient.client.account.Accounts;
import com.skipclient.client.account.Microsoft;
import com.skipclient.client.gui.ClickGuiScreen;
import com.skipclient.client.gui.MainMenuScreen;
import com.skipclient.client.mc.Game;
import com.skipclient.client.mc.Keys;
import com.skipclient.client.module.HudWidget;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import com.skipclient.client.module.impl.FreelookModule;
import com.skipclient.client.sky.SkyboxManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.UUIDUtil;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** Przechodzi po calym modzie w prawdziwej grze i robi zrzuty. Bledy ida do logu z napisem [proba]. */
public class Proba implements FabricClientGameTest {
    private interface Krok { void run() throws Exception; }

    private ClientGameTestContext c;
    private int nr = 0, bledy = 0;

    private static void pisz(String s) { System.out.println("[proba] " + s); }

    private void faza(String nazwa, Krok k) {
        pisz("== " + nazwa);
        try {
            k.run();
        } catch (Throwable e) {
            bledy++;
            pisz("BLAD w: " + nazwa + ": " + e);
            e.printStackTrace();
        }
    }

    private void foto(String nazwa) {
        c.waitTicks(2);
        c.takeScreenshot(String.format("%02d-%s", nr++, nazwa));
    }

    private static Module mod(String n) {
        for (Module m : SkipClientClient.MODULES.getModules()) if (m.name.equals(n)) return m;
        throw new IllegalArgumentException("nie ma modulu " + n);
    }

    private void ustaw(boolean on, String... n) {
        c.runOnClient(mc -> { for (String s : n) mod(s).setEnabled(on); });
    }

    private static void strona(int p) throws Exception {
        Field f = ClickGuiScreen.class.getDeclaredField("page");
        f.setAccessible(true);
        f.setInt(null, p);
    }

    private static void zakladka(int t) throws Exception {
        Field f = ClickGuiScreen.class.getDeclaredField("tab");
        f.setAccessible(true);
        f.setInt(null, t);
    }

    private void menu(int p) throws Exception {
        strona(p);
        c.runOnClient(mc -> Game.open(new ClickGuiScreen()));
        c.waitTicks(14);
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        c = ctx;
        c.getInput().resizeWindow(1280, 720);
        c.waitTicks(40);
        faza("ekran startowy", () -> {
            String s = c.computeOnClient(mc -> String.valueOf(Game.screen()));
            pisz("ekran: " + s);
            if (!s.contains("MainMenuScreen")) throw new AssertionError("zamiast wlasnego menu jest " + s);
            foto("start");
            menu(13);
            foto("ustawienia-z-menu");
            if (FabricLoader.getInstance().isModLoaded("viafabricplus")) {
                pisz("via: " + c.computeOnClient(mc -> Via.installed() + " " + Via.version()));
                c.runOnClient(mc -> Via.open(new MainMenuScreen()));
                c.waitTicks(10);
                pisz("ekran via: " + c.computeOnClient(mc -> String.valueOf(Game.screen())));
                foto("inne-wersje");
            }
        });
        faza("konta", () -> {
            var ja = c.computeOnClient(mc -> mc.getUser());
            pisz("konto z gry: " + ja.getName());
            c.runOnClient(mc -> { if (!Accounts.addOffline("Proba_123")) throw new AssertionError(Accounts.note); });
            c.waitTicks(3);
            String nick = c.computeOnClient(mc -> mc.getUser().getName() + " " + mc.getUser().getProfileId() + " " + mc.getGameProfile().name());
            pisz("po zmianie: " + nick);
            if (!nick.equals("Proba_123 " + UUIDUtil.createOfflinePlayerUUID("Proba_123") + " Proba_123")) throw new AssertionError(nick);
            menu(12);
            foto("konta");
            try (TestSingleplayerContext s = c.worldBuilder().create()) {
                s.getClientWorld().waitForChunksRender();
                String w = c.computeOnClient(mc -> mc.player.getGameProfile().name() + " " + mc.player.getUUID());
                pisz("w swiecie: " + w);
                if (!w.startsWith("Proba_123 ")) throw new AssertionError("w swiecie gra " + w);
                c.runOnClient(mc -> Accounts.use(Accounts.all().get(0)));
                if (c.computeOnClient(mc -> mc.getUser() == ja)) throw new AssertionError("przelaczylo konto w swiecie");
                ustaw(false, "Main Menu");
            }
            c.runOnClient(mc -> Accounts.use(Accounts.all().get(0)));
            if (!c.computeOnClient(mc -> mc.getUser() == ja)) throw new AssertionError("nie wrocilo konto z launchera");
            c.runOnClient(mc -> Microsoft.login());
            pisz("Microsoft: " + Accounts.note);
            menu(12);
            foto("konta-microsoft");
        });
        ustaw(false, "Main Menu");
        c.setScreen(TitleScreen::new);
        c.waitTicks(5);

        List<Module> wszystkie = SkipClientClient.MODULES.getModules();
        try (TestSingleplayerContext swiat = c.worldBuilder().create()) {
            swiat.getClientWorld().waitForChunksRender();
            swiat.getServer().runCommand("gamemode creative @a");
            swiat.getServer().runCommand("time set noon");
            c.waitTicks(20);
            faza("hud", () -> foto("hud"));
            faza("prawy shift", () -> {
                c.getInput().pressKey(Keys.RIGHT_SHIFT);
                c.waitTicks(4);
                String s = c.computeOnClient(mc -> String.valueOf(Game.screen()));
                if (!s.contains("ClickGuiScreen")) throw new AssertionError("prawy shift otworzyl " + s);
            });
            for (int p = 0; p < 14; p++) {
                int q = p;
                faza("strona menu " + p, () -> { menu(q); foto("menu-" + q); });
            }
            faza("zakladki muzyki", () -> {
                for (int t = 1; t < 4; t++) { zakladka(t); menu(7); foto("muzyka-" + t); }
                zakladka(0);
            });
            faza("edycja hudu", () -> {
                c.runOnClient(mc -> Game.open(null));
                c.waitTicks(3);
                c.getInput().pressKey(Keys.RIGHT_CONTROL);
                c.waitTicks(10);
                String s = c.computeOnClient(mc -> String.valueOf(Game.screen()));
                if (!s.contains("HudEditScreen")) throw new AssertionError("prawy ctrl otworzyl " + s);
                foto("edycja");
            });
            c.runOnClient(mc -> Game.open(null));

            faza("kazdy modul po kolei", () -> {
                for (Module m : wszystkie) {
                    boolean byl = m.isEnabled();
                    pisz("modul " + m.name);
                    c.runOnClient(mc -> m.setEnabled(true));
                    c.waitTicks(3);
                    if (!m.isEnabled() && !m.silent) pisz("sam sie wylaczyl: " + m.name);
                    for (Setting s : m.getSettings()) if (s instanceof Setting.Mode w) {
                        String przed = w.get();
                        for (String o : w.options) {
                            c.runOnClient(mc -> { w.load(o); m.onSettingChanged(); });
                            c.waitTick();
                        }
                        c.runOnClient(mc -> { w.load(przed); m.onSettingChanged(); });
                    }
                    c.runOnClient(mc -> m.setEnabled(byl));
                }
            });

            faza("kosmetyki", () -> {
                swiat.getServer().runCommand("item replace entity @a weapon.mainhand with diamond_sword");
                swiat.getServer().runCommand("tp @a 0 -60 0 0 5");
                ustaw(true, "Wings", "Cape", "Hat", "Halo", "Glasses", "Weapon Skins", "Tail", "Scarf", "Boots", "Magic Circle", "Crystals", "Own Nametag");
                c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                c.waitTicks(10);
                foto("plecy");
                c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
                c.waitTicks(5);
                foto("przod");
                ustaw(true, "Backpack", "Balloon", "Energy Rings", "Headphones");
                ustaw(false, "Wings", "Cape", "Magic Circle", "Crystals", "Halo");
                c.waitTicks(5);
                foto("reszta");
                c.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
                c.waitTicks(5);
                foto("bron-w-rece");
            });

            faza("niebo", () -> {
                ustaw(true, "Custom Skybox");
                swiat.getServer().runCommand("tp @a 0 -60 0 0 -20");
                for (String s : new String[]{"Galaxy", "Aurora", "Sunset"}) {
                    c.runOnClient(mc -> SkyboxManager.selected = s);
                    c.waitTicks(30);
                    foto("niebo-" + s);
                }
            });

            faza("motion blur", () -> {
                ustaw(true, "Motion Blur");
                for (int i = 0; i < 25; i++) {
                    c.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 18));
                    c.waitTick();
                }
                c.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 18)); // obrot takze w klatce ze zrzutu
                c.takeScreenshot(String.format("%02d-motion-blur", nr++));
                pisz("efekt motion blur: " + c.computeOnClient(mc -> com.skipclient.client.mc.BlurFx.on() + ", FPS " + Game.fps()));
                ustaw(false, "Motion Blur");
            });

            faza("walka", () -> {
                ustaw(true, "Combo", "Hit Particles", "Attack Sounds", "Hurt Flash", "Totem Pop", "Totem Skin", "Low Health", "Hit Stats");
                swiat.getServer().runCommand("tp @a 0 -60 0 0 10");
                swiat.getServer().runCommand("summon zombie 0 -60 2 {NoAI:1b}");
                c.waitTicks(10);
                for (int i = 0; i < 3; i++) { c.getInput().pressKey(o -> o.keyAttack); c.waitTicks(4); }
                foto("bicie");
                swiat.getServer().runCommand("kill @e[type=zombie]");
                swiat.getServer().runCommand("item replace entity @a weapon.offhand with totem_of_undying");
                swiat.getServer().runCommand("gamemode survival @a");
                c.waitTicks(5);
                foto("totem-w-rece");
                swiat.getServer().runCommand("damage @p 100");
                c.waitTicks(8);
                foto("totem-pop");
                swiat.getServer().runCommand("gamemode creative @a");
            });

            faza("zoom", () -> {
                c.getInput().holdKeyFor(Keys.C, 10);
                c.waitTicks(5);
            });

            faza("freelook", () -> {
                ustaw(true, "Wings", "Weapon Skins", "Own Nametag");
                Module m = SkipClientClient.MODULES.get(FreelookModule.class);
                c.runOnClient(mc -> { m.getSettings().get(0).load("true"); mc.player.setYRot(0); mc.player.setXRot(0); });
                c.getInput().pressKey(Keys.LEFT_ALT);
                c.waitTicks(3);
                c.runOnClient(mc -> mc.player.turn(1000f, 100f));
                c.waitTicks(4);
                String s = c.computeOnClient(mc -> "wlaczony " + FreelookModule.active() + ", postac " + Math.round(mc.player.getYRot()) + ", kamera " + Math.round(Game.camera().yaw()) + ", widok " + mc.options.getCameraType());
                pisz("freelook: " + s);
                foto("freelook");
                if (!s.startsWith("wlaczony true, postac 0, kamera 150, ")) throw new AssertionError(s);
                c.getInput().pressKey(Keys.LEFT_ALT);
                c.waitTicks(3);
                s = c.computeOnClient(mc -> FreelookModule.active() + " " + Math.round(Game.camera().yaw()) + " " + mc.options.getCameraType().isFirstPerson());
                if (!s.equals("false 0 true")) throw new AssertionError("po wylaczeniu: " + s);
                c.runOnClient(mc -> m.getSettings().get(0).load("false"));
                for (String x : new String[]{"hypixel.net", "MC.Hypixel.net:25565", "mc.hypixel.net."}) if (!FreelookModule.forbidden(x)) throw new AssertionError("Hypixel: " + x);
                for (String x : new String[]{"nothypixel.net", "play.serwer.pl", null}) if (FreelookModule.forbidden(x)) throw new AssertionError("inny serwer: " + x);
            });

            for (String p : Config.PRESETS.keySet()) faza("preset " + p, () -> {
                c.runOnClient(mc -> Config.preset(p));
                c.waitTicks(6);
                foto("preset-" + p.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", "-"));
            });

            faza("zrzuty na strone", () -> {
                c.runOnClient(mc -> {
                    Config.reset();
                    mc.options.guiScale().set(2);
                    mc.gui.getChat().clearMessages(false);
                });
                c.getInput().resizeWindow(1600, 900);
                ustaw(false, "Main Menu", "Notifications");
                for (String x : new String[]{"clear @a", "effect clear @a", "kill @e[type=!player]", "item replace entity @a weapon.mainhand with diamond_sword", "item replace entity @a armor.head with netherite_helmet",
                        "item replace entity @a armor.chest with netherite_chestplate", "item replace entity @a armor.legs with netherite_leggings", "item replace entity @a armor.feet with netherite_boots",
                        "item replace entity @a hotbar.1 with golden_apple 16", "item replace entity @a hotbar.2 with ender_pearl 16", "item replace entity @a hotbar.3 with totem_of_undying",
                        "effect give @a speed 600 1 true", "effect give @a strength 600 1 true", "gamemode survival @a", "tp @a 0 -60 0 0 -18"}) swiat.getServer().runCommand(x);
                c.runOnClient(mc -> { Lang.index = 2; SkyboxManager.selected = "Aurora"; });
                ustaw(true, "Custom Skybox", "World Time", "Compass", "Armor", "Potions", "CPS", "Ping", "Combo", "Item Counter", "Weapon Skins", "Wings", "Cape", "Halo");
                c.runOnClient(mc -> { for (Module m : wszystkie) if (m.isEnabled() && m instanceof HudWidget w) w.settle(); mc.gui.getChat().clearMessages(false); });
                c.waitTicks(260);
                foto("strona-hud");
                menu(5);
                foto("strona-menu-pl");
                zakladka(2);
                menu(7);
                foto("strona-muzyka");
                zakladka(0);
                c.runOnClient(mc -> Lang.index = 1);
                menu(5);
                foto("strona-menu-en");
                c.runOnClient(mc -> Game.open(null));
                c.runOnClient(mc -> { Lang.index = 2; SkyboxManager.selected = "Sunset"; Game.hideHud(true); mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); });
                swiat.getServer().runCommand("clear @a armor");
                for (String x : new String[]{"head", "chest", "legs", "feet"}) swiat.getServer().runCommand("item replace entity @a armor." + x + " with air");
                swiat.getServer().runCommand("tp @a 0 -60 0 0 4");
                c.waitTicks(40);
                foto("strona-kosmetyki");
                c.runOnClient(mc -> { Game.hideHud(false); mc.options.setCameraType(CameraType.FIRST_PERSON); });
                swiat.getServer().runCommand("gamemode creative @a");
            });

            faza("wszystko naraz", () -> {
                c.runOnClient(mc -> { for (Module m : wszystkie) if (!m.name.startsWith("Quick Chat") && !m.name.equals("Next Config") && !m.name.equals("Main Menu")) m.setEnabled(true); });
                c.waitTicks(40);
                foto("wszystko");
                c.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                c.waitTicks(30);
                foto("wszystko-plecy");
            });

            faza("nether", () -> {
                swiat.getServer().runCommand("execute in minecraft:the_nether run tp @a 0 90 0");
                c.waitTicks(80);
                foto("nether");
            });

            faza("jezyki", () -> {
                for (int i = 1; i < Lang.CODES.length; i++) {
                    int q = i;
                    c.runOnClient(mc -> Lang.index = q);
                    menu(0);
                    foto("jezyk-" + Lang.CODES[i]);
                }
                c.runOnClient(mc -> Game.open(null));
            });
            c.runOnClient(mc -> { for (Module m : wszystkie) m.setEnabled(false); mc.options.setCameraType(CameraType.FIRST_PERSON); });
            c.waitTicks(3);
        }

        faza("wejscie z launchera", () -> {
            var plik = FabricLoader.getInstance().getGameDir().resolve("skip-client/wejdz.txt");
            java.nio.file.Files.writeString(plik, "127.0.0.1:1\n" + (System.currentTimeMillis() - 3_600_000));
            if (c.computeOnClient(mc -> LauncherLink.join()) || java.nio.file.Files.exists(plik)) throw new AssertionError("stara karteczka zadzialala");
            java.nio.file.Files.writeString(plik, "127.0.0.1:1\n" + System.currentTimeMillis());
            if (!c.computeOnClient(mc -> LauncherLink.join())) throw new AssertionError("nie wchodzi na serwer");
            c.waitTicks(80); // Windows dopiero po dwoch sekundach mowi, ze nikogo tam nie ma
            pisz("po karteczce: " + c.computeOnClient(mc -> Game.screen().getClass().getSimpleName()));
            foto("wejscie-z-launchera");
            c.setScreen(TitleScreen::new);
            pisz("czas.txt: " + java.nio.file.Files.readAllLines(FabricLoader.getInstance().getGameDir().resolve("skip-client/czas.txt")));
        });
        faza("powrot do menu", () -> {
            ustaw(true, "Main Menu");
            c.waitTicks(20);
            if (!c.computeOnClient(mc -> Game.screen() instanceof MainMenuScreen)) throw new AssertionError("po wyjsciu ze swiata nie ma wlasnego menu");
            foto("po-wyjsciu");
            c.runOnClient(mc -> { Config.reset(); Lang.index = 2; SkyboxManager.selected = "Galaxy"; });
            c.waitTicks(20);
            foto("strona-start");
        });
        ustaw(false, "Main Menu");
        c.setScreen(TitleScreen::new);
        c.waitTicks(3);
        pisz("KONIEC, bledow w fazach: " + bledy);
    }
}
