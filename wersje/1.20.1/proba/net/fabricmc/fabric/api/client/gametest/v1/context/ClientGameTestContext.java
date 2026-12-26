package net.fabricmc.fabric.api.client.gametest.v1.context;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

/** Prowadzi gre z osobnego watku: to, co ma sie stac w grze, idzie na jej watek, a tutaj czekamy na tiki. */
public final class ClientGameTestContext {
    public interface Akcja { void run(Minecraft mc) throws Exception; }
    public interface Pytanie<T> { T run(Minecraft mc) throws Exception; }

    private final Minecraft mc = Minecraft.getInstance();
    private volatile long tiki = 0;
    private int swiaty = 0;

    public ClientGameTestContext() {
        ClientTickEvents.END_CLIENT_TICK.register(c -> tiki++);
        mc.options.pauseOnLostFocus = false;
        mc.options.tutorialStep = TutorialSteps.NONE;
        mc.options.onboardAccessibility = false;
        runOnClient(m -> m.setScreen(new TitleScreen())); // przy pierwszym starcie gra pyta najpierw o ulatwienia
    }

    public void runOnClient(Akcja a) {
        computeOnClient(m -> {
            a.run(m);
            return null;
        });
    }

    public <T> T computeOnClient(Pytanie<T> p) {
        try {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    return p.run(mc);
                } catch (Exception e) {
                    throw new CompletionException(e);
                }
            }, r -> mc.tell(r)).join();
        } catch (CompletionException e) {
            if (e.getCause() instanceof RuntimeException r) throw r;
            if (e.getCause() instanceof Error x) throw x;
            throw e;
        }
    }

    void czekajNa(BooleanSupplier co, String nazwa) {
        long koniec = System.currentTimeMillis() + 120_000;
        while (!computeOnClient(m -> co.getAsBoolean())) {
            if (System.currentTimeMillis() > koniec) throw new AssertionError("nie doczekalem sie: " + nazwa);
            waitTicks(5);
        }
    }

    public void waitTick() { waitTicks(1); }

    public void waitTicks(int n) {
        long do_ = tiki + n, koniec = System.currentTimeMillis() + 120_000;
        while (tiki < do_) {
            if (System.currentTimeMillis() > koniec) throw new AssertionError("gra stoi");
            try {
                Thread.sleep(5);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }
    }

    public void setScreen(Supplier<Screen> s) { runOnClient(m -> m.setScreen(s.get())); }

    public void takeScreenshot(String name) {
        runOnClient(m -> {
            File f = new File(m.gameDirectory, "screenshots/" + name + ".png");
            f.getParentFile().mkdirs();
            try (NativeImage img = Screenshot.takeScreenshot(m.getMainRenderTarget())) { img.writeToFile(f); }
        });
    }

    public final class Input {
        public void resizeWindow(int w, int h) {
            runOnClient(m -> GLFW.glfwSetWindowSize(m.getWindow().getWindow(), w, h));
            waitTicks(5);
        }

        private void klawisz(int key, int akcja) { runOnClient(m -> m.keyboardHandler.keyPress(m.getWindow().getWindow(), key, 0, akcja, 0)); }

        public void pressKey(int key) { holdKeyFor(key, 1); }

        public void holdKeyFor(int key, int ticks) {
            klawisz(key, GLFW.GLFW_PRESS);
            waitTicks(ticks);
            klawisz(key, GLFW.GLFW_RELEASE);
        }

        public void pressKey(Function<Options, KeyMapping> f) {
            InputConstants.Key k = f.apply(mc.options).getDefaultKey();
            runOnClient(m -> {
                KeyMapping.set(k, true);
                KeyMapping.click(k);
            });
            waitTicks(1);
            runOnClient(m -> KeyMapping.set(k, false));
        }
    }

    public Input getInput() { return new Input(); }

    public final class WorldBuilder {
        public TestSingleplayerContext create() {
            runOnClient(m -> {
                GameRules rules = new GameRules();
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
                rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                m.createWorldOpenFlows().createFreshLevel("proba" + swiaty++, new LevelSettings("Proba", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                        new WorldOptions(1, false, false), r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
            });
            return new TestSingleplayerContext(ClientGameTestContext.this);
        }
    }

    public WorldBuilder worldBuilder() { return new WorldBuilder(); }
}
