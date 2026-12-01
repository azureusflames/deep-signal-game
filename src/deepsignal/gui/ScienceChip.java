package deepsignal.gui;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;

/** Science balance pill. Counts up with a glow when you earn some. */
final class ScienceChip extends JComponent {
    private int target;
    private double shown;
    private double glow;
    private final Timer timer;

    ScienceChip(int value) {
        target = value;
        shown = value;
        setToolTipText("Science: earned from first clears, new personal bests and anomalies. Spend it in the R&D Lab.");
        timer = new Timer(16, e -> {
            double diff = target - shown;
            if (Math.abs(diff) < 0.5) shown = target;
            else shown += diff * 0.12 + Math.signum(diff) * 0.3;
            glow = Math.max(0, glow - 0.015);
            repaint();
            if (shown == target && glow == 0) ((Timer) e.getSource()).stop();
        });
    }

    void setValue(int v, boolean animate) {
        if (v > target && animate) glow = 1;
        target = v;
        if (!animate) shown = v;
        if (animate) timer.start();
        else repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        java.awt.FontMetrics a = getFontMetrics(Theme.HUD.deriveFont(Theme.s(14f))), b = getFontMetrics(Theme.UI_BOLD.deriveFont(Theme.s(10.5f)));
        int h = Math.max(Theme.si(30), a.getHeight() + Theme.si(8));
        return new Dimension(h + a.stringWidth("00000") + b.stringWidth("SCIENCE") + Theme.si(16), h);
    }

    static void paintIcon(Graphics2D g, int cx, int cy, int r) {
        Polygon hex = new Polygon();
        for (int k = 0; k < 6; k++) {
            double a = Math.PI / 6 + k * Math.PI / 3;
            hex.addPoint((int) Math.round(cx + Math.cos(a) * r), (int) Math.round(cy + Math.sin(a) * r));
        }
        g.setColor(Theme.alpha(Theme.SCIENCE, 60));
        g.fillPolygon(hex);
        g.setColor(Theme.SCIENCE);
        g.setStroke(new BasicStroke(1.6f));
        g.drawPolygon(hex);
        g.fillOval(cx - r / 3, cy - r / 3, 2 * (r / 3) + 1, 2 * (r / 3) + 1);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int h = getHeight();
        if (glow > 0) {
            g.setColor(Theme.alpha(Theme.SCIENCE, (int) (90 * glow)));
            g.fillRoundRect(0, 0, getWidth(), h, h, h);
        }
        g.setColor(Theme.alpha(Theme.SCIENCE, 30));
        g.fillRoundRect(2, 2, getWidth() - 4, h - 4, h - 4, h - 4);
        g.setColor(Theme.alpha(Theme.SCIENCE, 120));
        g.drawRoundRect(2, 2, getWidth() - 5, h - 5, h - 4, h - 4);
        paintIcon(g, h / 2 + 2, h / 2, Math.max(7, h / 4));
        g.setFont(Theme.HUD.deriveFont(Theme.s(14f)));
        FontMetrics fm = g.getFontMetrics();
        String v = String.valueOf((int) Math.round(shown));
        g.setColor(Theme.TEXT);
        int tx = h - 2;
        g.drawString(v, tx, (h + fm.getAscent() - fm.getDescent()) / 2);
        g.setFont(Theme.UI_BOLD.deriveFont(Theme.s(10.5f)));
        g.setColor(Theme.SCIENCE);
        g.drawString("SCIENCE", tx + fm.stringWidth(v) + Theme.si(6), (h + fm.getAscent() - fm.getDescent()) / 2 - 1);
        g.dispose();
    }
}
