import deepsignal.api.*;
import java.util.*;

/*
 * MISSION 1: FIRST LIGHT
 * ------------------------------------------------------------------
 * Objective: drive onto the beacon B, 10 tiles due EAST of where you land.
 *
 * Hardware:
 *   probe.move(Direction.EAST)   drive one tile (1 tick, 1 energy)
 *   probe.idle()                 wait one tick
 *   probe.log("text")            write to the telemetry log (shows in the replay)
 *
 * Once run() starts, nobody on Earth can help. The game runs your code,
 * then replays the telemetry as it arrives back home.
 * Stars: clear it / do it in 10 ticks / do it in 3 lines of code.
 *
 * Run it: press UPLOAD & RUN in the game window (or ./play.sh 1 in a terminal).
 */
public class FirstLight implements ProbeProgram {

    @Override
    public void run(Probe probe) {
        probe.log("Hello from the surface!");
        probe.move(Direction.EAST);
        // ...this only gets you 1 tile. Is there a way to repeat it?
    }
}
