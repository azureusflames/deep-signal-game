import deepsignal.api.*;
import java.util.*;

/*
 * MISSION 5: BOULDER FIELD
 * ------------------------------------------------------------------
 * Objective: reach the beacon (targets().get(0)) through a boulder field
 * nobody has mapped. No orbital map this time: the boulders are too small to see from orbit.
 *
 * New hardware (research LIDAR):
 *   probe.look(dir)        -> Tile  what's next to you (free). Map edge = ROCK.
 *   probe.here()           -> Tile  what you're standing on (free)
 *   probe.mapWidth(), probe.mapHeight()
 *
 * Your Labyrinth search works here if you treat tiles you haven't seen yet as open,
 * remember what LIDAR shows you in a Map<Pos, Tile>, and re-plan after every step.
 *
 * Run it: press UPLOAD & RUN in the game window (or ./play.sh 5 in a terminal).
 */
public class BoulderField implements ProbeProgram {

    @Override
    public void run(Probe probe) {
        Pos beacon = probe.targets().get(0);

        // Your code here.
    }
}
