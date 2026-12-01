package deepsignal.api;

/** What a patch of ground can be. */
public enum Tile {
    /** Flat regolith. Safe. */
    GROUND('.', true),
    /** Soft sand. Safe, but driving onto it costs 2 ticks and 3 energy. */
    SAND('~', true),
    /** Boulder. Blocks movement: move() returns false. The map edge also reads as ROCK. */
    ROCK('#', false),
    /** Crater. Driving into one ends the mission. */
    CRATER('O', false),
    /** A site worth drilling. Safe. Becomes GROUND once drilled. */
    SAMPLE('*', true),
    /** The goal marker. Safe. */
    BEACON('B', true),
    /** A rare crystal formation. Safe. drill() it for bonus science. Becomes GROUND once drilled. */
    ANOMALY('%', true),
    /** Europa ice. Safe, but frictionless: you slide until the next tile isn't ice. */
    ICE('=', true),
    /** A crack in the ice. Driving or sliding into one ends the mission. */
    CRACK('X', false),
    /** A cryovolcano vent. Safe to cross while calm; fatal while erupting (see the thermal camera). */
    GEYSER('^', true),
    /** The source of the deep signal. */
    SOURCE('$', true),
    /** Not sensed. Only appears in Scan results for positions outside the scan area. */
    UNKNOWN('?', false);

    public final char symbol;
    private final boolean safe;

    Tile(char symbol, boolean safe) {
        this.symbol = symbol;
        this.safe = safe;
    }

    /** True if the probe can drive onto this tile without being blocked or destroyed. */
    public boolean isSafe() { return safe; }
}
