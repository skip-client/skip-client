package com.skipclient.proba;

import com.skipclient.client.Config;
import com.skipclient.client.Lang;
import com.skipclient.client.SkipClientClient;
import com.skipclient.client.mc.Game;
import com.skipclient.client.mc.Keys;
import com.skipclient.client.mc.Opts;
import com.skipclient.client.module.HudWidget;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import com.skipclient.client.module.impl.FreelookModule;
import com.skipclient.client.sky.SkyboxManager;
import com.skipclient.client.util.Zegar;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;

import java.util.ArrayList;
import java.util.List;

/** Kreci film 3: walka 1v1 z botem na wlasnej arenie. 30 klatek na sekunde, pionowo, prawdziwa gra. */
public class Proba implements FabricClientGameTest {
    private interface Klatka { void run(int f) throws Exception; }

    private ClientGameTestContext c;
    private TestSingleplayerContext swiat;
    private TestInput we;
    private double tiki = 0;
    /** Przed tikiem i po nim, z watku testu. */
    private Klatka przed, po;

    private static Module mod(String n) {
        for (Module m : SkipClientClient.MODULES.getModules()) if (m.name.equals(n)) return m;
        throw new IllegalArgumentException("nie ma modulu " + n);
    }

    private static void set(String m, String s, String v) {
        for (Setting x : mod(m).getSettings()) if (x.name.equals(s)) { x.load(v); mod(m).onSettingChanged(); return; }
        throw new IllegalArgumentException(m + "." + s);
    }

    private static final String[] KOSMETYKI = {"Wings", "Halo", "Magic Circle", "Crystals", "Cape", "Hat", "Glasses", "Headphones", "Tail", "Balloon", "Energy Rings", "Scarf", "Backpack", "Boots", "Weapon Skins", "Back Weapon", "Orbiting Blades", "Pet", "Trail"};

    /** "Wings=Dragon;Hat=Horns;Halo" */
    private static void stroj(String s) {
        for (String k : KOSMETYKI) mod(k).setEnabled(false);
        for (String x : s.split(";")) {
            String[] p = x.split("=");
            if (p.length > 1) for (Setting o : mod(p[0]).getSettings()) if (o instanceof Setting.Mode || o instanceof Setting.Choice) { o.load(p[1]); break; }
            mod(p[0]).setEnabled(true);
        }
    }

    private void scena(String nazwa, int klatek, Klatka co) throws Exception {
        long t0 = System.currentTimeMillis();
        for (int f = 0; f < klatek; f++) {
            double t = f * 20 / 30.0;
            if (f == 0) tiki = -1;
            while (tiki < Math.floor(t)) {
                tiki++;
                int n = (int) tiki;
                if (przed != null) przed.run(n);
                c.waitTick();
                if (po != null) po.run(n);
            }
            int k = f;
            Zegar.film += 33_333_333L;
            float reszta = (float) (t - Math.floor(t));
            c.runOnClient(mc -> { dt = reszta; co.run(k); });
            zdjecie(String.format("%s-%04d", nazwa, f), reszta);
            if (f % 30 == 0) System.out.println("[proba] " + nazwa + " " + f + " po " + (System.currentTimeMillis() - t0) / 1000 + " s");
        }
        System.out.println("[proba] scena " + nazwa + ": " + klatek + " klatek w " + (System.currentTimeMillis() - t0) / 1000 + " s");
        przed = po = null;
    }

