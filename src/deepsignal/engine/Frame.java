package deepsignal.engine;

import deepsignal.api.Direction;
import deepsignal.api.Pos;
import deepsignal.api.Tile;

/**
 * One tick of telemetry, as recorded for the replay.
 *
 * @param action     what the probe was doing: land, move, sand, slide, bump, crater, drill, drill-miss,
 *                   drill-anomaly, scan, transmit, transmit-fail, idle, cpu
 * @param actionStep which tick of a multi-tick action this is (0-based)
 * @param actionLen  how many ticks the action takes
 * @param line       line in the player's source that issued the action, or -1
 * @param file       source file that line is in (mission file or a library module), or null
 */
public record Frame(int tick, Pos probe, Direction facing, double energy, int held, int drilled, int sent,
                    boolean storm, double light, boolean comm, boolean erupting, Tile[][] grid, boolean[][] seen,
                    String action, int actionStep, int actionLen, int line, String file) {
}
