package com.skipclient.client.mc;

import com.skipclient.client.module.impl.FreelookModule;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.SettingsScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.render.Camera;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.TntEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.LightType;
import org.lwjgl.opengl.Display;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Rzeczy, ktore kazda wersja Minecrafta trzyma gdzie indziej. Reszta klienta pyta tylko tutaj. */
public final class Game {
    public static final String VERSION = "1.8.9";
    /** Moduly do rzeczy, ktorych ta wersja gry nie zna, wiec nie ma ich na liscie. */
    public static final java.util.Set<String> MISSING = java.util.Set.of("Totem Pops", "Totem Alert", "Totem Pop", "Totem Skin", "Totem Sound", "Low Shield", "Attack Cooldown", "Item Cooldowns", "Elytra Info");
    private static final Minecraft MC = Minecraft.getInstance();

    private Game() {}

    private static MinecraftClient game() { return MinecraftClient.getInstance(); }
    private static BlockPos feet() { return new BlockPos(game().player.x, game().player.y, game().player.z); }

    // ---------- ekrany ----------

    public static Screen screen() { return game().currentScreen; }
    public static void open(Screen s) { game().setScreen(s); }
    public static boolean onTitle() { return screen() instanceof TitleScreen; }
    /** Ta gra wczytuje zasoby bez osobnego ekranu. */
    public static boolean loading() { return false; }
    /** HUD schowany przez F1. */
    public static boolean hudHidden() { return game().options.hudHidden; }
    public static void hideHud(boolean on) { game().options.hudHidden = on; }

    public static void singleplayer(Screen parent) { open(new SelectWorldScreen(parent)); }
    public static void multiplayer(Screen parent) { open(new MultiplayerScreen(parent)); }
    public static void options(Screen parent) { open(new SettingsScreen(parent, game().options)); }
    public static void connect(Screen parent, String address) { open(new ConnectScreen(parent, game(), new ServerInfo(address, address, false))); }

    // ---------- swiat ----------

    public record Cam(double x, double y, double z, float yaw, float pitch) {}

    /** Ile minelo miedzy poprzednim a nastepnym tikiem, 0..1. */
    static float partial() { return game().ticker.tickDelta; }

    /** Stopy tego, czyimi oczami patrzysz, juz wygladzone miedzy tikami. Wzgledem nich gra rysuje swiat. */
    static double[] origin() {
        var e = game().getCameraEntity();
        float k = partial();
        return new double[]{e.prevTickX + (e.x - e.prevTickX) * k, e.prevTickY + (e.y - e.prevTickY) * k, e.prevTickZ + (e.z - e.prevTickZ) * k};
    }

    public static Cam camera() {
        var e = game().getCameraEntity();
        float k = partial(), yaw = FreelookModule.yaw(e.prevYaw + (e.yaw - e.prevYaw) * k), pitch = FreelookModule.pitch(e.prevPitch + (e.pitch - e.prevPitch) * k);
        double[] o = origin();
        Vec3d v = Camera.getPosition(); // od stop do kamery, takze w widoku z tylu
        boolean front = game().options.perspective == 2;
        return new Cam(o[0] + v.x, o[1] + v.y, o[2] + v.z, front ? yaw + 180 : yaw, front ? -pitch : pitch);
    }

    /** Godzina w swiecie, w tikach. */
    public static long time() { return game().world.getTimeOfDay(); }

    /** Jasnosc takze poza suwakiem z gry. */
    public static void gamma(double v) { game().options.gamma = (float) v; }

