package deepsignal.engine;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The R&D tree: hardware that unlocks API calls, plus optional upgrades. Bought with science. */
public final class Research {
    private Research() {}

    public enum Branch { CORE, SENSORS, POWER, MOBILITY, SCIENCE }

    /**
     * @param features API features this node fits to the probe (hardware nodes only)
     * @param col      column in the tree layout
     * @param row      row in the tree layout
     */
    public record Node(String id, String name, Branch branch, int cost, int mass, List<String> requires,
                       List<String> features, String description, int col, int row) {
        public boolean isHardware() { return !features.isEmpty(); }

        /** Software and the chassis don't take payload space and are always "fitted". */
        public boolean isPayload() { return mass > 0; }
    }

    public static final List<Node> ALL = List.of(
            node("drive", "DRIVE MOTORS", Branch.CORE, 0, 0, List.of(), List.of("move"),
                    "Six wheels and a will to roam. Fitted at launch.", 0, 3),

            node("nav", "NAV COMPUTER", Branch.CORE, 10, 2, List.of("drive"), List.of("nav", "targets"),
                    "position(), mapWidth(), mapHeight() and targets(): know where you are and where to go.", 1, 1),
            node("drill", "CORE DRILL", Branch.SCIENCE, 10, 4, List.of("drive"), List.of("drill"),
                    "drill() and samplesHeld(). Also extracts anomalies, worth bonus science.", 1, 5),

            node("lidar", "LIDAR", Branch.SENSORS, 30, 2, List.of("nav"), List.of("look"),
                    "look(dir) and here(): sense the tiles around you.", 2, 0),
            node("coproc", "Coprocessor", Branch.CORE, 20, 1, List.of("nav"), List.of(),
                    "Free sensor reads per tick: 100 -> 400. Busy loops waste less time.", 2, 1),
            node("power", "POWER MONITOR", Branch.POWER, 25, 1, List.of("nav"), List.of("power"),
                    "energy() and maxEnergy(): read the battery.", 2, 2),
            node("map", "ORBITAL MAP", Branch.SENSORS, 25, 1, List.of("nav"), List.of("map"),
                    "orbitalMap(): the whole terrain as a Tile[][] grid, photographed at landing.", 2, 3),
            node("library", "SOFTWARE LIBRARY", Branch.CORE, 15, 0, List.of("nav"), List.of(),
                    "Shared code modules in player/lib/ that every mission can use. Write a Navigator once, reuse it forever.", 2, 4),
            node("drill1", "Drill Motor I", Branch.SCIENCE, 30, 2, List.of("drill"), List.of(),
                    "drill() takes 2 ticks and 3 energy (was 3 and 4).", 2, 5),

            node("scanner", "WIDE SCANNER", Branch.SENSORS, 50, 4, List.of("lidar"), List.of("scan"),
                    "scan(): sense everything within 3 tiles (1 in a dust storm). 1 tick, 2 energy.", 3, 0),
            node("tyres", "All-Terrain Tyres", Branch.MOBILITY, 45, 4, List.of("lidar"), List.of(),
                    "Sand costs 1 tick and 1.5 energy (was 2 ticks, 3 energy).", 3, 1),
            node("solar", "SOLAR SENSOR", Branch.POWER, 50, 2, List.of("power"), List.of("solar"),
                    "light() and dustStorm(): plan around the sun.", 3, 2),
            node("battery1", "Battery Cells I", Branch.POWER, 25, 3, List.of("power"), List.of(),
                    "+20% battery capacity (and starting charge).", 3, 3),
            node("thermalCam", "THERMAL CAMERA", Branch.SENSORS, 60, 3, List.of("map"), List.of("thermal"),
                    "ticksUntilEruption() and ticksUntilCalm(): read the geyser cycle.", 3, 4),
            node("drill2", "Drill Motor II", Branch.SCIENCE, 60, 3, List.of("drill1"), List.of(),
                    "drill() takes 1 tick and 2 energy.", 3, 5),

            node("antenna", "COMMS ANTENNA", Branch.SENSORS, 50, 3, List.of("scanner"), List.of("comms"),
                    "commWindowOpen() and transmit(): send data home.", 4, 0),
            node("scanRange", "Scanner Range", Branch.SENSORS, 60, 2, List.of("scanner"), List.of(),
                    "scan() radius +1 (3 -> 4).", 4, 1),
            node("solarEff1", "Solar Efficiency I", Branch.POWER, 40, 2, List.of("solar"), List.of(),
                    "+25% solar charging.", 4, 2),
            node("battery2", "Battery Cells II", Branch.POWER, 50, 3, List.of("battery1"), List.of(),
                    "+20% more battery capacity (+40% total).", 4, 3),
            node("thermal", "Thermal Insulation", Branch.POWER, 50, 2, List.of("battery1"), List.of(),
                    "Heater drain -40%. Nights hurt less.", 4, 4),

            node("uplink", "UPLINK RECEIVER", Branch.SENSORS, 40, 1, List.of("antenna"), List.of("uplink"),
                    "receive(): messages from mission control.", 5, 0),
            node("antennaAmp", "Antenna Amplifier", Branch.SENSORS, 50, 2, List.of("antenna"), List.of(),
                    "transmit() takes 1 tick; comm windows last 8 ticks longer.", 5, 1),
            node("solarEff2", "Solar Efficiency II", Branch.POWER, 80, 2, List.of("solarEff1"), List.of(),
                    "+50% solar charging in total.", 5, 2),
            node("battery3", "Battery Cells III", Branch.POWER, 90, 3, List.of("battery2"), List.of(),
                    "+60% battery capacity in total.", 5, 3),

            node("tracker", "SIGNAL TRACKER", Branch.SENSORS, 80, 3, List.of("uplink"), List.of("signal"),
                    "signal(): strength of the deep signal. 100 at the source, 3 less per tile away.", 6, 0)
    );

    private static Node node(String id, String name, Branch b, int cost, int mass, List<String> req,
                             List<String> features, String desc, int col, int row) {
        return new Node(id, name, b, cost, mass, req, features, desc, col, row);
    }

    public static Node get(String id) {
        for (Node n : ALL) if (n.id().equalsIgnoreCase(id)) return n;
        return null;
    }

    /** The hardware node that provides an API feature. */
    public static Node providing(String feature) {
        for (Node n : ALL) if (n.features().contains(feature)) return n;
        return null;
    }

    /** Hardware nodes needed to provide all the given features. */
    public static List<Node> nodesFor(Collection<String> features) {
        Set<Node> out = new LinkedHashSet<>();
        for (Node n : ALL) for (String f : features) if (n.features().contains(f)) out.add(n);
        return new ArrayList<>(out);
    }

    public static boolean prerequisitesMet(Node n, Progress p) {
        for (String r : n.requires()) if (!p.owns(r)) return false;
        return true;
    }

    public static boolean canBuy(Node n, Progress p) {
        return !p.owns(n.id()) && prerequisitesMet(n, p) && p.science() >= n.cost();
    }

    /** True if at least one node can be bought right now. */
    public static boolean anythingAffordable(Progress p) {
        for (Node n : ALL) if (canBuy(n, p)) return true;
        return false;
    }
}
