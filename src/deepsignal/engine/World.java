package deepsignal.engine;

import deepsignal.api.Direction;
import deepsignal.api.LockedSystemException;
import deepsignal.api.Message;
import deepsignal.api.Pos;
import deepsignal.api.Tile;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;

/** The simulated planet surface plus the probe's physical state. One instance per landing site. */
public final class World {
    public enum Outcome { RUNNING, SUCCESS, FAILURE }

    public record LogLine(int tick, String text, boolean event) {}

    /** Where a move ends up: the final tile, how many tiles were slid over ice, and whether it ended in a hole. */
    record Slide(Pos end, int slid, boolean fell, boolean blocked) {}

    private static final int MAX_LOG_LINES = 5000;

    final Level level;
    final long seed;
    final Loadout loadout;
    final double maxEnergy;
    final int width, height;
    final Tile[][] grid;      // [y][x]
    final boolean[][] seen;   // tiles the probe has sensed
    private Tile[][] landingMap;
    final List<Pos> targets = new ArrayList<>();
    private final List<Pos> samples = new ArrayList<>();
    private final List<Pos> anomalies = new ArrayList<>();
    private final List<int[]> storms = new ArrayList<>();
    private final List<Message> scheduled = new ArrayList<>();
    final Deque<Message> inbox = new ArrayDeque<>();
    final List<Frame> frames = new ArrayList<>();
    final List<LogLine> logs = new ArrayList<>();
    private final Random eventRng;

    Pos probe, beacon, source;
    int geyserPeriod = 1, geyserLength, geyserPhase;
    Direction facing = Direction.EAST;
    private String pendingAction = "land";
    private int line = -1;
    private String lineFile;
    volatile int crashLine = -1;
    volatile String crashFile;
    double energy, energyUsed;
    int tick, samplesHeld, samplesDrilled, samplesTransmitted;
    private int freeCalls;
    private boolean lastStorm, lastComm, lastGeyser;

    volatile boolean killed;
    volatile Outcome outcome = Outcome.RUNNING;
    volatile String reason = "";
    volatile boolean hung;

    World(Level level, long seed, Loadout loadout) {
        this.level = level;
        this.seed = seed;
        this.loadout = loadout;
        this.maxEnergy = level.maxEnergy * loadout.batteryMult();
        this.width = level.width;
        this.height = level.height;
        this.grid = new Tile[height][width];
        this.seen = new boolean[height][width];
        generate();
        energy = level.startEnergy * loadout.batteryMult();
        eventRng = new Random(seed * 31 + 17);

        if (level.storms) {
            Random r = new Random(seed * 977 + 5);
            int t = 30 + r.nextInt(60);
            while (t < level.maxTicks) {
                int len = 25 + r.nextInt(26);
                storms.add(new int[]{t, t + len});
                t += len + 70 + r.nextInt(80);
            }
        }
        if (level.uplinks) {
            for (int i = 0; i < samples.size(); i++) {
                int sent = i * level.uplinkInterval;
                scheduled.add(new Message("SAMPLE", samples.get(i), sent, sent + level.delay));
            }
        }
        landingMap = new Tile[height][];
        for (int y = 0; y < height; y++) {
            landingMap[y] = grid[y].clone();
            for (int x = 0; x < width; x++)     // too small to see from orbit
                if (landingMap[y][x] == Tile.ANOMALY || landingMap[y][x] == Tile.SOURCE) landingMap[y][x] = Tile.GROUND;
        }
        markSeen(probe);
        lastStorm = stormAt(0);
        lastComm = commAt(0);
        lastGeyser = eruptingAt(0);
        recordFrame("land", 0, 1);
        pendingAction = "idle";
    }

    // ------------------------------------------------------------------ map generation

    private void generate() {
        for (int attempt = 0; attempt < 5000; attempt++) {
            Random r = new Random(seed * 1_000_003L + level.genId * 7919L + attempt);
            samples.clear();
            targets.clear();
            beacon = null;
            source = null;
            Set<Pos> used = new HashSet<>();
            boolean ok = switch (level.generator) {
                case RANDOM -> genRandom(r, used);
                case WALLS -> genWalls(r, used);
                case MAZE -> genMaze(r, used);
                case ICE -> genIce(r, used);
                case GEYSERS -> genGeysers(r, used);
            };
            if (!ok) continue;
            placeAnomaly(r, used);
            return;
        }
        throw new IllegalStateException("Could not generate a valid map for " + level.name + " seed " + seed);
    }

