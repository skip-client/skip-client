package com.skipclient.client.forge;

import net.minecraftforge.fml.common.Mod;

/** Wpis na liscie modow w Forge. Wlacza nas MinecraftClientMixin, bo klawisze musza byc gotowe, zanim gra wczyta swoje ustawienia. */
@Mod(modid = "skip-client", name = "Skip Client", version = Loader.VERSION, acceptedMinecraftVersions = "[1.8.9]", acceptableRemoteVersions = "*", clientSideOnly = true)
public class SkipForge {}
