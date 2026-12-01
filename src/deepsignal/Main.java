package deepsignal;

import deepsignal.api.ProbeProgram;
import deepsignal.engine.Economy;
import deepsignal.engine.Level;
import deepsignal.engine.Levels;
import deepsignal.engine.Loadout;
import deepsignal.engine.ProgramLoader;
import deepsignal.engine.Progress;
import deepsignal.engine.Replay;
import deepsignal.engine.Research;
import deepsignal.engine.Result;
import deepsignal.engine.Runner;
import deepsignal.engine.Scoring;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static deepsignal.engine.Ansi.bold;
import static deepsignal.engine.Ansi.cyan;
import static deepsignal.engine.Ansi.dim;
import static deepsignal.engine.Ansi.green;
import static deepsignal.engine.Ansi.red;
import static deepsignal.engine.Ansi.yellow;

/** Entry point: opens the game window, or runs the terminal version when given arguments. */
public final class Main {
    private Main() {}

    static final Path LIB = Path.of("player", "lib");

    public static void main(String[] args) throws IOException {
        if (args.length == 0) {
            deepsignal.gui.GameApp.launch();
            return;
        }
        switch (args[0]) {
            case "help", "-h", "--help" -> usage();
            case "list" -> listMissions(Progress.load());
            case "lab" -> printLab(Progress.load());
            case "buy" -> buy(args.length > 1 ? args[1] : "");
            case "loadout" -> loadout(args);
            case "fit", "unfit" -> fit(args, args[0].equals("fit"));
            case "story" -> story();
            case "--shot" -> {
                try {
                    deepsignal.gui.GameApp.screenshot(Arrays.copyOfRange(args, 1, args.length));
                } catch (Exception e) {
                    throw new IOException(e);
                }
            }
            default -> runMission(args);
        }
    }

    static Level level(String arg) {
        try {
            return Levels.get(Integer.parseInt(arg));
        } catch (NumberFormatException e) {
            return Levels.byKey(arg);
        }
    }

    public static Path playerFile(Level l) { return Path.of("player", l.className + ".java"); }

    // ------------------------------------------------------------------ running a mission

    private static void runMission(String[] args) throws IOException {
        Level level = level(args[0]);
        if (level == null) {
            System.out.println("No mission '" + args[0] + "'. Missions run 1-" + Levels.ALL.size() + " (see ./play.sh list).");
            return;
        }
        Long onlySeed = null;
        Integer fps = null;
        boolean fast = false, brief = false;
        Path program = null;
        try {
            for (int i = 1; i < args.length; i++) {
                switch (args[i]) {
                    case "--seed" -> onlySeed = Long.parseLong(args[++i]);
                    case "--speed" -> fps = Integer.parseInt(args[++i]);
                    case "--fast" -> fast = true;
                    case "--brief" -> brief = true;
                    case "--program" -> program = Path.of(args[++i]);
                    default -> {
                        System.out.println("Unknown option: " + args[i]);
                        usage();
                        return;
                    }
                }
            }
        } catch (ArrayIndexOutOfBoundsException | NumberFormatException e) {
            System.out.println("Bad option value.");
            usage();
            return;
        }
        Progress progress = Progress.load();
        if (brief) {
            printBriefing(level);
            return;
        }
        boolean dev = program != null;
        if (!dev && !progress.unlocked(level)) {
            Level prev = Levels.previous(level);
            if (prev != null && !progress.cleared(prev)) System.out.println("Mission " + level.id + " is locked. Clear " + prev.name + " first.");
            else System.out.println("Mission " + level.id + " needs " + level.requiresStars + " stars; you have " + progress.totalStars() + ".");
            return;
        }
        Loadout loadout = dev ? Loadout.base(level) : Loadout.of(progress, level);
        List<Research.Node> missing = loadout.missingFor(level);
        if (!missing.isEmpty()) {
            System.out.println("Mission " + level.id + " needs hardware your probe doesn't have yet:");
            for (Research.Node n : missing) System.out.println("  " + n.name() + "  (" + n.cost() + " science)   ./play.sh buy " + n.id());
            System.out.println(dim("  You have " + progress.science() + " science. See everything: ./play.sh lab"));
            return;
        }
        if (program == null) program = playerFile(level);
        if (!Files.exists(program)) {
            System.out.println("Flight software not found: " + program);
            return;
        }
        Path lib = loadout.library() ? LIB : null;

        if (!dev && !progress.storySeen(level)) {
            printTransmission(level.intro);
            progress.setStorySeen(level);
            progress.save();
        }
        printBriefing(level);
        System.out.println(dim("Uploading " + program + (lib != null ? " + player/lib/" : "") + " ..."));
        Class<? extends ProbeProgram> cls = ProgramLoader.load(program, lib);
        if (cls == null) return;

        long[] seeds = onlySeed != null ? new long[]{onlySeed} : level.seeds;
        System.out.println(dim("Upload OK. Landing at " + seeds.length + " site" + (seeds.length > 1 ? "s" : "") + "..."));
        List<Result> results = new ArrayList<>();
        for (long s : seeds) {
            Result r = Runner.run(level, s, cls, loadout);
            results.add(r);
            if (r.hung()) break;   // it will hang at every site; don't make the player wait
        }

        Result shown = results.stream().filter(r -> !r.success()).findFirst().orElse(results.get(0));
        if (fast) {
            System.out.println();
            System.out.println(dim("Last telemetry from site #" + shown.seed() + ":"));
            Replay.printTail(shown.world(), 8);
        } else {
            Replay.play(shown.world(), fps);
        }
        report(level, results, onlySeed == null, dev, program, lib, progress);
    }

