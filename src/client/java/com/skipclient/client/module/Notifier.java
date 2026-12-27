package com.skipclient.client.module;

import com.skipclient.client.Lang;

import java.util.ArrayList;
import java.util.List;

public class Notifier {
    public record Entry(String text, boolean on, long born) {}

    public static boolean active = false;
    public static final List<Entry> ENTRIES = new ArrayList<>();

    public static void push(Module m, boolean on) { push(m.name + (on ? "  ON" : "  OFF"), on); }

    public static void push(String text, boolean on) {
        if (!active) return;
        ENTRIES.add(new Entry(Lang.t(text), on, com.skipclient.client.util.Zegar.ms()));
        while (ENTRIES.size() > 5) ENTRIES.remove(0);
    }
}
