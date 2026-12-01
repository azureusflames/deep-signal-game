package deepsignal.gui;

import deepsignal.api.Direction;
import deepsignal.api.Pos;
import deepsignal.api.Tile;
import deepsignal.engine.Frame;
import deepsignal.engine.Level;
import deepsignal.engine.World;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Draws the planet surface and plays back a mission's telemetry. */
final class WorldView extends JComponent {

    interface Listener {
        void frameChanged(int index, Frame frame);

        void finished();
    }

    private static final int HUD_H = 58;      // in overlay units (scaled by the text size)
    /** Overlay (HUD, banners) coordinate space: the view size divided by the text scale. */
    private double ok = 1;
    /** Logical width the HUD's blocks needed last frame. */
    private int hudNeeded = 600;
    private int vw, vh;

    private int hudPx() { return (int) Math.round(HUD_H * ok); }

    private World world;
    private List<Frame> frames = List.of();
    private double t;                 // playback position, in frame indices
    private boolean playing;
    private double speed = 15;        // ticks per second
    private double acquiring;         // seconds left in the "acquiring signal" intro
    private double acquireTotal;
    private boolean finishedFired;
    private boolean preview;          // showing a freshly landed world, no program run yet
    private int lastIndex = -1;
    private long lastNanos = System.nanoTime();
    private final long startNanos = System.nanoTime();
    private Listener listener;
    private int hoverX = -1, hoverY = -1;
    private BufferedImage nightLayer;
    private long celebrateAt, shakeAt;
    private final Timer timer;
    private int idleTicks;
    private int lastHoverTile = -1;

    /**
     * Background + terrain for the current tick, drawn once and reused every frame. Drawing ~500
     * tiles and fog squares per frame is slow on some Java2D pipelines (XRender on Linux), so
     * frames only blit this image and draw the few animated things on top.
     */
    private BufferedImage base;
    private Object baseKey;
    /** Tiles with animated props (samples, beacon, anomaly, source, geysers) in the cached tick. */
    private final java.util.List<int[]> animated = new java.util.ArrayList<>();

    // layout of the current paint
    private int tile, ox, oy;

