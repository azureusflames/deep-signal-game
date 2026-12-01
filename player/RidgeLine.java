import deepsignal.api.*;
import java.util.*;

/*
 * MISSION 3: RIDGE LINE
 * ------------------------------------------------------------------
 * Objective: reach the beacon. Two rock ridges run top to bottom between you
 * and it. Each has ONE gap, at a different row at every site.
 *
 * No new hardware. The trick is the return value:
 *   boolean moved = probe.move(Direction.EAST);   // false = you hit rock (1 tick, 0.5 energy)
 *
 * Think about what to do when move() returns false. Careful: a strategy that turns
 * around too eagerly can walk straight back through the gap it just found.
 *
 * Run it: press UPLOAD & RUN in the game window (or ./play.sh 3 in a terminal).
 */
public class RidgeLine implements ProbeProgram {

    @Override
    public void run(Probe probe) {
        Pos beacon = probe.targets().get(0);

        // Your code here.
    }
}
