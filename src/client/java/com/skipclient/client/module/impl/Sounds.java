package com.skipclient.client.module.impl;

import com.skipclient.client.module.Module;
import com.skipclient.client.module.Notifier;
import com.skipclient.client.module.Setting;
import com.skipclient.client.music.MusicPlayer;
import com.skipclient.client.util.Files2;
import com.skipclient.client.util.Sfx;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Dzwieki slyszysz tylko Ty. Kazdy modul moze grac gotowy dzwiek, dzwiek z gry albo Twoj plik z folderu sounds. */
public class Sounds {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final Random RND = new Random();
    private static final List<String> GAME = List.of("Orb", "Level Up", "Anvil", "Cat", "Arrow");
    private static Attack attack;
    private static Totem totem;
    private static Ui ui;

    public static List<Module> create() {
        return List.of(attack = new Attack(),
                new Hit(), new Combo(),
                new Kill(), new Hurt(), new Miss(), totem = new Totem(), new Heartbeat(), new Mention(), ui = new Ui(), new Volume(), new Background(), new NoMusic());
    }

    static List<String> all() {
        List<String> l = new ArrayList<>(Sfx.names());
        l.addAll(Sfx.BUILT_IN.size(), GAME);
        return l;
    }

    private static List<String> withFirst(String... first) {
        List<String> l = new ArrayList<>(List.of(first));
        l.addAll(all());
        return l;
    }

