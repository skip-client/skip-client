package com.skipclient.client.mc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.sounds.SoundSource;

import java.util.function.Function;

/** Opcje gry, ktore zmieniaja moduly. null = ta wersja gry nie ma takiej opcji. */
public final class Opts {
    public interface Opt<T> {
        T get();
        void set(T value);
    }

    public static final Opt<Integer> RENDER_DISTANCE = of(Options::renderDistance), SIMULATION_DISTANCE = of(Options::simulationDistance), FPS_LIMIT = of(Options::framerateLimit),
            CLOUD_RANGE = of(Options::cloudRange), WEATHER_RADIUS = of(Options::weatherRadius), BIOME_BLEND = of(Options::biomeBlendRadius), MIPMAPS = of(Options::mipmapLevels), FOV = of(Options::fov);
    public static final Opt<Boolean> CUTOUT_LEAVES = of(Options::cutoutLeaves), TRANSPARENCY = of(Options::improvedTransparency), VIGNETTE = of(Options::vignette), VSYNC = of(Options::enableVsync),
            ENTITY_SHADOWS = of(Options::entityShadows), SMOOTH_LIGHT = of(Options::ambientOcclusion), VIEW_BOBBING = of(Options::bobView), HIDE_LIGHTNING = of(Options::hideLightningFlash);
    public static final Opt<Double> CHUNK_FADE = of(Options::chunkSectionFadeInTime), ENTITY_DISTANCE = of(Options::entityDistanceScaling), HURT_TILT = of(Options::damageTiltStrength),
            FOV_EFFECTS = of(Options::fovEffectScale), SCREEN_EFFECTS = of(Options::screenEffectScale), GAMMA = of(Options::gamma),
            MASTER_VOLUME = of(o -> o.getSoundSourceOptionInstance(SoundSource.MASTER)), MUSIC_VOLUME = of(o -> o.getSoundSourceOptionInstance(SoundSource.MUSIC));
    /** Listy do wyboru: pierwsza wartosc to najmniej (chmury), ostatnia najmniej (czasteczki, bezczynnosc). */
    public static final Opt<Enum<?>> AFK_LIMIT = list(Options::inactivityFpsLimit), PARTICLES = list(Options::particles), CLOUDS = list(Options::cloudStatus);

    private Opts() {}

    private static <T> Opt<T> of(Function<Options, OptionInstance<T>> f) {
        return new Opt<>() {
            @Override public T get() { return f.apply(Minecraft.getInstance().options).get(); }
            @Override public void set(T value) { f.apply(Minecraft.getInstance().options).set(value); }
        };
    }

    @SuppressWarnings("unchecked")
    private static <E extends Enum<E>> Opt<Enum<?>> list(Function<Options, OptionInstance<E>> f) {
        return (Opt<Enum<?>>) (Opt<?>) of(f);
    }
}