    private static void report(Level level, List<Result> results, boolean fullSet, boolean dev,
                               Path program, Path lib, Progress progress) throws IOException {
        System.out.println();
        System.out.println(bold("MISSION " + level.id + ": " + level.name.toUpperCase()));
        for (Result r : results) {
            if (r.success())
                System.out.printf("  site #%-3d %s  %4d ticks  %6.1f energy%n", r.seed(), green("SUCCESS"), r.ticks(), r.energyUsed());
            else
                System.out.printf("  site #%-3d %s  T+%-4d %s%n", r.seed(), red("FAILED "), r.ticks(), r.reason());
        }
        long ok = results.stream().filter(Result::success).count();
        System.out.println();
        int lines = Scoring.countLines(program, lib);
        if (dev) {
            if (ok == results.size()) {
                double ticks = Math.round(results.stream().mapToInt(Result::ticks).average().orElse(0));
                boolean[] s = Economy.starsFor(level, ticks, lines);
                System.out.println(green(bold("MISSION COMPLETE")) + "  " + starText(s) + dim("  avg " + Economy.fmt(ticks)
                        + " ticks (target " + level.parTicks + "), " + lines + " lines (target " + level.parLines + ")"));
                System.out.println(dim("  (--program run: progress and science not saved)"));
            } else System.out.println(red(bold("MISSION FAILED")) + dim("  (--program run)"));
            return;
        }
        Economy.Payout pay = Economy.settle(level, results, lines, progress, fullSet);
        progress.save();
        if (ok < results.size()) {
            System.out.println(red(bold("MISSION FAILED")) + "  " + ok + "/" + results.size() + " landing sites completed.");
            if (results.size() > 1)
                System.out.println("  Your program has to work at EVERY site, and the terrain is different each time.");
            Result f = results.stream().filter(r -> !r.success()).findFirst().orElseThrow();
            System.out.println(dim("  Focus on one site:  ./play.sh " + level.id + " --seed " + f.seed()));
            printPayout(pay, false);
            return;
        }
        if (!fullSet) {
            System.out.println(green("Site passed.") + " Run without --seed to attempt the full mission.");
            printPayout(pay, false);
            return;
        }
        System.out.println(green(bold("MISSION COMPLETE")) + "  " + starText(pay.stars()) + dim("  (averages across all sites; lower is better)"));
        String[] labels = {"Ticks ", "Energy", "Lines "};
        String[] pars = {"  target " + level.parTicks, "", "  target " + level.parLines};
        for (int k = 0; k < 3; k++) {
            String bestTxt = Double.isNaN(pay.bests()[k]) ? "" : dim("  best " + Economy.fmt(pay.bests()[k]));
            boolean rec = pay.records()[k] && !Double.isNaN(pay.bests()[k]);
            System.out.println("  " + labels[k] + "  " + bold(Economy.fmt(pay.values()[k])) + dim(pars[k]) + bestTxt + (rec ? yellow("  NEW RECORD") : ""));
        }
        printPayout(pay, true);
        if (pay.firstClear()) printTransmission(level.outro);
        Level next = Levels.next(level);
        if (pay.firstClear() && next != null)
            System.out.println(cyan("\n  Next: " + next.name + (progress.unlocked(next) ? "" : " (needs " + next.requiresStars + " stars)")
                    + ". Check what hardware it needs:  ./play.sh lab"));
    }

