package com.skipclient.client.mc;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;

/** Warstwa na postaci gracza, wolana tak jak w nowej grze. */
public abstract class RenderLayer extends net.minecraft.client.renderer.entity.layers.RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final AvatarRenderState state = new AvatarRenderState();

    protected RenderLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    public abstract void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yaw, float pitch);

    @Override
    public final void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer who, float walk, float walkSpeed, float partial, float age, float yaw, float pitch) {
        state.id = who.getId();
        state.isInvisible = who.isInvisible();
        submit(pose, new SubmitNodeCollector(buffers), light, state, yaw, pitch);
    }
}
