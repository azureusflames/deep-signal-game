package deepsignal.gui;

import deepsignal.engine.World;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.BorderLayout;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/** Telemetry console: system messages plus the probe's log, revealed in sync with playback. */
final class Console extends JPanel {
    private record Line(String text, Color color, boolean bold) {}

    private final JTextPane pane = new JTextPane();
    private final List<Line> system = new ArrayList<>();
    private List<World.LogLine> telemetry = List.of();
    private String telemetryHeader;
    private int shown;

    Console() {
        super(new BorderLayout());
        pane.setEditable(false);
        pane.setBackground(Theme.CODE_GUTTER);
        pane.setFont(Theme.CONSOLE);
        pane.setBorder(Theme.pad(6, 10, 6, 10));
        JScrollPane sp = new JScrollPane(pane);
        sp.setBorder(BorderFactory.createEmptyBorder());
        add(sp, BorderLayout.CENTER);
    }

    void clear() {
        system.clear();
        telemetry = List.of();
        telemetryHeader = null;
        shown = 0;
        pane.setText("");
    }

    void system(String text, Color c) { system(text, c, false); }

    void system(String text, Color c, boolean bold) {
        Line l = new Line(text, c, bold);
        system.add(l);
        if (telemetryHeader == null) append(l);
        else rebuild(shown);
    }

    void setTelemetry(String header, List<World.LogLine> logs) {
        telemetry = logs;
        telemetryHeader = header;
        shown = 0;
        rebuild(0);
    }

    /** Reveal telemetry up to the given probe tick. */
    void syncTo(int tick) {
        int count = 0;
        while (count < telemetry.size() && telemetry.get(count).tick() <= tick) count++;
        if (count == shown) return;
        if (count < shown) {
            rebuild(count);
            return;
        }
        for (int i = shown; i < count; i++) append(lineFor(telemetry.get(i)));
        shown = count;
    }

    private void rebuild(int count) {
        pane.setText("");
        for (Line l : system) append(l);
        if (telemetryHeader != null) append(new Line(telemetryHeader, Theme.TEXT_DIM, true));
        for (int i = 0; i < count; i++) append(lineFor(telemetry.get(i)));
        shown = count;
    }

    private static Line lineFor(World.LogLine l) {
        String tag = String.format("T+%-4d ", l.tick());
        return l.event() ? new Line(tag + l.text(), Theme.ACCENT_2, false)
                : new Line(tag + "LOG  " + l.text(), Theme.TEXT, false);
    }

    private void append(Line l) {
        StyledDocument doc = pane.getStyledDocument();
        SimpleAttributeSet s = new SimpleAttributeSet();
        StyleConstants.setForeground(s, l.color());
        StyleConstants.setBold(s, l.bold());
        try {
            doc.insertString(doc.getLength(), l.text() + "\n", s);
        } catch (BadLocationException ignored) {
            // cannot happen at end of document
        }
        pane.setCaretPosition(doc.getLength());
    }
}
