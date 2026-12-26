package net.fabricmc.fabric.api.client.gametest.v1.context;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;

public final class TestSingleplayerContext implements AutoCloseable {
    public final class World {
        public void waitForChunksRender() {
            c.czekajNa(() -> Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null, "swiat");
            c.waitTicks(60);
        }
    }

    public final class Server {
        public void runCommand(String command) {
            var s = Minecraft.getInstance().getSingleplayerServer();
            s.submit(() -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), command)).join();
        }
    }

    private final ClientGameTestContext c;

    TestSingleplayerContext(ClientGameTestContext c) { this.c = c; }

    public World getClientWorld() { return new World(); }
    public Server getServer() { return new Server(); }

    @Override
    public void close() {
        c.runOnClient(mc -> {
            mc.level.disconnect();
            mc.clearLevel();
            mc.setScreen(new TitleScreen());
        });
        c.waitTicks(10);
    }
}
