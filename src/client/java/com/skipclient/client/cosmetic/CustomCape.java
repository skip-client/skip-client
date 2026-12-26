package com.skipclient.client.cosmetic;

import com.skipclient.client.util.Files2;
import com.skipclient.client.util.Tex;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.Locale;

/** Peleryna z pierwszego obrazka w .minecraft/skip-client/cape. */
class CustomCape {
    private static final Identifier ID = Tex.id("dynamic/cape");
    private static boolean asked = false;
    private static volatile boolean ready = false;

    static File dir() { return Files2.dir("cape"); }

    static void reload() { asked = false; }

    static Identifier get() {
        if (!asked) {
            asked = true;
            Tex.IO.execute(() -> {
                File[] f = dir().listFiles((d, n) -> n.toLowerCase(Locale.ROOT).matches(".*\\.(png|jpe?g)"));
                if (f == null || f.length == 0) return;
                Arrays.sort(f);
                try {
                    BufferedImage img = ImageIO.read(f[0]);
                    if (img != null) Tex.upload(ID, Tex.scale(img, 320, 512, false), () -> ready = true);
                } catch (Exception e) {
                    System.out.println("[Skip Client] Peleryna: " + e);
                }
            });
        }
        return ready ? ID : null;
    }
}
