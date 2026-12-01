package deepsignal.gui;

import deepsignal.api.Tile;
import deepsignal.engine.Level;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/** Procedurally painted terrain sprites, cached per tile size. */
final class TileArt {
    private TileArt() {}

    private static final int VARIANTS = 4;
    private static int cachedSize = -1;
    private static Level.Planet cachedPlanet;
    private static boolean icy;
    private static BufferedImage[] ground, sand, rock, crater, ice, crack, geyser;

    static synchronized void ensure(int size, Level.Planet planet) {
        if (size == cachedSize && planet == cachedPlanet) return;
        cachedSize = size;
        cachedPlanet = planet;
        icy = planet == Level.Planet.EUROPA;
        ground = new BufferedImage[VARIANTS];
        sand = new BufferedImage[VARIANTS];
        rock = new BufferedImage[VARIANTS];
        crater = new BufferedImage[VARIANTS];
        ice = new BufferedImage[VARIANTS];
        crack = new BufferedImage[VARIANTS];
        geyser = new BufferedImage[VARIANTS];
        for (int v = 0; v < VARIANTS; v++) {
            ground[v] = ground(size, v);
            sand[v] = sand(size, v);
            rock[v] = rock(size, v);
            crater[v] = crater(size, v);
            ice[v] = ice(size, v);
            crack[v] = crack(size, v);
            geyser[v] = geyser(size, v);
        }
    }

    /** Base sprite for a tile. SAMPLE and BEACON draw on ground; their props are animated separately. */
    static BufferedImage sprite(Tile t, int x, int y) {
        int v = hash(x, y) % VARIANTS;
        return switch (t) {
            case SAND -> sand[v];
            case ROCK -> rock[v];
            case CRATER -> crater[v];
            case ICE -> ice[v];
            case CRACK -> crack[v];
            case GEYSER -> geyser[v];
            default -> ground[v];
        };
    }

    static int hash(int x, int y) {
        int h = x * 73856093 ^ y * 19349663;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return h & 0x7fffffff;
    }

    private static Graphics2D gfx(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        return g;
    }

    private static void paintGround(Graphics2D g, int s, Random r) {
        int dr = r.nextInt(16) - 8, dg = r.nextInt(10) - 5;
        g.setColor(icy ? new Color(196 + dg, 210 + dg, 224 + dg) : new Color(166 + dr, 82 + dg, 48 + dg));
        g.fillRect(0, 0, s, s);
        for (int i = 0; i < s * s / 14; i++) {        // dust (or frost) speckle
            int x = r.nextInt(s), y = r.nextInt(s);
            if (icy) g.setColor(r.nextBoolean() ? new Color(240, 248, 255, 120) : new Color(140, 160, 185, 90));
            else g.setColor(r.nextBoolean() ? new Color(196, 110, 70, 90) : new Color(110, 50, 30, 80));
            g.fillRect(x, y, 1, 1);
        }
        int pebbles = 1 + r.nextInt(3);
        for (int i = 0; i < pebbles; i++) {
            double pr = s * (0.03 + r.nextDouble() * 0.04);
            double px = r.nextDouble() * (s - 2 * pr), py = r.nextDouble() * (s - 2 * pr);
            g.setColor(icy ? new Color(120, 135, 160, 150) : new Color(90, 42, 26, 160));
            g.fill(new Ellipse2D.Double(px, py + pr * 0.3, pr * 2, pr * 1.5));
            g.setColor(icy ? new Color(250, 252, 255, 160) : new Color(200, 120, 80, 150));
            g.fill(new Ellipse2D.Double(px + pr * 0.3, py, pr * 1.2, pr * 0.8));
        }
        g.setColor(new Color(0, 0, 0, 22));                 // faint grid seam
        g.drawLine(s - 1, 0, s - 1, s - 1);
        g.drawLine(0, s - 1, s - 1, s - 1);
    }

    private static BufferedImage ground(int s, int v) {
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = gfx(img);
        paintGround(g, s, new Random(1000 + v));
        g.dispose();
        return img;
    }

