import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;
import javax.accessibility.*;
import javax.swing.SwingUtilities;

/**
 * Loaded into the unchanged packaged app as a Java assistive technology. It only reports what a screen
 * reader would see and sends real mouse and keyboard input through the operating system.
 */
public class Driver {
    public Driver() {
        int port = Integer.getInteger("auxly.driver.port", 0);
        if (port == 0) return;
        Thread t = new Thread(() -> serve(port), "feature-test-driver");
        t.setDaemon(true);
        t.start();
    }

    private static void serve(int port) {
        try (ServerSocket server = new ServerSocket(port, 5, InetAddress.getLoopbackAddress())) {
            while (true) {
                try (Socket s = server.accept()) {
                    String line = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8)).readLine();
                    String out;
                    try { out = run(line.split("\t")); } catch (Throwable e) { out = "ERROR " + e; }
                    s.getOutputStream().write(out.getBytes(StandardCharsets.UTF_8));
                } catch (IOException e) { /* next client */ }
            }
        } catch (IOException e) { e.printStackTrace(); }
    }

    private static String run(String[] a) throws Exception {
        Robot r = new Robot();
        switch (a[0]) {
            case "windows": {
                StringBuilder b = new StringBuilder();
                for (Window w : Window.getWindows()) if (w.isVisible()) {
                    Rectangle q = w.getBounds();
                    String title = w instanceof Frame f ? f.getTitle() : w instanceof Dialog d ? d.getTitle() : "";
                    b.append(title).append('\t').append(q.x).append('\t').append(q.y).append('\t').append(q.width).append('\t')
                        .append(q.height).append('\t').append(w.isAlwaysOnTop()).append('\t').append(w.isFocused()).append('\n');
                }
                return b.toString();
            }
            case "tree": {
                StringBuilder b = new StringBuilder();
                SwingUtilities.invokeAndWait(() -> {
                    for (Window w : Window.getWindows()) if (w.isVisible()) {
                        String title = w instanceof Frame f ? f.getTitle() : "";
                        walkComponent(w, title, b);
                    }
                });
                return b.toString();
            }
            case "click": case "rclick": case "dclick": {
                int button = a[0].equals("rclick") ? InputEvent.BUTTON3_DOWN_MASK : InputEvent.BUTTON1_DOWN_MASK;
                int x = Integer.parseInt(a[1]), y = Integer.parseInt(a[2]);
                r.mouseMove(x - 3, y); r.delay(40); r.mouseMove(x, y); r.delay(150);
                for (int i = 0; i < (a[0].equals("dclick") ? 2 : 1); i++) {
                    r.mousePress(button); r.delay(70); r.mouseRelease(button); r.delay(70);
                }
                return "ok";
            }
            case "move": r.mouseMove(Integer.parseInt(a[1]), Integer.parseInt(a[2])); return "ok";
            case "wheel": r.mouseMove(Integer.parseInt(a[1]), Integer.parseInt(a[2])); r.delay(80);
                for (int i = 0, n = Integer.parseInt(a[3]); i < Math.abs(n); i++) { r.mouseWheel(Integer.signum(n)); r.delay(60); }
                return "ok";
            case "drag": {
                int x = Integer.parseInt(a[1]), y = Integer.parseInt(a[2]), x2 = Integer.parseInt(a[3]), y2 = Integer.parseInt(a[4]);
                r.mouseMove(x, y); r.delay(150); r.mousePress(InputEvent.BUTTON1_DOWN_MASK); r.delay(80);
                for (int i = 1; i <= 15; i++) { r.mouseMove(x + (x2 - x) * i / 15, y + (y2 - y) * i / 15); r.delay(30); }
                r.delay(100); r.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
                return "ok";
            }
            case "key": {
                List<Integer> codes = new ArrayList<>();
                for (String k : a[1].split("\\+")) codes.add(KeyEvent.class.getField("VK_" + k.toUpperCase(Locale.ROOT)).getInt(null));
                for (int c : codes) r.keyPress(c);
                r.delay(60);
                Collections.reverse(codes);
                for (int c : codes) r.keyRelease(c);
                return "ok";
            }
            case "paste": {
                var text = new java.awt.datatransfer.StringSelection(a[1]);
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(text, text);
                r.delay(100);
                return run(new String[] {"key", "CONTROL+V"});
            }
            case "clipboard":
                return (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(java.awt.datatransfer.DataFlavor.stringFlavor);
            case "resize": {
                SwingUtilities.invokeAndWait(() -> {
                    for (Window w : Window.getWindows()) if (w.isVisible() && w instanceof Frame f && f.getTitle().startsWith(a[1]))
                        w.setBounds(Integer.parseInt(a[2]), Integer.parseInt(a[3]), Integer.parseInt(a[4]), Integer.parseInt(a[5]));
                });
                return "ok";
            }
            default: return "ERROR unknown";
        }
    }

    private static void walkComponent(Component c, String window, StringBuilder b) {
        if (!c.isShowing()) return;
        if (c.getClass().getName().contains("skiko") || c.getClass().getName().contains("Skia") || c.getClass().getName().contains("compose")) {
            AccessibleContext x = c.getAccessibleContext();
            if (x != null && x.getAccessibleChildrenCount() > 0 && !(c instanceof Container k && k.getComponentCount() > 0 && !isCompose(x))) {
                walk(x, window, b, 0);
            }
        }
        if (c instanceof Container k) for (Component d : k.getComponents()) walkComponent(d, window, b);
    }

    private static boolean isCompose(AccessibleContext x) {
        Accessible child = x.getAccessibleChild(0);
        return child != null && child.getClass().getName().contains("ompose");
    }

    private static void walk(AccessibleContext x, String window, StringBuilder b, int depth) {
        if (depth > 80) return;
        try {
            AccessibleComponent p = x.getAccessibleComponent();
            String name = x.getAccessibleName(), desc = x.getAccessibleDescription();
            AccessibleText text = x.getAccessibleText();
            String value = "";
            if (text != null && text.getCharCount() > 0 && text.getCharCount() < 400) {
                if (x.getAccessibleEditableText() != null) value = x.getAccessibleEditableText().getTextRange(0, text.getCharCount());
            }
            AccessibleValue num = x.getAccessibleValue();
            if (num != null && num.getCurrentAccessibleValue() != null) value += " =" + num.getCurrentAccessibleValue();
            if (p != null && ((name != null && !name.isBlank()) || (desc != null && !desc.isBlank()) || !value.isBlank())) {
                Point at = p.getLocationOnScreen();
                Dimension d = p.getSize();
                if (at != null && d != null && d.width > 0 && d.height > 0)
                    b.append(window).append('\t').append(clean(name)).append('\t').append(x.getAccessibleRole()).append('\t')
                        .append(at.x).append('\t').append(at.y).append('\t').append(d.width).append('\t').append(d.height).append('\t')
                        .append(x.getAccessibleStateSet()).append('\t').append(clean(desc)).append('\t').append(clean(value)).append('\n');
            }
        } catch (RuntimeException e) { /* a node that just left the screen */ }
        int n = x.getAccessibleChildrenCount();
        for (int i = 0; i < n; i++) {
            Accessible k = x.getAccessibleChild(i);
            if (k != null && k.getAccessibleContext() != null) walk(k.getAccessibleContext(), window, b, depth + 1);
        }
    }

    private static String clean(String s) { return s == null ? "" : s.replaceAll("[\\t\\r\\n]+", " "); }
}
