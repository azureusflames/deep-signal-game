package deepsignal.gui;

import javax.swing.BorderFactory;
import javax.swing.UIManager;
import javax.swing.border.Border;
import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Colours and fonts. Everything is driven by {@link Settings}: call {@link #apply} and rebuild the
 * UI to change them. Fixed sizes in the code go through {@link #s} so they follow the text size.
 */
final class Theme {
    private Theme() {}

    /** Colour presets: name -> {bg, panel, panel2, border, text, textDim, bar, selection, button, buttonBorder, codeBg, gutter}. */
    static final Map<String, int[]> PALETTES = new LinkedHashMap<>();
    static final Map<String, String> PALETTE_NAMES = new LinkedHashMap<>();
    static final Map<String, Integer> ACCENTS = new LinkedHashMap<>();

    static {
        PALETTES.put("mission", new int[]{0x12151c, 0x181c25, 0x1f2430, 0x2a3040, 0xd8dee9, 0x8a93a6, 0x0e1117, 0x283044, 0x2e3546, 0x4a546a, 0x141821, 0x11141b});
        PALETTE_NAMES.put("mission", "Mission Control");
        PALETTES.put("deep", new int[]{0x0a0d14, 0x10141e, 0x171d2a, 0x232c3e, 0xdde6f5, 0x8c98b0, 0x070a10, 0x1f2a42, 0x253047, 0x45526e, 0x0d111a, 0x0a0d15});
        PALETTE_NAMES.put("deep", "Deep Space");
        PALETTES.put("contrast", new int[]{0x000000, 0x0b0b0b, 0x1a1a1a, 0x6a6a6a, 0xffffff, 0xc8c8c8, 0x000000, 0x333333, 0x2a2a2a, 0x9a9a9a, 0x050505, 0x000000});
        PALETTE_NAMES.put("contrast", "High Contrast");
        PALETTES.put("dusk", new int[]{0x1b1a22, 0x23212c, 0x2c2a37, 0x3b3848, 0xe6e1ee, 0x9c96ab, 0x15141b, 0x3a3550, 0x3a3648, 0x5c5670, 0x1e1d26, 0x18171f});
        PALETTE_NAMES.put("dusk", "Martian Dusk");

        ACCENTS.put("orange", 0xff8a3d);
        ACCENTS.put("blue", 0x4fc3f7);
        ACCENTS.put("green", 0x66d17a);
        ACCENTS.put("violet", 0xb388ff);
        ACCENTS.put("gold", 0xffc857);
        ACCENTS.put("pink", 0xff6fae);
    }

    static Color BG, PANEL, PANEL_2, BORDER, TEXT, TEXT_DIM, BAR, SELECTION, BUTTON, BUTTON_BORDER;
    static Color ACCENT = new Color(0xff8a3d);
    static final Color ACCENT_2 = new Color(0x4fc3f7);   // telemetry cyan
    static final Color GOOD = new Color(0x66d17a);
    static final Color BAD = new Color(0xff5f5f);
    static final Color WARN = new Color(0xffc857);
    static final Color SCIENCE = new Color(0x7fdbff);
    static final Color ANOMALY = new Color(0xd07dff);

    // code editor
    static Color CODE_BG, CODE_GUTTER;
    static Color CODE_TEXT = new Color(0xd8dee9);
    static final Color CODE_KEYWORD = new Color(0xc792ea);
    static final Color CODE_TYPE = new Color(0xffcb6b);
    static final Color CODE_STRING = new Color(0xc3e88d);
    static final Color CODE_NUMBER = new Color(0xf78c6c);
    static final Color CODE_COMMENT = new Color(0x6c7589);
    static final Color CODE_API = new Color(0x82aaff);
    static final Color CODE_CONST = new Color(0x89ddff);
    static Color CODE_CURRENT_LINE;

    /** Default font preferences, first installed one wins. Settings can override each with any installed family. */
    static final List<String> UI_PREFS = List.of("Lato", "Roboto", "Noto Sans");
    static final List<String> CODE_PREFS = List.of("Cascadia Code", "Inter", "Noto Sans");
    static final List<String> HUD_PREFS = List.of("IBM Plex Sans", "Inter", "Noto Sans");

    private static List<String> installed;
    private static String uiFamily, codeFamily, hudFamily;

    /** Text scale relative to the original 13px design. */
    private static float scale = 1f;
    /** Spacing scale: grows much more slowly than text, so bigger text doesn't balloon the layout. */
    private static float spacing = 1f;

    static Font MONO, MONO_SMALL, CONSOLE, UI, UI_BOLD, UI_SMALL, TITLE, HUD;
    /** Unscaled fonts for the planet view's overlays and the tech tree, which scale as a whole. */
    static Font F_UI, F_UI_BOLD, F_UI_SMALL, F_TITLE, F_HUD;

    static {
        apply(new Settings());
    }

    /** Scales a font size designed for the default 13px text. */
    static float s(float size) { return size * scale; }

    /** Scales spacing (padding, gaps, fixed widths). Deliberately damped compared with text. */
    static int si(int px) { return Math.round(px * spacing); }

    static float scale() { return scale; }

    static void apply(Settings st) {
        int[] p = PALETTES.getOrDefault(st.theme, PALETTES.get("mission"));
        BG = new Color(p[0]);
        PANEL = new Color(p[1]);
        PANEL_2 = new Color(p[2]);
        BORDER = new Color(p[3]);
        TEXT = new Color(p[4]);
        TEXT_DIM = new Color(p[5]);
        BAR = new Color(p[6]);
        SELECTION = new Color(p[7]);
        BUTTON = new Color(p[8]);
        BUTTON_BORDER = new Color(p[9]);
        CODE_BG = new Color(p[10]);
        CODE_GUTTER = new Color(p[11]);
        CODE_TEXT = TEXT;
        CODE_CURRENT_LINE = mix(CODE_BG, Color.WHITE, 0.04);
        ACCENT = new Color(ACCENTS.getOrDefault(st.accent, 0xff8a3d));

        uiFamily = resolve(st.uiFamily, UI_PREFS, Font.SANS_SERIF);
        codeFamily = resolve(st.codeFamily, CODE_PREFS, Font.MONOSPACED);
        hudFamily = resolve(st.hudFamily, HUD_PREFS, Font.SANS_SERIF);
        F_UI = new Font(uiFamily, Font.PLAIN, 13);
        F_UI_BOLD = F_UI.deriveFont(Font.BOLD);
        F_UI_SMALL = F_UI.deriveFont(11.5f);
        F_TITLE = F_UI.deriveFont(Font.BOLD, 15f);
        F_HUD = new Font(hudFamily, Font.BOLD, 13);

        scale = st.uiFont / 13f;
        spacing = 1f + (scale - 1f) * 0.35f;
        UI = new Font(uiFamily, Font.PLAIN, Math.round(st.uiFont));
        UI_BOLD = UI.deriveFont(Font.BOLD);
        UI_SMALL = UI.deriveFont(s(11.5f));
        TITLE = UI.deriveFont(Font.BOLD, s(15f));
        HUD = new Font(hudFamily, Font.BOLD, Math.round(st.uiFont));
        MONO = new Font(codeFamily, Font.PLAIN, Math.round(st.codeFont));
        MONO_SMALL = new Font(codeFamily, Font.PLAIN, Math.round(s(12.5f)));
        CONSOLE = new Font(codeFamily, Font.PLAIN, Math.round(st.consoleFont));
    }

    static Color alpha(Color c, int a) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a))); }

    static Color mix(Color a, Color b, double t) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t), (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    /** CSS colour for HTML text. */
    static String hex(Color c) { return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue()); }

    static Border pad(int t, int l, int b, int r) { return BorderFactory.createEmptyBorder(si(t), si(l), si(b), si(r)); }

    /** Every font family installed on this machine. */
    static List<String> installedFamilies() {
        if (installed == null)
            installed = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        return installed;
    }

    /** The user's choice if it's installed, else the first installed preference, else a logical font. */
    static String resolve(String chosen, List<String> prefs, String fallback) {
        if (chosen != null && !chosen.isBlank() && installedFamilies().contains(chosen)) return chosen;
        for (String n : prefs) if (installedFamilies().contains(n)) return n;
        return fallback;
    }

    static String uiFamily() { return uiFamily; }

    static String codeFamily() { return codeFamily; }

    static String hudFamily() { return hudFamily; }

    /** Dark defaults for stock Swing widgets we don't paint ourselves. */
    static void install() {
        UIManager.put("Panel.background", PANEL);
        UIManager.put("Label.foreground", TEXT);
        UIManager.put("Label.font", UI);
        UIManager.put("ScrollPane.background", PANEL);
        UIManager.put("Viewport.background", PANEL);
        UIManager.put("SplitPane.background", BG);
        UIManager.put("SplitPane.dividerSize", 5);
        UIManager.put("SplitPaneDivider.border", BorderFactory.createEmptyBorder());
        UIManager.put("SplitPane.border", BorderFactory.createEmptyBorder());
        UIManager.put("ScrollBar.width", si(11));
        UIManager.put("ScrollBarUI", DarkScrollBarUI.class.getName());
        UIManager.put("ScrollBar.background", PANEL);
        UIManager.put("ScrollBar.thumb", BORDER);
        UIManager.put("ScrollBar.track", PANEL);
        UIManager.put("ToolTip.background", PANEL_2);
        UIManager.put("ToolTip.foreground", TEXT);
        UIManager.put("ToolTip.font", UI_SMALL);
        UIManager.put("ToolTip.border", BorderFactory.createLineBorder(BORDER));
        UIManager.put("List.background", PANEL);
        UIManager.put("List.foreground", TEXT);
        UIManager.put("Slider.background", PANEL);
        UIManager.put("OptionPane.background", PANEL);
        UIManager.put("OptionPane.messageForeground", TEXT);
        UIManager.put("OptionPane.messageFont", UI);
        UIManager.put("OptionPane.buttonFont", UI);
        UIManager.put("TextField.font", UI);
        UIManager.put("PopupMenu.background", PANEL_2);
        UIManager.put("PopupMenu.border", BorderFactory.createLineBorder(BORDER));
    }
}