    private static String starText(boolean[] s) {
        StringBuilder b = new StringBuilder();
        for (boolean x : s) b.append(x ? yellow("*") : dim("."));
        return "[" + b + "]";
    }

    private static void printPayout(Economy.Payout pay, boolean mentionEmpty) {
        if (pay.items().isEmpty()) {
            if (mentionEmpty) System.out.println(dim("  No new science this run. Beat a best, earn a star or find an anomaly."));
            return;
        }
        System.out.println();
        for (Economy.Item it : pay.items()) System.out.println("  " + cyan(String.format("+%-4d", it.science())) + " " + it.label());
        System.out.println("  " + bold("+" + pay.total() + " science") + dim("   balance " + pay.balance()));
    }

    private static void printTransmission(String text) {
        if (text == null || text.isBlank()) return;
        System.out.println();
        System.out.println(cyan(bold("  >> INCOMING TRANSMISSION")));
        StringBuilder line = new StringBuilder("  ");
        for (String w : text.split(" ")) {
            if (line.length() + w.length() > 86) {
                System.out.println(cyan(line.toString()));
                line = new StringBuilder("  ");
            }
            line.append(w).append(' ');
        }
        System.out.println(cyan(line.toString()));
    }

    // ------------------------------------------------------------------ R&D and loadout

    private static void printLab(Progress p) {
        System.out.println();
        System.out.println(bold("R&D LAB") + "   " + cyan(p.science() + " science"));
        System.out.println();
        for (Research.Branch b : Research.Branch.values()) {
            System.out.println(dim("  " + b));
            for (Research.Node n : Research.ALL) {
                if (n.branch() != b) continue;
                String state = p.owns(n.id()) ? green("owned    ")
                        : !Research.prerequisitesMet(n, p) ? dim("locked   ")
                        : Research.canBuy(n, p) ? yellow(String.format("%-4d sci ", n.cost()))
                        : red(String.format("%-4d sci ", n.cost()));
                System.out.printf("    %s %-20s %-21s %4s  %s%n", state, n.name(), dim(n.id()),
                        n.isPayload() ? n.mass() + "kg" : "", n.description());
            }
        }
        System.out.println();
        System.out.println(dim("  Buy with:  ./play.sh buy <id>"));
        System.out.println();
    }

    private static void buy(String id) {
        Progress p = Progress.load();
        Research.Node n = Research.get(id);
        if (n == null) {
            System.out.println("No research called '" + id + "'. See ./play.sh lab");
            return;
        }
        if (p.owns(n.id())) System.out.println(n.name() + " is already researched.");
        else if (!Research.prerequisitesMet(n, p)) System.out.println(n.name() + " needs " + String.join(", ", n.requires()) + " first.");
        else if (!p.buy(n)) System.out.println(n.name() + " costs " + n.cost() + " science; you have " + p.science() + ".");
        else {
            p.save();
            System.out.println(green("Researched " + n.name()) + ". " + p.science() + " science left.");
        }
    }

    private static void loadout(String[] args) {
        Level l = args.length > 1 ? level(args[1]) : null;
        if (l == null) {
            System.out.println("Usage: ./play.sh loadout N");
            return;
        }
        Progress p = Progress.load();
        Loadout lo = Loadout.of(p, l);
        System.out.println();
        System.out.println(bold("LOADOUT: " + l.name) + "   " + lo.mass() + "/" + lo.capacity() + " kg");
        for (Research.Node n : Research.nodesFor(l.features))
            System.out.printf("  %s %-20s %2dkg  %s%n", p.owns(n.id()) ? green("[req]") : red("[!!!]"), n.name(), n.mass(),
                    p.owns(n.id()) ? dim("required") : red("required, not researched"));
        for (Research.Node n : Loadout.optional(p, l))
            System.out.printf("  %s %-20s %2dkg  %s%n", lo.fitted().contains(n.id()) ? yellow("[ x ]") : dim("[   ]"), n.name(), n.mass(), dim(n.id()));
        System.out.println();
        System.out.println(dim("  ./play.sh fit " + l.id + " <id>   /   ./play.sh unfit " + l.id + " <id>"));
    }