    private static BufferedImage sand(int s, int v) {
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = gfx(img);
        Random r = new Random(2000 + v);
        g.setColor(new Color(212 + r.nextInt(10), 146 + r.nextInt(10), 84));
        g.fillRect(0, 0, s, s);
        g.setStroke(new BasicStroke(Math.max(1f, s / 22f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 3; i++) {
            double y = s * (0.22 + i * 0.28) + r.nextDouble() * s * 0.08;
            Path2D dune = new Path2D.Double();
            dune.moveTo(-2, y);
            dune.curveTo(s * 0.3, y - s * 0.12, s * 0.6, y + s * 0.12, s + 2, y - s * 0.02);
            g.setColor(new Color(160, 96, 50, 120));
            g.translate(0, Math.max(1, s / 24.0));
            g.draw(dune);
            g.translate(0, -Math.max(1, s / 24.0));
            g.setColor(new Color(246, 200, 140, 170));
            g.draw(dune);
        }
        g.setColor(new Color(0, 0, 0, 18));
        g.drawLine(s - 1, 0, s - 1, s - 1);
        g.drawLine(0, s - 1, s - 1, s - 1);
        g.dispose();
        return img;
    }

    private static BufferedImage rock(int s, int v) {
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = gfx(img);
        Random r = new Random(3000 + v);
        paintGround(g, s, new Random(1000 + v));
        double cx = s * (0.48 + r.nextDouble() * 0.06), cy = s * (0.5 + r.nextDouble() * 0.05);
        double rad = s * (0.36 + r.nextDouble() * 0.06);
        int n = 9;
        Polygon p = new Polygon();
        for (int i = 0; i < n; i++) {
            double a = 2 * Math.PI * i / n + r.nextDouble() * 0.3;
            double rr = rad * (0.72 + r.nextDouble() * 0.28);
            p.addPoint((int) (cx + Math.cos(a) * rr), (int) (cy + Math.sin(a) * rr * 0.85));
        }
        g.setColor(new Color(0, 0, 0, 80));                     // shadow
        g.fill(new Ellipse2D.Double(cx - rad * 0.95, cy + rad * 0.25, rad * 2.1, rad * 0.9));
        g.setPaint(icy ? new GradientPaint((float) (cx - rad), (float) (cy - rad), new Color(150, 162, 182),
                (float) (cx + rad), (float) (cy + rad), new Color(58, 66, 84))
                : new GradientPaint((float) (cx - rad), (float) (cy - rad), new Color(158, 128, 112),
                (float) (cx + rad), (float) (cy + rad), new Color(70, 52, 46)));
        g.fillPolygon(p);
        g.setColor(new Color(200, 172, 150, 150));               // lit edge
        g.setStroke(new BasicStroke(Math.max(1f, s / 30f)));
        for (int i = 0; i < n / 2; i++)
            g.drawLine(p.xpoints[(i + 5) % n], p.ypoints[(i + 5) % n], p.xpoints[(i + 6) % n], p.ypoints[(i + 6) % n]);
        g.setColor(new Color(40, 28, 24, 160));                  // crack
        g.drawLine((int) (cx - rad * 0.2), (int) (cy - rad * 0.3), (int) (cx + rad * 0.1), (int) (cy + rad * 0.2));
        g.dispose();
        return img;
    }

    private static BufferedImage crater(int s, int v) {
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = gfx(img);
        Random r = new Random(4000 + v);
        paintGround(g, s, new Random(1000 + v));
        double c = s / 2.0, outer = s * (0.44 + r.nextDouble() * 0.04), inner = outer * 0.78;
        g.setColor(new Color(214, 128, 86));                     // rim
        g.fill(new Ellipse2D.Double(c - outer, c - outer * 0.92, outer * 2, outer * 1.84));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(c + inner * 0.2, c + inner * 0.25), (float) inner,
                new float[]{0f, 0.7f, 1f},
                new Color[]{new Color(22, 10, 8), new Color(58, 24, 16), new Color(120, 54, 32)}));
        g.fill(new Ellipse2D.Double(c - inner, c - inner * 0.88, inner * 2, inner * 1.76));
        g.setColor(new Color(255, 190, 150, 90));                // lit far wall
        g.setStroke(new BasicStroke(Math.max(1f, s / 26f)));
        g.drawArc((int) (c - inner), (int) (c - inner * 0.88), (int) (inner * 2), (int) (inner * 1.76), 200, 140);
        g.dispose();
        return img;
    }

    private static BufferedImage ice(int s, int v) {
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = gfx(img);
        Random r = new Random(5000 + v);
        g.setPaint(new GradientPaint(0, 0, new Color(170, 214, 240), s, s, new Color(120, 175, 215)));
        g.fillRect(0, 0, s, s);
        g.setStroke(new BasicStroke(Math.max(1f, s / 18f)));
        for (int k = 0; k < 2; k++) {                       // glossy streaks
            double o = s * (0.15 + r.nextDouble() * 0.6);
            g.setColor(new Color(255, 255, 255, 110));
            g.draw(new java.awt.geom.Line2D.Double(o - s * 0.2, s * 0.15, o + s * 0.15, s * 0.5));
        }
        g.setStroke(new BasicStroke(1f));
        g.setColor(new Color(90, 140, 190, 120));            // hairline fractures
        double x = r.nextDouble() * s, y = r.nextDouble() * s;
        for (int k = 0; k < 4; k++) {
            double nx = x + (r.nextDouble() - 0.5) * s * 0.5, ny = y + (r.nextDouble() - 0.5) * s * 0.5;
            g.draw(new java.awt.geom.Line2D.Double(x, y, nx, ny));
            x = nx;
            y = ny;
        }
        g.setColor(new Color(255, 255, 255, 40));
        g.drawLine(0, 0, s - 1, 0);
        g.dispose();
        return img;
    }

    private static BufferedImage crack(int s, int v) {
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = gfx(img);
        Random r = new Random(6000 + v);
        paintGround(g, s, new Random(1000 + v));
        Path2D p = new Path2D.Double();
        boolean horizontal = v % 2 == 0;
        p.moveTo(horizontal ? -1 : s * (0.3 + r.nextDouble() * 0.4), horizontal ? s * (0.3 + r.nextDouble() * 0.4) : -1);
        for (int k = 1; k <= 5; k++) {
            double t = k / 5.0 * (s + 2) - 1, j = s * (0.35 + r.nextDouble() * 0.3);
            if (horizontal) p.lineTo(t, j);
            else p.lineTo(j, t);
        }
        g.setStroke(new BasicStroke(s * 0.32f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(40, 80, 130));
        g.draw(p);
        g.setStroke(new BasicStroke(s * 0.18f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(6, 14, 30));
        g.draw(p);
        g.dispose();
        return img;
    }

    private static BufferedImage geyser(int s, int v) {
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = gfx(img);
        paintGround(g, s, new Random(1000 + v));
        double c = s / 2.0, r1 = s * 0.36;
        g.setColor(new Color(230, 240, 250));
        g.fill(new Ellipse2D.Double(c - r1, c - r1 * 0.8, r1 * 2, r1 * 1.6));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(c, c), (float) (r1 * 0.8), new float[]{0f, 1f},
                new Color[]{new Color(20, 30, 50), new Color(90, 110, 140)}));
        g.fill(new Ellipse2D.Double(c - r1 * 0.6, c - r1 * 0.45, r1 * 1.2, r1 * 0.9));
        g.dispose();
        return img;
    }
}
