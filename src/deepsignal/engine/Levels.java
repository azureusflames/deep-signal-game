package deepsignal.engine;

import deepsignal.api.Pos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/** The campaign: Mars (chapter 1) and Europa (chapter 2). */
public final class Levels {
    private Levels() {}

    public static final List<Level> ALL;

    static {
        List<Level> all = new ArrayList<>();
        Level l;

        // ================================================================== MARS

        l = new Level("first-light", "FirstLight", "First Light", 1);
        l.width = 16; l.height = 5; l.seeds = new long[]{1}; l.maxTicks = 60; l.delay = 3;
        l.features = Set.of("move"); l.payload = 10;
        l.beacon = true; l.fixedStart = new Pos(1, 2); l.fixedBeacon = new Pos(11, 2);
        l.science = 20; l.parTicks = 10; l.parLines = 3;
        l.objectiveText = "Drive to the beacon B.";
        l.briefing = """
                Touchdown confirmed. The landing beacon B is 10 tiles due EAST of you.
                Drive onto it. Flat ground, nothing to worry about... this time.""";
        l.intro = "DS-1, this is Capcom. Telemetry confirms touchdown in Jezero Crater. Welcome to Mars. "
                + "One odd thing: during descent our antennas caught a faint radio pulse, repeating every 11 seconds. "
                + "Probably a glitch in the relay. Let's get you moving.";
        l.outro = "Clean drive. The pulse showed up again while you rolled, same 11-second rhythm. "
                + "The relay team swears their hardware is fine.";
        all.add(l);

        l = new Level("sample-run", "SampleRun", "Sample Run", 2);
        l.width = 16; l.height = 8; l.maxTicks = 200; l.delay = 6;
        l.features = Set.of("move", "nav", "targets", "drill"); l.payload = 12;
        l.samples = 3;
        l.objective = Level.Objective.DRILL_ALL;
        l.science = 40; l.parTicks = 28; l.parLines = 8;
        l.objectiveText = "Drill all 3 sample sites.";
        l.briefing = """
                Three sample sites are listed in your briefing: probe.targets().
                Every landing site is different, so read the coordinates. Don't hard-code a route.
                Drive onto each site and drill().""";
        l.intro = "Science wants core samples. The geologists marked three sites; the coordinates are in your briefing. "
                + "Please don't freelance.";
        l.outro = "Samples logged. One of them is faintly radioactive in a way nobody can explain. "
                + "Somebody mentioned purple crystals. Twice.";
        all.add(l);

        l = new Level("ridge-line", "RidgeLine", "Ridge Line", 7);
        l.generator = Level.Generator.WALLS;
        l.width = 20; l.height = 9; l.maxTicks = 200; l.delay = 7;
        l.maxEnergy = 999; l.startEnergy = 999;
        l.features = Set.of("move", "nav", "targets"); l.payload = 12;
        l.beacon = true; l.wallColumns = new int[]{6, 13}; l.rock = 0.03;
        l.science = 50; l.parTicks = 45; l.parLines = 12;
        l.objectiveText = "Get past two rock ridges to the beacon.";
        l.briefing = """
                Two ridges of rock cross the plain from top to bottom. Each one has a single gap,
                but orbital photos can't tell us where. move() returns false when you hit rock:
                use that to find your way through.""";
        l.intro = "Rock ridges ahead. The orbiter sees a gap in each one, but not where. "
                + "Your wheels will tell you when you hit something. Listen to them.";
        l.outro = "Through the ridges. The pulse is louder near those purple formations. "
                + "We're calling them anomalies until somebody has a better word.";
        all.add(l);

        l = new Level("labyrinth", "Labyrinth", "Labyrinth", 8);
        l.generator = Level.Generator.MAZE;
        l.width = 25; l.height = 13; l.maxTicks = 300; l.delay = 8;
        l.maxEnergy = 999; l.startEnergy = 999;
        l.features = Set.of("move", "nav", "targets", "map"); l.payload = 14;
        l.beacon = true;
        l.science = 60; l.parTicks = 70; l.parLines = 20;
        l.objectiveText = "Solve the canyon maze using the orbital map.";
        l.briefing = """
                A canyon maze. The orbiter mapped it: probe.orbitalMap() gives you the whole map as a
                Tile[][] grid, indexed map[y][x]. Find a route BEFORE you drive (try breadth-first search)
                and you'll beat the star target. Wandering works too, eventually.""";
        l.intro = "This canyon system is a maze. Good news: the orbiter mapped it, and we've uplinked the whole map "
                + "to your ORBITAL MAP module. Bad news: you still have to solve it.";
        l.outro = "Perfect. The pulse has structure. It's not noise, it's counting: 1, 1, 2, 3, 5, 8... "
                + "Someone out there is very fond of Fibonacci.";
        all.add(l);

        l = new Level("boulder-field", "BoulderField", "Boulder Field", 3);
        l.width = 24; l.height = 11; l.maxTicks = 300; l.delay = 8;
        l.maxEnergy = 999; l.startEnergy = 999;
        l.features = Set.of("move", "look", "nav", "targets"); l.payload = 15;
        l.rock = 0.22; l.beacon = true;
        l.science = 60; l.parTicks = 30; l.parLines = 45;
        l.objectiveText = "Reach the beacon through an unmapped boulder field.";
        l.briefing = """
                No orbital map here: the boulders are too small to see from orbit, and there are a LOT of them.
                look(dir) tells you what's next to you; move() returns false when you hit one.
                The beacon is targets().get(0). You need a strategy that gets around ANY obstacle layout.""";
        l.intro = "Out of the canyon and into a boulder field nobody mapped. You're on your own out there, DS-1. "
                + "That's what we built you for.";
        l.outro = "The counting pulse changed. Now it repeats one number, over and over. "
                + "The astronomers matched it to an orbital period. Jupiter's moons are on the shortlist.";
        all.add(l);

        l = new Level("crater-country", "CraterCountry", "Crater Country", 4);
        l.width = 26; l.height = 12; l.maxTicks = 300; l.delay = 10;
        l.maxEnergy = 60; l.startEnergy = 60; l.costLimit = 36;
        l.features = Set.of("move", "look", "nav", "targets", "power"); l.payload = 16;
        l.rock = 0.14; l.crater = 0.07; l.sand = 0.14; l.beacon = true;
        l.science = 80; l.parTicks = 40; l.parLines = 45;
        l.objectiveText = "Reach the beacon on 60 energy without falling into a crater.";
        l.briefing = """
                Craters (O) are fatal: one wrong move ends the mission. Look before you leap.
                Sand (~) costs 3 energy per tile, and you have 60 energy with no way to recharge.
                Bumping into rocks also wastes power.""";
        l.intro = "Craters ahead and a weak battery. One wrong move and DS-1 becomes a very expensive lawn ornament.";
        l.outro = "Still alive. Good. The period in that pulse matches Europa's orbit to six decimal places. "
                + "Nobody in this room is sleeping tonight.";
        all.add(l);

        l = new Level("long-night", "LongNight", "Long Night", 5);
        l.width = 36; l.height = 12; l.maxTicks = 800; l.delay = 12;
        l.maxEnergy = 60; l.startEnergy = 35;
        l.features = Set.of("move", "look", "nav", "targets", "drill", "power", "solar"); l.payload = 16;
        l.rock = 0.10; l.crater = 0.04; l.sand = 0.08; l.samples = 3; l.sampleSpread = 12;
        l.solar = true; l.baseDrain = 0.25; l.storms = true; l.dayOffset = 35;
        l.objective = Level.Objective.DRILL_ALL;
        l.science = 150; l.parTicks = 440; l.parLines = 60;
        l.objectiveText = "Drill 3 distant sites. The trek is longer than your battery.";
        l.briefing = """
                The solar panels charge you during the day (1.6 x light() per tick). idle() to wait.
                A day is 100 ticks and about half of it is night. Heaters drain 0.25 energy every tick, always.
                Dust storms show up without warning and cut sunlight to 20%. Don't get caught at 0.""";
        l.intro = "Winter is coming to your hemisphere. Long nights, dust storms, and a trek your battery can't cover. "
                + "The sun is your friend. Patience is your other friend.";
        l.outro = "You made it through the night. The pulse faded during the storm and came back at dawn. "
                + "It isn't coming from Mars. Mars is only echoing it.";
        all.add(l);

        l = new Level("signal-delay", "SignalDelay", "Signal Delay", 6);
        l.width = 30; l.height = 14; l.maxTicks = 1200; l.delay = 20;
        l.maxEnergy = 80; l.startEnergy = 60;
        l.features = Set.of("move", "look", "nav", "targets", "drill", "power", "solar", "scan", "comms", "uplink");
        l.payload = 22;
        l.rock = 0.12; l.crater = 0.04; l.sand = 0.08; l.samples = 4; l.samplesKnown = false;
        l.solar = true; l.baseDrain = 0.2; l.storms = true;
        l.comms = true; l.uplinks = true; l.rockslides = true;
        l.objective = Level.Objective.TRANSMIT; l.transmitGoal = 3;
        l.science = 200; l.parTicks = 290; l.parLines = 85;
        l.objectiveText = "Find samples, drill them, and transmit 3 to Earth.";
        l.briefing = """
                You have no sample coordinates. The orbiter will uplink them (receive()) as it finds them,
                but every message reaches you 20 ticks after Earth sends it. scan() can find samples too.
                You can only transmit() while Earth is above the horizon (commWindowOpen()).
                Seismic activity: rockslides may block routes you already mapped.""";
        l.intro = "Last Mars objective. The orbiter will feed you sample sites as it finds them, but light takes time "
                + "and you're a long way from home. Get the data back during the comm windows. This one matters.";
        l.outro = "Data received. Triangulated with the orbiter: the pulse comes from beneath the ice of Europa. "
                + "Funding for a second probe, DS-2, was approved in eleven minutes. That's a record.";
        all.add(l);

        // ================================================================== EUROPA

        l = new Level("thin-ice", "ThinIce", "Thin Ice", 9);
        l.planet = Level.Planet.EUROPA;
        l.generator = Level.Generator.ICE;
        l.width = 22; l.height = 12; l.maxTicks = 300; l.delay = 40;
        l.maxEnergy = 80; l.startEnergy = 80;
        l.features = Set.of("move", "look", "nav", "targets", "map"); l.payload = 14;
        l.ice = 0.62; l.rock = 0.12; l.crack = 0.05; l.beacon = true;
        l.requiresStars = 12;
        l.science = 120; l.parTicks = 28; l.parLines = 35;
        l.objectiveText = "Reach the beacon across ice that never lets you stop.";
        l.briefing = """
                Ice (=) is frictionless: drive onto it and you SLIDE until the next tile isn't ice,
                or until a rock stops you. Slide into a crack (X) and you're gone.
                Sliding costs no energy. Use orbitalMap() to simulate your slides before you commit.""";
        l.intro = "DS-2, welcome to Europa. Surface temperature minus 160. Most of the surface is ice so smooth "
                + "you'll slide until something stops you. Your orbital map is loaded. Plan every move.";
        l.outro = "Nicely skated. Down here the pulse is strong enough to hear without amplification. "
                + "Capcom has started humming it.";
        all.add(l);

        l = new Level("geyser-field", "GeyserField", "Geyser Field", 10);
        l.planet = Level.Planet.EUROPA;
        l.generator = Level.Generator.GEYSERS;
        l.width = 26; l.height = 11; l.maxTicks = 300; l.delay = 40;
        l.maxEnergy = 80; l.startEnergy = 80;
        l.features = Set.of("move", "look", "nav", "targets", "map", "thermal"); l.payload = 15;
        l.rock = 0.08; l.geyserColumns = new int[]{5, 10, 15, 20}; l.beacon = true;
        l.science = 140; l.parTicks = 40; l.parLines = 40;
        l.objectiveText = "Cross four bands of erupting geysers.";
        l.briefing = """
                Geyser vents (^) erupt on a cycle. Be on one when it erupts and the probe is destroyed.
                The cycle is different at every site: read it with the thermal camera,
                ticksUntilEruption() and ticksUntilCalm(). Wait on solid ground, then dash across.""";
        l.intro = "Cryovolcanoes. They erupt on a cycle your THERMAL CAMERA can read. "
                + "Get caught on a vent when it blows and that's the end of DS-2. Timing is everything.";
        l.outro = "Through the geysers. Then something happened: the pulse answered our ping. "
                + "It is responding to DS-2.";
        all.add(l);

        l = new Level("deep-signal", "DeepSignal", "The Deep Signal", 11);
        l.planet = Level.Planet.EUROPA;
        l.generator = Level.Generator.ICE;
        l.width = 30; l.height = 14; l.maxTicks = 500; l.delay = 40;
        l.maxEnergy = 120; l.startEnergy = 120;
        l.features = Set.of("move", "look", "nav", "map", "signal"); l.payload = 20;
        l.ice = 0.18; l.rock = 0.12; l.crack = 0.05; l.source = true;
        l.objective = Level.Objective.REACH_SOURCE;
        l.science = 300; l.parTicks = 34; l.parLines = 50;
        l.objectiveText = "Find the source of the signal. No coordinates.";
        l.briefing = """
                The source is hidden somewhere on this ice field. probe.signal() reads its strength:
                100 at the source, 3 less for every tile of straight-line distance.
                Follow it uphill, or measure from a few spots and work out exactly where it is.""";
        l.intro = "This is it. The source is close. The SIGNAL TRACKER reads its strength: louder as you get closer. "
                + "No coordinates, no orbital help. Find it.";
        l.outro = "DS-2... it's an antenna, half-buried in the ice. Not ours. It just decoded itself into text. "
                + "The first line reads: public class. Somebody out there writes flight software too. Stand by...";
        all.add(l);

        for (int i = 0; i < all.size(); i++) all.get(i).id = i + 1;
        ALL = Collections.unmodifiableList(all);
    }

    public static Level get(int id) {
        for (Level l : ALL) if (l.id == id) return l;
        return null;
    }

    public static Level byKey(String key) {
        for (Level l : ALL) if (l.key.equalsIgnoreCase(key) || l.className.equalsIgnoreCase(key)) return l;
        return null;
    }

    public static Level next(Level l) { return get(l.id + 1); }

    public static Level previous(Level l) { return get(l.id - 1); }

    static String hardwareMessage(String feature) {
        return "Hardware not fitted to this probe: " + hardwareName(feature)
                + ". Research it in the R&D Lab, and make sure it's in your loadout.";
    }

    public static String hardwareName(String feature) {
        Research.Node n = Research.providing(feature);
        return n == null ? feature : n.name();
    }

    /** First mission that needs the hardware for a feature, or -1. */
    public static int firstMissionWith(String feature) {
        for (Level l : ALL) if (l.features.contains(feature)) return l.id;
        return -1;
    }

    /** Names of the hardware a level requires, in tree order. */
    public static List<String> hardwareFor(Level level) {
        List<String> out = new ArrayList<>();
        for (Research.Node n : Research.nodesFor(level.features)) out.add(n.name());
        return out;
    }
}
