package com.skipclient.client.module;

public abstract class Setting {
    public final String name;

    protected Setting(String name) { this.name = name; }

    public String save() { return ""; }
    public void load(String s) {}

    public static class Bool extends Setting {
        public boolean value;

        public Bool(String name, boolean def) {
            super(name);
            this.value = def;
        }

        @Override public String save() { return String.valueOf(value); }
        @Override public void load(String s) { value = Boolean.parseBoolean(s); }
    }

    public static class Slider extends Setting {
        public double value;
        public final double min, max, step;
        public final String suffix;

        public Slider(String name, double min, double max, double step, double def, String suffix) {
            super(name);
            this.min = min;
            this.max = max;
            this.step = step;
            this.suffix = suffix;
            this.value = def;
        }

        public void set(double v) {
            v = min + Math.round((v - min) / step) * step;
            value = Math.max(min, Math.min(max, v));
        }

        public int geti() { return (int) Math.round(value); }
        public float getf() { return (float) value; }

        /** Wartosc z przetlumaczona jednostka. */
        public String shown(String unit) {
            String n = step >= 1 ? String.valueOf(Math.round(value)) : String.format(java.util.Locale.ROOT, step >= 0.1 ? "%.1f" : "%.2f", value);
            return n + (suffix.startsWith(" ") ? " " : "") + unit;
        }

        public String display() { return shown(suffix.trim()); }

        @Override public String save() { return String.valueOf(value); }

        @Override public void load(String s) {
            try { set(Double.parseDouble(s)); } catch (NumberFormatException ignored) {}
        }
    }

    public static class Mode extends Setting {
        public final String[] options;
        public int index;

        public Mode(String name, int def, String... options) {
            super(name);
            this.options = options;
            this.index = def;
        }

        public String get() { return options[index]; }
        public void cycle(int d) { index = Math.floorMod(index + d, options.length); }

        @Override public String save() { return options[index]; }

        @Override public void load(String s) {
            for (int i = 0; i < options.length; i++) if (options[i].equals(s)) index = i;
        }
    }

    /** Lista, ktora moze sie zmieniac w trakcie gry, np. gotowe dzwieki + pliki z folderu. */
    public static class Choice extends Setting {
        private final java.util.function.Supplier<java.util.List<String>> options;
        public String value;

        public Choice(String name, String def, java.util.function.Supplier<java.util.List<String>> options) {
            super(name);
            this.options = options;
            this.value = def;
        }

        public void cycle(int d) {
            java.util.List<String> l = options.get();
            if (!l.isEmpty()) value = l.get(Math.floorMod(Math.max(0, l.indexOf(value)) + (l.contains(value) ? d : 0), l.size()));
        }

        public boolean is(String s) { return value.equals(s); }
        @Override public String save() { return value; }
        @Override public void load(String s) { value = s; }
    }

    public static class Text extends Setting {
        public String value;

        public Text(String name, String def) {
            super(name);
            this.value = def;
        }

        @Override public String save() { return value; }
        @Override public void load(String s) { value = s.length() > 200 ? s.substring(0, 200) : s; }
    }

    /** Przycisk w ustawieniach modulu, nic nie zapisuje. */
    public static class Action extends Setting {
        public final Runnable run;

        public Action(String name, Runnable run) {
            super(name);
            this.run = run;
        }
    }
}
