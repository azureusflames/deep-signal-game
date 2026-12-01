package deepsignal.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;

/** Small vector icons (the UI font has no star or diamond glyphs). */
final class Icons {
    private Icons() {}

    static void star(Graphics2D g, double cx, double cy, double r, boolean filled, Color c) {
        Path2D p = new Path2D.Double();
        for (int k = 0; k < 10; k++) {
            double a = -Math.PI / 2 + k * Math.PI / 5;
            double rr = k % 2 == 0 ? r : r * 0.45;
            double x = cx + Math.cos(a) * rr, y = cy + Math.sin(a) * rr;
            if (k == 0) p.moveTo(x, y);
            else p.lineTo(x, y);
        }
        p.closePath();
        if (filled) {
            g.setColor(c);
            g.fill(p);
        } else {
            g.setColor(Theme.alpha(c, 110));
            g.setStroke(new BasicStroke(1.1f));
            g.draw(p);
        }
    }

    static void diamond(Graphics2D g, double cx, double cy, double r, boolean filled, Color c) {
        Path2D p = new Path2D.Double();
        p.moveTo(cx, cy - r);
        p.lineTo(cx + r * 0.75, cy);
        p.lineTo(cx, cy + r);
        p.lineTo(cx - r * 0.75, cy);
        p.closePath();
        if (filled) {
            g.setColor(c);
            g.fill(p);
        } else {
            g.setColor(Theme.alpha(c, 90));
            g.setStroke(new BasicStroke(1f));
            g.draw(p);
        }
    }

    static void lock(Graphics2D g, int x, int y, Color c) {
        g.setColor(c);
        g.setStroke(new BasicStroke(1.4f));
        g.drawArc(x + 2, y, 6, 7, 0, 180);
        g.fillRoundRect(x, y + 4, 10, 7, 2, 2);
    }
}