    /** Zwykle takeScreenshot czeka na obraz caly tik, przez co gra na filmie bylaby 2,5 raza za szybka. To czeka w miejscu. */
    private void zdjecie(String nazwa, float reszta) {
        c.runOnClient(mc -> {
            mc.gameRenderer.render(net.fabricmc.fabric.mixin.client.gametest.screenshot.DeltaTrackerDefaultValueAccessor.create(reszta), true);
            boolean[] jest = {false};
            net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget(), obraz -> {
                try (obraz) {
                    java.nio.file.Path d = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("screenshots");
                    java.nio.file.Files.createDirectories(d);
                    obraz.writeToFile(d.resolve(nazwa + ".png"));
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
                jest[0] = true;
            });
            long koniec = System.nanoTime() + 20_000_000_000L;
            while (!jest[0]) {
                org.lwjgl.opengl.GL11.glFinish();
                com.mojang.blaze3d.systems.RenderSystem.executePendingTasks();
                if (System.nanoTime() > koniec) throw new IllegalStateException("zdjecie " + nazwa + " nie przyszlo");
            }
        });
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        c = ctx;
        try {
            film();
            System.out.println("[proba] KONIEC");
        } catch (Throwable t) {
            System.out.println("[proba] PADLO: " + t);
            t.printStackTrace();
        }
    }

    private void wlacz(boolean on, String lista) { c.runOnClient(mc -> { for (String s : lista.split(";")) mod(s).setEnabled(on); }); }

    private void komenda(String k) {
        try {
            swiat.getServer().runCommand(k);
        } catch (Throwable t) {
            System.out.println("[proba] komenda " + k + ": " + t.getMessage());
        }
    }

    // ---------- kamera i celowanie ----------

    private float dt;
    private float yaw, pitch, kam;

    private static float wrap(float d) { d %= 360; return d >= 180 ? d - 360 : d < -180 ? d + 360 : d; }
    private static float lagodnie(float x) { x = Math.max(0, Math.min(1, x)); return x * x * (3 - 2 * x); }
    private double[] gdzie(Entity e) { return new double[]{e.xo + (e.getX() - e.xo) * dt, e.yo + (e.getY() - e.yo) * dt, e.zo + (e.getZ() - e.zo) * dt}; }

    private static Mannequin bot(Minecraft mc) {
        for (Entity e : mc.level.entitiesForRendering()) if (e instanceof Mannequin m) return m;
        return null;
    }

    private static Mannequin bot(ServerLevel l) {
        for (Entity e : l.getAllEntities()) if (e instanceof Mannequin m) return m;
        return null;
    }

    private void patrz(LocalPlayer p) {
        p.setYRot(yaw);
        p.yRotO = yaw;
        p.setXRot(pitch);
        p.xRotO = pitch;
    }

    /** Obrot kamery freelooka o tyle stopni, jakby ruszyla sie mysz. */
    private static void kreci(float dYaw, float dPitch) { FreelookModule.turn(dYaw / 0.15f, dPitch / 0.15f); }

    // ---------- arena ----------

