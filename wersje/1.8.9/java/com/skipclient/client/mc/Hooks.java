package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.GlStateManager;
import com.skipclient.client.module.impl.Combat;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

/** Miejsca, w ktorych gra wola klienta. Ta wersja nie ma gotowych zdarzen, wiec wszystko wolaja nasze mixiny. */
public final class Hooks {
    private static final Map<String, List<BooleanSupplier>> HIDDEN = new HashMap<>();
    private static final List<Consumer<Entity>> ATTACK = new ArrayList<>();
    private static final List<Consumer<String>> CHAT = new ArrayList<>();
    private static final List<Function<double[], Paint>> OUTLINE = new ArrayList<>();
    private static Consumer<GuiGraphics> under = g -> { }, over = g -> { };
    /** Wolaja je mixiny. */
    public static Runnable started = () -> { }, stopping = () -> { }, joined = () -> { }, tick = () -> { };

    /** Rysowanie w swiecie, juz przesuniete do kamery. */
    public interface Paint { void draw(Matrix4f m, VertexConsumer v); }

    private Hooks() {}

    public static void game(Runnable onStart, Runnable onStop, Runnable onJoin, Runnable onTick) {
        started = onStart;
        stopping = onStop;
        joined = onJoin;
        tick = onTick;
    }

    /** under = pod HUD-em gry, over = nad nim. */
    public static void hud(Consumer<GuiGraphics> below, Consumer<GuiGraphics> above) {
        under = below;
        over = above;
    }

    public static void drawHud(boolean below) {
        GuiGraphics g = GuiGraphics.start();
        (below ? under : over).accept(g);
        g.finish();
    }

    /** Czesc HUD-u gry, ktora mozna schowac. Chowa ja InGameHudMixin. */
    public static void hide(String part, BooleanSupplier hidden) { HIDDEN.computeIfAbsent(part, p -> new ArrayList<>()).add(hidden); }

    public static boolean hidden(String part) {
        for (BooleanSupplier b : HIDDEN.getOrDefault(part, List.of())) if (b.getAsBoolean()) return true;
        return false;
    }

    /** Twoj cios w cokolwiek zywego. */
    public static void attack(Consumer<Entity> what) { ATTACK.add(what); }

    public static void attacked(net.minecraft.entity.Entity e) {
        ATTACK.forEach(a -> a.accept(Entity.of(e)));
        // nowe serwery przysylaja dzwiek kazdego ciosu, a 1.8.9 nie ma go wcale, wiec rodzaj ciosu ustalamy sami, tak jak liczy go gra
        var me = MinecraftClient.getInstance().player;
        if (!(e instanceof net.minecraft.entity.LivingEntity l)) return;
        boolean crit = me.fallDistance > 0 && !me.onGround && !me.isClimbing() && !me.isTouchingWater() && me.vehicle == null;
        Combat.sound("entity.player.attack." + (l.timeUntilRegen > l.defaultMaxHealth / 2 ? "weak" : crit ? "crit" : me.isSprinting() ? "knockback" : "strong"), me.x, me.y, me.z);
    }

    /** Czat 1.8.9 nie mowi, czy pisze gracz, czy serwer: wszystko trafia tutaj. */
    public static void serverChat(Consumer<String> line) { CHAT.add(line); }
    public static void playerChat(Consumer<String> line) {}
    public static void chat(String line) { CHAT.forEach(c -> c.accept(line)); }

    /** Obrys bloku w swiecie: najmniejsze x, y, z i najwieksze x, y, z. null = blok bez ksztaltu. */
    private static double[] box(BlockPos pos) {
        var world = MinecraftClient.getInstance().world;
        Block block = world.getBlockState(pos).getBlock();
        if (block.getMaterial() == Material.AIR) return null;
        block.setBoundingBox(world, pos);
        Box b = block.getSelectionBox(world, pos);
        return b == null ? null : new double[]{b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ};
    }

    /** Ramka bloku, na ktory patrzysz. null = zostaje zwykla. */
    public static void outline(Function<double[], Paint> what) { OUTLINE.add(what); }

    /** true = narysowana nasza, gra ma juz nie rysowac swojej. */
    public static boolean drawOutline(BlockPos pos) {
        double[] box = box(pos);
        if (box == null) return false;
        for (Function<double[], Paint> f : OUTLINE) {
            Paint p = f.apply(box);
            if (p == null) continue;
            Game.Cam cam = Game.camera();
            double[] o = Game.origin();
            RenderType.BOXES.on();
            GlStateManager.disableCull();
            GlStateManager.depthMask(false);
            Matrix4f m = new Matrix4f().translation((float) (cam.x() - o[0]), (float) (cam.y() - o[1]), (float) (cam.z() - o[2]));
            SubmitNodeCollector.draw(RenderType.BOXES, v -> p.draw(m, v));
            GlStateManager.enableCull();
            RenderType.off();
            return true;
        }
        return false;
    }

    /** Warstwe kosmetykow doklada PlayerEntityRendererMixin. */
    public static void cosmetics() {}
}
