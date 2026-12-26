package com.skipclient.client.mc;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.skipclient.client.cosmetic.CosmeticsLayer;
import com.skipclient.client.util.Tex;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

/** Miejsca, w ktorych gra wola klienta. */
public final class Hooks {
    private static final Map<String, Identifier> PARTS = Map.of(
            "Crosshair", VanillaHudElements.CROSSHAIR,
            "Hide Scoreboard", VanillaHudElements.SCOREBOARD,
            "Hide Boss Bar", VanillaHudElements.BOSS_BAR,
            "Hide Effects", VanillaHudElements.STATUS_EFFECTS,
            "Hide Item Name", VanillaHudElements.HELD_ITEM_TOOLTIP,
            "Hide Titles", VanillaHudElements.TITLE_AND_SUBTITLE,
            "Hide Action Bar", VanillaHudElements.OVERLAY_MESSAGE,
            "Hide Hotbar", VanillaHudElements.HOTBAR,
            "Hide Pumpkin And Portal", VanillaHudElements.MISC_OVERLAYS);

    /** Rysowanie w swiecie, juz przesuniete do kamery. */
    public interface Paint { void draw(Matrix4f m, VertexConsumer v); }

    private Hooks() {}

    public static void game(Runnable started, Runnable stopping, Runnable joined, Runnable tick) {
        ClientLifecycleEvents.CLIENT_STARTED.register(c -> started.run());
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> stopping.run());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, c) -> c.execute(joined));
        ClientTickEvents.END_CLIENT_TICK.register(c -> tick.run());
    }

    /** under = pod HUD-em gry, over = nad nim. */
    public static void hud(Consumer<GuiGraphics> under, Consumer<GuiGraphics> over) {
        HudElementRegistry.addFirst(Tex.id("ambient"), (g, tick) -> under.accept(g));
        HudRenderCallback.EVENT.register((g, tick) -> over.accept(g));
    }

    /** Czesc HUD-u gry, ktora mozna schowac. */
    public static void hide(String part, BooleanSupplier hidden) {
        HudElementRegistry.replaceElement(PARTS.get(part), old -> (g, tick) -> {
            if (!hidden.getAsBoolean()) old.render(g, tick);
        });
    }

    /** Twoj cios w cokolwiek zywego. */
    public static void attack(Consumer<Entity> what) {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClientSide() && player == Minecraft.getInstance().player) what.accept(entity);
            return InteractionResult.PASS;
        });
    }

    public static void serverChat(Consumer<String> line) {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> { if (!overlay) line.accept(message.getString()); });
    }

    public static void playerChat(Consumer<String> line) {
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> line.accept(message.getString()));
    }

    /** Obrys bloku w swiecie: najmniejsze x, y, z i najwieksze x, y, z. null = blok bez ksztaltu. */
    private static double[] box(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        var shape = level.getBlockState(pos).getShape(level, pos);
        if (shape.isEmpty()) return null;
        var b = shape.bounds();
        return new double[]{pos.getX() + b.minX, pos.getY() + b.minY, pos.getZ() + b.minZ, pos.getX() + b.maxX, pos.getY() + b.maxY, pos.getZ() + b.maxZ};
    }

    /** Ramka bloku, na ktory patrzysz. null = zostaje zwykla. */
    public static void outline(Function<double[], Paint> what) {
        WorldRenderEvents.BEFORE_BLOCK_OUTLINE.register((ctx, state) -> {
            if (ctx.matrices() == null || ctx.consumers() == null) return true;
            double[] box = box(state.pos());
            Paint p = box == null ? null : what.apply(box);
            if (p != null) p.draw(ctx.matrices().last().pose(), ctx.consumers().getBuffer(RenderTypes.debugFilledBox()));
            return p == null;
        });
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void cosmetics() {
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer) helper.register(new CosmeticsLayer((AvatarRenderer) renderer));
        });
    }
}
