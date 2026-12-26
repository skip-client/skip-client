package net.fabricmc.fabric.api.client.gametest.v1;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Fabric ma takie proby dopiero od nowszych wersji gry. Tu tyle samo, ile uzywa Proba.java. */
public interface FabricClientGameTest { void runTest(ClientGameTestContext context); }
