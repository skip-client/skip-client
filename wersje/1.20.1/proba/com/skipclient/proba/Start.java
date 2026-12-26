package com.skipclient.proba;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Puszcza Probe w osobnym watku, gdy gra juz stoi, a na koniec zamyka gre. */
public class Start implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
            Thread t = new Thread(() -> {
                try {
                    Thread.sleep(3000);
                    while (mc.getOverlay() != null) Thread.sleep(200);
                    new Proba().runTest(new ClientGameTestContext());
                } catch (Throwable e) {
                    System.out.println("[proba] PADLA: " + e);
                    e.printStackTrace();
                }
                mc.tell(mc::stop);
            }, "proba");
            t.setDaemon(true);
            t.start();
        });
    }
}
