package com.skipclient.client.account;

import com.mojang.authlib.exceptions.AuthenticationException;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import com.skipclient.client.mixin.MinecraftAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;

import java.util.Optional;
import java.util.UUID;

/** Podmienia konto w dzialajacej grze. To, z czym gra wystartowala, zostaje odlozone na bok i wraca bez zmian. */
final class Session {
    private record Kept(User user, UserApiService api, PlayerSocialManager social, ProfileKeyPairManager keys, ReportingContext reports) {}

    private static final Minecraft MC = Minecraft.getInstance();
    private static Kept original;

    private Session() {}

    static User original() { return original == null ? MC.getUser() : original.user; }

    /** Bez tokenu (null) konto jest offline. */
    static void use(String name, UUID id, String token) {
        MinecraftAccessor a = (MinecraftAccessor) MC;
        if (original == null) original = new Kept(MC.getUser(), a.skip$userApi(), MC.getPlayerSocialManager(), MC.getProfileKeyPairManager(), MC.getReportingContext());
        User user = new User(name, id.toString().replace("-", ""), token == null ? "" : token, Optional.empty(), Optional.empty(), token == null ? User.Type.LEGACY : User.Type.MSA);
        UserApiService api = UserApiService.OFFLINE;
        if (token != null) try {
            api = new YggdrasilAuthenticationService(MC.getProxy()).createUserApiService(token);
        } catch (AuthenticationException e) {
            System.out.println("[Skip Client] " + e);
        }
        set(new Kept(user, api, new PlayerSocialManager(MC, api), token == null ? ProfileKeyPairManager.EMPTY_KEY_MANAGER : ProfileKeyPairManager.create(api, user, MC.gameDirectory.toPath()),
                ReportingContext.create(ReportEnvironment.local(), api)));
    }

    static void restore() {
        if (original != null) set(original);
        original = null;
    }

    private static void set(Kept k) {
        MinecraftAccessor a = (MinecraftAccessor) MC;
        a.skip$user(k.user);
        a.skip$userApi(k.api);
        a.skip$social(k.social);
        a.skip$keys(k.keys);
        a.skip$reports(k.reports);
    }
}
