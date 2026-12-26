package com.skipclient.client.module.impl;

import com.skipclient.client.Config;
import com.skipclient.client.Theme;
import com.skipclient.client.module.Module;
import com.skipclient.client.module.Notifier;
import com.skipclient.client.module.Setting;
import com.skipclient.client.util.Sfx;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Skroty pod klawisz i ostrzezenia o wlasnym sprzecie. */
public class Extras {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final int RED = 0xFF4D5E;

    public static List<Module> create() {
        return List.of(new ToggleSneak(), new Chat("Quick Chat 1", "gg"), new Chat("Quick Chat 2", "gl hf"), new Chat("Quick Chat 3", "/spawn"), new Coords(), new NextConfig(),
                new Durability(), new Potion(), new TotemAlert(), new Food(), new Pause(), new AutoGG(), chat = new ChatTime(), own = new OwnName());
    }

    private static ChatTime chat;
    private static OwnName own;

    /** "gg" po wygranej, tak jak w innych klientach. */
    static class AutoGG extends Module {
        private final Setting.Text message = add(new Setting.Text("Message", "gg"));
        private final Setting.Text words = add(new Setting.Text("Trigger Words", "Winner, 1st Killer, Victory, Game Over, Zwycięzca, Wygrał"));
        private final Setting.Slider delay = add(new Setting.Slider("Delay", 0, 5, 0.5, 1, " s"));
        private long send = 0, last = 0;

        AutoGG() {
            super("Auto GG", Category.GAMEPLAY, "Pisze gg, gdy skończy się gra");
            listed = false;
            ClientReceiveMessageEvents.GAME.register((text, overlay) -> {
                long now = System.currentTimeMillis();
                if (!isEnabled() || overlay || send > 0 || now - last < 30_000) return;
                String s = text.getString().toLowerCase(Locale.ROOT);
                for (String w : words.value.toLowerCase(Locale.ROOT).split(",")) if (w.trim().length() > 2 && s.contains(w.trim())) {
                    send = now + Math.round(delay.value * 1000);
                    return;
                }
            });
        }

        @Override
        public void onTick() {
            if (send == 0 || System.currentTimeMillis() < send) return;
            send = 0;
            last = System.currentTimeMillis();
            String s = message.value.trim();
            if (MC.getConnection() != null && !s.isEmpty() && !s.startsWith("/")) MC.getConnection().sendChat(s);
        }
    }

    static class ChatTime extends Module {
        private final Setting.Mode format = add(new Setting.Mode("Format", 0, "HH:mm", "HH:mm:ss", "hh:mm a"));

        ChatTime() {
            super("Chat Time", Category.GAMEPLAY, "Godzina przed każdą wiadomością na czacie");
            listed = false;
        }
    }

