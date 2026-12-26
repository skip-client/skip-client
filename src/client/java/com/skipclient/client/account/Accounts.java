package com.skipclient.client.account;

import com.skipclient.client.online.Online;
import com.skipclient.client.util.Files2;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.entity.player.PlayerSkin;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Lista kont. Pierwsze zawsze jest to z launchera, z nim tez startuje kazda gra. Na dysku lezy tylko lista nickow:
 * tokeny Microsoftu sa wylacznie w pamieci, wiec po restarcie trzeba kliknac konto i potwierdzic je w przegladarce.
 */
public final class Accounts {
    public enum Kind { LAUNCHER, OFFLINE, MICROSOFT }

    public static final class Account {
        public final Kind kind;
        public final String name;
        final UUID id;
        private String token = null;
        private long until = 0;
        private volatile PlayerSkin skin = null;
        private boolean asked = false;

        private Account(Kind kind, String name, UUID id) {
            this.kind = kind;
            this.name = name;
            this.id = id;
        }

        /** Microsoft: czy da sie wejsc od razu, bez przegladarki. */
        public boolean ready() { return kind != Kind.MICROSOFT || token != null && System.currentTimeMillis() < until; }

        public PlayerSkin skin() {
            if (!asked) {
                asked = true;
                if (kind != Kind.OFFLINE) CompletableFuture.supplyAsync(() -> MC.services().sessionService().fetchProfile(id, false))
                        .thenCompose(p -> MC.getSkinManager().get(p.profile())).thenAccept(s -> s.ifPresent(x -> skin = x)).exceptionally(e -> null);
            }
            return skin == null ? DefaultPlayerSkin.get(id) : skin;
        }
    }

    private static final Minecraft MC = Minecraft.getInstance();
    private static final List<Account> ALL = new ArrayList<>();
    private static Account active;
    /** Ostatni komunikat na stronie Accounts, klucz do Lang.t. */
    public static volatile String note = "";

    private Accounts() {}

    public static List<Account> all() {
        if (ALL.isEmpty()) load();
        return ALL;
    }

    public static Account active() {
        all();
        return active;
    }

    private static File file() { return new File(Files2.dir(""), "accounts.txt"); }

    private static void load() {
        var me = Session.original();
        active = new Account(Kind.LAUNCHER, me.getName(), me.getProfileId());
        ALL.add(active);
        try {
            if (file().exists()) for (String line : Files.readAllLines(file().toPath())) {
                String[] p = line.split("\t");
                if (p.length == 2 && p[0].equals("offline") && valid(p[1])) ALL.add(offline(p[1]));
                if (p.length == 3 && p[0].equals("microsoft") && valid(p[1])) ALL.add(new Account(Kind.MICROSOFT, p[1], UUID.fromString(p[2])));
            }
        } catch (Exception e) {
            System.out.println("[Skip Client] Konta: " + e);
        }
    }

    private static void save() {
        List<String> l = new ArrayList<>();
        for (Account a : ALL) {
            if (a.kind == Kind.OFFLINE) l.add("offline\t" + a.name);
            if (a.kind == Kind.MICROSOFT) l.add("microsoft\t" + a.name + "\t" + a.id);
        }
        try {
            Files.write(file().toPath(), l);
        } catch (Exception e) {
            System.out.println("[Skip Client] Konta: " + e);
        }
    }

    private static boolean valid(String name) { return name.matches("[A-Za-z0-9_]{3,16}"); }

    private static Account offline(String name) { return new Account(Kind.OFFLINE, name, UUIDUtil.createOfflinePlayerUUID(name)); }

    /** Dodaje konto offline i od razu na nie przechodzi. Falsz = cos nie tak, powod jest w note. */
    public static boolean addOffline(String name) {
        if (!valid(name)) {
            note = "3 to 16 letters, digits or _";
            return false;
        }
        Account a = null;
        for (Account x : all()) if (x.kind == Kind.OFFLINE && x.name.equals(name)) a = x;
        if (a == null) {
            ALL.add(a = offline(name));
            save();
        }
        use(a);
        return true;
    }

    /** Wolane z watku gry, gdy logowanie w przegladarce sie udalo. */
    static void signedIn(String name, UUID id, String token, long until) {
        Account a = null;
        for (Account x : all()) if (x.kind == Kind.MICROSOFT && x.id.equals(id)) a = x;
        if (a == null || !a.name.equals(name)) {
            if (a != null) ALL.remove(a);
            ALL.add(a = new Account(Kind.MICROSOFT, name, id));
            save();
        }
        a.token = token;
        a.until = until;
        use(a);
    }

    public static void use(Account a) {
        if (a == active) return;
        if (MC.level != null) {
            note = "Leave the world first, then switch";
            return;
        }
        if (!a.ready()) {
            Microsoft.login();
            return;
        }
        if (a.kind == Kind.LAUNCHER) Session.restore(); else Session.use(a.name, a.id, a.token);
        active = a;
        note = a.kind == Kind.OFFLINE ? "Offline works in singleplayer and on servers without account check" : "";
        Online.accountChanged();
    }

    public static void remove(Account a) {
        if (a.kind == Kind.LAUNCHER) return;
        if (a == active) {
            use(ALL.getFirst());
            if (a == active) return; // w swiecie nie przelaczamy, wiec tez nie usuwamy
        }
        a.token = null;
        ALL.remove(a);
        save();
    }
}
