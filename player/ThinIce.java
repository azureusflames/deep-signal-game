import deepsignal.api.*;
import java.util.*;

/*
 * MISSION 9: THIN ICE  (EUROPA)
 * ------------------------------------------------------------------
 * Objective: reach the beacon across Europa's ice.
 *
 * ICE (=) is frictionless. Drive onto it and you SLIDE in the same direction until
 * the next tile isn't ice (you stop on it) or a rock blocks you (you stop on the ice).
 * Slide into a CRACK (X) and the mission is over. Sliding costs no energy.
 *
 * You have orbitalMap(). Write a slide(from, direction) function that predicts where
 * a move ends, then search over those outcomes (each state is where you come to rest).
 *
 * Run it: press UPLOAD & RUN in the game window (or ./play.sh 9 in a terminal).
 */
public class ThinIce implements ProbeProgram {

    @Override
    public void run(Probe probe) {
        Tile[][] map = probe.orbitalMap();
        Pos goal = probe.targets().get(0);

        // Your code here.
    }
}
