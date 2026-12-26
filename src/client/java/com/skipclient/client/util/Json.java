package com.skipclient.client.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Maly czytnik JSON: Map, List, String, Double, Boolean albo null. */
public class Json {
    private final String s;
    private int i = 0, depth = 0;

    private Json(String s) { this.s = s; }

    public static Object parse(String text) {
        Json j = new Json(text);
        Object v = j.value();
        j.space();
        if (j.i != j.s.length()) throw j.bad();
        return v;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> object(String text) {
        return parse(text) instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }

    public static String str(Object map, String key) { return map instanceof Map<?, ?> m && m.get(key) != null ? String.valueOf(m.get(key)) : ""; }

    public static String quote(String t) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : t.toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 32) b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        return b.append('"').toString();
    }

    private IllegalArgumentException bad() { return new IllegalArgumentException("Zly JSON w miejscu " + i); }

    private void space() { while (i < s.length() && s.charAt(i) <= ' ') i++; }

    private char next() {
        space();
        if (i >= s.length()) throw bad();
        return s.charAt(i);
    }

    private Object value() {
        if (depth > 40) throw bad();
        char c = next();
        if (c == '{' || c == '[') {
            i++;
            depth++;
            char end = c == '{' ? '}' : ']';
            Map<String, Object> map = new LinkedHashMap<>();
            List<Object> list = new ArrayList<>();
            if (next() == end) i++;
            else while (true) {
                if (c == '{') {
                    if (next() != '"') throw bad();
                    String k = string();
                    if (next() != ':') throw bad();
                    i++;
                    map.put(k, value());
                } else list.add(value());
                char n = next();
                i++;
                if (n == end) break;
                if (n != ',') throw bad();
            }
            depth--;
            return c == '{' ? map : list;
        }
        if (c == '"') return string();
        for (String w : new String[]{"true", "false", "null"}) if (s.startsWith(w, i)) {
            i += w.length();
            return w.equals("null") ? null : (Object) w.equals("true");
        }
        int from = i;
        while (i < s.length() && "+-.eE0123456789".indexOf(s.charAt(i)) >= 0) i++;
        if (from == i) throw bad();
        return Double.parseDouble(s.substring(from, i));
    }

    private String string() {
        StringBuilder b = new StringBuilder();
        for (i++; ; i++) {
            if (i >= s.length()) throw bad();
            char c = s.charAt(i);
            if (c == '"') break;
            if (c != '\\') {
                b.append(c);
                continue;
            }
            if (++i >= s.length()) throw bad();
            c = s.charAt(i);
            if (c == 'u') {
                if (i + 4 >= s.length()) throw bad();
                b.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                i += 4;
            } else b.append(switch (c) { case 'n' -> '\n'; case 't' -> '\t'; case 'r' -> '\r'; case 'b' -> '\b'; case 'f' -> '\f'; default -> c; });
        }
        i++;
        return b.toString();
    }
}
