package com.skipclient.client.mc;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.sound.SoundCategory;
import org.lwjgl.opengl.Display;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** Opcje gry, ktore zmieniaja moduly. null = ta wersja gry nie ma takiej opcji. */
public final class Opts {
    public interface Opt<T> {
        T get();
        void set(T value);
    }

    public enum Particles { ALL, DECREASED, MINIMAL }
    public enum Clouds { OFF, FAST, FANCY }

    /** Opcje, ktorych ta gra nie ma w menu, a da sie je dorobic. Czytaja je mixiny. */
    public static int weatherRadius = 10, biomeBlend = 1;
    public static boolean vignette = true, cutoutLeaves = true, hideLightning = false;
    public static double entityDistance = 1, hurtTilt = 1, fovEffects = 1, screenEffects = 1;
    private static int smooth = 2;

    public static final Opt<Integer> RENDER_DISTANCE = own(() -> o().viewDistance, v -> o().viewDistance = v), SIMULATION_DISTANCE = null, FPS_LIMIT = own(() -> o().maxFramerate, v -> o().maxFramerate = v),
            CLOUD_RANGE = null, WEATHER_RADIUS = own(() -> weatherRadius, v -> weatherRadius = v), BIOME_BLEND = own(() -> biomeBlend, v -> { biomeBlend = v; chunks(); }),
            MIPMAPS = own(() -> o().mipmapLevels, v -> { if (v != o().mipmapLevels) o().setValue(GameOptions.Option.MIPMAP_LEVELS, v); }), FOV = own(() -> Math.round(o().fov), v -> o().fov = v);
    public static final Opt<Boolean> CUTOUT_LEAVES = own(() -> cutoutLeaves, v -> { cutoutLeaves = v; chunks(); }), TRANSPARENCY = null, VIGNETTE = own(() -> vignette, v -> vignette = v),
            VSYNC = own(() -> o().vsync, v -> Display.setVSyncEnabled(o().vsync = v)), ENTITY_SHADOWS = own(() -> o().entityShadows, v -> o().entityShadows = v),
            SMOOTH_LIGHT = own(() -> o().ao > 0, v -> {
                if (o().ao > 0) smooth = o().ao;
                o().ao = v ? smooth : 0;
                chunks();
            }), VIEW_BOBBING = own(() -> o().bobView, v -> o().bobView = v), HIDE_LIGHTNING = own(() -> hideLightning, v -> hideLightning = v);
    public static final Opt<Double> CHUNK_FADE = null, ENTITY_DISTANCE = own(() -> entityDistance, v -> entityDistance = v), HURT_TILT = own(() -> hurtTilt, v -> hurtTilt = v),
            FOV_EFFECTS = own(() -> fovEffects, v -> fovEffects = v), SCREEN_EFFECTS = own(() -> screenEffects, v -> screenEffects = v), GAMMA = own(() -> (double) o().gamma, v -> o().gamma = v.floatValue()),
            MASTER_VOLUME = volume(SoundCategory.MASTER), MUSIC_VOLUME = volume(SoundCategory.MUSIC);
    /** Listy do wyboru: pierwsza wartosc to najmniej (chmury), ostatnia najmniej (czasteczki, bezczynnosc). */
    public static final Opt<Enum<?>> AFK_LIMIT = null, PARTICLES = own(() -> Particles.values()[Math.max(0, Math.min(2, o().particle))], v -> o().particle = v.ordinal()),
            CLOUDS = own(() -> Clouds.values()[Math.max(0, Math.min(2, o().cloudMode))], v -> o().cloudMode = v.ordinal());

    private Opts() {}

    private static GameOptions o() { return MinecraftClient.getInstance().options; }

    /** Swiat od nowa: liscie i swiatlo sa zapisane w gotowych chunkach. */
    private static void chunks() {
        MinecraftClient g = MinecraftClient.getInstance();
        if (g.worldRenderer != null && g.world != null) g.worldRenderer.reload();
    }

    private static Opt<Double> volume(SoundCategory c) { return own(() -> (double) o().getSoundVolume(c), v -> o().setSoundVolume(c, v.floatValue())); }

    private static <T> Opt<T> own(Supplier<T> get, Consumer<T> set) {
        return new Opt<>() {
            @Override public T get() { return get.get(); }
            @Override public void set(T value) { set.accept(value); }
        };
    }
}
