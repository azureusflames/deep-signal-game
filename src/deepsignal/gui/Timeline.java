package deepsignal.gui;

import deepsignal.engine.Frame;
import deepsignal.engine.World;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;

/** Scrubbable timeline with markers for notable events. */
final class Timeline extends JComponent {
    private record Marker(int index, Color color) {}

    private static final int PAD = 10;
    private int count;
    private double pos;
    private final List<Marker> markers = new ArrayList<>();
    private DoubleConsumer onSeek = v -> {};

    Timeline() {
        setPreferredSize(new Dimension(200, 26));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText("Drag to scrub through the telemetry");
        MouseAdapter m = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) { seekTo(e.getX()); }

            @Override
            public void mouseDragged(MouseEvent e) { seekTo(e.getX()); }
        };
        addMouseListener(m);
        addMouseMotionListener(m);
    }

    void onSeek(DoubleConsumer c) { onSeek = c; }

    void setWorld(World w) {
        markers.clear();
        if (w == null) {
            count = 0;
            repaint();
            return;
        }
        List<Frame> frames = w.frames();
        count = frames.size();
        for (int i = 0; i < frames.size(); i++) {
            Frame f = frames.get(i);
            if (f.actionStep() != 0) continue;
            switch (f.action()) {
                case "drill" -> markers.add(new Marker(i, Theme.ACCENT_2));
                case "drill-anomaly" -> markers.add(new Marker(i, Theme.ANOMALY));
                case "transmit" -> markers.add(new Marker(i, Theme.GOOD));
                case "crater" -> markers.add(new Marker(i, Theme.BAD));
                default -> { }
            }
        }
        markers.add(new Marker(count - 1, w.outcome() == World.Outcome.SUCCESS ? Theme.GOOD : Theme.BAD));
        repaint();
    }

    void setPos(double p) {
        pos = p;
        repaint();
    }

    private void seekTo(int x) {
        if (count < 2) return;
        double frac = Math.max(0, Math.min(1, (x - PAD) / (double) (getWidth() - 2 * PAD)));
        onSeek.accept(frac * (count - 1));
    }

    private int xFor(double index) {
        if (count < 2) return PAD;
        return (int) (PAD + index / (count - 1) * (getWidth() - 2 * PAD));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int cy = getHeight() / 2;
        g.setColor(Theme.PANEL_2);
        g.fillRoundRect(PAD, cy - 3, getWidth() - 2 * PAD, 6, 6, 6);
        if (count >= 2) {
            g.setColor(Theme.alpha(Theme.ACCENT, 170));
            g.fillRoundRect(PAD, cy - 3, xFor(pos) - PAD, 6, 6, 6);
            for (Marker m : markers) {
                g.setColor(m.color());
                int x = xFor(m.index());
                g.fillRect(x - 1, cy - 8, 2, 16);
            }
            int tx = xFor(pos);
            g.setColor(Color.WHITE);
            g.fillOval(tx - 6, cy - 6, 12, 12);
            g.setColor(Theme.ACCENT);
            g.drawOval(tx - 6, cy - 6, 12, 12);
        }
        g.dispose();
    }
}
