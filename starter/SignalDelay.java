import deepsignal.api.*;
import java.util.*;

/*
 * MISSION 8: SIGNAL DELAY
 * ------------------------------------------------------------------
 * Objective: get 3 samples' data back to Earth (transmit them).
 *
 * You land with NO sample coordinates. Two ways to find them:
 *   - the orbiter uplinks a site every 60 ticks: probe.receive() -> Message or null.
 *     Each message reaches you 20 ticks after Earth sent it. msg.type() is "SAMPLE", msg.pos() is where.
 *   - probe.scan() -> Scan: every tile within 3 of you (1 in a storm). 1 tick, 2 energy.
 *       scan.find(Tile.SAMPLE) -> List<Pos>,  scan.at(pos) -> Tile
 *
 * Getting data home:
 *   - probe.commWindowOpen(): true for 18 ticks of every 60
 *   - probe.transmit(): sends ONE held sample (2 ticks, 3 energy). Fails outside a window.
 *
 * Also: solar/night/storms (battery 80, drain 0.2/tick), craters, sand,
 * and ROCKSLIDES: tiles you already mapped as open can turn to rock.
 *
 * Run it: press UPLOAD & RUN in the game window (or ./play.sh 8 in a terminal).
 */
public class SignalDelay implements ProbeProgram {

    @Override
    public void run(Probe probe) {
        // Your code here.
    }
}
