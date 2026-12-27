package com.skipclient.client.mc;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;

/** Warstwa na postaci gracza, wolana tak jak w nowej grze. */
public abstract class RenderLayer extends net.minecraft.client.renderer.entity.layers.RenderLayer<PlayerRenderState, PlayerModel> {
    protected RenderLayer(RenderLayerParent<PlayerRenderState, PlayerModel> parent) { super(parent); }

    public abstract void submit(PoseStack pose, SubmitNodeCollector out, int light, PlayerRenderState state, float yaw, float pitch);

    @Override
    public final void render(PoseStack pose, MultiBufferSource buffers, int light, PlayerRenderState state, float yaw, float pitch) {
        submit(pose, new SubmitNodeCollector(buffers), light, state, yaw, pitch);
    }
}
