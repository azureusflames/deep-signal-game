import deepsignal.api.*;
import java.util.*;

/*
 * MISSION 2: SAMPLE RUN
 * ------------------------------------------------------------------
 * Objective: drill all 3 sample sites (*). Runs at 3 landing sites, each with
 * different sample positions. Don't hard-code a route.
 *
 * New hardware (research NAV COMPUTER and CORE DRILL in the R&D Lab first):
 *   probe.position()          -> Pos        where you are (free)
 *   probe.targets()           -> List<Pos>  the sample sites from your briefing (free)
 *   probe.drill()             drill the tile you're on (3 ticks, 4 energy)
 *
 * Useful helpers on Pos:  pos.x(), pos.y(), pos.directionTo(other), pos.distanceTo(other)
 * No obstacles here. Tip: write a goTo(Pos) helper. You'll reuse it a lot.
 *
 * Run it: press UPLOAD & RUN in the game window (or ./play.sh 2 in a terminal).
 */
public class SampleRun implements ProbeProgram {

    @Override
    public void run(Probe probe) {
        List<Pos> sites = probe.targets();
        probe.log("Briefing lists " + sites.size() + " sites: " + sites);

        // Your code here.
    }
}
