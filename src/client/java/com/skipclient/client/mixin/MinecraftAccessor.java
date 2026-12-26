package com.skipclient.client.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.CompletableFuture;

/** Pola z kontem gracza, dla menedzera kont. */
@Mixin(Minecraft.class)
public interface MinecraftAccessor {
    @Accessor("userApiService") UserApiService skip$userApi();
    @Accessor("profileFuture") CompletableFuture<ProfileResult> skip$profile();

    @Mutable @Accessor("user") void skip$user(User user);
    @Mutable @Accessor("userApiService") void skip$userApi(UserApiService api);
    @Mutable @Accessor("playerSocialManager") void skip$social(PlayerSocialManager social);
    @Mutable @Accessor("profileKeyPairManager") void skip$keys(ProfileKeyPairManager keys);
    @Mutable @Accessor("reportingContext") void skip$reports(ReportingContext reports);
    @Mutable @Accessor("profileFuture") void skip$profile(CompletableFuture<ProfileResult> profile);
}
