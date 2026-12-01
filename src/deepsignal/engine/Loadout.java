package deepsignal.engine;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the probe carries on one mission: the hardware it requires, plus optional gear that fits
 * in the payload budget, and the effects of any fitted upgrades.
 *
 * @param fitted   ids of optional gear actually fitted
 * @param mass     payload used (required + optional), kg
 * @param capacity the mission's payload budget, kg
 */
public record Loadout(Set<String> features, double batteryMult, double solarMult, double drainMult,
                      int drillTicks, double drillEnergy, int sandTicks, double sandEnergy,
                      int scanBonus, int transmitTicks, int commBonus, int freeCalls,
                      List<String> fitted, int mass, int capacity) {

    /** Exactly the mission's required hardware, no upgrades. Used for reference runs and previews. */
    public static Loadout base(Level level) {
        Set<String> f = new HashSet<>(level.features);
        f.add("move");
        return new Loadout(Set.copyOf(f), 1, 1, 1, 3, 4, 2, 3, 0, 2, 0, 100, List.of(), requiredMass(level), level.payload);
    }

    /** The player's loadout for a mission: required hardware they own, plus their chosen optional gear. */
    public static Loadout of(Progress p, Level level) {
        Set<String> on = new HashSet<>();
        int mass = 0;
        for (Research.Node n : Research.nodesFor(level.features))
            if (p.owns(n.id())) {
                on.add(n.id());
                mass += n.mass();
            }
        List<String> fitted = new ArrayList<>();
        List<String> choice = p.loadoutChoice(level);
        List<Research.Node> candidates = new ArrayList<>();
        if (choice == null) candidates.addAll(optional(p, level));           // default: everything that fits
        else for (String id : choice) {
            Research.Node n = Research.get(id);
            if (n != null && optional(p, level).contains(n)) candidates.add(n);
        }
        for (Research.Node n : candidates) {
            if (mass + n.mass() > level.payload) continue;
            on.add(n.id());
            fitted.add(n.id());
            mass += n.mass();
        }
        if (p.owns("library")) on.add("library");

        Set<String> f = new HashSet<>();
        for (String id : on) f.addAll(Research.get(id).features());
        f.add("move");
        if (on.contains("library")) f.add("library");
        double battery = 1 + 0.2 * count(on, "battery1", "battery2", "battery3");
        double solar = 1 + 0.25 * count(on, "solarEff1", "solarEff2");
        double drain = on.contains("thermal") ? 0.6 : 1;
        int drillTicks = on.contains("drill2") ? 1 : on.contains("drill1") ? 2 : 3;
        double drillEnergy = on.contains("drill2") ? 2 : on.contains("drill1") ? 3 : 4;
        int sandTicks = on.contains("tyres") ? 1 : 2;
        double sandEnergy = on.contains("tyres") ? 1.5 : 3;
        int scanBonus = on.contains("scanRange") ? 1 : 0;
        int transmitTicks = on.contains("antennaAmp") ? 1 : 2;
        int commBonus = on.contains("antennaAmp") ? 8 : 0;
        int freeCalls = on.contains("coproc") ? 400 : 100;
        return new Loadout(Set.copyOf(f), battery, solar, drain, drillTicks, drillEnergy, sandTicks, sandEnergy,
                scanBonus, transmitTicks, commBonus, freeCalls, List.copyOf(fitted), mass, level.payload);
    }

    /** Owned gear that isn't required by the mission and takes payload space: what the player can choose from. */
    public static List<Research.Node> optional(Progress p, Level level) {
        Set<Research.Node> required = new HashSet<>(Research.nodesFor(level.features));
        List<Research.Node> out = new ArrayList<>();
        for (Research.Node n : Research.ALL)          // upgrades first: the default loadout packs those before spare hardware
            if (p.owns(n.id()) && n.isPayload() && !required.contains(n) && !n.isHardware()) out.add(n);
        for (Research.Node n : Research.ALL)
            if (p.owns(n.id()) && n.isPayload() && !required.contains(n) && n.isHardware()) out.add(n);
        return out;
    }

    public static int requiredMass(Level level) {
        int m = 0;
        for (Research.Node n : Research.nodesFor(level.features)) m += n.mass();
        return m;
    }

    private static int count(Set<String> on, String... ids) {
        int n = 0;
        for (String id : ids) if (on.contains(id)) n++;
        return n;
    }

    public boolean has(String feature) { return features.contains(feature); }

    public boolean library() { return features.contains("library"); }

    /** Required hardware this loadout lacks (not researched yet). */
    public List<Research.Node> missingFor(Level level) {
        List<Research.Node> out = new ArrayList<>();
        for (Research.Node n : Research.nodesFor(level.features))
            for (String f : n.features())
                if (level.features.contains(f) && !features.contains(f)) {
                    out.add(n);
                    break;
                }
        return out;
    }
}