    private void arena() {
        List<String> k = new ArrayList<>(List.of("gamemode creative @a", "gamerule advance_time false", "gamerule send_command_feedback false", "gamerule spawn_mobs false", "gamerule random_tick_speed 0", "gamerule natural_health_regeneration false", "gamerule show_advancement_messages false",
                "gamerule max_snow_accumulation_height 0", "gamerule show_death_messages false", "time set 5000", "weather clear", "kill @e[type=!player]"));
        for (int x = -64; x < 64; x += 32) for (int z = -64; z < 64; z += 32) for (int y = -64; y < 0; y += 32) k.add("fillbiome " + x + " " + y + " " + z + " " + (x + 31) + " " + (y + 31) + " " + (z + 31) + " minecraft:snowy_plains");
        k.add("fill -64 -61 -64 63 -61 63 minecraft:snow_block");
        java.util.Random los = new java.util.Random(7);
        for (int i = 0; i < 46; i++) {
            double a = i * Math.PI * 2 / 46 + los.nextDouble() * 0.1, r = 21 + (i % 3) * 5 + los.nextDouble() * 2;
            int x = (int) Math.round(Math.cos(a) * r), z = (int) Math.round(Math.sin(a) * r);
            boolean duze = i % 3 == 2;
            k.add("fill " + x + " -61 " + z + " " + (x + 1) + " -61 " + (z + 1) + " minecraft:dirt");
            k.add("place feature minecraft:" + (i % 7 == 3 ? "ice_spike" : duze ? "mega_spruce" : "spruce") + " " + x + " -60 " + z);
        }
        for (int x = -48; x < 48; x += 16) for (int z = -48; z < 48; z += 16) k.add("place feature minecraft:freeze_top_layer " + x + " -60 " + z);
        for (int z = -17; z <= 17; z++) for (int x = -17; x <= 17; x++) {
            double r = Math.sqrt(x * x + z * z);
            if (r > 17.4) continue;
            String b = r > 16.4 ? "polished_deepslate" : r > 11.5 && r <= 12.5 ? (Math.floorMod((int) Math.round(Math.atan2(z, x) * 12), 6) == 0 ? "sea_lantern" : "cyan_terracotta") : r < 2.6 && r > 1.6 ? "sea_lantern" : Math.floorMod(x + z, 2) == 0 ? "deepslate_tiles" : "polished_deepslate";
            k.add("setblock " + x + " -61 " + z + " minecraft:" + b);
            if (r > 16.4) {
                k.add("setblock " + x + " -60 " + z + " minecraft:deepslate_tile_wall");
                k.add("fill " + x + " -58 " + z + " " + x + " -55 " + z + " minecraft:barrier");
                if (Math.floorMod((int) Math.round(Math.atan2(z, x) * 17), 9) == 0) {
                    k.add("setblock " + x + " -59 " + z + " minecraft:deepslate_tile_wall");
                    k.add("setblock " + x + " -58 " + z + " minecraft:lantern");
                }
            } else k.add("fill " + x + " -60 " + z + " " + x + " -56 " + z + " minecraft:air");
        }
        k.addAll(List.of("kill @e[type=item]", "clear @a", "effect clear @a", "gamemode survival @a",
                "item replace entity @a weapon.mainhand with diamond_sword", "item replace entity @a hotbar.1 with golden_apple 5", "item replace entity @a hotbar.2 with ender_pearl 16", "item replace entity @a hotbar.3 with netherite_axe", "item replace entity @a hotbar.4 with cooked_beef 64", "item replace entity @a weapon.offhand with shield",
                "item replace entity @a armor.head with netherite_helmet", "item replace entity @a armor.chest with netherite_chestplate", "item replace entity @a armor.legs with netherite_leggings", "item replace entity @a armor.feet with netherite_boots",
                "effect give @a speed 600 0 true", "effect give @a strength 600 0 true", "tp @a 0.5 -60 -6.5 0 0"));
        for (String s : k) komenda(s);
    }

    private void botWchodzi() {
        komenda("kill @e[type=minecraft:mannequin]");
        komenda("summon minecraft:mannequin 0.5 -60 6.5 {Rotation:[180f,0f],hide_description:1b,CustomName:\"Bot\",CustomNameVisible:1b,profile:{texture:\"minecraft:entity/player/wide/kai\"},attributes:[{id:\"minecraft:max_health\",base:1000.0d},{id:\"minecraft:knockback_resistance\",base:0.45d}],Health:1000f,"
                + "equipment:{mainhand:{id:\"minecraft:diamond_sword\",count:1},offhand:{id:\"minecraft:shield\",count:1},head:{id:\"minecraft:diamond_helmet\",count:1},chest:{id:\"minecraft:diamond_chestplate\",count:1},legs:{id:\"minecraft:diamond_leggings\",count:1},feet:{id:\"minecraft:diamond_boots\",count:1}}}");
    }

    // ---------- bot ----------

    private int hurtBota = 0, trafien = 0, umarl = -1;
    private int machaBot = 0;
    private float ostatni = -1;

