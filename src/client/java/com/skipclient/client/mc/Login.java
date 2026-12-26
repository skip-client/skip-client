package com.skipclient.client.mc;

import com.skipclient.client.online.Online;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.ProfileKeyPair;

import java.security.Signature;
import java.util.concurrent.TimeUnit;

/** Dowod dla serwera Skip Online, ze to Twoje konto: klucz gracza, ktory gra i tak dostaje od Mojang. Token nigdzie nie wychodzi. */
public final class Login {
    private static final Minecraft MC = Minecraft.getInstance();

    private Login() {}

    /** null = konto offline. */
    public static Online.Account account() throws Exception {
        ProfileKeyPair k = MC.getProfileKeyPairManager().prepareKeyPair().get(30, TimeUnit.SECONDS).orElse(null);
        if (k == null || MC.getUser().getProfileId() == null) return null;
        var data = k.publicKey().data();
        return new Online.Account() {
            @Override public String id() { return MC.getUser().getProfileId().toString(); }
            @Override public String name() { return MC.getUser().getName(); }
            @Override public long expires() { return data.expiresAt().toEpochMilli(); }
            @Override public byte[] key() { return data.key().getEncoded(); }
            @Override public byte[] mojangSignature() { return data.keySignature(); }

            @Override
            public byte[] sign(byte[] bytes) throws Exception {
                Signature s = Signature.getInstance("SHA256withRSA");
                s.initSign(k.privateKey());
                s.update(bytes);
                return s.sign();
            }
        };
    }
}
