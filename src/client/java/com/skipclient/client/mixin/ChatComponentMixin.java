package com.skipclient.client.mixin;

import com.skipclient.client.module.impl.Extras;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Godzina przy wiadomosciach. */
@Mixin(ChatComponent.class)
public class ChatComponentMixin {
    @ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
            require = 0, at = @At("HEAD"), argsOnly = true)
    private Component skip$time(Component message) {
        String time = Extras.chatTime();
        return time == null || message == null ? message : Component.empty().append(Component.literal(time + " ").withStyle(s -> s.withColor(Extras.chatTimeColor()))).append(message);
    }
}
