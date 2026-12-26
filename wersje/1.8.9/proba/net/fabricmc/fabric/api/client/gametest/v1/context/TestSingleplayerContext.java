package net.fabricmc.fabric.api.client.gametest.v1.context;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.entity.player.ServerPlayerEntity;

import java.util.concurrent.CompletableFuture;

public final class TestSingleplayerContext implements AutoCloseable {
    public final class World {
        public void waitForChunksRender() {
            c.czekajNa(() -> MinecraftClient.getInstance().player != null && MinecraftClient.getInstance().currentScreen == null, "swiat");
            c.waitTicks(60);
        }
    }

    /** Proba pisze polecenia po nowemu, wiec tu zamieniamy je na te z 1.8. null = w 1.8 nie ma takiej rzeczy. */
    private static String dawniej(String p) {
        String s = p.replace("zombie", "Zombie").replace("!player", "!Player").replace("time set noon", "time set 6000").replace("-60", "4").replace("NoAI:1b", "NoAI:1").replace("netherite", "diamond");
        if (s.contains("totem") || s.startsWith("damage ") || s.startsWith("execute in ")) return null;
        if (s.startsWith("item replace entity")) {
            String[] w = s.split(" "); // item replace entity @a weapon.mainhand with diamond_sword 16
            if (w[4].equals("weapon.offhand") || w[6].equals("air")) return null;
            return "replaceitem entity @a slot." + w[4].replace("weapon.mainhand", "hotbar.0") + " " + w[6] + (w.length > 7 ? " " + w[7] : "");
        }
        if (s.equals("effect clear @a")) return "effect @a clear";
        if (s.startsWith("effect give ")) return s.replace("effect give ", "effect ");
        if (s.equals("clear @a armor")) return "clear @a";
        return s;
    }

    public final class Server {
        public void runCommand(String command) {
            var s = MinecraftClient.getInstance().getServer();
            String p = dawniej(command);
            CompletableFuture<Void> f = new CompletableFuture<>();
            s.submit(() -> {
                try {
                    // bez portalu gra umie przeniesc tylko do Endu
                    if (command.startsWith("execute in minecraft:the_nether")) for (Object g : s.getPlayerManager().getPlayers().toArray()) s.getPlayerManager().teleportToDimension((ServerPlayerEntity) g, 1);
                    if (p != null && s.getCommandManager().execute(s, p) == 0) System.out.println("[proba] nie wyszlo: " + p);
                } finally {
                    f.complete(null);
                }
            });
            f.join();
        }
    }

    private final ClientGameTestContext c;

    TestSingleplayerContext(ClientGameTestContext c) { this.c = c; }

    public World getClientWorld() { return new World(); }
    public Server getServer() { return new Server(); }

    @Override
    public void close() {
        c.runOnClient(mc -> {
            MinecraftClient g = MinecraftClient.getInstance();
            g.world.disconnect();
            g.connect(null);
            g.setScreen(new TitleScreen());
        });
        c.waitTicks(10);
    }
}