    /** Ruch bota: obrot w strone gracza, dochodzenie, krok w bok, skok. */
    private static void botIdzie(Mannequin b, ServerPlayer p, double do_, double sila, int n) {
        double dx = p.getX() - b.getX(), dz = p.getZ() - b.getZ(), d = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
        float y = (float) Math.toDegrees(Math.atan2(-dx, dz));
        b.setYRot(y);
        b.setYHeadRot(y);
        b.setYBodyRot(y);
        b.setXRot((float) -Math.toDegrees(Math.atan2(p.getY() - b.getY(), d)));
        if (!b.onGround()) return;
        double bok = Math.sin(n * 0.16) * 0.045 * (d < 5 ? 1 : 0), przod = d > do_ ? sila : d < do_ - 0.7 ? -0.05 : 0;
        var v = b.getDeltaMovement();
        // nie za blisko muru: im dalej od srodka, tym mocniej ciagnie z powrotem
        double r = Math.max(0.1, Math.hypot(b.getX(), b.getZ())), sr = n < UCIEKA || n > ZJADL ? Math.min(0.1, Math.max(0, r - 4) * 0.02) : 0;
        b.setDeltaMovement(v.x + dx / d * przod - dz / d * bok - b.getX() / r * sr, v.y, v.z + dz / d * przod + dx / d * bok - b.getZ() / r * sr);
    }

    /** Zamach bota u klienta, gdyby gra sama go nie policzyla. */
    private void zamachBota() {
        c.runOnClient(mc -> {
            Mannequin b = bot(mc);
            if (b == null) return;
            if (b.swinging && b.attackAnim == ostatni) {
                b.swingTime++;
                if (b.swingTime >= 6) { b.swingTime = 0; b.swinging = false; }
                b.attackAnim = b.swingTime / 6f;
            }
            ostatni = b.attackAnim;
        });
    }

    private void film() throws Exception {
        String film = System.getProperty("film", "abc");
        we = c.getInput();
        we.resizeWindow(1080, 1920);
        c.waitTicks(20);
        c.runOnClient(mc -> { mod("Main Menu").setEnabled(false); com.skipclient.client.account.Accounts.addOffline("Salweqx_"); });
        c.waitTicks(3);
        try (TestSingleplayerContext s = c.worldBuilder().create()) {
            swiat = s;
            s.getClientWorld().waitForChunksRender();
            c.runOnClient(mc -> {
                Config.reset();
                Lang.index = 2;
                mc.options.guiScale().set(3);
                mc.options.renderDistance().set(8);
                Opts.WEATHER_RADIUS.set(3);
                SkyboxManager.selected = "Aurora";
                mod("Custom Skybox").setEnabled(true);
                System.out.println("[proba] nick " + mc.player.getName().getString());
            });
            wlacz(false, "Main Menu;FPS;Coordinates;Active Modules;Notifications;Now Playing;Quick Chat 1;Quick Chat 2;Quick Chat 3;Ping;Reach;CPS");
            we.resizeWindow(1080, 1920);
            arena();
            c.waitTicks(200);
            wlacz(true, "Keystrokes;Attack Cooldown;Low Shield;Combo;Health;Armor;Potions;Hit Particles;Hit Marker;Custom Crosshair;No View Bobbing;No FOV Effects;Hand Animations;Low Health;Kill Effect;Own Nametag;Freelook;Weather Changer;Toggle Sprint");
            c.runOnClient(mc -> {
                stroj("Weapon Skins=Frost;Cape=Aurora");
                set("Hand Animations", "X", "-0.4");
                set("Hand Animations", "Y", "0.34");
                set("Hand Animations", "Scale", "1");
                set("Hit Particles", "Type", "Magic");
                set("Hit Particles", "Amount", "6");
                set("Low Health", "Strength", "0.35");
                Setting pogoda = mod("Weather Changer").getSettings().get(0);
                pogoda.load(((Setting.Mode) pogoda).options[1]);
                String[] co = {"Attack Cooldown", "Potions", "Armor", "Keystrokes", "Combo", "Health"};
                String[] x = {"50", "1", "1", "1", "50", "50"}, y = {"55", "31", "43", "61", "71", "76"};
                for (int i = 0; i < co.length; i++) { set(co[i], "Position X", x[i]); set(co[i], "Position Y", y[i]); }
                set("Health", "Scale", "1.4");
                set("Combo", "Scale", "1.4");
                set("Attack Cooldown", "Scale", "1.8");
                set("Attack Cooldown", "Width", "50");
                set("Low Shield", "Lower By", "0.45");
                Opts.FOV.set(82);
            });
            c.waitTicks(170);
            c.runOnClient(mc -> { mc.gui.getChat().clearMessages(false); Zegar.start(); });
            if (film.contains("a")) poczatek();
            if (film.contains("b")) walka();
            if (film.contains("c")) koniec();
            Zegar.film = -1;
        }
    }