    private static void fit(String[] args, boolean on) {
        Level l = args.length > 2 ? level(args[1]) : null;
        Research.Node n = args.length > 2 ? Research.get(args[2]) : null;
        if (l == null || n == null) {
            System.out.println("Usage: ./play.sh " + (on ? "fit" : "unfit") + " N <id>");
            return;
        }
        Progress p = Progress.load();
        if (!Loadout.optional(p, l).contains(n)) {
            System.out.println(n.name() + " isn't optional gear you own for this mission.");
            return;
        }
        List<String> choice = new ArrayList<>(Loadout.of(p, l).fitted());
        choice.remove(n.id());
        if (on) choice.add(n.id());
        p.setLoadoutChoice(l, choice);
        Loadout after = Loadout.of(p, l);
        if (on && !after.fitted().contains(n.id())) {
            System.out.println(red("Doesn't fit: ") + n.name() + " is " + n.mass() + "kg; " + (l.payload - after.mass()) + "kg free.");
            return;
        }
        p.save();
        loadout(new String[]{"loadout", args[1]});
    }

    private static void story() {
        Progress p = Progress.load();
        for (Level l : Levels.ALL) {
            if (!p.storySeen(l)) break;
            System.out.println(bold("\n" + l.id + ". " + l.name));
            printTransmission(l.intro);
            if (p.cleared(l)) printTransmission(l.outro);
        }
    }

    // ------------------------------------------------------------------ listings

    private static void printBriefing(Level level) {
        System.out.println();
        System.out.println(bold("MISSION " + level.id + ": " + level.name.toUpperCase()) + dim("   " + level.chapter()));
        System.out.println(cyan("Objective: ") + level.objectiveText);
        System.out.println(level.briefing.indent(2).stripTrailing());
        System.out.println(dim("  Requires: " + String.join(", ", Levels.hardwareFor(level))
                + "   |   payload " + level.payload + "kg   |   clock " + level.maxTicks + " ticks   |   delay " + level.delay
                + "   |   " + level.seeds.length + " site" + (level.seeds.length > 1 ? "s" : "")));
        System.out.println(dim("  Stars: clear / speed (avg ticks <= " + level.parTicks + ") / elegance (lines <= " + level.parLines + ")"));
        System.out.println();
    }

    private static void listMissions(Progress progress) {
        System.out.println();
        System.out.println(bold("DEEP SIGNAL") + dim("  -  you can't drive the probe. You can only program it."));
        String chapter = "";
        for (Level l : Levels.ALL) {
            if (!l.chapter().equals(chapter)) {
                chapter = l.chapter();
                System.out.println();
                System.out.println(dim("  " + chapter + (l.requiresStars > 0 ? "   (needs " + l.requiresStars + " stars)" : "")));
            }
            boolean cleared = progress.cleared(l), open = progress.unlocked(l);
            String status = cleared ? green("cleared ") : open ? yellow("ready   ") : dim("locked  ");
            StringBuilder stars = new StringBuilder();
            for (String s : Progress.STARS) stars.append(progress.star(l, s) ? yellow("*") : dim("."));
            String anomalies = dim("anomalies " + progress.anomaliesFound(l) + "/" + l.seeds.length);
            System.out.printf("  %2d  %-16s %s [%s]  %s  %s%n", l.id, l.name, status, stars, anomalies, dim("player/" + l.className + ".java"));
        }
        System.out.println();
        System.out.println("  " + cyan(progress.science() + " science") + "   " + yellow(progress.totalStars() + " stars")
                + dim("   ./play.sh lab  to spend science"));
        System.out.println(dim("  ./play.sh  opens the game window;  ./play.sh help  for terminal commands"));
        System.out.println();
    }

    private static void usage() {
        System.out.println("""
                Usage:
                  ./play.sh                 open the game window
                  ./play.sh list            missions, stars, anomalies and science
                  ./play.sh N               upload player/<Mission>.java and run mission N at every landing site
                  ./play.sh N --brief       show the mission briefing only
                  ./play.sh N --seed S      run only landing site S (anomalies count; clears and stars don't)
                  ./play.sh N --fast        skip the animated replay
                  ./play.sh N --speed FPS   replay speed in frames per second
                  ./play.sh N --program F   run a different .java file (progress isn't saved)
                  ./play.sh lab             the R&D tree
                  ./play.sh buy ID          research something, e.g. ./play.sh buy nav
                  ./play.sh loadout N       what mission N's probe carries (payload limit)
                  ./play.sh fit N ID        add optional gear to mission N's loadout (unfit to remove)
                  ./play.sh story           replay the transmissions you've received
                """);
    }
}