    WorldView() {
        setOpaque(true);
        setBackground(Theme.BG);
        timer = new Timer(16, e -> tick());
        timer.start();
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                hoverX = e.getX();
                hoverY = e.getY();
                int[] t = world == null ? null : hoverTile();
                int key = t == null ? -1 : t[1] * 10000 + t[0];
                if (key != lastHoverTile) {          // repaint right away when the hovered tile changes
                    lastHoverTile = key;
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoverX = hoverY = -1;
                lastHoverTile = -1;
                repaint();
            }
        };
        addMouseMotionListener(mouse);
        addMouseListener(mouse);
    }

    // ------------------------------------------------------------------ playback API

    void setListener(Listener l) { listener = l; }

    /** Forget the cached terrain (benchmarks; also safe to call any time). */
    void dropCache() { baseKey = null; }

    /** Stops the animation timer (the window is closing or being rebuilt). */
    void dispose() { timer.stop(); }

    void showPreview(World w) {
        world = w;
        repaint();
        frames = w.frames();
        t = 0;
        playing = false;
        acquiring = 0;
        preview = true;
        finishedFired = true;
        lastIndex = -1;
        fireFrame();
    }

    void play(World w, boolean withSignalIntro) {
        world = w;
        repaint();
        frames = w.frames();
        t = 0;
        preview = false;
        finishedFired = false;
        lastIndex = -1;
        playing = true;
        acquireTotal = withSignalIntro ? Math.min(1.6, Math.max(0.6, w.level().delay / Math.max(speed, 1))) : 0;
        acquiring = acquireTotal;
        fireFrame();
    }

    void togglePlay() {
        if (world == null || preview) return;
        if (!playing && t >= frames.size() - 1) {
            t = 0;
            finishedFired = false;
        }
        playing = !playing;
        repaint();
    }

    void pause() { playing = false; }

    boolean isPlaying() { return playing; }

    boolean hasRun() { return world != null && !preview; }

    void seek(double index) {
        if (world == null) return;
        acquiring = 0;
        t = Math.max(0, Math.min(frames.size() - 1, index));
        if (t < frames.size() - 1) finishedFired = false;
        fireFrame();
        repaint();
    }

    void step(int delta) {
        pause();
        seek(Math.floor(t) + delta);
        if (t >= frames.size() - 1) fireFinished();
    }

    void setSpeed(double ticksPerSecond) { speed = ticksPerSecond; }

    /** Confetti burst (mission success). */
    void celebrate() {
        celebrateAt = System.currentTimeMillis();
        repaint();
    }

    /** Screen shake (mission failure). */
    void shake() {
        shakeAt = System.currentTimeMillis();
        repaint();
    }

    int frameIndex() { return (int) Math.floor(t); }

    int frameCount() { return frames.size(); }

    World world() { return world; }

    private void tick() {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - lastNanos) / 1e9);
        lastNanos = now;
        if (world != null && !preview) {
            if (acquiring > 0) {
                acquiring -= dt;
            } else if (playing) {
                t += dt * speed;
                if (t >= frames.size() - 1) {
                    t = frames.size() - 1;
                    playing = false;
                    fireFinished();
                }
                fireFrame();
            }
        }
        if (!isShowing()) return;
        long nowMs = System.currentTimeMillis();
        boolean busy = playing || acquiring > 0 || nowMs - celebrateAt < 2700 || nowMs - shakeAt < 600;
        // 60 fps while something moves; otherwise ~12 fps for the gentle idle animations (pulses, steam)
        if (busy || ++idleTicks >= 5) {
            idleTicks = 0;
            repaint();
        }
    }

    private void fireFrame() {
        int i = frameIndex();
        if (i != lastIndex && i >= 0 && i < frames.size()) {
            if (playing && i == lastIndex + 1 && speed <= 60) frameSound(frames.get(i), lastIndex >= 0 ? frames.get(lastIndex) : null);
            lastIndex = i;
            if (listener != null) listener.frameChanged(i, frames.get(i));
        }
    }

    private void frameSound(Frame f, Frame prev) {
        if (prev != null && f.erupting() && !prev.erupting()) SoundFx.play(SoundFx.Sfx.STEAM);
        if (f.actionStep() != 0) return;
        switch (f.action()) {
            case "bump" -> SoundFx.play(SoundFx.Sfx.BUMP);
            case "drill", "drill-miss" -> SoundFx.play(SoundFx.Sfx.DRILL);
            case "drill-anomaly" -> SoundFx.play(SoundFx.Sfx.ANOMALY);
            case "scan" -> SoundFx.play(SoundFx.Sfx.SCAN);
            case "transmit" -> SoundFx.play(SoundFx.Sfx.TRANSMIT);
            case "slide" -> SoundFx.play(SoundFx.Sfx.SLIDE);
            default -> { }
        }
    }

    private void fireFinished() {
        if (finishedFired) return;
        finishedFired = true;
        if (listener != null) listener.finished();
    }

    // ------------------------------------------------------------------ painting

    private double seconds() { return (System.nanoTime() - startNanos) / 1e9; }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        // HUD follows the text size, but never wider than the view: it measures itself every frame
        ok = Math.max(0.8, Math.min(Theme.scale(), getWidth() / (double) Math.max(400, hudNeeded)));
        vw = (int) (getWidth() / ok);
        vh = (int) (getHeight() / ok);
        long sinceShake = System.currentTimeMillis() - shakeAt;
        if (sinceShake < 500) {
            double k = 1 - sinceShake / 500.0;
            g.translate(Math.sin(sinceShake * 0.09) * 9 * k, Math.cos(sinceShake * 0.11) * 6 * k);
        }

        if (world == null) {
            paintBackground(g);
            centerText(g, "DEEP SIGNAL", getHeight() / 2 - 10, Theme.F_TITLE.deriveFont(28f), Theme.ACCENT);
            centerText(g, "Pick a mission in the Missions tab", getHeight() / 2 + 22, Theme.F_UI, Theme.TEXT_DIM);
            g.dispose();
            return;
        }

        int i = Math.max(0, Math.min(frames.size() - 1, frameIndex()));
        Frame f = frames.get(i);
        Frame next = frames.get(Math.min(frames.size() - 1, i + 1));
        double frac = playing || acquiring > 0 ? Math.max(0, t - i) : 0;
        boolean atEnd = !preview && i >= frames.size() - 1 && !playing && acquiring <= 0;

        layoutMap();
        TileArt.ensure(tile, world.level().planet);
        g.drawImage(baseFor(i, f), 0, 0, null);
        paintAnimatedTiles(g, f);
        paintTargets(g);
        paintTrail(g, i, f, next, frac);

        // probe position: moves (and multi-tile slides) glide smoothly across the whole action
        double[] pos = probePos(i, frac);
        double px = pos[0], py = pos[1];
        double progress = next.actionLen() > 0 ? (next.actionStep() + frac) / next.actionLen() : frac;
        String act = frac > 0 ? next.action() : (atEnd ? f.action() : "idle");
        if (atEnd) progress = 1;

        paintEffectsBelow(g, act, progress, px, py, f);
        paintRover(g, px, py, angleBetween(f.facing(), next.facing(), frac), act, progress, atEnd);
        paintEffectsAbove(g, act, progress, px, py, next);
        paintEnvironment(g, f, next, frac, px, py);
        paintCelebration(g);
        paintHoverBox(g);
        Graphics2D o = (Graphics2D) g.create();
        o.scale(ok, ok);
        paintHud(o, f);
        paintHover(o, f);
        if (acquiring > 0) paintAcquiring(o);
        if (atEnd) paintEndBanner(o);
        if (preview) paintPreviewHint(o);
        o.dispose();
        g.dispose();
    }

    private static boolean isMove(String a) { return a.equals("move") || a.equals("sand") || a.equals("slide"); }

    /** Interpolated probe position at playback index i + frac. */
    private double[] probePos(int i, double frac) {
        int j = frac > 0 ? Math.min(frames.size() - 1, i + 1) : i;      // the frame whose tick we're inside
        Frame fj = frames.get(j);
        if (!isMove(fj.action()) || fj.actionLen() <= 1 && frac == 0) {
            Frame f = frames.get(i), n = frames.get(Math.min(frames.size() - 1, i + 1));
            return new double[]{f.probe().x() + (n.probe().x() - f.probe().x()) * frac, f.probe().y() + (n.probe().y() - f.probe().y()) * frac};
        }
        int startIdx = Math.max(0, j - fj.actionStep() - 1);
        Pos a = frames.get(startIdx).probe(), b = fj.probe();
        double p = frac > 0 ? (fj.actionStep() + frac) / fj.actionLen() : (fj.actionStep() + 1.0) / fj.actionLen();
        if (fj.action().equals("slide")) p = 1 - Math.pow(1 - p, 1.6);      // ease out: glide to a stop
        return new double[]{a.x() + (b.x() - a.x()) * p, a.y() + (b.y() - a.y()) * p};
    }

    private void paintJupiter(Graphics2D g) {
        int r = Math.max(60, Math.min(getWidth(), getHeight()) / 3);
        int cx = getWidth() - r / 2, cy = hudPx() + r / 3;
        java.awt.Shape old = g.getClip();
        g.clip(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        Color[] bands = {new Color(0xc9a27e), new Color(0xe3cfb4), new Color(0xa8714f), new Color(0xd9bd9a), new Color(0xb98a66), new Color(0xe8d9c4), new Color(0x9e6b4c)};
        for (int k = 0; k < 14; k++) {
            g.setColor(Theme.alpha(bands[k % bands.length], 150));
            g.fillRect(cx - r, cy - r + k * (2 * r / 14), 2 * r, 2 * r / 14 + 1);
        }
        g.setColor(new Color(0xb5543a));
        g.fill(new Ellipse2D.Double(cx - r * 0.45, cy + r * 0.18, r * 0.32, r * 0.18));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx - r * 0.4, cy - r * 0.3), r * 1.6f, new float[]{0f, 1f},
                new Color[]{new Color(0, 0, 0, 0), new Color(5, 8, 16, 220)}));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setClip(old);
    }

    private void paintCelebration(Graphics2D g) {
        long since = System.currentTimeMillis() - celebrateAt;
        if (since > 2600) return;
        double t = since / 1000.0;
        Random r = new Random(11);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        Color[] colors = {Theme.ACCENT, Theme.ACCENT_2, Theme.GOOD, Theme.WARN, Theme.ANOMALY, Color.WHITE};
        for (int k = 0; k < 140; k++) {
            double ang = -Math.PI / 2 + (r.nextDouble() - 0.5) * 2.2, v = 260 + r.nextDouble() * 380;
            double x = getWidth() / 2.0 + Math.cos(ang) * v * t;
            double y = getHeight() * 0.62 + Math.sin(ang) * v * t + 420 * t * t;
            double fade = Math.max(0, 1 - t / 2.6);
            g.setColor(Theme.alpha(colors[k % colors.length], (int) (230 * fade)));
            AffineTransform old = g.getTransform();
            g.translate(x, y);
            g.rotate(t * 8 + k);
            g.fillRect(-4, -2, 8, 4);
            g.setTransform(old);
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    private void layoutMap() {
        int availW = getWidth() - 32, availH = getHeight() - hudPx() - Theme.si(30);
        tile = Math.max(8, Math.min(64, Math.min(availW / world.width(), availH / world.height())));
        ox = (getWidth() - tile * world.width()) / 2;
        oy = hudPx() + 10 + (availH - tile * world.height()) / 2;
    }

    private double cx(double x) { return ox + (x + 0.5) * tile; }

    private double cy(double y) { return oy + (y + 0.5) * tile; }

    private void paintStars(Graphics2D g) {
        Random r = new Random(7);
        for (int k = 0; k < 90; k++) {
            int x = r.nextInt(Math.max(1, getWidth())), y = r.nextInt(Math.max(1, getHeight()));
            int a = 40 + r.nextInt(80);
            g.setColor(new Color(255, 255, 255, a));
            g.fillRect(x, y, 1, 1);
        }
    }

    private void paintBackground(Graphics2D g) {
        g.setPaint(new GradientPaint(0, 0, Theme.mix(Theme.BG, java.awt.Color.WHITE, 0.02), 0, getHeight(), Theme.mix(Theme.BG, java.awt.Color.BLACK, 0.3)));
        g.fillRect(0, 0, getWidth(), getHeight());
        paintStars(g);
        if (world != null && world.level().planet == Level.Planet.EUROPA) paintJupiter(g);
    }

    /** The background and this tick's terrain, rebuilt only when something it shows changes. */
    private BufferedImage baseFor(int index, Frame f) {
        java.util.List<Object> key = java.util.List.of(getWidth(), getHeight(), System.identityHashCode(frames), index, tile,
                world.level().planet, Theme.BG.getRGB(), hudPx());
        if (base != null && key.equals(baseKey)) return base;
        if (base == null || base.getWidth() != getWidth() || base.getHeight() != getHeight())
            base = new BufferedImage(Math.max(1, getWidth()), Math.max(1, getHeight()), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = base.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        paintBackground(g);
        paintTerrain(g, f);
        g.dispose();
        baseKey = key;
        return base;
    }

    /** Static terrain (sprites, fog, frame), drawn into the cached base image. */
    private void paintTerrain(Graphics2D g, Frame f) {
        g.setColor(new Color(0, 0, 0, 120));
        g.fillRoundRect(ox - 6, oy - 6, tile * world.width() + 12, tile * world.height() + 12, 12, 12);
        animated.clear();
        Color fog = new Color(12, 8, 14, 165);
        for (int y = 0; y < world.height(); y++) {
            for (int x = 0; x < world.width(); x++) {
                Tile tt = f.grid()[y][x];
                int px = ox + x * tile, py = oy + y * tile;
                g.drawImage(TileArt.sprite(tt, x, y), px, py, null);
                boolean seen = f.seen()[y][x];
                boolean prop = tt == Tile.SAMPLE || tt == Tile.BEACON || (tt == Tile.ANOMALY && seen)
                        || (tt == Tile.SOURCE && seen) || (tt == Tile.GEYSER && f.erupting());
                if (prop) animated.add(new int[]{x, y});
                if (!seen && tt != Tile.BEACON && tt != Tile.GEYSER) {
                    g.setColor(fog);      // fog: orbital imagery only
                    g.fillRect(px, py, tile, tile);
                }
            }
        }
        g.setColor(new Color(255, 140, 80, 60));
        g.setStroke(new BasicStroke(1.5f));
        g.drawRoundRect(ox - 2, oy - 2, tile * world.width() + 4, tile * world.height() + 4, 8, 8);
    }

    /** The few tiles that animate every frame, drawn over the cached terrain (and re-fogged if unseen). */
    private void paintAnimatedTiles(Graphics2D g, Frame f) {
        double time = seconds();
        Color fog = new Color(12, 8, 14, 165);
        for (int[] a : animated) {
            int x = a[0], y = a[1], px = ox + x * tile, py = oy + y * tile;
            Tile tt = f.grid()[y][x];
            if (tt == Tile.SAMPLE) paintSample(g, px, py, time + x * 0.7 + y * 1.3);
            if (tt == Tile.BEACON) paintBeacon(g, px, py, time);
            if (tt == Tile.ANOMALY) paintAnomaly(g, px, py, time);
            if (tt == Tile.SOURCE) paintSource(g, px, py, time);
            if (tt == Tile.GEYSER) paintSteam(g, px, py, time + x * 0.37 + y * 0.71);
            if (!f.seen()[y][x] && tt != Tile.BEACON && tt != Tile.GEYSER) {
                Object aa = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
                g.setColor(fog);
                g.fillRect(px, py, tile, tile);
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, aa);
            }
        }
    }

    private void paintSample(Graphics2D g, int px, int py, double time) {
        double pulse = 0.5 + 0.5 * Math.sin(time * 3);
        double c = tile / 2.0;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(px + c, py + c), (float) (tile * 0.55),
                new float[]{0f, 1f}, new Color[]{new Color(90, 230, 255, (int) (90 + 70 * pulse)), new Color(90, 230, 255, 0)}));
        g.fillRect(px, py, tile, tile);
        double[][] crystals = {{0.5, 0.55, 0.22}, {0.33, 0.62, 0.14}, {0.66, 0.64, 0.15}};
        for (double[] k : crystals) {
            double x = px + tile * k[0], y = py + tile * k[1], h = tile * k[2] * 1.6, w = tile * k[2] * 0.7;
            Path2D d = new Path2D.Double();
            d.moveTo(x, y - h);
            d.lineTo(x + w, y - h * 0.25);
            d.lineTo(x, y + h * 0.35);
            d.lineTo(x - w, y - h * 0.25);
            d.closePath();
            g.setColor(new Color(60, 200, 235));
            g.fill(d);
            g.setColor(new Color(220, 255, 255, 200));
            g.draw(new java.awt.geom.Line2D.Double(x, y - h, x - w * 0.5, y - h * 0.3));
        }
    }

    /** A rare crystal: violet, slowly rotating shards with orbiting sparks. Only drawn once sensed. */
    private void paintAnomaly(Graphics2D g, int px, int py, double time) {
        double c = tile / 2.0;
        double pulse = 0.5 + 0.5 * Math.sin(time * 4);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(px + c, py + c), (float) (tile * 0.7),
                new float[]{0f, 1f}, new Color[]{new Color(210, 120, 255, (int) (110 + 80 * pulse)), new Color(210, 120, 255, 0)}));
        g.fillRect(px - tile / 4, py - tile / 4, tile + tile / 2, tile + tile / 2);
        AffineTransform saved = g.getTransform();
        g.translate(px + c, py + c);
        g.rotate(time * 0.6);
        for (int k = 0; k < 3; k++) {
            g.rotate(Math.PI * 2 / 3);
            Path2D shard = new Path2D.Double();
            shard.moveTo(0, -tile * 0.36);
            shard.lineTo(tile * 0.1, -tile * 0.05);
            shard.lineTo(0, tile * 0.05);
            shard.lineTo(-tile * 0.1, -tile * 0.05);
            shard.closePath();
            g.setColor(new Color(200, 110, 255));
            g.fill(shard);
            g.setColor(new Color(250, 220, 255, 220));
            g.draw(new java.awt.geom.Line2D.Double(0, -tile * 0.36, -tile * 0.05, -tile * 0.1));
        }
        g.setTransform(saved);
        for (int k = 0; k < 4; k++) {
            double a = time * 2.2 + k * Math.PI / 2;
            double ox2 = Math.cos(a) * tile * 0.42, oy2 = Math.sin(a) * tile * 0.25;
            g.setColor(new Color(255, 230, 255, 200));
            g.fill(new Ellipse2D.Double(px + c + ox2 - 1.5, py + c + oy2 - 1.5, 3, 3));
        }
    }

    private void paintSteam(Graphics2D g, int px, int py, double time) {
        double c = tile / 2.0;
        for (int k = 0; k < 7; k++) {
            double ph = (time * 1.4 + k / 7.0) % 1.0;
            double rr = tile * (0.15 + ph * 0.45);
            double sx = px + c + Math.sin(time * 3 + k) * tile * 0.15 * ph;
            double sy = py + c - ph * tile * 1.6;
            g.setColor(new Color(235, 245, 255, (int) (170 * (1 - ph))));
            g.fill(new Ellipse2D.Double(sx - rr, sy - rr, rr * 2, rr * 2));
        }
    }

    /** The source of the deep signal: an alien antenna pulsing with rings. */
    private void paintSource(Graphics2D g, int px, int py, double time) {
        double c = tile / 2.0;
        for (int k = 0; k < 3; k++) {
            double ph = (time * 0.8 + k / 3.0) % 1.0;
            double rr = tile * (0.2 + ph * 1.4);
            g.setColor(new Color(90, 255, 200, (int) (160 * (1 - ph))));
            g.setStroke(new BasicStroke(2f));
            g.draw(new Ellipse2D.Double(px + c - rr, py + c - rr, rr * 2, rr * 2));
        }
        g.setColor(new Color(30, 40, 50));
        g.fillRect((int) (px + c - tile * 0.05), (int) (py + tile * 0.2), Math.max(2, tile / 10), (int) (tile * 0.6));
        g.setColor(new Color(120, 255, 210));
        g.fill(new Ellipse2D.Double(px + c - tile * 0.16, py + tile * 0.12, tile * 0.32, tile * 0.18));
    }

    private void paintBeacon(Graphics2D g, int px, int py, double time) {
        double c = tile / 2.0;
        double ring = (time % 1.6) / 1.6;
        g.setColor(new Color(240, 90, 220, (int) (180 * (1 - ring))));
        g.setStroke(new BasicStroke(Math.max(1.5f, tile / 16f)));
        double rr = tile * (0.2 + ring * 0.5);
        g.draw(new Ellipse2D.Double(px + c - rr, py + c - rr * 0.6, rr * 2, rr * 1.2));
        g.setColor(new Color(60, 50, 60));
        g.fillRect((int) (px + c - tile * 0.04), (int) (py + tile * 0.25), Math.max(2, tile / 12), (int) (tile * 0.45));
        boolean on = (time % 1.0) < 0.6;
        g.setColor(on ? new Color(255, 110, 240) : new Color(130, 50, 120));
        double lr = tile * 0.11;
        g.fill(new Ellipse2D.Double(px + c - lr, py + tile * 0.22 - lr, lr * 2, lr * 2));
    }

    private void paintTargets(Graphics2D g) {
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{4f, 4f}, (float) (seconds() * 8)));
        g.setColor(new Color(255, 255, 255, 110));
        for (Pos p : world.targets()) {
            int px = ox + p.x() * tile, py = oy + p.y() * tile;
            g.drawRoundRect(px + 2, py + 2, tile - 4, tile - 4, 6, 6);
        }
    }

    private void paintTrail(Graphics2D g, int upTo, Frame f, Frame next, double frac) {
        Path2D path = new Path2D.Double();
        Pos last = null;
        for (int k = 0; k <= upTo; k++) {
            Pos p = frames.get(k).probe();
            if (p.equals(last)) continue;
            if (last == null) path.moveTo(cx(p.x()), cy(p.y()));
            else path.lineTo(cx(p.x()), cy(p.y()));
            last = p;
        }
        if (last == null) return;
        path.lineTo(cx(f.probe().x() + (next.probe().x() - f.probe().x()) * frac),
                cy(f.probe().y() + (next.probe().y() - f.probe().y()) * frac));
        g.setStroke(new BasicStroke(Math.max(2f, tile / 9f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(120, 210, 255, 70));
        g.draw(path);
    }

    private static double angleOf(Direction d) {
        return switch (d) {
            case EAST -> 0;
            case SOUTH -> Math.PI / 2;
            case WEST -> Math.PI;
            case NORTH -> -Math.PI / 2;
        };
    }

    private static double angleBetween(Direction a, Direction b, double frac) {
        double from = angleOf(a), to = angleOf(b);
        double diff = Math.atan2(Math.sin(to - from), Math.cos(to - from));
        return from + diff * Math.min(1, frac * 3);
    }

    private void paintRover(Graphics2D g, double px, double py, double angle, String act, double p, boolean atEnd) {
        double x = cx(px), y = cy(py);
        double s = tile;
        double scale = 1, spin = 0;
        boolean dead = atEnd && world.outcome() == World.Outcome.FAILURE;
        if ("bump".equals(act)) {                      // lurch forward and back
            double k = Math.sin(Math.PI * p) * 0.18 * s;
            x += Math.cos(angle) * k;
            y += Math.sin(angle) * k;
        }
        if (act.startsWith("drill")) {
            x += Math.sin(p * 90) * s * 0.025;
        }
        if ("crater".equals(act) || (dead && "crater".equals(frames.get(frames.size() - 1).action()))) {
            double k = atEnd ? 1 : p;
            scale = 1 - 0.75 * k;
            spin = k * Math.PI * 1.5;
        }
        AffineTransform saved = g.getTransform();
        g.translate(x, y);
        g.rotate(angle + spin);
        g.scale(scale, scale);

        Color body = dead ? new Color(120, 120, 120) : new Color(226, 230, 236);
        Color panel = dead ? new Color(50, 55, 60) : new Color(40, 70, 140);
        // shadow
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new RoundRectangle2D.Double(-s * 0.34, -s * 0.26 + s * 0.06, s * 0.68, s * 0.56, s * 0.12, s * 0.12));
        // wheels (3 per side)
        g.setColor(new Color(30, 30, 34));
        for (int k = -1; k <= 1; k++) {
            double wx = k * s * 0.22 - s * 0.07;
            g.fill(new RoundRectangle2D.Double(wx, -s * 0.36, s * 0.15, s * 0.11, s * 0.04, s * 0.04));
            g.fill(new RoundRectangle2D.Double(wx, s * 0.25, s * 0.15, s * 0.11, s * 0.04, s * 0.04));
        }
        // body
        g.setColor(body);
        g.fill(new RoundRectangle2D.Double(-s * 0.3, -s * 0.25, s * 0.58, s * 0.5, s * 0.1, s * 0.1));
        // solar panel
        g.setColor(panel);
        g.fill(new RoundRectangle2D.Double(-s * 0.27, -s * 0.21, s * 0.36, s * 0.42, s * 0.05, s * 0.05));
        g.setColor(new Color(110, 150, 230, dead ? 40 : 140));
        g.setStroke(new BasicStroke(Math.max(1f, (float) (s / 48))));
        for (int k = 1; k < 3; k++) {
            double gx = -s * 0.27 + k * s * 0.12;
            g.draw(new java.awt.geom.Line2D.Double(gx, -s * 0.21, gx, s * 0.21));
        }
        g.draw(new java.awt.geom.Line2D.Double(-s * 0.27, 0, s * 0.09, 0));
        // camera mast at the front
        g.setColor(new Color(60, 64, 72));
        g.fill(new Ellipse2D.Double(s * 0.13, -s * 0.07, s * 0.14, s * 0.14));
        g.setColor(dead ? new Color(90, 30, 30) : new Color(255, 120, 60));
        g.fill(new Ellipse2D.Double(s * 0.2, -s * 0.035, s * 0.07, s * 0.07));
        g.setTransform(saved);
    }

    private void paintEffectsBelow(Graphics2D g, String act, double p, double px, double py, Frame f) {
        if ("scan".equals(act)) {
            Level lv = world.level();
            int r = f.storm() ? 1 : lv.scanRadius;
            double half = (r + 0.5) * tile * Math.min(1, p * 1.4);
            g.setColor(new Color(80, 220, 255, (int) (60 * (1 - p))));
            g.fill(new Rectangle.Double(cx(px) - half, cy(py) - half, half * 2, half * 2));
            g.setColor(new Color(120, 240, 255, (int) (220 * (1 - p))));
            g.setStroke(new BasicStroke(2f));
            g.draw(new Rectangle.Double(cx(px) - half, cy(py) - half, half * 2, half * 2));
        }
    }

    private void paintEffectsAbove(Graphics2D g, String act, double p, double px, double py, Frame next) {
        double x = cx(px), y = cy(py);
        switch (act) {
            case "drill", "drill-miss", "drill-anomaly" -> {
                Random r = new Random((long) (p * 12));
                boolean hit = !"drill-miss".equals(act);
                boolean anomaly = "drill-anomaly".equals(act);
                if (anomaly) floatText(g, "+SCIENCE", x, y - tile * 0.7 - p * 18, Theme.ANOMALY, 1.2 - p);
                for (int k = 0; k < (anomaly ? 26 : hit ? 14 : 6); k++) {
                    double a = r.nextDouble() * Math.PI * 2, d = tile * (0.15 + r.nextDouble() * (anomaly ? 0.7 : 0.4));
                    g.setColor(anomaly ? new Color(220, 140, 255, 220) : hit ? new Color(140, 240, 255, 200) : new Color(255, 200, 120, 160));
                    double sx = x + Math.cos(a) * d, sy = y + Math.sin(a) * d;
                    g.fill(new Ellipse2D.Double(sx - 1.5, sy - 1.5, 3, 3));
                }
            }
            case "transmit" -> {
                g.setStroke(new BasicStroke(Math.max(2f, tile / 10f)));
                g.setColor(new Color(110, 255, 140, 120));
                g.draw(new java.awt.geom.Line2D.Double(x, y, x + tile * 1.5, hudPx()));
                for (int k = 0; k < 4; k++) {
                    double q = (p * 2 + k * 0.25) % 1.0;
                    double bx = x + (tile * 1.5) * q, by = y + (hudPx() - y) * q;
                    g.setColor(new Color(180, 255, 190));
                    g.fill(new Ellipse2D.Double(bx - 3, by - 3, 6, 6));
                }
            }
            case "transmit-fail" -> floatText(g, "NO CARRIER", x, y - tile * 0.6 - p * 10, Theme.BAD, 1 - p);
            case "bump" -> floatText(g, "BUMP", x, y - tile * 0.6 - p * 10, Theme.WARN, 1 - p);
            case "cpu" -> floatText(g, "CPU BUSY", x, y - tile * 0.6 - p * 10, Theme.TEXT_DIM, 1 - p);
            default -> { }
        }
    }

    private void floatText(Graphics2D g, String s, double x, double y, Color c, double alpha) {
        g.setFont(Theme.F_HUD.deriveFont(11f));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Theme.alpha(c, (int) (255 * Math.max(0, Math.min(1, alpha)))));
        g.drawString(s, (float) (x - fm.stringWidth(s) / 2.0), (float) y);
    }

    private void paintEnvironment(Graphics2D g, Frame f, Frame next, double frac, double px, double py) {
        int mw = tile * world.width(), mh = tile * world.height();
        double sun = world.sunAt(f.tick()) + (world.sunAt(next.tick()) - world.sunAt(f.tick())) * frac;
        double dark = world.level().solar ? Math.max(0, 1 - sun * 1.6) : 0;
        if (dark > 0.01) {
            if (nightLayer == null || nightLayer.getWidth() != mw || nightLayer.getHeight() != mh)
                nightLayer = new BufferedImage(mw, mh, BufferedImage.TYPE_INT_ARGB);
            Graphics2D n = nightLayer.createGraphics();
            n.setComposite(AlphaComposite.Src);
            n.setColor(new Color(8, 12, 40, (int) (175 * dark)));
            n.fillRect(0, 0, mw, mh);
            n.setComposite(AlphaComposite.DstOut);    // headlight cuts through the dark
            double lx = (px + 0.5) * tile, ly = (py + 0.5) * tile, lr = tile * 2.6;
            n.setPaint(new RadialGradientPaint(new Point2D.Double(lx, ly), (float) lr, new float[]{0f, 1f},
                    new Color[]{new Color(0, 0, 0, 230), new Color(0, 0, 0, 0)}));
            n.fill(new Ellipse2D.Double(lx - lr, ly - lr, lr * 2, lr * 2));
            n.dispose();
            g.drawImage(nightLayer, ox, oy, null);
        }
        if (f.storm()) {
            g.setColor(new Color(190, 110, 60, 70));
            g.fillRect(ox, oy, mw, mh);
            Rectangle oldClip = g.getClipBounds();
            g.clipRect(ox, oy, mw, mh);
            double time = seconds();
            Random r = new Random(3);
            g.setStroke(new BasicStroke(1.2f));
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            for (int k = 0; k < 160; k++) {
                double sx = (r.nextDouble() * mw + time * (180 + r.nextDouble() * 120)) % mw;
                double sy = (r.nextDouble() * mh + time * 30) % mh;
                g.setColor(new Color(230, 170, 110, 60 + r.nextInt(90)));
                g.draw(new java.awt.geom.Line2D.Double(ox + sx, oy + sy, ox + sx - 9, oy + sy - 2));
            }
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setClip(oldClip);
        }
    }

    // ------------------------------------------------------------------ HUD

    private void paintHud(Graphics2D g, Frame f) {
        Level lv = world.level();
        g.setColor(Theme.BAR);
        g.fillRect(0, 0, vw, HUD_H);
        g.setColor(Theme.BORDER);
        g.drawLine(0, HUD_H, vw, HUD_H);
        final int gap = 26;
        int x = 16;

        // mission clock
        String head = "MISSION " + lv.id + "  -  SITE #" + world.seed();
        g.setFont(Theme.F_UI_SMALL);
        int headW = g.getFontMetrics().stringWidth(head);
        label(g, head, x);
        g.setFont(Theme.F_HUD.deriveFont(20f));
        g.setColor(Theme.TEXT);
        String clock = "T+" + f.tick();
        g.drawString(clock, x, 45);
        int cw = g.getFontMetrics().stringWidth(clock);
        g.setFont(Theme.F_UI_SMALL);
        g.setColor(Theme.TEXT_DIM);
        String max = "/ " + lv.maxTicks;
        g.drawString(max, x + cw + 6, 45);
        x += Math.max(headW, cw + 6 + g.getFontMetrics().stringWidth(max + "00")) + gap;

        // power: bar with the value beside it
        double frac = Math.max(0, Math.min(1, f.energy() / world.maxEnergy()));
        label(g, "POWER", x);
        Color ec = frac < 0.2 ? Theme.BAD : frac < 0.45 ? Theme.WARN : Theme.GOOD;
        int bw = 110;
        g.setColor(Theme.PANEL_2);
        g.fillRoundRect(x, 31, bw, 12, 8, 8);
        g.setColor(ec);
        g.fillRoundRect(x, 31, Math.max(4, (int) (bw * frac)), 12, 8, 8);
        g.setFont(Theme.F_HUD.deriveFont(12f));
        g.setColor(ec);
        String et = String.format("%.1f", f.energy());
        g.drawString(et, x + bw + 8, 42);
        x += bw + 8 + g.getFontMetrics().stringWidth("000.0") + gap;

        if (lv.samples > 0) {
            label(g, "SAMPLES", x);
            g.setFont(Theme.F_HUD.deriveFont(13f));
            g.setColor(Theme.ACCENT_2);
            String s = f.drilled() + "/" + lv.samples + " drilled" + (lv.comms ? "  " + f.sent() + "/" + lv.transmitGoal + " sent" : "");
            g.drawString(s, x, 42);
            x += g.getFontMetrics().stringWidth(s) + gap;
        }
        if (lv.solar) {
            label(g, "SUN", x);
            paintSunIcon(g, x + 8, 37, f.light());
            g.setFont(Theme.F_HUD.deriveFont(13f));
            g.setColor(Theme.TEXT);
            g.drawString(Math.round(f.light() * 100) + "%", x + 22, 42);
            x += 22 + g.getFontMetrics().stringWidth("100%") + gap;
        }
        // badges and signal delay: in the HUD if there's room, otherwise in a footer under the map
        List<String> badges = new ArrayList<>();
        List<Color> badgeColors = new ArrayList<>();
        if (lv.comms) {
            badges.add(f.comm() ? "COMM OPEN" : "COMM CLOSED");
            badgeColors.add(f.comm() ? Theme.GOOD : Theme.TEXT_DIM);
        }
        if (f.storm()) {
            badges.add("DUST STORM");
            badgeColors.add(Theme.WARN);
        }
        if (lv.generator == Level.Generator.GEYSERS) {
            badges.add(f.erupting() ? "GEYSERS ERUPTING" : "GEYSERS CALM");
            badgeColors.add(f.erupting() ? Theme.BAD : Theme.TEXT_DIM);
        }
        if (lv.source) {
            badges.add(String.format("SIGNAL %.1f", world.signalAt(f.probe())));
            badgeColors.add(new Color(120, 255, 210));
        }
        g.setFont(Theme.F_UI_BOLD.deriveFont(11f));
        int badgesW = 0;
        for (String b : badges) badgesW += g.getFontMetrics().stringWidth(b) + 22;
        g.setFont(Theme.F_UI_SMALL);
        FontMetrics fm = g.getFontMetrics();
        String d1 = "SIGNAL DELAY " + lv.delay + " TICKS";
        String d2 = preview ? "awaiting upload" : "Earth receives this at T+" + (f.tick() + lv.delay);
        int dw = Math.max(fm.stringWidth(d1), fm.stringWidth(d2));
        hudNeeded = x + 16;
        boolean badgesFit = x + badgesW <= vw - 16;
        boolean delayFits = badgesFit && x + badgesW + dw + 16 <= vw - 16;
        if (badgesFit) for (int k = 0; k < badges.size(); k++) x += badge(g, badges.get(k), x, 24, badgeColors.get(k)) + 8;
        if (delayFits) {
            int rx = vw - 16;
            g.setFont(Theme.F_UI_SMALL);
            g.setColor(Theme.ACCENT);
            g.drawString(d1, rx - fm.stringWidth(d1), 20);
            g.setColor(Theme.TEXT_DIM);
            g.drawString(d2, rx - fm.stringWidth(d2), 42);
        } else {
            int fy = (int) ((oy + tile * world.height()) / ok) + 22;
            int fx = (int) (ox / ok);
            if (!badgesFit) for (int k = 0; k < badges.size(); k++) fx += badge(g, badges.get(k), fx, fy - 15, badgeColors.get(k)) + 8;
            g.setFont(Theme.F_UI_SMALL);
            g.setColor(Theme.ACCENT);
            g.drawString(d1, fx + 6, fy);
            g.setColor(Theme.TEXT_DIM);
            g.drawString(d2, fx + 6 + fm.stringWidth(d1) + 14, fy);
        }
    }

    private void label(Graphics2D g, String text, int x) {
        g.setFont(Theme.F_UI_SMALL);
        g.setColor(Theme.TEXT_DIM);
        g.drawString(text, x, 20);
    }

    private int badge(Graphics2D g, String text, int x, int y, Color c) {
        g.setFont(Theme.F_UI_BOLD.deriveFont(11f));
        int w = g.getFontMetrics().stringWidth(text) + 14;
        g.setColor(Theme.alpha(c, 40));
        g.fillRoundRect(x, y, w, 22, 10, 10);
        g.setColor(c);
        g.drawRoundRect(x, y, w, 22, 10, 10);
        g.drawString(text, x + 7, y + 15);
        return w;
    }

    private void paintSunIcon(Graphics2D g, int x, int y, double light) {
        Color c = light > 0 ? new Color(255, 200, 80) : new Color(140, 150, 200);
        g.setColor(c);
        if (light > 0) {
            g.fill(new Ellipse2D.Double(x - 5, y - 5, 10, 10));
            g.setStroke(new BasicStroke(1.5f));
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4;
                g.draw(new java.awt.geom.Line2D.Double(x + Math.cos(a) * 7, y + Math.sin(a) * 7, x + Math.cos(a) * 9, y + Math.sin(a) * 9));
            }
        } else {
            g.fill(new Ellipse2D.Double(x - 6, y - 6, 12, 12));
            g.setColor(Theme.BAR);
            g.fill(new Ellipse2D.Double(x - 2, y - 8, 12, 12));
        }
    }

    /** Hovered tile, or null. */
    private int[] hoverTile() {
        if (hoverX < ox || hoverY < oy || tile == 0) return null;
        int tx = (hoverX - ox) / tile, ty = (hoverY - oy) / tile;
        if (tx < 0 || ty < 0 || tx >= world.width() || ty >= world.height()) return null;
        return new int[]{tx, ty};
    }

    private void paintHoverBox(Graphics2D g) {
        int[] t = hoverTile();
        if (t == null) return;
        g.setColor(new Color(255, 255, 255, 140));
        g.setStroke(new BasicStroke(1.5f));
        g.drawRect(ox + t[0] * tile, oy + t[1] * tile, tile, tile);
    }

    /** Coordinates label next to the cursor (overlay space). */
    private void paintHover(Graphics2D g, Frame f) {
        int[] t = hoverTile();
        if (t == null) return;
        int tx = t[0], ty = t[1];
        int hx = (int) (hoverX / ok), hy = (int) (hoverY / ok);
        String label = "(" + tx + "," + ty + ")  " + (f.seen()[ty][tx] ? f.grid()[ty][tx].name() : "not sensed");
        g.setFont(Theme.F_HUD.deriveFont(11f));
        int w = g.getFontMetrics().stringWidth(label) + 12;
        int lx = Math.min(hx + 14, vw - w - 4), ly = hy + 18;
        g.setColor(new Color(0, 0, 0, 200));
        g.fillRoundRect(lx, ly, w, 20, 8, 8);
        g.setColor(Theme.TEXT);
        g.drawString(label, lx + 6, ly + 14);
    }

    private void paintAcquiring(Graphics2D g) {
        g.setColor(new Color(5, 7, 12, 200));
        g.fillRect(0, HUD_H + 1, vw, vh - HUD_H);
        double k = 1 - acquiring / Math.max(0.001, acquireTotal);
        int ticksLeft = (int) Math.ceil(world.level().delay * (1 - k));
        int cyy = vh / 2;
        centerText(g, "ACQUIRING SIGNAL", cyy - 14, Theme.F_HUD.deriveFont(22f), Theme.ACCENT_2, vw);
        centerText(g, "first telemetry arrives in " + ticksLeft + " ticks", cyy + 14, Theme.F_UI, Theme.TEXT_DIM, vw);
        int bars = 24, bw = 8, total = bars * (bw + 4);
        int bx = (vw - total) / 2;
        double time = seconds();
        for (int b = 0; b < bars; b++) {
            double h = 6 + 14 * Math.abs(Math.sin(time * 6 + b * 0.5)) * (b < bars * k ? 1 : 0.3);
            g.setColor(b < bars * k ? Theme.ACCENT_2 : Theme.BORDER);
            g.fillRect(bx + b * (bw + 4), (int) (cyy + 50 - h), bw, (int) h);
        }
    }

    private void paintEndBanner(Graphics2D g) {
        boolean ok = world.outcome() == World.Outcome.SUCCESS;
        String title = ok ? "OBJECTIVE COMPLETE" : "SIGNAL LOST";
        Color c = ok ? Theme.GOOD : Theme.BAD;
        int w = Math.min(vw - 40, 560);
        List<String> lines = ok ? List.of("T+" + frames.get(frames.size() - 1).tick() + "  -  telemetry complete")
                : wrap(g, world.reason(), w - 40);
        int h = 54 + lines.size() * 18;
        int x = (vw - w) / 2, y = vh - h - 18;
        g.setColor(new Color(10, 12, 18, 225));
        g.fillRoundRect(x, y, w, h, 14, 14);
        g.setColor(c);
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(x, y, w, h, 14, 14);
        g.setFont(Theme.F_HUD.deriveFont(18f));
        g.drawString(title, x + 20, y + 30);
        g.setFont(Theme.F_UI);
        g.setColor(Theme.TEXT);
        for (int k = 0; k < lines.size(); k++) g.drawString(lines.get(k), x + 20, y + 52 + k * 18);
    }

    private void paintPreviewHint(Graphics2D g) {
        String s = "Write your flight software, then press  UPLOAD & RUN  (Ctrl+Enter)";
        g.setFont(Theme.F_UI);
        int w = g.getFontMetrics().stringWidth(s) + 28;
        int x = (vw - w) / 2, y = vh - 46;
        g.setColor(new Color(10, 12, 18, 210));
        g.fillRoundRect(x, y, w, 32, 12, 12);
        g.setColor(Theme.ACCENT);
        g.drawRoundRect(x, y, w, 32, 12, 12);
        g.setColor(Theme.TEXT);
        g.drawString(s, x + 14, y + 21);
    }

    private List<String> wrap(Graphics2D g, String text, int width) {
        g.setFont(Theme.F_UI);
        FontMetrics fm = g.getFontMetrics();
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (line.length() > 0 && fm.stringWidth(line + " " + word) > width) {
                out.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            line.append(word);
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }

    private void centerText(Graphics2D g, String s, int y, java.awt.Font font, Color c) { centerText(g, s, y, font, c, getWidth()); }

    private void centerText(Graphics2D g, String s, int y, java.awt.Font font, Color c, int width) {
        g.setFont(font);
        g.setColor(c);
        g.drawString(s, (width - g.getFontMetrics().stringWidth(s)) / 2, y);
    }
}
