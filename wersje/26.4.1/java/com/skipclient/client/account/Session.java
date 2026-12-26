package com.skipclient.client.account;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.services.MinecraftServicesDiscoveryService;
import com.mojang.authlib.services.ProfileResult;
import com.skipclient.client.mixin.MinecraftAccessor;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.gui.screens.social.RemoteFriendListUpdateHandler;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Podmienia konto w dzialajacej grze. To, z czym gra wystartowala, zostaje odlozone na bok i wraca bez zmian. */
final class Session {
    private record Kept(User user, UserApiService api, PlayerSocialManager social, ProfileKeyPairManager keys, ReportingContext reports, CompletableFuture<ProfileResult> profile) {}

    private static final Minecraft MC = Minecraft.getInstance();
    private static Kept original;

    private Session() {}

    static User original() { return original == null ? MC.getUser() : original.user; }

    /** Bez tokenu (null) konto jest offline. */
    static void use(String name, UUID id, String token) {
        MinecraftAccessor a = (MinecraftAccessor) MC;
        if (original == null) original = new Kept(MC.getUser(), a.skip$userApi(), MC.getPlayerSocialManager(), MC.getProfileKeyPairManager(), MC.getReportingContext(), a.skip$profile());
        User user = new User(name, id, token == null ? "" : token, Optional.empty(), Optional.empty());
        var service = MinecraftServicesDiscoveryService.create(MC.getProxy(), SharedConstants.getCurrentVersion().name());
        UserApiService api = token == null ? UserApiService.OFFLINE : service.createUserApiService(token);
        var friends = service.createFriendsService(token == null ? "" : token);
        set(new Kept(user, api, new PlayerSocialManager(MC, api, friends, new RemoteFriendListUpdateHandler(friends, MC)), token == null ? ProfileKeyPairManager.EMPTY_KEY_MANAGER : ProfileKeyPairManager.create(api, user, MC.gameDirectory.toPath()),
                ReportingContext.create(ReportEnvironment.local(), api),
                token == null ? CompletableFuture.completedFuture(null) : CompletableFuture.supplyAsync(() -> MC.services().sessionService().fetchProfile(id, true))));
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
        a.skip$profile(k.profile);
    }
}