    /** Odliczanie: kamera okraza gracza z przodu do tylu, dalej stoi bot. */
    private void poczatek() throws Exception {
        botWchodzi();
        komenda("title @a times 0 11 4");
        wlacz(false, "Keystrokes;Attack Cooldown;Combo;Health;Armor;Potions;Custom Crosshair");
        c.waitTicks(10);
        yaw = pitch = 0;
        c.runOnClient(mc -> patrz(mc.player));
        we.holdKey(Keys.LEFT_ALT);
        c.waitTicks(3);
        c.runOnClient(mc -> kreci(198, 6));
        c.waitTicks(3);
        kam = 0;
        przed = n -> {
            String t = n == 8 ? "3" : n == 24 ? "2" : n == 40 ? "1" : null;
            if (t != null) komenda("title @a title {text:\"" + t + "\",color:\"" + (t.equals("3") ? "aqua" : t.equals("2") ? "light_purple" : "red") + "\",bold:1b}");
        };
        scena("a", 96, f -> {
            float u = lagodnie(f / 80f) * 190;
            kreci(-(u - kam), f < 80 ? 0.05f : 0);
            kam = u;
        });
        we.releaseKey(Keys.LEFT_ALT);
        c.waitTicks(3);
    }

    private static final int UCIEKA = 128, FREE = 137, WRACA = 218, JE = 220, ZJADL = 256;
    private static final int[] CIOSY = {36, 56, 96, 113};

    private float obrot = 0;
    private int cios = 0;
    private int blok = -99, skokOd = -99, tarczaOd = -1, toporOd = 0, wTopor = -99;
    private int tarczaBota = -1;
    private boolean pekla = false, klikniety = false;

