package deepsignal.gui;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Per-machine display and sound preferences. Stored in saves/settings.properties (not synced). */
final class Settings {
    private static final Path FILE = Path.of("saves", "settings.properties");

    static final float DEFAULT_UI = 14f, DEFAULT_CODE = 15f, DEFAULT_CONSOLE = 14f, DEFAULT_SCALE = 1f;

    float uiFont = DEFAULT_UI;
    float codeFont = DEFAULT_CODE;
    float consoleFont = DEFAULT_CONSOLE;
    /** Whole-window scale (HiDPI). Applied at startup, so changing it needs a restart. */
    float uiScale = DEFAULT_SCALE;
    String theme = "mission";
    String accent = "orange";
    boolean sound = true;
    /** Chosen font families; empty means "automatic" (the preference lists in Theme). */
    String uiFamily = "", codeFamily = "", hudFamily = "";
    /** Java2D pipeline: "standard", "opengl" or "software". Applied at startup. */
    String renderer = "standard";

    static Settings load() {
        Settings s = new Settings();
        if (!Files.exists(FILE)) return s;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(FILE)) {
            p.load(r);
        } catch (IOException e) {
            return s;
        }
        s.uiFont = num(p, "uiFont", DEFAULT_UI, 10, 26);
        s.codeFont = num(p, "codeFont", DEFAULT_CODE, 10, 30);
        s.consoleFont = num(p, "consoleFont", DEFAULT_CONSOLE, 9, 26);
        s.uiScale = num(p, "uiScale", DEFAULT_SCALE, 1, 3);
        s.theme = p.getProperty("theme", s.theme);
        s.accent = p.getProperty("accent", s.accent);
        s.sound = !"false".equals(p.getProperty("sound"));
        s.uiFamily = p.getProperty("uiFamily", "");
        s.codeFamily = p.getProperty("codeFamily", "");
        s.hudFamily = p.getProperty("hudFamily", "");
        s.renderer = p.getProperty("renderer", "standard");
        return s;
    }

    private static float num(Properties p, String key, float def, float min, float max) {
        try {
            return Math.max(min, Math.min(max, Float.parseFloat(p.getProperty(key, String.valueOf(def)))));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    void save() {
        Properties p = new Properties();
        p.setProperty("uiFont", String.valueOf(uiFont));
        p.setProperty("codeFont", String.valueOf(codeFont));
        p.setProperty("consoleFont", String.valueOf(consoleFont));
        p.setProperty("uiScale", String.valueOf(uiScale));
        p.setProperty("theme", theme);
        p.setProperty("accent", accent);
        p.setProperty("sound", String.valueOf(sound));
        p.setProperty("uiFamily", uiFamily);
        p.setProperty("codeFamily", codeFamily);
        p.setProperty("hudFamily", hudFamily);
        p.setProperty("renderer", renderer);
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer w = Files.newBufferedWriter(FILE)) {
                p.store(w, "Deep Signal display settings (this machine only)");
            }
        } catch (IOException ignored) {
            // settings are a convenience
        }
    }
}
