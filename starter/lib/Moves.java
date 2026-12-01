import deepsignal.api.*;

/*
 * A library module. Once you've researched the SOFTWARE LIBRARY, every .java file in
 * player/lib/ is compiled alongside your mission code, so any mission can call it:
 *
 *     Moves.repeat(probe, Direction.EAST, 10);
 *
 * Put the code you keep rewriting in here: a goTo(), a path-finder, a slide simulator...
 * (Library lines count toward every mission's line score, so keep it tidy.)
 */
public class Moves {

    /** Drive in one direction several times. Returns how many moves succeeded. */
    public static int repeat(Probe probe, Direction d, int times) {
        int ok = 0;
        for (int i = 0; i < times; i++) if (probe.move(d)) ok++;
        return ok;
    }
}
