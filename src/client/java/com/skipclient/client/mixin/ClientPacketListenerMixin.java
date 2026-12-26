package com.skipclient.client.mixin;

import com.skipclient.client.module.impl.Combat;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tylko odczyt tego, co serwer i tak przysyla: dzwiek ciosu, smierc i pekniety totem. Nic nie jest wysylane. */
@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {
    @Inject(method = "handleSoundEvent", require = 0, at = @At("HEAD"), cancellable = true)
    private void skip$sound(ClientboundSoundPacket packet, CallbackInfo ci) {
        if (Combat.sound(packet)) ci.cancel();
    }

    @Inject(method = "handleEntityEvent", require = 0, at = @At("HEAD"), cancellable = true)
    private void skip$event(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        if (Combat.entityEvent(packet)) ci.cancel();
    }
}
