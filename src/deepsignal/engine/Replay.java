package deepsignal.engine;

import deepsignal.api.Tile;

import java.util.ArrayList;
import java.util.List;

import static deepsignal.engine.Ansi.BOLD;
import static deepsignal.engine.Ansi.DIM;
import static deepsignal.engine.Ansi.RESET;

/** Plays back a mission's telemetry in the terminal, the way mission control receives it. */
public final class Replay {
    private static final int LOG_LINES = 7;

    private Replay() {}

    public static void play(World w, Integer fpsOverride) {
        List<Frame> frames = w.frames;
        int fps = fpsOverride != null ? fpsOverride : Math.max(8, Math.min(120, frames.size() / 20));
        long frameNs = 1_000_000_000L / Math.max(1, fps);
        Thread restoreCursor = new Thread(() -> System.out.print(RESET + "\033[?25h"));
        Runtime.getRuntime().addShutdownHook(restoreCursor);
        System.out.print("\033[2J\033[?25l");
        try {
            for (int i = 0; i < frames.size(); i++) {
                long start = System.nanoTime();
                System.out.print(render(w, frames.get(i), i == frames.size() - 1));
                System.out.flush();
                long sleep = frameNs - (System.nanoTime() - start);
                if (sleep > 0) Thread.sleep(sleep / 1_000_000, (int) (sleep % 1_000_000));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            System.out.print(RESET + "\033[?25h");
            System.out.flush();
            try {
                Runtime.getRuntime().removeShutdownHook(restoreCursor);
            } catch (IllegalStateException ignored) {
                // JVM already shutting down
            }
        }
    }

    /** Non-animated fallback: print the last few telemetry lines. */
    public static void printTail(World w, int n) {
        int from = Math.max(0, w.logs.size() - n);
        for (int i = from; i < w.logs.size(); i++) System.out.println(formatLog(w.logs.get(i)));
    }

    private static String render(World w, Frame f, boolean last) {
        Level lv = w.level;
        StringBuilder sb = new StringBuilder("\033[H");
        line(sb, BOLD + " DEEP SIGNAL " + RESET + DIM + "| " + RESET + "Mission " + lv.id + ": " + lv.name
                + DIM + "  |  landing site #" + w.seed + RESET);
        line(sb, String.format(" T+%-4d %sprobe clock  -  Earth receives this frame at T+%d (signal delay %d)%s",
                f.tick(), DIM, f.tick() + lv.delay, lv.delay, RESET));

        StringBuilder st = new StringBuilder(" PWR ")
                .append(bar(f.energy() / w.maxEnergy()))
                .append(String.format(" %5.1f/%-4.0f", f.energy(), w.maxEnergy()));
        if (lv.samples > 0) st.append("  SAMPLES held ").append(f.held()).append(" drilled ").append(f.drilled());
        if (lv.comms) st.append(" sent ").append(f.sent()).append('/').append(lv.transmitGoal);
        if (lv.solar) st.append(String.format("  SUN %3.0f%%", f.light() * 100));
        if (f.storm()) st.append("  \033[1;33mDUST STORM" + RESET);
        if (lv.comms) st.append(f.comm() ? "  \033[1;32mCOMM OPEN" + RESET : "  " + DIM + "comm closed" + RESET);
        line(sb, st.toString());

        line(sb, DIM + " +" + "-".repeat(w.width) + "+" + RESET);
        boolean crashed = last && w.outcome == World.Outcome.FAILURE;
        for (int y = 0; y < w.height; y++) {
            StringBuilder row = new StringBuilder(" " + DIM + "|" + RESET);
            for (int x = 0; x < w.width; x++) {
                boolean isProbe = f.probe().x() == x && f.probe().y() == y;
                row.append(cell(f.grid()[y][x], f.seen()[y][x], isProbe, crashed));
            }
            row.append(DIM).append('|').append(RESET);
            line(sb, row.toString());
        }
        line(sb, DIM + " +" + "-".repeat(w.width) + "+" + RESET);
        line(sb, DIM + " @ probe  B beacon  * sample  % anomaly  # rock  O crater  ~ sand  = ice  X crack  ^ geyser   (blank/dim = not sensed by the probe yet)" + RESET);

        List<World.LogLine> recent = new ArrayList<>();
        for (World.LogLine l : w.logs) {
            if (l.tick() > f.tick()) break;
            recent.add(l);
        }
        int from = Math.max(0, recent.size() - LOG_LINES);
        for (int i = 0; i < LOG_LINES; i++) {
            int idx = from + i;
            line(sb, idx < recent.size() ? formatLog(recent.get(idx)) : "");
        }
        if (last) {
            line(sb, "");
            if (w.outcome == World.Outcome.SUCCESS) line(sb, " \033[1;32m>>> OBJECTIVE COMPLETE <<<" + RESET);
            else line(sb, " \033[1;31m>>> SIGNAL LOST: " + RESET + w.reason);
        }
        sb.append("\033[J");
        return sb.toString();
    }

    private static String formatLog(World.LogLine l) {
        String text = l.text().length() > 90 ? l.text().substring(0, 87) + "..." : l.text();
        return String.format(" %sT+%-4d%s %s", DIM, l.tick(), RESET,
                l.event() ? "\033[36m" + text + RESET : "LOG  " + text);
    }

    private static String cell(Tile t, boolean seen, boolean probe, boolean crashed) {
        if (probe) return (crashed ? "\033[1;31m" : "\033[1;92m") + "@" + RESET;
        String color = switch (t) {
            case GROUND -> "\033[90m";
            case SAND -> "\033[33m";
            case ROCK -> "\033[37m";
            case CRATER -> "\033[31m";
            case SAMPLE -> "\033[1;36m";
            case BEACON -> "\033[1;35m";
            case ANOMALY -> "\033[1;95m";
            case ICE -> "\033[96m";
            case CRACK -> "\033[34m";
            case GEYSER -> "\033[97m";
            case SOURCE -> "\033[1;92m";
            default -> "";
        };
        if (!seen && (t == Tile.ANOMALY || t == Tile.SOURCE)) return DIM + "\033[90m" + " " + RESET;   // hidden until sensed
        if (!seen) {
            if (t == Tile.GROUND) return DIM + "\033[90m" + " " + RESET;
            if (t != Tile.BEACON) return DIM + color + t.symbol + RESET;
        }
        return color + t.symbol + RESET;
    }

    private static String bar(double frac) {
        int n = (int) Math.round(Math.max(0, Math.min(1, frac)) * 12);
        String color = frac < 0.2 ? "\033[31m" : frac < 0.45 ? "\033[33m" : "\033[32m";
        return color + "#".repeat(n) + DIM + ".".repeat(12 - n) + RESET;
    }

    private static void line(StringBuilder sb, String s) {
        sb.append(s).append("\033[K\n");
    }
}
