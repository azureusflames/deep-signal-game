import deepsignal.api.*;
import java.util.*;

/*
 * MISSION 10: GEYSER FIELD  (EUROPA)
 * ------------------------------------------------------------------
 * Objective: reach the beacon across four bands of geyser vents (^).
 *
 * All vents erupt together on a cycle. Be on a vent when they erupt and DS-2 is destroyed.
 * Crossing a vent while it's calm is fine. The cycle is different at every site.
 *
 * New hardware (research THERMAL CAMERA):
 *   probe.ticksUntilEruption()   0 if erupting now, else ticks until the next eruption
 *   probe.ticksUntilCalm()       0 if calm now, else ticks until it's calm again
 *
 * The orbital map shows the vents. Wait on solid ground until the calm window is long
 * enough to get across, then go.
 *
 * Run it: press UPLOAD & RUN in the game window (or ./play.sh 10 in a terminal).
 */
public class GeyserField implements ProbeProgram {

    @Override
    public void run(Probe probe) {
        Tile[][] map = probe.orbitalMap();

        // Your code here.
    }
}
