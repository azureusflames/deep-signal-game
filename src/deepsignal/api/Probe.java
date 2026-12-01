package deepsignal.api;

import java.util.List;

/**
 * Your probe's hardware. Every call goes to real (simulated) hardware.
 *
 * <p>Actions (move, drill, scan, transmit, idle) take time: the world advances by
 * the listed number of ticks. Sensor reads (look, position, energy, ...) are free,
 * but the CPU can only do {@value #FREE_CALLS_PER_TICK} of them per tick. Go over that
 * and a tick passes, so busy-waiting still costs time.
 *
 * <p>Hardware is fitted over the campaign. Calling something not fitted yet throws
 * {@link LockedSystemException}.
 */
public interface Probe {

    int FREE_CALLS_PER_TICK = 100;

    // ---- DRIVE_MOTORS (always fitted) ---------------------------------------------

    /**
     * Drive one tile. 1 tick, 1 energy. Onto SAND: 2 ticks, 3 energy.
     * Blocked by ROCK or the map edge: returns false, 1 tick, 0.5 energy.
     * Into a CRATER: the mission ends.
     */
    boolean move(Direction direction);

    /** Wait one tick. Solar panels (if any) keep charging. */
    void idle();

    /** Wait several ticks. */
    void idle(int ticks);

    /** Ticks since landing. */
    int tick();

    /** The mission clock limit. When tick() reaches it, the mission fails. */
    int missionLength();

    /** Write a line to the telemetry log (shown in the replay). */
    void log(String message);

    // ---- LIDAR ----------------------------------------------------------------------

    /** The tile next to you. Free. The map edge reads as ROCK. */
    Tile look(Direction direction);

    /** The tile under the probe. Free. */
    Tile here();

    // ---- NAV_COMPUTER ---------------------------------------------------------------

    /** Where you are. Free. */
    Pos position();

    int mapWidth();

    int mapHeight();

    // ---- MISSION_BRIEFING -----------------------------------------------------------

    /** Coordinates mission control gave you before landing (beacon and/or sample sites). */
    List<Pos> targets();

    // ---- CORE_DRILL -----------------------------------------------------------------

    /** Drill the tile you're on. 3 ticks, 4 energy. Returns true if it was a SAMPLE or an ANOMALY. */
    boolean drill();

    /** Samples collected but not yet transmitted. */
    int samplesHeld();

    // ---- WIDE_SCANNER ---------------------------------------------------------------

    /** Sense every tile within 3 tiles of you (1 during a dust storm). 1 tick, 2 energy. */
    Scan scan();

    // ---- POWER_MONITOR --------------------------------------------------------------

    /** Battery charge. At 0 the probe dies. */
    double energy();

    double maxEnergy();

    // ---- SOLAR_SENSOR ---------------------------------------------------------------

    /** Current sunlight, 0.0 (night) to 1.0 (clear noon). Solar charge per tick = 1.6 * light. */
    double light();

    /** True while a dust storm cuts sunlight to 20% and scanner range to 1. */
    boolean dustStorm();

    // ---- HIGH_GAIN_ANTENNA ----------------------------------------------------------

    /** True while Earth is above the horizon and you can transmit. */
    boolean commWindowOpen();

    /**
     * Send one held sample's data to Earth. 2 ticks, 3 energy.
     * With no window or no samples: returns false, 1 tick, 0.5 energy.
     */
    boolean transmit();

    // ---- ORBITAL_MAP ----------------------------------------------------------------

    /**
     * The terrain as photographed from orbit at landing, indexed {@code map[y][x]}. Free.
     * Shows rocks, craters, sand, ice, cracks, geysers, samples and the beacon. Anomalies and the
     * signal source are too small to see (they show as GROUND), and later changes (rockslides,
     * drilled samples) aren't in it.
     */
    Tile[][] orbitalMap();

    // ---- THERMAL_CAMERA -------------------------------------------------------------

    /** Ticks until the geysers next erupt; 0 if they're erupting right now. Free. */
    int ticksUntilEruption();

    /** Ticks until the geysers are calm again; 0 if they're calm now. Free. */
    int ticksUntilCalm();

    // ---- SIGNAL_TRACKER -------------------------------------------------------------

    /** Strength of the deep signal: 100 at the source, minus 3 per tile of straight-line distance. Free. */
    double signal();

    // ---- UPLINK_RECEIVER ------------------------------------------------------------

    /** The next message from Earth that has arrived, or null if none. Free. */
    Message receive();
}
