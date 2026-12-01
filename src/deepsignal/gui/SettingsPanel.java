package deepsignal.gui;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Map;
import java.util.function.Consumer;

/** Text sizes, window scale, colours and sound. Changes apply right away (scale after a restart). */
final class SettingsPanel extends JPanel {
    private final Settings settings;
    private final Runnable onApply;
    private final float startupScale;

    SettingsPanel(Settings settings, float startupScale, Runnable onApply) {
        super(new BorderLayout());
        this.settings = settings;
        this.onApply = onApply;
        this.startupScale = startupScale;
        setBackground(Theme.BG);

        JPanel col = new JPanel();
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setBackground(Theme.BG);
        col.setBorder(Theme.pad(18, 28, 28, 28));

        JLabel title = new JLabel("SETTINGS");
        title.setFont(Theme.HUD.deriveFont(Theme.s(20f)));
        title.setForeground(Theme.ACCENT);
        title.setAlignmentX(LEFT_ALIGNMENT);
        col.add(title);
        col.add(note("Saved on this machine only (saves/settings.properties). Changes apply immediately."));
        col.add(Box.createVerticalStrut(Theme.si(18)));

        col.add(section("TEXT SIZE"));
        col.add(row("Interface", "Menus, buttons, briefings, the planet HUD.",
                stepper(settings.uiFont, 10, 26, 2, v -> settings.uiFont = v), sample("Mission Control", Theme.UI)));
        col.add(row("Code editor", "The Java editor (its own size, separate from the interface).",
                stepper(settings.codeFont, 10, 30, 2, v -> settings.codeFont = v), sample("probe.move(Direction.EAST);", Theme.MONO)));
        col.add(row("Telemetry console", "The log under the planet view (its own size).",
                stepper(settings.consoleFont, 9, 26, 2, v -> settings.consoleFont = v), sample("T+42  Core sample extracted", Theme.CONSOLE)));

        col.add(Box.createVerticalStrut(Theme.si(16)));
        col.add(section("FONTS"));
        col.add(row("Interface font", "Menus, buttons, briefings. Default: " + String.join(", ", Theme.UI_PREFS) + ".",
                fontButton("Interface font", settings.uiFamily, Theme.uiFamily(), Theme.UI_PREFS, Font.PLAIN, v -> settings.uiFamily = v), null));
        col.add(row("Code font", "The code editor and telemetry console. Default: " + String.join(", ", Theme.CODE_PREFS) + ".",
                fontButton("Code font", settings.codeFamily, Theme.codeFamily(), Theme.CODE_PREFS, Font.PLAIN, v -> settings.codeFamily = v), null));
        col.add(row("HUD font", "Numbers and headings on the planet view, titles (bold). Default: " + String.join(", ", Theme.HUD_PREFS) + ".",
                fontButton("HUD font", settings.hudFamily, Theme.hudFamily(), Theme.HUD_PREFS, Font.BOLD, v -> settings.hudFamily = v), null));

        col.add(Box.createVerticalStrut(Theme.si(16)));
        col.add(section("WINDOW SCALE"));
        JPanel scales = flow();
        for (float sc : new float[]{1f, 1.25f, 1.5f, 1.75f, 2f}) {
            TabButton b = new TabButton(Math.round(sc * 100) + "%", Theme.UI_BOLD);
            b.setSelectedTab(Math.abs(settings.uiScale - sc) < 0.01);
            b.addActionListener(e -> {
                settings.uiScale = sc;
                settings.save();
                onApply.run();
            });
            scales.add(b);
        }
        String scaleNote = Math.abs(settings.uiScale - startupScale) > 0.01
                ? "Restart Deep Signal to apply " + Math.round(settings.uiScale * 100) + "%."
                : "Scales the whole window, for high-resolution screens. Takes effect after a restart.";
        col.add(row("Scale", scaleNote, scales, null));

        col.add(Box.createVerticalStrut(Theme.si(16)));
        col.add(section("GRAPHICS"));
        JPanel pipes = flow();
        String[][] modes = {{"standard", "Standard"}, {"opengl", "OpenGL"}, {"software", "Software"}};
        for (String[] m : modes) {
            TabButton b = new TabButton(m[1], Theme.UI_BOLD);
            b.setSelectedTab(settings.renderer.equals(m[0]));
            b.addActionListener(e -> {
                settings.renderer = m[0];
                settings.save();
                onApply.run();
            });
            pipes.add(b);
        }
        String active = System.getProperty("sun.java2d.opengl") != null ? "OpenGL"
                : "false".equals(System.getProperty("sun.java2d.xrender")) ? "Software" : "Standard";
        String pipeNote = "If the game (or your whole system) lags, try OpenGL; if OpenGL shows a blank or glitchy window, "
                + "use Software. Takes effect after a restart. Running now: " + active + ".";
        col.add(row("Rendering", pipeNote, pipes, null));

        col.add(Box.createVerticalStrut(Theme.si(16)));
        col.add(section("COLOURS"));
        JPanel themes = flow();
        for (Map.Entry<String, int[]> e : Theme.PALETTES.entrySet())
            themes.add(new Swatch(Theme.PALETTE_NAMES.get(e.getKey()), e.getValue(), e.getKey().equals(settings.theme), () -> {
                settings.theme = e.getKey();
                apply();
            }));
        col.add(row("Theme", "Window and panel colours.", themes, null));
        JPanel accents = flow();
        for (Map.Entry<String, Integer> e : Theme.ACCENTS.entrySet())
            accents.add(new Dot(new Color(e.getValue()), e.getKey().equals(settings.accent), () -> {
                settings.accent = e.getKey();
                apply();
            }));
        col.add(row("Accent", "Highlights, selected tabs and the main buttons.", accents, null));

        col.add(Box.createVerticalStrut(Theme.si(16)));
        col.add(section("SOUND"));
        JPanel sound = flow();
        TabButton on = new TabButton("On", Theme.UI_BOLD), off = new TabButton("Off", Theme.UI_BOLD);
        on.setSelectedTab(settings.sound);
        off.setSelectedTab(!settings.sound);
        on.addActionListener(e -> { settings.sound = true; apply(); });
        off.addActionListener(e -> { settings.sound = false; apply(); });
        sound.add(on);
        sound.add(off);
        col.add(row("Sound effects", "Replay sounds, transmissions and purchases.", sound, null));

        col.add(Box.createVerticalStrut(Theme.si(24)));
        FlatButton reset = new FlatButton("Reset to defaults", Theme.BUTTON);
        reset.addActionListener(e -> {
            Settings d = new Settings();
            settings.uiFont = d.uiFont;
            settings.codeFont = d.codeFont;
            settings.consoleFont = d.consoleFont;
            settings.uiScale = d.uiScale;
            settings.theme = d.theme;
            settings.accent = d.accent;
            settings.sound = d.sound;
            settings.uiFamily = d.uiFamily;
            settings.codeFamily = d.codeFamily;
            settings.hudFamily = d.hudFamily;
            settings.renderer = d.renderer;
            apply();
        });
        JPanel resetRow = flow();
        resetRow.add(reset);
        col.add(resetRow);
        col.add(Box.createVerticalGlue());

        JScrollPane sp = new JScrollPane(col);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(Theme.BG);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        add(sp, BorderLayout.CENTER);
    }