    /** Jedno ujecie: walka, ucieczka z freelookiem, zlote jablko, wygrana. */
    private void walka() throws Exception {
        botWchodzi();
        komenda("title @a times 0 12 5");
        komenda("tp @a 0.5 -60 -6.5 0 0");
        c.waitTicks(10);
        yaw = pitch = 0;
        c.runOnClient(mc -> patrz(mc.player));
        przed = n -> {
            if (n == 0) komenda("title @a title {text:\"START!\",color:\"green\",bold:1b}");
            boolean bije = n < UCIEKA || n > ZJADL, ucieka = n >= UCIEKA && n < JE;
            // odleglosc, naladowanie ciosu, na ziemi, predkosc w dol, sprint, tarcza bota, przedmiot w rece
            double[] st = c.computeOnClient(mc -> {
                Mannequin b = bot(mc);
                LocalPlayer p = mc.player;
                return new double[]{b == null ? 99 : p.distanceTo(b), p.getAttackStrengthScale(0), p.onGround() ? 1 : 0, p.getDeltaMovement().y, p.isSprinting() ? 1 : 0, b != null && b.isUsingItem() ? 1 : 0, p.getInventory().getSelectedSlot()};
            });
            double d = st[0], moc = st[1];
            boolean ziemia = st[2] > 0, botTarcza = st[5] > 0, miecz = st[6] == 0, tarcza = bije && n < UCIEKA && n >= 47 && (cios == 1 || n < blok + 5);

            // ---- klawisze gracza
            if (umarl >= 0) {
                if (n == umarl + 1) { we.releaseKey(o -> o.keyUp); we.releaseKey(o -> o.keyLeft); we.releaseKey(o -> o.keyRight); we.releaseKey(o -> o.keyAttack); }
                int m = n - umarl;
                if (m > 14 && m < 40) { if (m % 6 == 0) we.holdKey(o -> o.keyShift); if (m % 6 == 3) we.releaseKey(o -> o.keyShift); }
            } else {
                boolean w = ucieka || n > 3 && d > (n < 32 ? 4.8 : ziemia ? 2.8 : 3.4);
                if (n >= JE && n <= ZJADL) w = false;
                if (w) we.holdKey(o -> o.keyUp); else we.releaseKey(o -> o.keyUp);
                boolean s = n >= JE + 4 && n < ZJADL - 4 || bije && d < 2.1;
                if (s) we.holdKey(o -> o.keyDown); else we.releaseKey(o -> o.keyDown);
                int m = n % 38;
                boolean bok = bije && d < 5;
                if (bok && m >= 4 && m < 12) we.holdKey(o -> o.keyLeft); else we.releaseKey(o -> o.keyLeft);
                if (bok && m >= 23 && m < 31) we.holdKey(o -> o.keyRight); else we.releaseKey(o -> o.keyRight);
                // skok, gdy miecz jest w polowie naladowany: spada akurat wtedy, gdy jest gotowy
                boolean skok = n == UCIEKA + 52 || bije && n > 14 && ziemia && miecz && !tarcza && !botTarcza && moc > 0.5 && d < 3.7;
                if (skok) we.holdKey(o -> o.keyJump); else we.releaseKey(o -> o.keyJump);
                boolean kryt = bije && miecz && !tarcza && !botTarcza && moc > 0.93 && !ziemia && st[3] < -0.08 && d < 3.0 && st[4] == 0;
                // topor na tarcze bota, potem od razu z powrotem miecz
                boolean cios2 = false;
                if (bije && n < UCIEKA) {
                    if (botTarcza && miecz) { if (++tarczaOd == 9) we.holdKey(o -> o.keyHotbarSlots[3]); }
                    if (st[6] == 3) {
                        we.releaseKey(o -> o.keyHotbarSlots[3]);
                        toporOd++;
                        cios2 = botTarcza && toporOd > 4 && d < 2.9 && wTopor < 0;
                        if (cios2) { wTopor = n; System.out.println("[os] topor " + n); }
                        if (!botTarcza && toporOd > 6 && n > wTopor + 3) we.holdKey(o -> o.keyHotbarSlots[0]);
                    } else if (toporOd > 0) we.releaseKey(o -> o.keyHotbarSlots[0]);
                }
                boolean klik = (kryt || cios2) && !klikniety;
                if (klik) { we.holdKey(o -> o.keyAttack); if (kryt) System.out.printf(java.util.Locale.ROOT, "[os] kryt %d moc %.2f vy %.2f dyst %.2f%n", n, moc, st[3], d); } else we.releaseKey(o -> o.keyAttack);
                klikniety = klik;
                if (n < UCIEKA) { if (tarcza) we.holdKey(o -> o.keyUse); else we.releaseKey(o -> o.keyUse); }
                if (n == FREE) we.holdKey(Keys.LEFT_ALT);
                if (n == WRACA) we.releaseKey(Keys.LEFT_ALT);
                if (n == JE - 1) we.holdKey(o -> o.keyHotbarSlots[1]);
                if (n == JE) { we.releaseKey(o -> o.keyHotbarSlots[1]); we.holdKey(o -> o.keyUse); }
                if (n == ZJADL - 1) we.releaseKey(o -> o.keyUse);
                if (n == ZJADL) we.holdKey(o -> o.keyHotbarSlots[0]);
                if (n == ZJADL + 1) we.releaseKey(o -> o.keyHotbarSlots[0]);
            }

            // ---- bot, na serwerze
            swiat.getServer().runOnServer(sr -> {
                ServerLevel l = sr.overworld();
                ServerPlayer p = sr.getPlayerList().getPlayers().get(0);
                Mannequin b = bot(l);
                if (b == null || b.isDeadOrDying()) return;
                double g = b.distanceTo(p);
                if (n < 3) return;
                if (b.hurtTime > hurtBota && n > ZJADL) trafien++;
                hurtBota = b.hurtTime;
                if (n > ZJADL && trafien >= 1) b.setHealth(1);
                if (cios == 2 && n >= blok + 18 && !pekla) {
                    if (!b.isUsingItem() && tarczaBota < 0) { b.startUsingItem(InteractionHand.OFF_HAND); tarczaBota = n; }
                    else if (wTopor > 0) // graczowi topor wylacza tarcze sam, manekinowi gra tego nie robi
                     { b.stopUsingItem(); pekla = true; System.out.println("[os] pekla " + n); }
                }
                boolean oslona = b.isUsingItem();
                double sila = oslona ? 0.05 : n < UCIEKA ? 0.125 : n < JE ? (g > 4.7 ? 0.23 : g > 3.9 ? 0.18 : g > 3.3 ? 0.14 : 0.08) : n < JE + 16 ? 0.02 : n < ZJADL + 4 ? 0.07 : 0.12;
                botIdzie(b, p, n < UCIEKA || n >= JE ? 2.75 : 2.3, g < 4.4 && (n < UCIEKA || n > ZJADL) ? sila * 0.6 : sila, n);
                if (b.onGround() && (n == 11 || n == UCIEKA + 48)) { var v = b.getDeltaMovement(); b.setDeltaMovement(v.x, 0.42, v.z); }
                boolean trafia = !oslona && cios < CIOSY.length && n >= CIOSY[cios] && (cios != 2 || pekla) && n < UCIEKA && g < 3.3 && b.hurtTime < 7;
                if (trafia || n > ZJADL && n % 14 == 4 || n > FREE && n < JE && n % 23 == 0) b.swing(InteractionHand.MAIN_HAND);
                if (trafia) {
                    cios++;
                    boolean zablokowal = p.isBlocking();
                    p.hurtServer(l, l.damageSources().mobAttack(b), 15f);
                    if (cios == 2) blok = n;
                    System.out.println("[os] cios " + n + (zablokowal ? " blok" : ""));
                }
            });
        };
        po = n -> {
            zamachBota();
            boolean[] padl = {false};
            swiat.getServer().runOnServer(sr -> { Mannequin b = bot(sr.overworld()); padl[0] = b != null && b.isDeadOrDying(); });
            if (padl[0] && umarl < 0) {
                umarl = n;
                System.out.println("[os] umarl " + n);
                komenda("title @a times 2 60 10");
                komenda("title @a title {text:\"WYGRANA!\",color:\"aqua\",bold:1b}");
            }
            if (umarl >= 0 && (n - umarl) % 7 == 3 && n - umarl < 40) rakieta(n);
            String o = c.computeOnClient(mc -> {
                Mannequin b = bot(mc);
                return String.format(java.util.Locale.ROOT, "gt %d hp %.1f dyst %.2f poz %.1f %.1f yaw %.0f free %s mach %.2f hurtB %d hurtP %d", mc.level.getGameTime(), mc.player.getHealth(), b == null ? -1 : mc.player.distanceTo(b), mc.player.getX(), mc.player.getZ(), mc.player.getYRot(), FreelookModule.active(), b == null ? 0 : b.attackAnim, b == null ? 0 : b.hurtTime, mc.player.hurtTime);
            });
            System.out.println("[os] " + n + " " + o);
        };
        kam = 0;
        scena("b", 480, f -> {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer p = mc.player;
            Mannequin b = bot(mc);
            double t = f * 20 / 30.0;
            double[] ja = gdzie(p);
            boolean ucieka = t >= UCIEKA && t < JE;
            float cy, cp, k;
            if (ucieka) { // w kolko areny
                double r = Math.max(0.5, Math.hypot(ja[0], ja[2])), rx = ja[0] / r, rz = ja[2] / r, q = (9.5 - r) / 3;
                double dx = -rz + rx * q, dz = rx + rz * q;
                cy = (float) Math.toDegrees(Math.atan2(-dx, dz));
                cp = 4;
                k = 0.16f;
                obrot = 0;
            } else if (b != null && !b.isDeadOrDying()) {
                double[] on = gdzie(b);
                double dx = on[0] - ja[0], dz = on[2] - ja[2], d = Math.max(0.6, Math.hypot(dx, dz));
                cy = (float) Math.toDegrees(Math.atan2(-dx, dz)) + (float) (Math.sin(f * 0.23) * 1.6 + Math.sin(f * 0.61) * 0.7);
                cp = (float) Math.toDegrees(Math.atan2(ja[1] + 1.62 - (on[1] + 1.25), d)) + (float) Math.sin(f * 0.31) * 1.1f;
                obrot = Math.min(1, obrot + 1 / 16f);
                k = 0.18f + 0.42f * obrot;
            } else {
                cy = yaw;
                cp = -14;
                k = 0.07f;
            }
            yaw += wrap(cy - yaw) * k;
            pitch += (cp - pitch) * k;
            patrz(p);
            if (FreelookModule.active()) {
                // kamera ma byc z przodu i troche z boku, wtedy widac i postac, i bota za nia
                float u = lagodnie((float) ((t - FREE - 2) / 14)) * (1 - lagodnie((float) ((t - WRACA + 12) / 12)));
                double[] on = b == null ? ja : gdzie(b);
                float wBota = (float) Math.toDegrees(Math.atan2(-(on[0] - ja[0]), on[2] - ja[2]));
                float cel = yaw + u * (((wBota - 27 - yaw) % 360 + 360) % 360);
                kreci(wrap(cel - FreelookModule.yaw(0)), (float) (4 + 9 * u) - FreelookModule.pitch(0));
            }
        });
    }

