package com.skipclient.client.cosmetic;

import com.skipclient.client.module.Module;
import com.skipclient.client.module.Setting;
import com.skipclient.client.util.Files2;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;

import java.util.List;
import java.util.Random;

/** Kosmetyki widzisz tylko Ty: na serwerze nikt inny ich nie zobaczy. */
public class Cosmetics {
    /** Twoje kosmetyki sa w Look.MINE. Reszta wspolna: kolejnosc na liscie. */
    public static List<Module> create() { return Look.MINE.all; }

    private static class Item extends Module {
        Item(String name, String desc) {
            super(name, Category.COSMETIC, desc);
            listed = false;
        }
    }

    static class Wings extends Item {
        final Setting.Mode style = add(new Setting.Mode("Style", 0, "Angel", "Dragon", "Butterfly", "Energy", "Phoenix", "Void", "Frost", "Monarch"));
        final Setting.Mode color = add(new Setting.Mode("Color", 0, "Original", "Theme"));
        final Setting.Slider size = add(new Setting.Slider("Size", 0.5, 1.8, 0.05, 1, "x"));
        final Setting.Slider speed = add(new Setting.Slider("Flap Speed", 0.2, 3, 0.1, 1, "x"));
        final Setting.Slider flap = add(new Setting.Slider("Flap Range", 0, 2, 0.1, 1, "x"));
        final Setting.Slider spread = add(new Setting.Slider("Fold Back", 0, 75, 5, 30, " deg"));
        final Setting.Slider lift = add(new Setting.Slider("Height", -0.5, 0.5, 0.05, 0, ""));
        final Setting.Slider opacity = add(new Setting.Slider("Opacity", 20, 100, 5, 100, "%"));
        final Setting.Bool glow = add(new Setting.Bool("Glow", true));

        Wings() { super("Wings", "Osiem rodzajów, z animacją machania"); }
    }

    static class Halo extends Item {
        final Setting.Slider size = add(new Setting.Slider("Size", 0.5, 1.6, 0.05, 1, "x"));

        Halo() { super("Halo", "Świecąca aureola nad głową"); }
    }

    static class Aura extends Item {
        final Setting.Slider size = add(new Setting.Slider("Size", 0.5, 2.5, 0.1, 1.2, "x"));
        final Setting.Slider speed = add(new Setting.Slider("Speed", 0.2, 3, 0.1, 1, "x"));

        Aura() { super("Magic Circle", "Kręcący się krąg pod nogami"); }
    }

    static class Orbs extends Item {
        final Setting.Slider count = add(new Setting.Slider("Count", 1, 8, 1, 3, ""));
        final Setting.Slider speed = add(new Setting.Slider("Speed", 0.2, 3, 0.1, 1, "x"));

        Orbs() { super("Crystals", "Kryształy krążące wokół Ciebie"); }
    }

    static class Cape extends Item {
        final Setting.Mode style = add(new Setting.Mode("Style", 0, "Galaxy", "Sunset", "Aurora", "Royal", "Skip", "Custom"));
        final Setting.Slider wave = add(new Setting.Slider("Wind", 0, 2, 0.1, 1, "x"));
        final Setting.Slider length = add(new Setting.Slider("Length", 0.5, 1.4, 0.05, 1, "x"));
        final Setting.Bool glow = add(new Setting.Bool("Glow", false));

        Cape() {
            super("Cape", "Peleryna, także z Twojego obrazka");
            add(new Setting.Action("Open Cape Folder", () -> Files2.open(CustomCape.dir())));
            add(new Setting.Action("Reload Custom Cape", CustomCape::reload));
        }
    }

    static class Hat extends Item {
        final Setting.Mode style = add(new Setting.Mode("Style", 0, "Crown", "Horns", "Cat Ears", "Top Hat", "Santa", "Wizard", "Propeller", "Flower Crown"));
        final Setting.Mode color = add(new Setting.Mode("Color", 0, "Original", "Theme"));

        Hat() { super("Hat", "Korona, rogi, uszy, czapka Mikołaja, czarodziej..."); }
    }

    static class Glasses extends Item {
        final Setting.Mode style = add(new Setting.Mode("Style", 0, "Sunglasses", "Pixel", "Hearts", "Visor"));
        final Setting.Slider size = add(new Setting.Slider("Size", 0.7, 1.5, 0.05, 1, "x"));
        final Setting.Slider lift = add(new Setting.Slider("Height", -0.2, 0.2, 0.01, 0, ""));

        Glasses() { super("Glasses", "Okulary: zwykłe, pixelowe, serca, wizjer"); }
    }

