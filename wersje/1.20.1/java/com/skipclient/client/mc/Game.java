package com.skipclient.client.mc;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.OptionsScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Rzeczy, ktore kazda wersja Minecrafta trzyma gdzie indziej. Reszta klienta pyta tylko tutaj. */
public final class Game {
    public static final String VERSION = "1.20.1";
    /** Moduly do rzeczy, ktorych ta wersja gry nie zna, wiec nie ma ich na liscie. */
    public static final java.util.Set<String> MISSING = java.util.Set.of();
    private static final Minecraft MC = Minecraft.getInstance();

    private Game() {}

    // ---------- ekrany ----------

    public static Screen screen() { return MC.screen; }
    public static void open(Screen s) { MC.setScreen(s); }
    public static boolean onTitle() { return MC.screen instanceof TitleScreen; }
    /** Czerwony ekran wczytywania zasobow. */
    public static boolean loading() { return MC.getOverlay() != null; }
    /** HUD schowany przez F1. */
    public static boolean hudHidden() { return MC.options.hideGui; }
    public static void hideHud(boolean on) { MC.options.hideGui = on; }

    public static void singleplayer(Screen parent) { open(make(SelectWorldScreen.class, parent)); }
    public static void multiplayer(Screen parent) { open(make(JoinMultiplayerScreen.class, parent)); }
    public static void options(Screen parent) { open(make(OptionsScreen.class, parent)); }

    public static void connect(Screen parent, String address) {
        ConnectScreen.startConnecting(parent, MC, ServerAddress.parseString(address), new ServerData(address, address, false), false);
    }

    /** Ekrany z gry. Konstruktor dopasowany do tego, co akurat przyjmuje: ekran, opcje, ewentualnie wartosc logiczna. */
    static Screen make(Class<? extends Screen> type, Screen parent) {
        for (Constructor<?> c : type.getConstructors()) {
            Class<?>[] p = c.getParameterTypes();
            Object[] args = new Object[p.length];
            boolean ok = p.length > 0;
            for (int i = 0; i < p.length; i++) {
                if (p[i] == Screen.class) args[i] = parent;
                else if (p[i] == Options.class) args[i] = MC.options;
                else if (p[i] == boolean.class) args[i] = false;
                else ok = false;
            }
            if (ok) try {
                return (Screen) c.newInstance(args);
            } catch (Exception e) {
                System.out.println("[Skip Client] " + type.getSimpleName() + ": " + e);
            }
        }
        return parent;
    }

    // ---------- swiat ----------

    public record Cam(double x, double y, double z, float yaw, float pitch) {}

    public static Cam camera() {
        var c = MC.gameRenderer.getMainCamera();
        return new Cam(c.getPosition().x, c.getPosition().y, c.getPosition().z, c.getYRot(), c.getXRot());
    }

    /** Godzina w swiecie, w tikach. */
    public static long time() { return MC.level.getDayTime(); }

    /** Jasnosc takze poza suwakiem z gry. Pole, bo set() nie przepuszcza wiecej niz 1.0. */
    public static void gamma(double v) { MC.options.gamma().value = v; }

    public static boolean inWorld() { return MC.level != null && MC.player != null; }
    public static String dimension() { return MC.level.dimension().location().getPath(); }
    public static String biome() { return MC.level.getBiome(MC.player.blockPosition()).unwrapKey().map(k -> k.location().getPath()).orElse(""); }

    // ---------- na co patrzysz ----------

    public enum Aim { NOTHING, BLOCK, ENTITY }

    public static Aim aim() {
        HitResult h = MC.hitResult;
        return h == null || h.getType() == HitResult.Type.MISS ? Aim.NOTHING : h instanceof EntityHitResult ? Aim.ENTITY : Aim.BLOCK;
    }

    /** Od oczu do miejsca, na ktore patrzysz. */
    public static double aimDistance() { return MC.hitResult.getLocation().distanceTo(MC.player.getEyePosition()); }
    public static String aimedBlock() { return aim() == Aim.BLOCK && MC.hitResult instanceof BlockHitResult b ? MC.level.getBlockState(b.getBlockPos()).getBlock().getName().getString() : null; }

    // ---------- otoczenie ----------

