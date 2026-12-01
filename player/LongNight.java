import deepsignal.api.*;
import java.util.*;

/*
 * MISSION 7: LONG NIGHT
 * ------------------------------------------------------------------
 * Objective: drill all 3 sample sites in targets(). They're far apart and
 * the trek needs more energy than your battery holds.
 *
 * Power model:
 *   - battery max 60, you land with 35, late in the afternoon
 *   - solar charge per tick = 1.6 * probe.light()
 *   - heaters drain 0.25 per tick, always, even while idle
 *   - a day is 100 ticks; about half of it is night (light 0)
 *   - dust storms arrive without warning: light drops to 20% for 25-50 ticks
 *
 * New hardware (research SOLAR SENSOR):  probe.light(), probe.dustStorm()
 * probe.idle() was always there. Now it's how you recharge.
 *
 * Run it: press UPLOAD & RUN in the game window (or ./play.sh 7 in a terminal).
 */
public class LongNight implements ProbeProgram {

    @Override
    public void run(Probe probe) {
        // Your code here.
    }
}
