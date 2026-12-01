package deepsignal.engine;

import deepsignal.api.Pos;

import java.util.ArrayList;
import java.util.List;

/** Turns mission results into science and stars. Shared by the terminal and GUI front-ends. */
public final class Economy {
    private Economy() {}

    public static final String[] METRICS = {"ticks", "energy", "lines"};
    private static final String[] METRIC_WORDS = {"fewer ticks", "less energy", "fewer lines"};

    public record Item(String label, int science) {}

    /**
     * @param values   averaged ticks, energy and lines (null unless every site passed)
     * @param bests    previous bests (NaN where none)
     * @param records  which metrics set a new best
     * @param stars    {clear, speed, elegant} earned by this run
     * @param newStars which of those are earned for the first time
     */
    public record Payout(List<Item> items, int total, int balance, boolean cleared, boolean firstClear,
                         double[] values, double[] bests, boolean[] records, boolean[] stars, boolean[] newStars) {}

    public static int anomalyValue(Level level) { return 10 + 5 * level.id; }

    public static int starValue(Level level) { return Math.max(5, level.science / 4); }

    /** Which stars a run with these averages earns: {clear, speed, elegant}. */
    public static boolean[] starsFor(Level level, double ticks, double lines) {
        return new boolean[]{true, ticks <= level.parTicks, lines <= level.parLines};
    }

    /**
     * Pays out a run and updates progress (the caller saves it).
     * Anomalies count for every site that succeeded; clear, star and record bonuses need every site to pass.
     */
    public static Payout settle(Level level, List<Result> results, int lines, Progress p, boolean fullSet) {
        List<Item> items = new ArrayList<>();
        for (Result r : results) {
            if (!r.success()) continue;
            for (Pos a : r.world().anomalies()) {
                if (p.anomaly(level, r.seed())) continue;
                p.setAnomaly(level, r.seed());
                items.add(new Item("Anomaly sampled at site #" + r.seed() + " " + a, anomalyValue(level)));
            }
        }

        boolean all = fullSet && results.size() == level.seeds.length && results.stream().allMatch(Result::success);
        double[] values = null, bests = null;
        boolean[] records = null, stars = null, newStars = new boolean[3];
        boolean first = false;
        if (all) {
            first = !p.cleared(level);
            double ticks = Math.round(results.stream().mapToInt(Result::ticks).average().orElse(0));
            double energy = Math.round(results.stream().mapToDouble(Result::energyUsed).average().orElse(0) * 10) / 10.0;
            values = new double[]{ticks, energy, lines};
            bests = new double[3];
            records = new boolean[3];
            boolean[] had = new boolean[3];
            for (int s = 0; s < 3; s++) had[s] = p.star(level, Progress.STARS[s]);
            for (int k = 0; k < 3; k++) {
                bests[k] = p.best(level, METRICS[k]);
                records[k] = p.record(level, METRICS[k], values[k]);
            }
            stars = starsFor(level, ticks, lines);
            for (int s = 0; s < 3; s++) {
                if (!stars[s]) continue;
                p.setStar(level, Progress.STARS[s]);
                newStars[s] = !had[s];
            }
            if (first) items.add(0, new Item("First clear", level.science));
            else {
                for (int k = 0; k < 3; k++) {
                    if (!records[k] || Double.isNaN(bests[k]) || bests[k] <= 0) continue;
                    double gain = (bests[k] - values[k]) / bests[k];
                    int sp = (int) Math.max(2, Math.round(level.science * gain));
                    items.add(new Item("New best: " + METRIC_WORDS[k] + " (" + fmt(bests[k]) + " -> " + fmt(values[k]) + ")", sp));
                }
            }
            if (newStars[1]) items.add(new Item("Star: SPEED (" + fmt(ticks) + " ticks, target " + level.parTicks + ")", starValue(level)));
            if (newStars[2]) items.add(new Item("Star: ELEGANCE (" + fmt(lines) + " lines, target " + level.parLines + ")", starValue(level)));
        }
        int total = items.stream().mapToInt(Item::science).sum();
        p.addScience(total);
        return new Payout(items, total, p.science(), all, first, values, bests, records, stars, newStars);
    }

    public static String fmt(double v) {
        if (Double.isNaN(v)) return "-";
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}