    /** Ktos z listy pod TAB. */
    public record Player(UUID id, String name) {}

    public static List<Player> players() {
        List<Player> l = new ArrayList<>();
        if (MC.getConnection() != null) for (var p : MC.getConnection().getOnlinePlayers()) l.add(new Player(p.getProfile().getId(), p.getProfile().getName()));
        return l;
    }

    public static int ping() {
        var c = MC.getConnection();
        var info = c == null || MC.player == null ? null : c.getPlayerInfo(MC.player.getUUID());
        return info == null ? 0 : info.getLatency();
    }

    /** Adres serwera albo null w grze jednoosobowej. */
    public static String server() { return MC.getCurrentServer() == null ? null : MC.getCurrentServer().ip; }
    public static int entities() { return MC.level.getEntityCount(); }
    /** Swiatlo tam, gdzie stoisz. */
    public static int light(boolean sky) { return MC.level.getBrightness(sky ? LightLayer.SKY : LightLayer.BLOCK, MC.player.blockPosition()); }
    public static float rain() { return MC.level.getRainLevel(1); }
    public static float thunder() { return MC.level.getThunderLevel(1); }

    /** Za ile tikow wybuchnie najblizsze TNT, -1 = zadnego nie ma w tym promieniu. */
    public static int tnt(double radius) {
        int fuse = -1;
        double best = radius * radius;
        for (Entity e : MC.level.entitiesForRendering()) if (e instanceof PrimedTnt t && e.distanceToSqr(MC.player) < best) {
            best = e.distanceToSqr(MC.player);
            fuse = t.getFuse();
        }
        return fuse;
    }

    // ---------- gracz ----------

    public static ItemStack held() { return MC.player.getInventory().getSelected(); }
    /** 1 = dopiero uzyty, 0 = mozna uzyc. */
    public static float cooldown(ItemStack s) { return MC.player.getCooldowns().getCooldownPercent(s.getItem(), 0); }
    public static String effectName(MobEffectInstance e) { return e.getEffect().getDisplayName().getString(); }

    /** Skorka z serwerow Mojang. Odpowiedz przychodzi pozniej, na watku gry. */
    public static void skin(UUID id, Consumer<ResourceLocation> ready) {
        CompletableFuture.supplyAsync(() -> MC.getMinecraftSessionService().fillProfileProperties(new GameProfile(id, ""), false))
                .thenAcceptAsync(p -> MC.getSkinManager().registerSkins(p, (type, texture, info) -> { if (type == MinecraftProfileTexture.Type.SKIN) ready.accept(texture); }, false), MC)
                .exceptionally(e -> null);
    }
    public static ResourceLocation defaultSkin(UUID id) { return DefaultPlayerSkin.getDefaultSkin(id); }

    // ---------- rozne ----------

    /** Nazwa zapisu w grze jednoosobowej albo null. */
    public static String save() { return MC.getSingleplayerServer() == null ? null : MC.getSingleplayerServer().getWorldData().getLevelName(); }
    /** Jezyk ustawiony w grze, np. "pl_pl". */
    public static String language() { return MC.getLanguageManager().getSelected(); }
    public static int fps() { return MC.getFps(); }
    public static void smoothCamera(boolean on) { MC.options.smoothCamera = on; }
    /** Czy okno gry jest na wierzchu. */
    public static boolean active() { return MC.isWindowActive(); }

    public static void face(GuiGraphics g, ResourceLocation skin, int x, int y, int size) { PlayerFaceRenderer.draw(g.game, skin, x, y, size); }

    /** Dzwieki z gry pod wlasnymi nazwami. false = nie ma takiego. */
    public static boolean sound(String name, float pitch, float volume) {
        SoundEvent s = switch (name) {
            case "Orb" -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case "Level Up" -> SoundEvents.PLAYER_LEVELUP;
            case "Anvil" -> SoundEvents.ANVIL_HIT;
            case "Cat" -> SoundEvents.CAT_AMBIENT;
            case "Arrow" -> SoundEvents.ARROW_HIT_PLAYER;
            case "Totem" -> SoundEvents.TOTEM_USE;
            default -> null;
        };
        if (s != null && volume > 0) MC.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, volume));
        return s != null;
    }
}