    private void rakieta(int n) {
        int[] kolory = {0x22D3EE, 0x7C5CFF, 0xFF4FA3, 0xFFD54A};
        double a = n * 2.4;
        komenda(String.format(java.util.Locale.ROOT, "summon minecraft:firework_rocket %.1f -58 %.1f {LifeTime:%d,FireworksItem:{id:\"minecraft:firework_rocket\",count:1,components:{\"minecraft:fireworks\":{explosions:[{shape:\"%s\",colors:[I;%d,16777215],has_trail:1b,has_twinkle:1b}]}}}}",
                Math.cos(a) * 9, Math.sin(a) * 9, 12 + n % 5, n % 2 == 0 ? "large_ball" : "star", kolory[Math.floorMod(n, 4)]));
    }

    /** Po walce: postac od przodu, sztuczne ognie i snieg. */
    private void koniec() throws Exception {
        komenda("kill @e[type=minecraft:mannequin]");
        komenda("effect clear @a");
        komenda("tp @a 0.5 -60 0.5 0 0");
        wlacz(false, "Keystrokes;Attack Cooldown;Combo;Health;Armor;Potions;Custom Crosshair");
        c.runOnClient(mc -> { stroj("Weapon Skins=Frost;Wings=Frost;Energy Rings"); Opts.FOV.set(74); });
        yaw = pitch = 0;
        c.waitTicks(30);
        c.runOnClient(mc -> patrz(mc.player));
        we.holdKey(Keys.LEFT_ALT);
        c.waitTicks(3);
        c.runOnClient(mc -> kreci(130, -4));
        c.waitTicks(3);
        przed = n -> {
            if (n % 9 == 2) rakieta(n);
            int m = n % 60;
            if (m > 6 && m < 30) { if (m % 6 == 1) we.holdKey(o -> o.keyShift); if (m % 6 == 4) we.releaseKey(o -> o.keyShift); }
            if (m == 40 || m == 50) we.holdKey(o -> o.keyAttack);
            if (m == 42 || m == 52) we.releaseKey(o -> o.keyAttack);
        };
        kam = 0;
        scena("c", 240, f -> {
            kreci(0.42f, 0);
            Opts.FOV.set(74);
        });
        we.releaseKey(Keys.LEFT_ALT);
    }
}
