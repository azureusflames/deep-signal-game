package deepsignal.engine;

import deepsignal.api.Pos;

import java.util.Set;

/** Static definition of one mission. Fields are set in {@link Levels}. */
public final class Level {
    public enum Objective { REACH_BEACON, DRILL_ALL, TRANSMIT, REACH_SOURCE }

    public enum Planet { MARS, EUROPA }

    /** How the terrain is built. */
    public enum Generator { RANDOM, WALLS, MAZE, ICE, GEYSERS }

    /** Position in the campaign (1-based, shown to the player). Set by Levels. */
    public int id;
    /** Stable identifier used in saves. */
    public final String key;
    /** Player's source file / class name, e.g. "BoulderField". */
    public final String className;
    public final String name;
    /** Seeds the terrain generator. Never changes, so maps stay the same when missions are reordered. */
    final int genId;
    public Planet planet = Planet.MARS;
    public Generator generator = Generator.RANDOM;
    public String objectiveText = "";
    public String briefing = "";
    /** "Incoming transmission" before the mission, and the reply after the first clear. */
    public String intro = "", outro = "";

    public int width = 20, height = 10;
    public long[] seeds = {1, 2, 3};
    public int maxTicks = 500;
    public double maxEnergy = 100, startEnergy = 100;
    /** Signal delay between probe and Earth, in ticks. */
    public int delay = 5;
    /** Hardware features the mission requires. */
    public Set<String> features = Set.of("move");
    /** Payload capacity in kg: required hardware plus whatever optional gear fits. */
    public int payload = 20;
    /** Stars (across all missions) needed before this mission unlocks. */
    public int requiresStars;

    // terrain
    public double rock, crater, sand, ice, crack;
    public int samples;
    /** Minimum Manhattan distance between sample sites. */
    public int sampleSpread = 5;
    public boolean samplesKnown = true;
    public boolean beacon;
    public boolean source;
    public Pos fixedStart, fixedBeacon;
    /** If > 0, regenerate maps until the cheapest route to the beacon costs at most this much energy. */
    public double costLimit;
    /** Rock walls (WALLS generator): one per column listed, each with a single gap. */
    public int[] wallColumns = {};
    /** Geyser bands (GEYSERS generator): two tiles wide, starting at these columns. */
    public int[] geyserColumns = {};

    // environment
    public boolean solar;
    public double solarPeak = 1.6, baseDrain;
    public int dayLength = 100;
    /** Shifts the day cycle. 10 = land in the morning; 35 = land in late afternoon. */
    public int dayOffset = 10;
    public boolean storms;
    public boolean comms;
    public int commPeriod = 60, commLength = 18;
    public boolean uplinks;
    public int uplinkInterval = 60;
    public boolean rockslides;
    public int rockslideEvery = 35;
    public int scanRadius = 3;

    /** Science paid for the first clear. */
    public int science = 20;
    /** Star targets: average ticks and lines of code at or under these earn a star each. */
    public int parTicks = Integer.MAX_VALUE, parLines = Integer.MAX_VALUE;

    public Objective objective = Objective.REACH_BEACON;
    public int transmitGoal;

    Level(String key, String className, String name, int genId) {
        this.key = key;
        this.className = className;
        this.name = name;
        this.genId = genId;
    }

    public String chapter() { return planet == Planet.MARS ? "MARS" : "EUROPA"; }
}
