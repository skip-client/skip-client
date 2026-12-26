package com.skipclient.client.mixin;

import com.skipclient.client.online.Names;
import com.skipclient.client.online.Online;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ikona przed nickiem nad glowa. */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {
    @Inject(method = "getNameTag", require = 0, at = @At("RETURN"), cancellable = true)
    private void skip$icon(Entity entity, CallbackInfoReturnable<Component> cir) {
        if (Online.aboveHead() && cir.getReturnValue() != null && entity instanceof AbstractClientPlayer p) {
            cir.setReturnValue(Names.with(cir.getReturnValue(), p.getUUID(), p.getName().getString()));
        }
    }
}
