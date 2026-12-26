package com.skipclient.client.mixin;

import com.skipclient.client.mc.Keys;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/** Nasze klawisze na liscie w Opcje > Sterowanie, jeszcze przed wczytaniem options.txt. */
@Mixin(GameOptions.class)
public class GameOptionsMixin {
    @Inject(method = "load", at = @At("HEAD"))
    private void skip$keys(CallbackInfo ci) {
        GameOptions o = (GameOptions) (Object) this;
        for (KeyBinding k : Keys.ALL) {
            if (o.allKeys == null || Arrays.asList(o.allKeys).contains(k)) continue;
            KeyBinding[] all = Arrays.copyOf(o.allKeys, o.allKeys.length + 1);
            all[all.length - 1] = k;
            o.allKeys = all;
        }
    }
}
