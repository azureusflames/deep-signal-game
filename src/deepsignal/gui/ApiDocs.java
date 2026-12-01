package deepsignal.gui;

import java.util.List;

/** The in-game hardware manual: what each Probe method does, and which hardware it needs. */
final class ApiDocs {
    private ApiDocs() {}

    /**
     * @param feature  level feature key that unlocks it (null = always fitted)
     * @param name     method name (used for autocomplete)
     * @param insert   text inserted after "probe." (cursor goes where | is)
     * @param returns  return type shown in the manual
     */
    record Entry(String feature, String name, String signature, String insert, String returns, String cost, String doc) {
        /** A ready-to-use call, e.g. probe.move(Direction.EAST). */
        String example() { return "probe." + EXAMPLES.getOrDefault(signature, insert.replace("|", "")).replace(";", ""); }

        /** What the call gives back, in plain words ("" for void). */
        String gives() {
            return switch (returns) {
                case "void" -> "";
                case "boolean" -> "gives back true or false";
                case "int" -> "gives back a whole number";
                case "double" -> "gives back a number";
                case "Pos" -> "gives back a Pos (x, y)";
                case "List<Pos>" -> "gives back a list of Pos";
                case "Tile[][]" -> "gives back a grid of Tiles: map[y][x]";
                case "Message" -> "gives back a Message, or null";
                default -> "gives back a " + returns;
            };
        }
    }

    private static final java.util.Map<String, String> EXAMPLES = java.util.Map.ofEntries(
            java.util.Map.entry("move(Direction d)", "move(Direction.EAST)"),
            java.util.Map.entry("idle(int ticks)", "idle(5)"),
            java.util.Map.entry("log(String msg)", "log(\"hello\")"),
            java.util.Map.entry("look(Direction d)", "look(Direction.NORTH)"));

    static final List<Entry> PROBE = List.of(
            new Entry("move", "move", "move(Direction d)", "move(Direction.|)", "boolean", "1 tick, 1 energy",
                    "Drive one tile. Sand: 2 ticks, 3 energy. Blocked by rock: returns false (1 tick, 0.5). Into a crater: mission over."),
            new Entry(null, "idle", "idle()", "idle();|", "void", "1 tick",
                    "Wait one tick. Solar panels keep charging."),
            new Entry(null, "idle", "idle(int ticks)", "idle(|);", "void", "n ticks",
                    "Wait several ticks."),
            new Entry(null, "log", "log(String msg)", "log(\"|\");", "void", "free",
                    "Write a line to the telemetry log."),
            new Entry(null, "tick", "tick()", "tick()|", "int", "free",
                    "Ticks since landing."),
            new Entry(null, "missionLength", "missionLength()", "missionLength()|", "int", "free",
                    "Mission clock limit."),
            new Entry("look", "look", "look(Direction d)", "look(Direction.|)", "Tile", "free",
                    "The tile next to you. The map edge reads as ROCK."),
            new Entry("look", "here", "here()", "here()|", "Tile", "free",
                    "The tile under the probe."),
            new Entry("nav", "position", "position()", "position()|", "Pos", "free",
                    "Where you are."),
            new Entry("nav", "mapWidth", "mapWidth()", "mapWidth()|", "int", "free", "Map width in tiles."),
            new Entry("nav", "mapHeight", "mapHeight()", "mapHeight()|", "int", "free", "Map height in tiles."),
            new Entry("targets", "targets", "targets()", "targets()|", "List<Pos>", "free",
                    "Coordinates from your mission briefing."),
            new Entry("drill", "drill", "drill()", "drill();|", "boolean", "3 ticks, 4 energy",
                    "Drill the tile you're on. True if it was a SAMPLE or ANOMALY (anomalies pay bonus science)."),
            new Entry("drill", "samplesHeld", "samplesHeld()", "samplesHeld()|", "int", "free",
                    "Samples collected but not transmitted."),
            new Entry("power", "energy", "energy()", "energy()|", "double", "free",
                    "Battery charge. At 0 the probe dies."),
            new Entry("power", "maxEnergy", "maxEnergy()", "maxEnergy()|", "double", "free", "Battery capacity."),
            new Entry("solar", "light", "light()", "light()|", "double", "free",
                    "Sunlight 0..1. Solar charge per tick = 1.6 x light."),
            new Entry("solar", "dustStorm", "dustStorm()", "dustStorm()|", "boolean", "free",
                    "True during a dust storm (light x0.2, scan range 1)."),
            new Entry("scan", "scan", "scan()", "scan()|", "Scan", "1 tick, 2 energy",
                    "Sense every tile within 3 of you (1 in a storm). Use scan.find(Tile.SAMPLE), scan.at(pos)."),
            new Entry("comms", "commWindowOpen", "commWindowOpen()", "commWindowOpen()|", "boolean", "free",
                    "True while Earth is above the horizon."),
            new Entry("comms", "transmit", "transmit()", "transmit()|", "boolean", "2 ticks, 3 energy",
                    "Send one held sample to Earth. Fails outside a comm window."),
            new Entry("map", "orbitalMap", "orbitalMap()", "orbitalMap()|", "Tile[][]", "free",
                    "The terrain photographed from orbit at landing, indexed map[y][x]. Anomalies and the signal source don't show."),
            new Entry("thermal", "ticksUntilEruption", "ticksUntilEruption()", "ticksUntilEruption()|", "int", "free",
                    "0 if the geysers are erupting now, else ticks until they next erupt."),
            new Entry("thermal", "ticksUntilCalm", "ticksUntilCalm()", "ticksUntilCalm()|", "int", "free",
                    "0 if the geysers are calm now, else ticks until they calm down."),
            new Entry("signal", "signal", "signal()", "signal()|", "double", "free",
                    "Deep signal strength: 100 at the source, 3 less per tile of straight-line distance."),
            new Entry("uplink", "receive", "receive()", "receive()|", "Message", "free",
                    "Next message from Earth, or null. msg.type(), msg.pos(), msg.sentTick().")
    );

    /** Completions after "Direction." / "Tile." / a Pos variable. */
    static final List<String> DIRECTION = List.of("NORTH", "EAST", "SOUTH", "WEST");
    static final List<String> TILE = List.of("GROUND", "SAND", "ROCK", "CRATER", "SAMPLE", "BEACON", "ANOMALY", "ICE", "CRACK", "GEYSER", "SOURCE", "UNKNOWN");
}
