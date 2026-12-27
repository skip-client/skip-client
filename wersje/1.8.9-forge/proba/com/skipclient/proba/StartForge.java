package com.skipclient.proba;

import net.minecraftforge.fml.common.Mod;

/** Forge nie zna wejsc z fabric.mod.json, wiec Start odpala sie z klasy moda. */
@Mod(modid = "skip-client-proba", name = "Skip Client: proba", version = "1", clientSideOnly = true)
public class StartForge {
    public StartForge() { new Start().onInitializeClient(); }
}
