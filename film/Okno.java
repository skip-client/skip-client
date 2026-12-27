import java.awt.*; import java.io.*; import java.nio.file.*; import javax.swing.*;
/** wlacza prawdziwy instalator Fabrica i ustawia w nim wersje, a zrzuty robi win.py */
public class Okno {
    static <T extends Component> T znajdz(Container c, Class<T> k, java.util.function.Predicate<T> p) { for (Component x : c.getComponents()) { if (k.isInstance(x) && p.test(k.cast(x))) return k.cast(x); if (x instanceof Container q) { T r = znajdz(q, k, p); if (r != null) return r; } } return null; }
    static void rect(String n, Component c) throws Exception { Point p = c.getLocationOnScreen(); double s = c.getGraphicsConfiguration().getDefaultTransform().getScaleX(); Files.writeString(Path.of(n + ".rect"), Math.round(p.x * s) + " " + Math.round(p.y * s) + " " + Math.round(c.getWidth() * s) + " " + Math.round(c.getHeight() * s)); }
    static void czekaj(String krok) throws Exception { Files.writeString(Path.of(krok + ".gotowe"), "1"); while (!Files.exists(Path.of(krok + ".dalej"))) Thread.sleep(100); }
    public static void main(String[] a) throws Exception {
        net.fabricmc.installer.Main.main(new String[0]); Thread.sleep(6000); Window w = null; for (Window x : Window.getWindows()) if (x.isVisible()) w = x; final Window o = w; System.out.println(o);
        JComboBox<?> g = znajdz(o, JComboBox.class, x -> x.getItemCount() > 0 && ("" + x.getItemAt(0)).matches("\\d+\\..*")); for (int i = 0; i < g.getItemCount(); i++) if ("1.21.11".equals("" + g.getItemAt(i))) { final int n = i; System.out.println("pozycja " + i + " z " + g.getItemCount()); SwingUtilities.invokeAndWait(() -> { o.setLocation(120, 60); o.toFront(); }); Thread.sleep(700); rect("wersja", g); czekaj("inst0"); SwingUtilities.invokeAndWait(() -> g.setPopupVisible(true)); Thread.sleep(500); czekaj("inst1"); SwingUtilities.invokeAndWait(() -> { g.setSelectedIndex(n); }); Thread.sleep(500); czekaj("inst2"); SwingUtilities.invokeAndWait(() -> g.setPopupVisible(false)); break; }
        Thread.sleep(500); JTabbedPane t = znajdz(o, JTabbedPane.class, x -> true); JButton b = znajdz((Container) (t == null ? o : t.getSelectedComponent()), JButton.class, x -> x.getText() != null && x.getText().length() > 4); System.out.println("guzik " + b.getText()); rect("guzik", b); czekaj("inst3"); SwingUtilities.invokeLater(b::doClick);
        for (int i = 0; i < 120; i++) { Thread.sleep(500); for (Window x : Window.getWindows()) if (x != o && x.isVisible() && x instanceof Dialog) { Thread.sleep(700); System.out.println(((Dialog) x).getTitle()); rect("dialog", x); czekaj("inst4"); System.exit(0); } }
        System.out.println("brak okna z wynikiem"); czekaj("inst4"); System.exit(1);
    }
}