    public static boolean inWorld() { return game().world != null && game().player != null; }
    public static String dimension() { return switch (game().world.dimension.getType()) { case -1 -> "the_nether"; case 1 -> "the_end"; default -> "overworld"; }; }
    public static String biome() { return game().world.getBiome(feet()).name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_"); }

    // ---------- na co patrzysz ----------

    public enum Aim { NOTHING, BLOCK, ENTITY }

    public static Aim aim() {
        BlockHitResult h = game().result;
        return h == null || h.type == BlockHitResult.Type.MISS ? Aim.NOTHING : h.type == BlockHitResult.Type.ENTITY ? Aim.ENTITY : Aim.BLOCK;
    }

    /** Od oczu do miejsca, na ktore patrzysz. */
    public static double aimDistance() { return game().result.pos.distanceTo(game().player.getCameraPosVec(1)); }

    public static String aimedBlock() {
        if (aim() != Aim.BLOCK) return null;
        Block b = game().world.getBlockState(game().result.getBlockPos()).getBlock();
        return b.getMaterial() == Material.AIR ? null : b.getTranslatedName();
    }

    // ---------- otoczenie ----------

    /** Ktos z listy pod TAB. */
    public record Player(UUID id, String name) {}

    public static List<Player> players() {
        List<Player> l = new ArrayList<>();
        if (game().getNetworkHandler() != null) for (PlayerListEntry p : game().getNetworkHandler().getPlayerList()) l.add(new Player(p.getProfile().getId(), p.getProfile().getName()));
        return l;
    }

    public static int ping() {
        var c = game().getNetworkHandler();
        PlayerListEntry p = c == null || game().player == null ? null : c.getPlayerListEntry(game().player.getUuid());
        return p == null ? 0 : p.getLatency();
    }

    /** Adres serwera albo null w grze jednoosobowej. */
    public static String server() { return game().isInSingleplayer() || game().getCurrentServerEntry() == null ? null : game().getCurrentServerEntry().address; }
    public static int entities() { return game().world.loadedEntities.size(); }
    /** Swiatlo tam, gdzie stoisz. */
    public static int light(boolean sky) { return game().world.getLightAtPos(sky ? LightType.SKY : LightType.BLOCK, feet()); }
    public static float rain() { return game().world.getRainGradient(1); }
    public static float thunder() { return game().world.getThunderGradient(1); }

    /** Za ile tikow wybuchnie najblizsze TNT, -1 = zadnego nie ma w tym promieniu. */
    public static int tnt(double radius) {
        int fuse = -1;
        double best = radius * radius;
        for (Object e : game().world.loadedEntities) if (e instanceof TntEntity t && t.squaredDistanceTo(game().player) < best) {
            best = t.squaredDistanceTo(game().player);
            fuse = t.fuseTimer;
        }
        return fuse;
    }

    // ---------- gracz ----------

    public static ItemStack held() { return MC.player().getMainHandItem(); }
    /** Perly i tarcze nie maja tu przerwy. */
    public static float cooldown(ItemStack s) { return 0; }
    public static String effectName(MobEffectInstance e) { return I18n.translate(e.raw().getTranslationKey()); }

    /** Skorka z serwerow Mojang. Wolac poza watkiem gry, odpowiedz przychodzi pozniej. */
    public static void skin(UUID id, Consumer<Identifier> ready) {
        CompletableFuture.supplyAsync(() -> game().getSessionService().fillProfileProperties(new GameProfile(id, null), false))
                .thenAccept(p -> MC.execute(() -> game().getSkinProvider().loadProfileSkin(p, (type, tex, info) -> { if (type == MinecraftProfileTexture.Type.SKIN) ready.accept(tex); }, false)))
                .exceptionally(e -> null);
    }
    public static Identifier defaultSkin(UUID id) { return DefaultSkinHelper.getTexture(id); }

    // ---------- rozne ----------

    /** Nazwa zapisu w grze jednoosobowej albo null. */
    public static String save() { return game().getServer() == null ? null : game().getServer().getLevelName(); }
    /** Jezyk ustawiony w grze, np. "pl_pl". */
    public static String language() { return String.valueOf(game().options.language).toLowerCase(Locale.ROOT); }
    public static int fps() { return MinecraftClient.getCurrentFps(); }
    public static void smoothCamera(boolean on) { game().options.smoothCameraEnabled = on; }
    /** Czy okno gry jest na wierzchu. */
    public static boolean active() { return Display.isActive(); }

    public static void face(GuiGraphics g, Identifier skin, int x, int y, int size) {
        g.blit(skin, x, y, 8, 8, size, size, 8, 8, 64, 64, -1);
        g.blit(skin, x, y, 40, 8, size, size, 8, 8, 64, 64, -1);
    }

    /** Dzwiek prosto do ucha, bez miejsca w swiecie. */
    private static final class Flat extends AbstractSoundInstance {
        Flat(String name, float pitch, float volume) {
            super(new Identifier(name));
            this.pitch = pitch;
            this.volume = volume;
            this.attenuationType = SoundInstance.AttenuationType.NONE;
        }
    }

    /** Dzwieki z gry pod wlasnymi nazwami. false = nie ma takiego. */
    public static boolean sound(String name, float pitch, float volume) {
        String s = switch (name) {
            case "Orb" -> "random.orb";
            case "Level Up" -> "random.levelup";
            case "Anvil" -> "random.anvil_land";
            case "Cat" -> "mob.cat.meow";
            case "Arrow" -> "random.successful_hit";
            default -> null;
        };
        if (s != null && volume > 0) game().getSoundManager().play(new Flat(s, pitch, volume));
        return s != null;
    }
}