    /** Wiadomosc z godzina albo bez zmian. */
    public static Component chatTime(Component c) {
        if (chat == null || !chat.isEnabled() || c == null) return c;
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern(chat.format.get(), Locale.ENGLISH));
        return Component.empty().append(Component.literal(time + " ").withStyle(s -> s.withColor(Theme.lerp(Theme.a(), 0xFFFFFF, 0.35f)))).append(c);
    }

    static class OwnName extends Module {
        OwnName() {
            super("Own Nametag", Category.VISUAL, "Widzisz swój nick w widoku z trzeciej osoby");
            listed = false;
        }
    }

    public static boolean ownName(LivingEntity e) {
        return own != null && own.isEnabled() && e == MC.player && MC.screen == null && !MC.options.hideGui && !MC.options.getCameraType().isFirstPerson();
    }

    static class ToggleSneak extends Module {
        ToggleSneak() { super("Toggle Sneak", Category.GAMEPLAY, "Kucanie bez trzymania, ustaw klawisz"); }

        @Override public void onTick() { if (MC.player != null && MC.screen == null) MC.options.keyShift.setDown(true); }
        @Override protected void onDisable() { MC.options.keyShift.setDown(false); }
    }

    /** Modul-akcja: wlaczony slucha swojego klawisza i robi jedna rzecz. */
    private abstract static class Press extends Module {
        Press(String name, String desc) {
            super(name, Category.GAMEPLAY, desc);
            listed = false;
        }

        abstract void run();
        @Override protected void onKey() { if (isEnabled()) run(); }
    }

    static class Chat extends Press {
        private final Setting.Text text;
        private long last = 0;

        Chat(String name, String def) {
            super(name, "Wysyła wiadomość albo komendę, ustaw klawisz");
            text = add(new Setting.Text("Message", def));
        }

        @Override
        void run() {
            String s = text.value.trim();
            // przerwa, zeby serwer nie uznal tego za spam
            if (s.isEmpty() || MC.getConnection() == null || System.currentTimeMillis() - last < 1500) return;
            last = System.currentTimeMillis();
            if (s.startsWith("/")) MC.getConnection().sendCommand(s.substring(1)); else MC.getConnection().sendChat(s);
        }
    }

    static class Coords extends Press {
        Coords() { super("Copy Coords", "Kopiuje Twoją pozycję, ustaw klawisz"); }

        @Override
        void run() {
            MC.keyboardHandler.setClipboard(HudWidgets.f("%.0f %.0f %.0f", Math.floor(MC.player.getX()), Math.floor(MC.player.getY()), Math.floor(MC.player.getZ())));
            Notifier.push("Coords copied", true);
        }
    }

    static class NextConfig extends Press {
        NextConfig() { super("Next Config", "Przełącza na następny config, ustaw klawisz"); }

        @Override
        void run() {
            List<String> l = Config.list().stream().sorted().toList();
            if (l.isEmpty()) Notifier.push("No configs yet", false);
            else Config.use(l.get((l.indexOf(Config.active) + 1) % l.size()));
        }
    }

    // ---------- ostrzezenia ----------

    private abstract static class Alert extends Module {
        private final Setting.Bool sound = add(new Setting.Bool("Sound", true));
        private int ticks = 0;

        Alert(String name, String desc) {
            super(name, Category.GAMEPLAY, desc);
            listed = false;
        }

        abstract void check();
        @Override public void onTick() { if (MC.player != null && ++ticks % 10 == 0) check(); }

        void warn(String s, int color) {
            Alerts.show(s, color);
            if (sound.value) Sfx.play("Bell", 0.4f, 1.3f);
        }
    }

    static class Durability extends Alert {
        private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
        private final Setting.Slider below = add(new Setting.Slider("Below", 2, 50, 1, 10, "%"));
        private final Set<EquipmentSlot> told = new HashSet<>();

        Durability() { super("Durability Alert", "Ostrzega, gdy zbroja albo broń się kończy"); }

        @Override
        void check() {
            for (EquipmentSlot s : SLOTS) {
                ItemStack i = MC.player.getItemBySlot(s);
                boolean low = i.isDamageableItem() && (i.getMaxDamage() - i.getDamageValue()) * 100.0 / i.getMaxDamage() < below.value;
                if (!low) told.remove(s);
                else if (told.add(s)) warn(i.getHoverName().getString() + " " + (i.getMaxDamage() - i.getDamageValue()), RED);
            }
        }
    }

    static class Potion extends Alert {
        private final Setting.Slider left = add(new Setting.Slider("Seconds Left", 3, 30, 1, 8, " s"));
        private final Set<String> told = new HashSet<>();

        Potion() { super("Potion Alert", "Ostrzega, gdy efekt zaraz się skończy"); }

        @Override
        void check() {
            Set<String> now = new HashSet<>();
            for (MobEffectInstance e : MC.player.getActiveEffects()) {
                int s = e.getDuration() / 20;
                if (e.isInfiniteDuration() || s > left.value || s < 1) continue;
                String n = e.getEffect().value().getDisplayName().getString();
                now.add(n);
                if (!told.contains(n)) warn(n + " " + s + " s", Theme.b());
            }
            told.clear();
            told.addAll(now);
        }
    }

    static class TotemAlert extends Alert {
        private boolean had = false;

        TotemAlert() { super("Totem Alert", "Ostrzega, gdy nie masz już totemu w ręce"); }

        @Override
        void check() {
            boolean has = MC.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) || MC.player.getMainHandItem().is(Items.TOTEM_OF_UNDYING);
            if (had && !has) warn("NO TOTEM", RED);
            had = has;
        }
    }

    static class Food extends Alert {
        private final Setting.Slider below = add(new Setting.Slider("Below", 1, 19, 1, 7, ""));
        private boolean told = false;

        Food() { super("Food Alert", "Przypomina o jedzeniu"); }

        @Override
        void check() {
            boolean low = MC.player.getFoodData().getFoodLevel() < below.value;
            if (low && !told) warn("Eat something", 0xFFB03D);
            told = low;
        }
    }

    static class Pause extends Alert {
        private final Setting.Slider every = add(new Setting.Slider("Every", 15, 180, 5, 60, " min"));
        private long next = 0;

        Pause() { super("Break Reminder", "Co godzinę przypomina o przerwie"); }

        @Override protected void onEnable() { next = 0; }

        @Override
        void check() {
            long now = System.currentTimeMillis();
            if (next == 0) next = now + every.geti() * 60000L;
            if (now < next) return;
            next = 0;
            warn("Time for a break", Theme.a());
        }
    }
}
