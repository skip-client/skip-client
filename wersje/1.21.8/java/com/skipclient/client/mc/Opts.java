package com.skipclient.client.mc;

import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.sounds.SoundSource;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** Opcje gry, ktore zmieniaja moduly. null = ta wersja gry nie ma takiej opcji. */
public final class Opts {
    public interface Opt<T> {
        T get();
        void set(T value);
    }

    /** Opcje, ktorych ta gra nie ma w menu, a da sie je dorobic. Czytaja je mixiny. */
    public static int weatherRadius = 0;
    public static boolean vignette = true, cutoutLeaves = true;

    public static final Opt<Integer> RENDER_DISTANCE = of(Options::renderDistance), SIMULATION_DISTANCE = of(Options::simulationDistance), FPS_LIMIT = of(Options::framerateLimit),
            CLOUD_RANGE = of(Options::cloudRange), WEATHER_RADIUS = own(() -> weatherRadius, v -> weatherRadius = v), BIOME_BLEND = of(Options::biomeBlendRadius), MIPMAPS = of(Options::mipmapLevels), FOV = of(Options::fov);
    public static final Opt<Boolean> CUTOUT_LEAVES = own(() -> cutoutLeaves, v -> {
                cutoutLeaves = v;
                Minecraft mc = Minecraft.getInstance();
                if (mc.levelRenderer != null) mc.levelRenderer.allChanged();
            }), TRANSPARENCY = own(() -> o().graphicsMode().get() == GraphicsStatus.FABULOUS, v -> {
                if (v || o().graphicsMode().get() == GraphicsStatus.FABULOUS) o().graphicsMode().set(v ? GraphicsStatus.FABULOUS : GraphicsStatus.FANCY);
            }), VIGNETTE = own(() -> vignette, v -> vignette = v), VSYNC = of(Options::enableVsync),
            ENTITY_SHADOWS = of(Options::entityShadows), SMOOTH_LIGHT = of(Options::ambientOcclusion), VIEW_BOBBING = of(Options::bobView), HIDE_LIGHTNING = of(Options::hideLightningFlash);
    public static final Opt<Double> CHUNK_FADE = null, ENTITY_DISTANCE = of(Options::entityDistanceScaling), HURT_TILT = of(Options::damageTiltStrength),
            FOV_EFFECTS = of(Options::fovEffectScale), SCREEN_EFFECTS = of(Options::screenEffectScale), GAMMA = of(Options::gamma),
            MASTER_VOLUME = of(o -> o.getSoundSourceOptionInstance(SoundSource.MASTER)), MUSIC_VOLUME = of(o -> o.getSoundSourceOptionInstance(SoundSource.MUSIC));
    /** Listy do wyboru: pierwsza wartosc to najmniej (chmury), ostatnia najmniej (czasteczki, bezczynnosc). */
    public static final Opt<Enum<?>> AFK_LIMIT = list(Options::inactivityFpsLimit), PARTICLES = list(Options::particles), CLOUDS = list(Options::cloudStatus);

    private Opts() {}

    private static Options o() { return Minecraft.getInstance().options; }

    private static <T> Opt<T> own(Supplier<T> get, Consumer<T> set) {
        return new Opt<>() {
            @Override public T get() { return get.get(); }
            @Override public void set(T value) { set.accept(value); }
        };
    }

    private static <T> Opt<T> of(Function<Options, OptionInstance<T>> f) { return own(() -> f.apply(o()).get(), v -> f.apply(o()).set(v)); }

    @SuppressWarnings("unchecked")
    private static <E extends Enum<E>> Opt<Enum<?>> list(Function<Options, OptionInstance<E>> f) { return (Opt<Enum<?>>) (Opt<?>) of(f); }
}
