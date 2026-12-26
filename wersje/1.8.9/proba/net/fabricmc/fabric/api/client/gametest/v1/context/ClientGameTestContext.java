package net.fabricmc.fabric.api.client.gametest.v1.context;

import com.skipclient.client.mc.KeyMapping;
import com.skipclient.client.mc.Minecraft;
import com.skipclient.client.mc.Options;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.world.level.LevelGeneratorType;
import net.minecraft.world.level.LevelInfo;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.IntBuffer;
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
    private final MinecraftClient gra = MinecraftClient.getInstance();
    private int swiaty = 0;

    public ClientGameTestContext() {
        gra.options.pauseOnLostFocus = false;
        gra.options.showInventoryAchievementHint = false;
    }

    public void runOnClient(Akcja a) {
        computeOnClient(m -> {
            a.run(m);
            return null;
        });
    }

    public <T> T computeOnClient(Pytanie<T> p) {
        try {
            CompletableFuture<T> f = new CompletableFuture<>();
            gra.submit(() -> {
                try {
                    f.complete(p.run(mc));
                } catch (Throwable e) {
                    f.completeExceptionally(e);
                }
            });
            return f.join();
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
            spij(250);
        }
    }

    private static void spij(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    public void waitTick() { waitTicks(1); }

    public void waitTicks(int n) {
        long do_ = tiki + n, koniec = System.currentTimeMillis() + 120_000;
        while (tiki < do_) {
            if (System.currentTimeMillis() > koniec) throw new AssertionError("gra stoi");
            spij(5);
        }
    }

    private static volatile int tiki = 0;

    static {
        Runnable stare = com.skipclient.client.mc.Hooks.tick;
        com.skipclient.client.mc.Hooks.tick = () -> {
            stare.run();
            tiki++;
        };
    }

    public void setScreen(Supplier<Screen> s) { runOnClient(m -> gra.setScreen(s.get())); }

    public void takeScreenshot(String name) {
        runOnClient(m -> {
            File f = new File(gra.runDirectory, "screenshots/" + name + ".png");
            f.getParentFile().mkdirs();
            Framebuffer b = gra.getFramebuffer();
            IntBuffer px = BufferUtils.createIntBuffer(b.textureWidth * b.textureHeight);
            b.beginRead();
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, px);
            b.endRead();
            BufferedImage img = new BufferedImage(b.viewportWidth, b.viewportHeight, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < b.viewportHeight; y++) for (int x = 0; x < b.viewportWidth; x++) img.setRGB(x, b.viewportHeight - 1 - y, px.get(y * b.textureWidth + x));
            ImageIO.write(img, "png", f);
        });
    }

    public final class Input {
        /** Rozmiar okna ustawia odpal.py. */
        public void resizeWindow(int w, int h) {}

        public void pressKey(int key) { holdKeyFor(key, 1); }

        public void holdKeyFor(int key, int ticks) {
            runOnClient(m -> {
                KeyBinding.setKeyPressed(key, true);
                KeyBinding.onKeyPressed(key);
            });
            waitTicks(ticks);
            runOnClient(m -> KeyBinding.setKeyPressed(key, false));
        }

        public void pressKey(Function<Options, KeyMapping> f) {
            int kod = computeOnClient(m -> f.apply(m.options()).raw().getCode());
            pressKey(kod);
        }
    }

    public Input getInput() { return new Input(); }

    public final class WorldBuilder {
        public TestSingleplayerContext create() {
            int nr = swiaty++;
            runOnClient(m -> gra.startIntegratedServer("proba" + nr, "Proba", new LevelInfo(1, LevelInfo.GameMode.CREATIVE, false, false, LevelGeneratorType.FLAT).enableCommands()));
            TestSingleplayerContext s = new TestSingleplayerContext(ClientGameTestContext.this);
            s.getClientWorld().waitForChunksRender();
            for (String r : new String[]{"doDaylightCycle", "doMobSpawning"}) s.getServer().runCommand("gamerule " + r + " false");
            return s;
        }
    }

    public WorldBuilder worldBuilder() { return new WorldBuilder(); }
}
