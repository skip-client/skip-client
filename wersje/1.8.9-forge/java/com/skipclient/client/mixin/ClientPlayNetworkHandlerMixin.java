package com.skipclient.client.mixin;

import com.skipclient.client.mc.Hooks;
import com.skipclient.client.module.impl.Combat;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.ChatMessageS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.GameJoinS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pierwsze wywolanie kazdego z tych miejsc jest poza watkiem gry i konczy sie wyjatkiem, wiec wstrzykujemy sie dopiero dalej. */
@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {
    @Inject(method = "onGameJoin", at = @At("RETURN"))
    private void skip$joined(GameJoinS2CPacket packet, CallbackInfo ci) { Hooks.joined.run(); }

    @Inject(method = "onChatMessage", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;getChatHud()Lnet/minecraft/client/gui/hud/ChatHud;"))
    private void skip$chat(ChatMessageS2CPacket packet, CallbackInfo ci) { Hooks.chat(packet.getMessage().asUnformattedString()); }

    @Inject(method = "onEntityStatus", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;handleStatus(B)V"))
    private void skip$event(EntityStatusS2CPacket packet, CallbackInfo ci) {
        Entity entity = packet.getEntity(MinecraftClient.getInstance().world);
        if (entity != null) Combat.entityEvent(com.skipclient.client.mc.Entity.of(entity), packet.getStatus());
    }
}
