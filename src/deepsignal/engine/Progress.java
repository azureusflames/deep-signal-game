package deepsignal.engine;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

/**
 * Everything the player has earned: cleared missions, bests, stars, anomalies, science, research,
 * loadouts, story progress and settings. Stored in saves/progress.properties, keyed by mission key.
 */
public final class Progress {
    private static final Path FILE = Path.of("saves", "progress.properties");
    private static final String VERSION = "3";
    public static final String[] STARS = {"clear", "speed", "elegant"};

    private final Properties props = new Properties();

    public static Progress load() {
        Progress p = new Progress();
        if (Files.exists(FILE)) {
            try (Reader r = Files.newBufferedReader(FILE)) {
                p.props.load(r);
            } catch (IOException ignored) {
                // start fresh
            }
        }
        if (!VERSION.equals(p.props.getProperty("version"))) {
            p.props.clear();               // saves from before the campaign was restructured aren't compatible
            p.props.setProperty("version", VERSION);
        }
        return p;
    }

    private String k(Level l, String rest) { return "m." + l.key + "." + rest; }

    private boolean flag(String key) { return Boolean.parseBoolean(props.getProperty(key)); }

    // ------------------------------------------------------------------ missions

    public boolean cleared(Level l) { return flag(k(l, "cleared")); }

    /** Playable: the previous mission is cleared and you have enough stars. */
    public boolean unlocked(Level l) {
        Level prev = Levels.previous(l);
        return (prev == null || cleared(prev)) && totalStars() >= l.requiresStars;
    }

    /** Best (lowest) value for a metric, or NaN if none recorded. */
    public double best(Level l, String metric) {
        String v = props.getProperty(k(l, "best." + metric));
        return v == null ? Double.NaN : Double.parseDouble(v);
    }

    /** Records a cleared run. Returns true if the value is a new best for that metric. */
    public boolean record(Level l, String metric, double value) {
        props.setProperty(k(l, "cleared"), "true");
        props.setProperty(k(l, "star.clear"), "true");
        double old = best(l, metric);
        if (Double.isNaN(old) || value < old) {
            props.setProperty(k(l, "best." + metric), String.valueOf(value));
            return true;
        }
        return false;
    }

    public boolean star(Level l, String name) { return flag(k(l, "star." + name)); }

    public void setStar(Level l, String name) { props.setProperty(k(l, "star." + name), "true"); }

    public int stars(Level l) {
        int n = 0;
        for (String s : STARS) if (star(l, s)) n++;
        return n;
    }

    public int totalStars() {
        int n = 0;
        for (Level l : Levels.ALL) n += stars(l);
        return n;
    }

    public boolean anomaly(Level l, long seed) { return flag(k(l, "anomaly." + seed)); }

    public void setAnomaly(Level l, long seed) { props.setProperty(k(l, "anomaly." + seed), "true"); }

    public int anomaliesFound(Level l) {
        int n = 0;
        for (long s : l.seeds) if (anomaly(l, s)) n++;
        return n;
    }

    public boolean storySeen(Level l) { return flag(k(l, "story")); }

    public void setStorySeen(Level l) { props.setProperty(k(l, "story"), "true"); }

    // ------------------------------------------------------------------ loadout

    /** Optional gear the player chose for a mission, or null if they never chose (use the default). */
    public List<String> loadoutChoice(Level l) {
        String v = props.getProperty(k(l, "loadout"));
        if (v == null) return null;
        List<String> out = new ArrayList<>();
        for (String s : v.split(",")) if (!s.isBlank()) out.add(s);
        return out;
    }

    public void setLoadoutChoice(Level l, List<String> ids) { props.setProperty(k(l, "loadout"), String.join(",", ids)); }

    // ------------------------------------------------------------------ science & research

    public int science() { return Integer.parseInt(props.getProperty("science", "0")); }

    public void addScience(int amount) { props.setProperty("science", String.valueOf(science() + amount)); }

    public boolean owns(String node) {
        if ("drive".equals(node)) return true;
        return Arrays.asList(props.getProperty("research", "").split(",")).contains(node);
    }

    /** Buys a research node. Returns false if it can't be bought. */
    public boolean buy(Research.Node n) {
        if (!Research.canBuy(n, this)) return false;
        addScience(-n.cost());
        String list = props.getProperty("research", "");
        props.setProperty("research", list.isEmpty() ? n.id() : list + "," + n.id());
        return true;
    }

    /** Research nodes the player has already seen as affordable in the lab (so the tab dot can clear). */
    public boolean labSeen(String node) {
        return Arrays.asList(props.getProperty("lab.seen", "").split(",")).contains(node);
    }

    public void markLabSeen(java.util.Collection<String> nodes) {
        java.util.Set<String> all = new java.util.LinkedHashSet<>(Arrays.asList(props.getProperty("lab.seen", "").split(",")));
        all.addAll(nodes);
        all.remove("");
        props.setProperty("lab.seen", String.join(",", all));
    }

    // ------------------------------------------------------------------ settings

    public boolean soundOn() { return !"false".equals(props.getProperty("setting.sound")); }

    public void setSoundOn(boolean on) { props.setProperty("setting.sound", String.valueOf(on)); }

    public void save() {
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer w = Files.newBufferedWriter(FILE)) {
                props.store(w, "Deep Signal progress");
            }
        } catch (IOException e) {
            System.out.println("Warning: couldn't save progress: " + e.getMessage());
        }
    }
}
