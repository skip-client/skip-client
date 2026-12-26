package com.skipclient.client.mc;

import com.skipclient.client.online.Online;
import com.skipclient.client.util.Json;
import com.skipclient.client.util.Net;

import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;

/**
 * Dowod dla serwera Skip Online, ze to Twoje konto: klucz gracza od Mojang. Nowe wersje gry pobieraja go same, a 1.8.9 jeszcze o nim nie wie,
 * wiec prosimy o niego tak samo jak one. Token trafia tylko do Mojang, do Skip Online idzie sam podpis.
 */
public final class Login {
    private Login() {}

    private static byte[] pem(String s) { return Base64.getMimeDecoder().decode(s.replaceAll("-----[A-Z ]+-----", "")); }

    /** null = konto offline. */
    public static Online.Account account() throws Exception {
        User me = Minecraft.getInstance().getUser();
        String token = me.raw().getAccessToken();
        if (token == null || token.length() < 20) return null;
        Net.Answer a = Net.post("https://api.minecraftservices.com/player/certificates", "", token);
        if (a.code() == 401 || a.code() == 403) return null;
        if (a.code() != 200) throw new java.io.IOException("HTTP " + a.code());
        var all = Json.object(a.body());
        Object pair = all.get("keyPair");
        long until = Instant.parse(Json.str(all, "expiresAt")).toEpochMilli();
        byte[] key = pem(Json.str(pair, "publicKey")), signature = Base64.getDecoder().decode(Json.str(all, "publicKeySignatureV2"));
        PrivateKey secret = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pem(Json.str(pair, "privateKey"))));
        return new Online.Account() {
            @Override public String id() { return me.getProfileId().toString(); }
            @Override public String name() { return me.getName(); }
            @Override public long expires() { return until; }
            @Override public byte[] key() { return key; }
            @Override public byte[] mojangSignature() { return signature; }

            @Override
            public byte[] sign(byte[] bytes) throws Exception {
                Signature s = Signature.getInstance("SHA256withRSA");
                s.initSign(secret);
                s.update(bytes);
                return s.sign();
            }
        };
    }
}
