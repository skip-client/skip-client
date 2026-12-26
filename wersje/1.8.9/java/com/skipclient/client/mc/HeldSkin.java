package com.skipclient.client.mc;

import com.mojang.blaze3d.platform.GlStateManager;
import com.skipclient.client.cosmetic.Look;
import com.skipclient.client.cosmetic.Weapons;
import com.skipclient.client.module.impl.Effects;
import com.skipclient.client.module.impl.ViewModelModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.model.json.ModelTransformation;
import net.minecraft.util.math.BlockPos;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;

import java.nio.FloatBuffer;

/** Bron i reka w 1.8.9. Ta gra trzyma przedmiot inaczej niz nowe, wiec najpierw przeliczamy jej uklad na nowy, a dalej idzie juz wspolny kod. */
public final class HeldSkin {
    private static final FloatBuffer BUFFER = BufferUtils.createFloatBuffer(16);
    /** Ustawienia miecza z plikow gry: przesuniecie, obrot i skala w 1.8.9 (na koncu gra dzieli wszystko przez 2) oraz te z nowych wersji. */
    private static final Matrix4f FIRST = place(0, 4, 2, -135, 25, 1.7f).scale(0.5f).mul(place(1.13f, 3.2f, 1.13f, -90, 25, 0.68f).invert());
    private static final Matrix4f THIRD = place(0, 1.25f, -3.5f, 90, -35, 0.85f).scale(0.5f).mul(place(0, 4, 0.5f, -90, 55, 0.85f).invert());

    private HeldSkin() {}

    private static Matrix4f place(float x, float y, float z, float turnY, float turnZ, float scale) {
        return new Matrix4f().translate(x / 16, y / 16, z / 16).rotateY((float) Math.toRadians(turnY)).rotateZ((float) Math.toRadians(turnZ)).scale(scale);
    }

    private static void apply(Matrix4f m) {
        BUFFER.clear();
        m.get(BUFFER);
        GlStateManager.multiMatrix(BUFFER);
    }

    /** true = narysowana skorka, gra ma nie rysowac przedmiotu. */
    public static boolean draw(net.minecraft.entity.LivingEntity who, net.minecraft.item.ItemStack stack, ModelTransformation.Mode mode) {
        boolean first = mode == ModelTransformation.Mode.FIRST_PERSON;
        if (stack == null || !(who instanceof AbstractClientPlayerEntity) || !first && mode != ModelTransformation.Mode.THIRD_PERSON) return false;
        int light = first ? who.world.getLight(new BlockPos(who.x, who.y + who.getEyeHeight(), who.z), 0) : who.isOnFire() ? LightTexture.FULL_BRIGHT : who.getLightmapCoordinates(Game.partial());
        PoseStack pose = new PoseStack();
        pose.last().pose().scale(2).mul(first ? FIRST : THIRD); // plaskie przedmioty gra powieksza dwa razy
        SubmitNodeCollector out = new SubmitNodeCollector();
        if (!Weapons.drawHeld(first ? Look.MINE : Look.of(who.getEntityId()), pose, out, light, new ItemStack(stack), first, false)) return false;
        out.flush(light);
        return true;
    }

    /** Hand Animations i Attack Animation, zanim gra ustawi reke po swojemu. */
    public static void move(net.minecraft.item.ItemStack held) {
        PoseStack p = new PoseStack();
        ItemStack s = new ItemStack(held);
        ViewModelModule.apply(p, InteractionHand.MAIN_HAND, s.isEmpty());
        Effects.hand(p, InteractionHand.MAIN_HAND, 0, s);
        apply(p.last().pose());
    }
}