    static class Headphones extends Item {
        final Setting.Mode color = add(new Setting.Mode("Color", 0, "Black", "White", "Theme"));
        final Setting.Bool beat = add(new Setting.Bool("Glow To Music", true));

        Headphones() { super("Headphones", "Słuchawki, które świecą do bitu"); }
    }

    static class Tail extends Item {
        final Setting.Mode style = add(new Setting.Mode("Style", 0, "Cat", "Fox", "Devil", "Dragon"));
        final Setting.Mode color = add(new Setting.Mode("Color", 0, "Original", "Theme"));
        final Setting.Slider length = add(new Setting.Slider("Length", 0.5, 1.6, 0.05, 1, "x"));
        final Setting.Slider speed = add(new Setting.Slider("Speed", 0.2, 3, 0.1, 1, "x"));

        Tail() { super("Tail", "Ogon kota, lisa, diabła albo smoka"); }
    }

    static class Balloon extends Item {
        final Setting.Mode color = add(new Setting.Mode("Color", 0, "Red", "Blue", "Gold", "Purple"));
        final Setting.Slider size = add(new Setting.Slider("Size", 0.5, 1.6, 0.1, 1, "x"));

        Balloon() { super("Balloon", "Balon na sznurku przy ramieniu"); }
    }

    static class Rings extends Item {
        final Setting.Slider count = add(new Setting.Slider("Count", 1, 5, 1, 3, ""));
        final Setting.Slider size = add(new Setting.Slider("Size", 0.5, 1.8, 0.1, 1, "x"));
        final Setting.Slider speed = add(new Setting.Slider("Speed", 0.2, 3, 0.1, 1, "x"));

        Rings() { super("Energy Rings", "Świecące pierścienie wirujące wokół Ciebie"); }
    }

    static class Scarf extends Item {
        final Setting.Mode style = add(new Setting.Mode("Style", 0, "Red", "Striped", "Black", "Theme"));
        final Setting.Slider length = add(new Setting.Slider("Length", 0.4, 1.5, 0.05, 1, "x"));

        Scarf() { super("Scarf", "Szalik, który powiewa za Tobą"); }
    }

    static class Backpack extends Item {
        final Setting.Mode style = add(new Setting.Mode("Style", 0, "Travel", "School", "Jetpack"));
        final Setting.Mode color = add(new Setting.Mode("Color", 0, "Original", "Theme"));

        Backpack() { super("Backpack", "Plecak albo jetpack z ogniem"); }
    }

    static class Boots extends Item {
        final Setting.Mode style = add(new Setting.Mode("Style", 0, "Glow", "Gold", "Hermes"));

        Boots() { super("Boots", "Świecące buty albo buty ze skrzydłami"); }
    }

    /** Ikona przed nickiem. Wylaczony modul = zwykle logo klienta. */
    public static class NickIcon extends Item {
        private final Setting.Mode icon = add(new Setting.Mode("Icon", 1, "Skip", "Crown", "Heart", "Star", "Skull", "Sword", "Flame", "Diamond", "Bolt", "Ghost"));

        NickIcon() { super("Nick Icon", "Inna ikona przy Twoim nicku, widzą ją gracze ze Skip Client"); }

        public int index() { return isEnabled() ? icon.index : 0; }
    }

    static class Trail extends Item {
        private final Setting.Mode type = add(new Setting.Mode("Type", 0, "Stars", "Flames", "Souls", "Hearts", "Notes", "Petals"));
        private final Random rnd = new Random();

        Trail() { super("Trail", "Ślad za Tobą, gdy biegniesz"); }

        @Override public void onTick() { spawn(Minecraft.getInstance().player); }

        void spawn(AbstractClientPlayer p) {
            var mc = Minecraft.getInstance();
            if (p == null || mc.level == null || mc.isPaused()) return;
            double dx = p.getX() - p.xo, dz = p.getZ() - p.zo;
            if (dx * dx + dz * dz < 0.003) return;
            ParticleOptions o = switch (type.get()) {
                case "Flames" -> ParticleTypes.FLAME;
                case "Souls" -> ParticleTypes.SOUL_FIRE_FLAME;
                case "Hearts" -> ParticleTypes.HEART;
                case "Notes" -> ParticleTypes.NOTE;
                case "Petals" -> ParticleTypes.CHERRY_LEAVES;
                default -> ParticleTypes.END_ROD;
            };
            mc.level.addParticle(o, p.getX() - dx * 2 + rnd.nextGaussian() * 0.12, p.getY() + 0.15 + rnd.nextDouble() * 0.3,
                    p.getZ() - dz * 2 + rnd.nextGaussian() * 0.12, 0, 0.01, 0);
        }
    }
}
