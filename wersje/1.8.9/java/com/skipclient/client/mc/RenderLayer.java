package com.skipclient.client.mc;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;

/** Warstwa na postaci gracza, wolana tak jak w nowej grze. */
public abstract class RenderLayer implements FeatureRenderer<AbstractClientPlayerEntity> {
    private final PlayerModel model;
    private final AvatarRenderState state = new AvatarRenderState();

    protected RenderLayer(PlayerEntityRenderer parent) { model = new PlayerModel(parent.getModel()); }

    protected PlayerModel getParentModel() { return model; }

    public abstract void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yaw, float pitch);

    @Override
    public final void render(AbstractClientPlayerEntity who, float walk, float walkSpeed, float partial, float age, float yaw, float pitch, float scale) {
        int light = who.isOnFire() ? LightTexture.FULL_BRIGHT : who.getLightmapCoordinates(partial);
        state.id = who.getEntityId();
        state.isInvisible = who.isInvisible();
        SubmitNodeCollector out = new SubmitNodeCollector();
        submit(new PoseStack(), out, light, state, yaw, pitch);
        out.flush(light);
    }

    @Override public final boolean combineTextures() { return false; }
}
