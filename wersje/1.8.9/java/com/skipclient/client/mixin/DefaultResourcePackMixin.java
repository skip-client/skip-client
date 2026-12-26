package com.skipclient.client.mixin;

import net.minecraft.resource.DefaultResourcePack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashSet;
import java.util.Set;

/** Obrazki i napisy z tego jara. Gra szuka plikow tylko w swoich folderach, wiec dopisujemy jej nasz. */
@Mixin(DefaultResourcePack.class)
public class DefaultResourcePackMixin {
    @Inject(method = "getNamespaces", at = @At("RETURN"), cancellable = true)
    private void skip$ours(CallbackInfoReturnable<Set<String>> cir) {
        Set<String> all = new HashSet<>(cir.getReturnValue());
        all.add("skip-client");
        cir.setReturnValue(all);
    }
}
