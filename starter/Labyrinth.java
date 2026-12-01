import deepsignal.api.*;
import java.util.*;

/*
 * MISSION 4: LABYRINTH
 * ------------------------------------------------------------------
 * Objective: reach the beacon at the far corner of a canyon maze.
 *
 * New hardware (research ORBITAL MAP):
 *   Tile[][] map = probe.orbitalMap();   // the whole map, indexed map[y][x]  (free)
 *   map[y][x].isSafe()                   // true for tiles you can drive onto
 *
 * You can see the whole maze before you move. Breadth-first search (a queue of
 * positions to visit, plus a Map<Pos, Pos> remembering how you reached each one)
 * finds the shortest route. The speed star needs it.
 *
 * Run it: press UPLOAD & RUN in the game window (or ./play.sh 4 in a terminal).
 */
public class Labyrinth implements ProbeProgram {

    @Override
    public void run(Probe probe) {
        Tile[][] map = probe.orbitalMap();
        Pos goal = probe.targets().get(0);

        // Your code here.
    }
}