    private void fill(Random r, double rock, double crater, double sand) {
        double rc = rock, cc = rc + crater, sc = cc + sand;
        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++) {
                double v = r.nextDouble();
                grid[y][x] = v < rc ? Tile.ROCK : v < cc ? Tile.CRATER : v < sc ? Tile.SAND : Tile.GROUND;
            }
    }

    private void clearAround(Pos c) {
        for (int dy = -1; dy <= 1; dy++)
            for (int dx = -1; dx <= 1; dx++) {
                Pos p = new Pos(c.x() + dx, c.y() + dy);
                if (inBounds(p)) set(p, Tile.GROUND);
            }
    }

    private void placeBeacon(Random r, Set<Pos> used) {
        if (!level.beacon) return;
        beacon = level.fixedBeacon != null ? level.fixedBeacon : new Pos(width - 2 - r.nextInt(3), 1 + r.nextInt(height - 2));
        set(beacon, Tile.BEACON);
        used.add(beacon);
        targets.add(beacon);
    }

    /** The original Mars generator. Kept byte-for-byte so tuned maps stay the same. */
    private boolean genRandom(Random r, Set<Pos> used) {
        fill(r, level.rock, level.crater, level.sand);
        probe = level.fixedStart != null ? level.fixedStart : new Pos(1 + r.nextInt(2), 1 + r.nextInt(height - 2));
        clearAround(probe);
        used.add(probe);
        placeBeacon(r, used);
        for (int guard = 0; samples.size() < level.samples && guard < 2000; guard++) {
            Pos p = new Pos(r.nextInt(width), r.nextInt(height));
            if (used.contains(p) || p.distanceTo(probe) < 5) continue;
            if (!samples.stream().allMatch(s -> s.distanceTo(p) >= level.sampleSpread)) continue;
            used.add(p);
            samples.add(p);
            set(p, Tile.SAMPLE);
        }
        if (samples.size() < level.samples) return false;
        if (level.samplesKnown) targets.addAll(samples);
        if (!goalsReachable()) return false;
        return !(level.beacon && level.costLimit > 0 && routeCost(probe, beacon) > level.costLimit);
    }

    /** Full-height rock ridges with one gap each. */
    private boolean genWalls(Random r, Set<Pos> used) {
        fill(r, level.rock, 0, 0);
        for (int col : level.wallColumns) {
            int gap = r.nextInt(height);
            for (int y = 0; y < height; y++) grid[y][col] = y == gap ? Tile.GROUND : Tile.ROCK;
            for (int dc = -1; dc <= 1; dc += 2)      // keep the ground beside a wall clear
                for (int y = 0; y < height; y++) if (grid[y][col + dc] == Tile.ROCK) grid[y][col + dc] = Tile.GROUND;
        }
        probe = new Pos(1, 1 + r.nextInt(height - 2));
        set(probe, Tile.GROUND);
        used.add(probe);
        placeBeacon(r, used);
        return goalsReachable();
    }

    /** A recursive-backtracker maze with a few extra openings, so there's more than one route. */
    private boolean genMaze(Random r, Set<Pos> used) {
        for (Tile[] row : grid) Arrays.fill(row, Tile.ROCK);
        Deque<Pos> stack = new ArrayDeque<>();
        Pos start = new Pos(1, 1);
        set(start, Tile.GROUND);
        stack.push(start);
        while (!stack.isEmpty()) {
            Pos c = stack.peek();
            List<Direction> dirs = new ArrayList<>(List.of(Direction.values()));
            java.util.Collections.shuffle(dirs, r);
            boolean moved = false;
            for (Direction d : dirs) {
                Pos n = new Pos(c.x() + d.dx * 2, c.y() + d.dy * 2);
                if (n.x() < 1 || n.y() < 1 || n.x() > width - 2 || n.y() > height - 2 || grid[n.y()][n.x()] != Tile.ROCK)
                    continue;
                set(c.step(d), Tile.GROUND);
                set(n, Tile.GROUND);
                stack.push(n);
                moved = true;
                break;
            }
            if (!moved) stack.pop();
        }
        for (int k = 0; k < width * height / 30; k++) {      // knock out some walls: loops make BFS worth it
            int x = 1 + r.nextInt(width - 2), y = 1 + r.nextInt(height - 2);
            if (grid[y][x] == Tile.ROCK && ((x % 2 == 0) != (y % 2 == 0))) grid[y][x] = Tile.GROUND;
        }
        probe = start;
        used.add(probe);
        beacon = new Pos(width - 2, height - 2);
        set(beacon, Tile.BEACON);
        used.add(beacon);
        targets.add(beacon);
        return goalsReachable();
    }

    /** Europa: sheets of ice with rocks and cracks. Reachability accounts for sliding. */
    private boolean genIce(Random r, Set<Pos> used) {
        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++) {
                double v = r.nextDouble();
                grid[y][x] = v < level.rock ? Tile.ROCK : v < level.rock + level.crack ? Tile.CRACK
                        : v < level.rock + level.crack + level.ice ? Tile.ICE : Tile.GROUND;
            }
        probe = new Pos(1 + r.nextInt(2), 1 + r.nextInt(height - 2));
        clearAround(probe);
        used.add(probe);
        if (level.beacon) {
            beacon = new Pos(width - 2 - r.nextInt(3), 1 + r.nextInt(height - 2));
            set(beacon, Tile.BEACON);
            used.add(beacon);
            targets.add(beacon);
        }
        if (level.source) {
            boolean[] reach = reachableFrom(probe);
            List<Pos> spots = new ArrayList<>();
            for (int y = 0; y < height; y++)
                for (int x = 0; x < width; x++)
                    if (reach[y * width + x] && grid[y][x] == Tile.GROUND && new Pos(x, y).distanceTo(probe) >= 18)
                        spots.add(new Pos(x, y));
            if (spots.isEmpty()) return false;
            source = spots.get(r.nextInt(spots.size()));
            set(source, Tile.SOURCE);
            used.add(source);
        }
        return goalsReachable();
    }

    /** Bands of geyser vents to cross, with solid ground between them to wait on. */
    private boolean genGeysers(Random r, Set<Pos> used) {
        fill(r, level.rock, 0, 0);
        for (int col : level.geyserColumns)
            for (int y = 0; y < height; y++) {
                grid[y][col] = Tile.GEYSER;
                grid[y][col + 1] = r.nextDouble() < 0.85 ? Tile.GEYSER : Tile.ROCK;
            }
        geyserPeriod = 10 + r.nextInt(7);
        geyserLength = 3 + r.nextInt(3);
        geyserPhase = r.nextInt(geyserPeriod);
        probe = new Pos(1, 1 + r.nextInt(height - 2));
        clearAround(probe);
        used.add(probe);
        placeBeacon(r, used);
        return goalsReachable();
    }

    /** One hidden anomaly per site, somewhere reachable and away from the landing zone. */
    private void placeAnomaly(Random r, Set<Pos> used) {
        boolean[] reach = reachableFrom(probe);
        List<Pos> spots = new ArrayList<>();
        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++) {
                Pos p = new Pos(x, y);
                if (reach[y * width + x] && grid[y][x] == Tile.GROUND && !used.contains(p) && p.distanceTo(probe) >= 4)
                    spots.add(p);
            }
        if (!spots.isEmpty()) set(spots.get(r.nextInt(spots.size())), Tile.ANOMALY);
    }

    /** Every remaining goal (samples, beacon, source) can be reached from the probe. */
    private boolean goalsReachable() {
        boolean[] reach = reachableFrom(probe);
        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++) {
                Tile t = grid[y][x];
                if ((t == Tile.SAMPLE || t == Tile.BEACON || t == Tile.SOURCE) && !reach[y * width + x]) return false;
            }
        return true;
    }

    /** Tiles reachable by driving (and sliding) without being blocked for good or destroyed. */
    private boolean[] reachableFrom(Pos start) {
        boolean[] seenBfs = new boolean[width * height];
        Deque<Pos> q = new ArrayDeque<>();
        q.add(start);
        seenBfs[start.y() * width + start.x()] = true;
        while (!q.isEmpty()) {
            Pos u = q.poll();
            for (Direction d : Direction.values()) {
                Slide s = slide(u, d);
                if (s.blocked() || s.fell()) continue;
                Pos v = s.end();
                if (seenBfs[v.y() * width + v.x()]) continue;
                seenBfs[v.y() * width + v.x()] = true;
                q.add(v);
            }
        }
        return seenBfs;
    }

    /**
     * Where driving one step from {@code from} in direction {@code d} ends up. Onto ice you keep
     * going until the next tile isn't ice (stopping on it), or a rock or the edge stops you.
     */
    Slide slide(Pos from, Direction d) {
        Pos next = from.step(d);
        Tile t = tileAt(next);
        if (t == Tile.ROCK) return new Slide(from, 0, false, true);
        if (t == Tile.CRATER || t == Tile.CRACK) return new Slide(next, 0, true, false);
        Pos cur = next;
        int slid = 0;
        while (tileAt(cur) == Tile.ICE) {
            Pos ahead = cur.step(d);
            Tile a = tileAt(ahead);
            if (a == Tile.ROCK) break;
            if (a == Tile.CRATER || a == Tile.CRACK) return new Slide(ahead, slid + 1, true, false);
            cur = ahead;
            slid++;
        }
        return new Slide(cur, slid, false, false);
    }

    /** Cheapest energy cost from a to b with full knowledge of the map. */
    private double routeCost(Pos a, Pos b) {
        double[] dist = new double[width * height];
        Arrays.fill(dist, Double.MAX_VALUE);
        PriorityQueue<double[]> pq = new PriorityQueue<>((p, q) -> Double.compare(p[0], q[0]));
        dist[a.y() * width + a.x()] = 0;
        pq.add(new double[]{0, a.y() * width + a.x()});
        while (!pq.isEmpty()) {
            double[] cur = pq.poll();
            int u = (int) cur[1];
            if (cur[0] > dist[u]) continue;
            Pos up = new Pos(u % width, u / width);
            if (up.equals(b)) return cur[0];
            for (Direction d : Direction.values()) {
                Pos v = up.step(d);
                if (!inBounds(v) || !tileAt(v).isSafe()) continue;
                double nd = cur[0] + (tileAt(v) == Tile.SAND ? 3 : 1);
                int vi = v.y() * width + v.x();
                if (nd < dist[vi]) {
                    dist[vi] = nd;
                    pq.add(new double[]{nd, vi});
                }
            }
        }
        return Double.MAX_VALUE;
    }

    // ------------------------------------------------------------------ map access

    boolean inBounds(Pos p) { return p.x() >= 0 && p.y() >= 0 && p.x() < width && p.y() < height; }

    Tile tileAt(Pos p) { return inBounds(p) ? grid[p.y()][p.x()] : Tile.ROCK; }

    void set(Pos p, Tile t) { grid[p.y()][p.x()] = t; }

    void markSeen(Pos p) { if (inBounds(p)) seen[p.y()][p.x()] = true; }

    Tile[][] orbitalMap() {
        Tile[][] copy = new Tile[height][];
        for (int y = 0; y < height; y++) copy[y] = landingMap[y].clone();
        return copy;
    }

    double signalStrength() {
        if (source == null) return 0;
        double d = Math.hypot(probe.x() - source.x(), probe.y() - source.y());
        return Math.max(0, Math.round((100 - 3 * d) * 100) / 100.0);
    }

    // ------------------------------------------------------------------ environment

    boolean stormAt(int t) {
        for (int[] s : storms) if (t >= s[0] && t < s[1]) return true;
        return false;
    }

    double lightAt(int t) {
        if (!level.solar) return 1.0;
        double raw = Math.sin(2 * Math.PI * (t + level.dayOffset) / level.dayLength);
        double l = Math.max(0, raw);
        if (stormAt(t)) l *= 0.2;
        return Math.round(l * 100) / 100.0;
    }

    boolean commAt(int t) {
        int length = Math.min(level.commPeriod - 1, level.commLength + loadout.commBonus());
        return level.comms && (t % level.commPeriod) >= level.commPeriod - length;
    }

    boolean eruptingAt(int t) {
        return level.generator == Level.Generator.GEYSERS && ((t + geyserPhase) % geyserPeriod) < geyserLength;
    }

    int ticksUntilEruption() {
        if (level.generator != Level.Generator.GEYSERS) return Integer.MAX_VALUE;
        int k = 0;
        while (!eruptingAt(tick + k)) k++;
        return k;
    }

    int ticksUntilCalm() {
        int k = 0;
        while (eruptingAt(tick + k)) k++;
        return k;
    }

    boolean stormNow() { return stormAt(tick); }

    double lightNow() { return lightAt(tick); }

    boolean commNow() { return commAt(tick); }

    private void environment() {
        boolean st = stormAt(tick);
        if (st != lastStorm) {
            event(st ? "Dust storm rolling in: solar and scanner range reduced" : "Dust storm has cleared");
            lastStorm = st;
        }
        if (level.comms) {
            boolean c = commAt(tick);
            if (c != lastComm) {
                event(c ? "Comm window OPEN: Earth above the horizon" : "Comm window closed");
                lastComm = c;
            }
        }
        boolean g = eruptingAt(tick);
        if (g != lastGeyser) {
            event(g ? "Geysers ERUPTING" : "Geysers calm");
            lastGeyser = g;
        }
        if (level.solar) energy = Math.min(maxEnergy, energy + level.solarPeak * loadout.solarMult() * lightAt(tick));
        if (level.baseDrain > 0) {
            double drain = level.baseDrain * loadout.drainMult();
            energy = Math.max(0, energy - drain);
            energyUsed += drain;
        }
        for (Iterator<Message> it = scheduled.iterator(); it.hasNext(); ) {
            Message m = it.next();
            if (m.receivedTick() <= tick) {
                inbox.add(m);
                event("Uplink arrived: " + m);
                it.remove();
            }
        }
        if (level.rockslides && tick % level.rockslideEvery == 0) rockslide();
    }

    private void rockslide() {
        for (int tries = 0; tries < 30; tries++) {
            Pos p = new Pos(probe.x() + eventRng.nextInt(11) - 5, probe.y() + eventRng.nextInt(11) - 5);
            if (!inBounds(p) || p.equals(probe) || tileAt(p) != Tile.GROUND) continue;
            set(p, Tile.ROCK);
            if (goalsReachable()) {
                event("Seismic tremor: rockslide at " + p);
                return;
            }
            set(p, Tile.GROUND);
        }
    }

    // ------------------------------------------------------------------ time & energy

    void spend(double e) {
        energy = Math.max(0, energy - e);
        energyUsed += e;
    }

    /** Tags the next advance() with what the probe is doing (for the replay). */
    void act(String action) { pendingAction = action; }

    /** Let time pass. May end the mission (throws MissionOver). */
    void advance(int ticks) {
        String action = pendingAction;
        pendingAction = "idle";
        captureCaller();
        for (int i = 0; i < ticks; i++) {
            tick++;
            freeCalls = 0;
            environment();
            recordFrame(action, i, ticks);
            if (eruptingAt(tick) && tileAt(probe) == Tile.GEYSER)
                fail("Caught on a geyser vent at " + probe + " when it erupted.");
            if (objectiveMet()) succeed("Objective complete");
            if (energy <= 0) fail("Battery depleted. The probe has entered permanent hibernation.");
            if (tick >= level.maxTicks) fail("Mission clock expired after " + tick + " ticks.");
        }
    }

    boolean objectiveMet() {
        return switch (level.objective) {
            case REACH_BEACON -> probe.equals(beacon);
            case DRILL_ALL -> samplesDrilled >= level.samples;
            case TRANSMIT -> samplesTransmitted >= level.transmitGoal;
            case REACH_SOURCE -> probe.equals(source);
        };
    }

    /** Gate for every API call: checks the mission is live and the hardware is fitted. */
    void call(String feature) {
        if (killed || outcome != Outcome.RUNNING) throw new MissionOver();
        if (feature != null && !loadout.has(feature))
            throw new LockedSystemException(Levels.hardwareMessage(feature));
    }

    /** A sensor read: free, but the CPU only manages so many per tick. */
    void free(String feature) {
        call(feature);
        if (++freeCalls > loadout.freeCalls()) {
            act("cpu");
            advance(1);
        }
    }

    // ------------------------------------------------------------------ outcome

    void succeed(String why) {
        outcome = Outcome.SUCCESS;
        reason = why;
        throw new MissionOver();
    }

    void fail(String why) {
        if (outcome == Outcome.RUNNING) {
            outcome = Outcome.FAILURE;
            reason = why;
        }
        String action = pendingAction;
        pendingAction = "idle";
        recordFrame(action, 0, 1);
        throw new MissionOver();
    }

    void programEnded() {
        if (outcome == Outcome.RUNNING) {
            outcome = Outcome.FAILURE;
            reason = "run() returned before the objective was met. The probe sits idle on the surface.";
        }
    }

    void crash(Throwable ex) {
        if (ex instanceof InvocationTargetException ite && ite.getCause() != null) ex = ite.getCause();
        if (ex instanceof MissionOver || outcome != Outcome.RUNNING) return;
        outcome = Outcome.FAILURE;
        String where = "";
        for (StackTraceElement e : ex.getStackTrace()) {
            if (isPlayerFrame(e.getClassName())) {
                where = " (at " + e.getFileName() + ":" + e.getLineNumber() + ")";
                crashLine = e.getLineNumber();
                crashFile = e.getFileName();
                break;
            }
        }
        if (ex instanceof LockedSystemException) reason = ex.getMessage() + where;
        else reason = "Software fault: " + ex.getClass().getSimpleName()
                + (ex.getMessage() != null ? ": " + ex.getMessage() : "") + where;
        event("Probe software crashed");
    }

    void hang() {
        hung = true;
        if (outcome == Outcome.RUNNING) {
            outcome = Outcome.FAILURE;
            reason = "Probe CPU unresponsive: your program looped for 3 real seconds without using any hardware.";
        }
    }

    // ------------------------------------------------------------------ telemetry

    void event(String text) {
        if (logs.size() < MAX_LOG_LINES) logs.add(new LogLine(tick, text, true));
    }

    void playerLog(String text) {
        if (logs.size() < MAX_LOG_LINES) logs.add(new LogLine(tick, text.replace('\n', ' '), false));
    }

    private static final StackWalker WALKER = StackWalker.getInstance();

    private static boolean isPlayerFrame(String className) {
        return !className.startsWith("deepsignal.") && !className.startsWith("java.") && !className.startsWith("jdk.")
                && !className.startsWith("sun.");
    }

    /** Remembers which line of the player's code (mission file or library) made the current hardware call. */
    private void captureCaller() {
        StackWalker.StackFrame f = WALKER.walk(frames -> frames
                .filter(fr -> isPlayerFrame(fr.getClassName()))
                .findFirst()
                .orElse(null));
        line = f == null ? -1 : f.getLineNumber();
        lineFile = f == null ? null : f.getFileName();
    }

    private void recordFrame(String action, int step, int len) {
        Tile[][] g = new Tile[height][];
        boolean[][] s = new boolean[height][];
        for (int y = 0; y < height; y++) {
            g[y] = grid[y].clone();
            s[y] = seen[y].clone();
        }
        frames.add(new Frame(tick, probe, facing, energy, samplesHeld, samplesDrilled, samplesTransmitted,
                stormAt(tick), lightAt(tick), commAt(tick), eruptingAt(tick), g, s, action, step, len, line, lineFile));
    }

    // ------------------------------------------------------------------ read-only views (replay, GUI)

    public Level level() { return level; }
    public long seed() { return seed; }
    public int width() { return width; }
    public int height() { return height; }
    public List<Frame> frames() { return frames; }
    public List<LogLine> logs() { return logs; }
    public Outcome outcome() { return outcome; }
    public String reason() { return reason; }
    public int crashLine() { return crashLine; }
    public String crashFile() { return crashFile; }
    public double maxEnergy() { return maxEnergy; }
    public Loadout loadout() { return loadout; }
    public List<Pos> anomalies() { return List.copyOf(anomalies); }
    public List<Pos> targets() { return List.copyOf(targets); }

    /** What the signal tracker would read at a position (0 if this mission has no source). */
    public double signalAt(Pos p) {
        if (source == null) return 0;
        return Math.max(0, 100 - 3 * Math.hypot(p.x() - source.x(), p.y() - source.y()));
    }
    void anomalyDrilled(Pos p) { anomalies.add(p); }

    /** Daylight ignoring dust storms, 0..1 (for drawing night). */
    public double sunAt(int t) {
        if (!level.solar) return 1.0;
        return Math.max(0, Math.sin(2 * Math.PI * (t + level.dayOffset) / level.dayLength));
    }
}
