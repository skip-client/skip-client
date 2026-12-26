package com.skipclient.proba;

import com.skipclient.client.mc.Game;
import com.skipclient.client.mc.Hooks;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Puszcza Probe w osobnym watku, gdy gra juz stoi, a na koniec zamyka gre. */
public class Start implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Thread t = new Thread(() -> {
            try {
                while (MinecraftClient.getInstance() == null || MinecraftClient.getInstance().currentScreen == null) Thread.sleep(200);
                Thread.sleep(3000);
                ClientGameTestContext c = new ClientGameTestContext();
                try {
                    wejscie(c);
                } catch (Throwable e) {
                    System.out.println("[proba] BLAD w: mysz i klawiatura: " + e);
                    e.printStackTrace();
                }
                try {
                    serwer(c);
                } catch (Throwable e) {
                    System.out.println("[proba] BLAD w: serwer: " + e);
                    e.printStackTrace();
                }
                new Proba().runTest(c);
            } catch (Throwable e) {
                System.out.println("[proba] PADLA: " + e);
                e.printStackTrace();
            }
            MinecraftClient.getInstance().scheduleStop();
        }, "proba");
        t.setDaemon(true);
        t.start();
    }

    private static void x(String... polecenie) throws Exception {
        List<String> p = new java.util.ArrayList<>(List.of(polecenie));
        if (System.getProperty("os.name").startsWith("Windows")) p.addAll(0, List.of("cmd", "/c")); // tam xdotool to maly skrypt z wersje/windows.py
        new ProcessBuilder(p).inheritIO().start().waitFor();
        Thread.sleep(500);
    }

    /** Zwykle wejscie na serwer (stawia go odpal.py), czat i lista graczy. */
    private static void serwer(ClientGameTestContext c) throws Exception {
        System.out.println("[proba] == serwer");
        List<String> czat = new CopyOnWriteArrayList<>();
        Hooks.serverChat(czat::add);
        c.runOnClient(mc -> Game.connect(Game.screen(), "127.0.0.1"));
        long koniec = System.currentTimeMillis() + 90_000;
        while (!c.computeOnClient(mc -> Game.inWorld() && Game.screen() == null)) {
            if (System.currentTimeMillis() > koniec) throw new AssertionError("nie wszedl na serwer, ekran: " + c.computeOnClient(mc -> String.valueOf(Game.screen())));
            Thread.sleep(500);
        }
        c.waitTicks(60);
        c.runOnClient(mc -> mc.getConnection().sendChat("siema z proby"));
        KeyBinding lista = MinecraftClient.getInstance().options.playerListKey;
        c.runOnClient(mc -> KeyBinding.setKeyPressed(lista.getCode(), true));
        c.waitTicks(30);
        c.takeScreenshot("serwer");
        c.runOnClient(mc -> KeyBinding.setKeyPressed(lista.getCode(), false));
        System.out.println("[proba] serwer " + c.computeOnClient(mc -> Game.server() + ", gracze " + Game.players() + ", ping " + Game.ping()) + ", czat " + czat);
        if (czat.stream().noneMatch(l -> l.contains("siema z proby"))) throw new AssertionError("nie widac wlasnej wiadomosci");
        c.runOnClient(mc -> {
            MinecraftClient g = MinecraftClient.getInstance();
            g.world.disconnect();
            g.connect(null);
            g.setScreen(new TitleScreen());
        });
        c.waitTicks(20);
    }

    /** Prawdziwa mysz i klawiatura: 1.8.9 oddaje je zupelnie inaczej niz nowe wersje. Okno gry zaczyna sie w lewym gornym rogu ekranu. */
    private static void wejscie(ClientGameTestContext c) throws Exception {
        System.out.println("[proba] == mysz i klawiatura");
        c.waitTicks(20);
        x("xdotool", "mousemove", "640", "464", "click", "1"); // Skip Menu
        c.waitTicks(20);
        String s = String.valueOf(MinecraftClient.getInstance().currentScreen);
        if (!s.contains("ClickGuiScreen")) throw new AssertionError("klikniecie otworzylo " + s);
        x("xdotool", "type", "--delay", "60", "Zoom"); // samo pisanie szuka modulu
        c.waitTicks(10);
        c.takeScreenshot("mysz-1-szukanie");
        x("xdotool", "key", "--delay", "60", "BackSpace", "BackSpace", "BackSpace", "BackSpace");
        x("xdotool", "mousemove", "900", "600", "click", "--repeat", "4", "--delay", "80", "5"); // kolko w dol
        c.waitTicks(15);
        c.takeScreenshot("mysz-2-kolko");
        x("xdotool", "key", "Escape");
        c.waitTicks(10);
        s = String.valueOf(MinecraftClient.getInstance().currentScreen);
        if (!s.contains("MainMenuScreen")) throw new AssertionError("Esc zostawil " + s);
    }
}