    public static void play(String name, float volume, float pitch) {
        SoundEvent s = switch (name) {
            case "Orb" -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case "Level Up" -> SoundEvents.PLAYER_LEVELUP;
            case "Anvil" -> SoundEvents.ANVIL_HIT;
            case "Cat" -> SoundEvents.CAT_AMBIENT;
            case "Arrow" -> SoundEvents.ARROW_HIT_PLAYER;
            default -> null;
        };
        if (s == null) Sfx.play(name, volume, pitch);
        else if (volume > 0) MC.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, volume * Sfx.master));
    }

    /** Modul z jednym dzwiekiem, glosnoscia i wysokoscia. */
    static class One extends Module {
        final Setting.Choice sound;
        final Setting.Slider volume, pitch, random;

        One(String name, String desc, String def, int vol, double p) {
            super(name, Category.SOUND, desc);
            listed = false;
            sound = add(new Setting.Choice("Sound", def, Sounds::all));
            volume = add(new Setting.Slider("Volume", 5, 100, 5, vol, "%"));
            pitch = add(new Setting.Slider("Pitch", 0.5, 2, 0.05, p, "x"));
            random = add(new Setting.Slider("Random Pitch", 0, 30, 1, 4, "%"));
            add(new Setting.Action("Test Sound", () -> play(1)));
            add(new Setting.Action("Open Sounds Folder", () -> Files2.open(Sfx.dir())));
        }

        void play(float k) {
            Sounds.play(sound.value, volume.getf() / 100, pitch.getf() * k * (1 + (RND.nextFloat() * 2 - 1) * random.getf() / 100));
        }
    }

    // ---------- walka ----------

    /** Podmienia dzwiek machniecia, ktory przysyla serwer, osobno dla kazdego rodzaju ciosu. */
    static class Attack extends Module {
        private final Setting.Choice crit = pick("Critical", "Sword"), strong = pick("Strong Hit", "Slash"), sweep = pick("Sweep", "Slash"),
                knock = pick("Knockback", "Punch"), weak = pick("Weak Hit", "Vanilla");
        private final Setting.Slider volume = add(new Setting.Slider("Volume", 5, 100, 5, 60, "%"));
        private final Setting.Slider pitch = add(new Setting.Slider("Pitch", 0.5, 2, 0.05, 1, "x"));
        private final Setting.Slider random = add(new Setting.Slider("Random Pitch", 0, 30, 1, 8, "%"));

        Attack() {
            super("Attack Sounds", Category.SOUND, "Własny dźwięk krytyka, sweepa i zwykłego ciosu");
            listed = false;
            add(new Setting.Action("Test Critical", () -> play(crit)));
            add(new Setting.Action("Test Strong Hit", () -> play(strong)));
            add(new Setting.Action("Open Sounds Folder", () -> Files2.open(Sfx.dir())));
        }

        private Setting.Choice pick(String name, String def) { return add(new Setting.Choice(name, def, () -> withFirst("Vanilla", "None"))); }

        private void play(Setting.Choice c) {
            if (!c.is("Vanilla")) Sounds.play(c.value, volume.getf() / 100, pitch.getf() * (1 + (RND.nextFloat() * 2 - 1) * random.getf() / 100));
        }

        boolean replace(String kind) {
            Setting.Choice c = switch (kind) {
                case "crit" -> crit;
                case "strong" -> strong;
                case "sweep" -> sweep;
                case "knockback" -> knock;
                default -> weak;
            };
            play(c);
            return !c.is("Vanilla");
        }
    }

    static boolean attack(String kind) { return attack != null && attack.isEnabled() && attack.replace(kind); }

    static class Hit extends One {
        Hit() {
            super("Hit Sound", "Dźwięk po trafieniu", "Ding", 50, 1);
            Combat.HIT.add(e -> { if (isEnabled()) play(1); });
        }
    }

    static class Combo extends One {
        private final Setting.Slider from = add(new Setting.Slider("From Combo", 2, 10, 1, 3, ""));

        Combo() {
            super("Combo Sound", "Coraz wyższy dźwięk z każdym trafieniem w combo", "Bell", 40, 0.8);
            Combat.HIT.add(e -> {
                int c = HudWidgets.combo();
                if (isEnabled() && c >= from.geti()) play((float) Math.pow(2, Math.min(12, c - from.geti()) / 12.0));
            });
        }
    }

    static class Kill extends One {
        Kill() {
            super("Kill Sound", "Dźwięk po zabójstwie", "Win", 60, 1);
            Combat.KILL.add(e -> { if (isEnabled()) play(1); });
        }
    }

    static class Hurt extends One {
        Hurt() {
            super("Hurt Sound", "Dźwięk, gdy ktoś trafi Ciebie", "Bonk", 40, 1);
            Combat.HURT.add(() -> { if (isEnabled()) play(1); });
        }
    }

    static class Miss extends One {
        private long click = 0;

        Miss() {
            super("Miss Sound", "Cichy świst, gdy machniesz w powietrze", "Slash", 20, 1.3);
            HudWidgets.Clicks.LEFT.add(() -> {
                if (isEnabled() && MC.player != null && MC.screen == null && HudWidgets.aimsAtNothing() && System.currentTimeMillis() - click > 120) {
                    click = System.currentTimeMillis();
                    play(1);
                }
            });
        }
    }

    static class Totem extends One {
        Totem() { super("Totem Sound", "Własny dźwięk, gdy pęknie Ci totem", "Magic", 70, 1); }
    }

    /** true = zagral nasz dzwiek. */
    static boolean totem() {
        if (totem == null || !totem.isEnabled()) return false;
        totem.play(1);
        return true;
    }

    static class Heartbeat extends One {
        private final Setting.Slider below = add(new Setting.Slider("Below", 1, 10, 0.5, 4, " hearts"));
        private long last = 0;

        Heartbeat() { super("Heartbeat", "Bicie serca, gdy masz mało HP", "Heartbeat", 60, 1); }

        @Override
        public void onTick() {
            if (MC.player == null || MC.isPaused()) return;
            float hearts = MC.player.getHealth() / 2;
            if (hearts <= 0 || hearts > below.value) return;
            long now = System.currentTimeMillis(), gap = 450 + Math.round(600 * hearts / below.value); // im mniej HP, tym szybciej
            if (now - last < gap) return;
            last = now;
            play(1);
        }
    }

    // ---------- reszta ----------

    static class Mention extends One {
        private final Setting.Text word = add(new Setting.Text("Extra Word", ""));

        Mention() {
            super("Mention Sound", "Dźwięk, gdy ktoś napisze Twój nick na czacie", "Pop", 60, 1);
            ClientReceiveMessageEvents.GAME.register((message, overlay) -> { if (!overlay) check(message.getString()); });
            ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> check(message.getString()));
        }

        private void check(String line) {
            if (!isEnabled() || MC.player == null) return;
            String s = line.toLowerCase(Locale.ROOT), me = MC.player.getName().getString().toLowerCase(Locale.ROOT), w = word.value.trim().toLowerCase(Locale.ROOT);
            // wlasna wiadomosc tez zawiera nick, wiec szukamy go dopiero za poczatkiem linijki
            if (s.indexOf(me, Math.min(s.length(), me.length() + 2)) < 0 && (w.isEmpty() || !s.contains(w))) return;
            play(1);
            Notifier.push("Mention", true);
        }
    }

    static class Ui extends Module {
        private final Setting.Slider volume = add(new Setting.Slider("Volume", 5, 100, 5, 25, "%"));
        private final Setting.Choice click = add(new Setting.Choice("Click", "Tick", Sounds::all));
        private final Setting.Choice on = add(new Setting.Choice("Module On", "Pop", Sounds::all));

        Ui() {
            super("UI Sounds", Category.SOUND, "Kliknięcia w menu Skip Client");
            listed = false;
        }
    }

    /** Dzwieki menu: "click", "on" albo "off". */
    public static void ui(String what) {
        if (ui == null || !ui.isEnabled()) return;
        play(what.equals("click") ? ui.click.value : ui.on.value, ui.volume.getf() / 100, what.equals("off") ? 0.7f : 1);
    }

    static class Volume extends Module {
        private final Setting.Slider master = add(new Setting.Slider("Volume", 0, 200, 5, 100, "%"));

        Volume() {
            super("Sound Mixer", Category.SOUND, "Głośność wszystkich dźwięków Skip Client");
            listed = false;
        }

        @Override protected void onEnable() { onSettingChanged(); }
        @Override public void onSettingChanged() { if (isEnabled()) Sfx.master = master.getf() / 100; }
        @Override protected void onDisable() { Sfx.master = 1; }
    }

    static class Background extends Module {
        private final Setting.Bool music = add(new Setting.Bool("Pause MP3 Too", false));
        private Double old;
        private boolean paused = false;

        Background() {
            super("Mute In Background", Category.SOUND, "Wycisza grę po alt+tab");
            listed = false;
        }

        @Override
        public void onTick() {
            boolean active = MC.isWindowActive();
            var o = MC.options.getSoundSourceOptionInstance(SoundSource.MASTER);
            if (!active && old == null) {
                old = o.get();
                o.set(0.0);
                if (music.value && MusicPlayer.INSTANCE.isPlaying()) {
                    MusicPlayer.INSTANCE.togglePause();
                    paused = true;
                }
            } else if (active && old != null) onDisable();
        }

        @Override
        protected void onDisable() {
            if (old != null) MC.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(old);
            old = null;
            if (paused && !MusicPlayer.INSTANCE.isPlaying()) MusicPlayer.INSTANCE.togglePause();
            paused = false;
        }
    }

    static class NoMusic extends Module {
        private Double old;

        NoMusic() {
            super("No Game Music", Category.SOUND, "Wyłącza muzykę Minecrafta, Twoja gra dalej");
            listed = false;
        }

        @Override
        protected void onEnable() {
            var o = MC.options.getSoundSourceOptionInstance(SoundSource.MUSIC);
            old = o.get();
            o.set(0.0);
        }

        @Override
        protected void onDisable() {
            if (old != null) MC.options.getSoundSourceOptionInstance(SoundSource.MUSIC).set(old);
            old = null;
        }
    }
}