    private void apply() {
        settings.save();
        onApply.run();
    }

    private static JPanel flow() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.si(8), 0));
        p.setOpaque(false);
        return p;
    }

    private static JLabel section(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.UI_BOLD.deriveFont(Theme.s(12f)));
        l.setForeground(Theme.ACCENT);
        l.setBorder(Theme.pad(0, 0, 8, 0));
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    private static JLabel note(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.UI_SMALL);
        l.setForeground(Theme.TEXT_DIM);
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    private static JLabel sample(String text, Font f) {
        JLabel l = new JLabel(text);
        l.setFont(f);
        l.setForeground(Theme.TEXT);
        return l;
    }

    /** Label + description on the left, control (and optional sample) on the right. */
    private static JComponent row(String name, String desc, JComponent control, JComponent sample) {
        JPanel p = new JPanel(new BorderLayout(Theme.si(20), 0));
        p.setBackground(Theme.PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BORDER), Theme.pad(12, 16, 12, 16)));
        JPanel text = new JPanel(new BorderLayout(0, Theme.si(2)));
        text.setOpaque(false);
        JLabel n = new JLabel(name);
        n.setFont(Theme.UI_BOLD);
        n.setForeground(Theme.TEXT);
        text.add(n, BorderLayout.NORTH);
        JLabel d = new JLabel("<html><body style='width:" + Theme.si(280) + "px'>" + desc + "</body></html>");
        d.setFont(Theme.UI_SMALL);
        d.setForeground(Theme.TEXT_DIM);
        text.add(d, BorderLayout.CENTER);
        p.add(text, BorderLayout.WEST);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.si(16), 0));
        right.setOpaque(false);
        right.add(control);
        if (sample != null) right.add(sample);
        p.add(right, BorderLayout.CENTER);
        p.setAlignmentX(LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Theme.si(1100), p.getPreferredSize().height));
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setBorder(Theme.pad(0, 0, 8, 0));
        wrap.add(p);
        wrap.setAlignmentX(LEFT_ALIGNMENT);
        wrap.setMaximumSize(new Dimension(Theme.si(1100), p.getPreferredSize().height + Theme.si(8)));
        return wrap;
    }

    private JComponent stepper(float value, int min, int max, int step, Consumer<Float> set) {
        JPanel p = flow();
        FlatButton minus = new FlatButton("-", Theme.BUTTON), plus = new FlatButton("+", Theme.BUTTON);
        JLabel v = new JLabel(Math.round(value) + " px");
        v.setFont(Theme.HUD);
        v.setForeground(Theme.TEXT);
        v.setPreferredSize(new Dimension(Theme.si(64), Theme.si(30)));
        v.setHorizontalAlignment(JLabel.CENTER);
        minus.setEnabled(value > min);
        plus.setEnabled(value < max);
        minus.addActionListener(e -> { set.accept(Math.max(min, value - step)); apply(); });
        plus.addActionListener(e -> { set.accept(Math.min(max, value + step)); apply(); });
        p.add(minus);
        p.add(v);
        p.add(plus);
        return p;
    }

    /** Shows the font in use (in that font); click to pick another from what's installed. */
    private JComponent fontButton(String title, String chosen, String inUse, java.util.List<String> prefs, int style, Consumer<String> set) {
        JPanel p = flow();
        FlatButton b = new FlatButton(inUse + (chosen.isBlank() ? "  (automatic)" : ""), Theme.BUTTON);
        b.setFont(new Font(inUse, style, Math.round(Theme.s(14f))));
        b.setToolTipText("Choose from the fonts installed on this computer");
        b.addActionListener(e -> FontPicker.show(javax.swing.SwingUtilities.getWindowAncestor(this), title, chosen, prefs, style,
                "Deep Signal 0123 T+42", v -> {
                    set.accept(v);
                    apply();
                }));
        p.add(b);
        if (!chosen.isBlank()) {
            FlatButton auto = new FlatButton("Use default", Theme.BUTTON);
            auto.setFont(Theme.UI_SMALL.deriveFont(Font.BOLD));
            auto.addActionListener(e -> {
                set.accept("");
                apply();
            });
            p.add(auto);
        }
        return p;
    }

    /** A theme preset: a mini preview of its colours plus the name. */
    private static final class Swatch extends JComponent {
        private final String name;
        private final int[] pal;
        private final boolean selected;

        Swatch(String name, int[] pal, boolean selected, Runnable onClick) {
            this.name = name;
            this.pal = pal;
            this.selected = selected;
            setPreferredSize(new Dimension(Theme.si(130), Theme.si(74)));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(name);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) { onClick.run(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth() - 2, h = getHeight() - 2, arc = Theme.si(10);
            g.setColor(new Color(pal[0]));
            g.fillRoundRect(1, 1, w, h, arc, arc);
            g.setColor(new Color(pal[1]));
            g.fillRect(Theme.si(8), Theme.si(8), Theme.si(32), h - Theme.si(30));
            g.setColor(new Color(pal[8]));
            g.fillRoundRect(Theme.si(46), Theme.si(10), Theme.si(40), Theme.si(14), 6, 6);
            g.setColor(new Color(pal[4]));
            g.fillRect(Theme.si(46), Theme.si(30), Theme.si(60), Theme.si(4));
            g.setColor(new Color(pal[5]));
            g.fillRect(Theme.si(46), Theme.si(38), Theme.si(44), Theme.si(4));
            g.setFont(Theme.UI_SMALL.deriveFont(Font.BOLD));
            g.setColor(new Color(pal[4]));
            g.drawString(name, Theme.si(8), h - Theme.si(6));
            g.setColor(selected ? Theme.ACCENT : new Color(pal[9]));
            g.setStroke(new BasicStroke(selected ? 3f : 1.2f));
            g.drawRoundRect(1, 1, w, h, arc, arc);
        }
    }

    /** An accent colour choice. */
    private static final class Dot extends JComponent {
        private final Color color;
        private final boolean selected;

        Dot(Color color, boolean selected, Runnable onClick) {
            this.color = color;
            this.selected = selected;
            setPreferredSize(new Dimension(Theme.si(36), Theme.si(36)));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) { onClick.run(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int d = getWidth() - Theme.si(8);
            g.setColor(color);
            g.fillOval(Theme.si(4), Theme.si(4), d, d);
            if (selected) {
                g.setColor(Theme.TEXT);
                g.setStroke(new BasicStroke(2.5f));
                g.drawOval(1, 1, getWidth() - 3, getHeight() - 3);
            }
        }
    }
}
