package deepsignal.api;

import java.util.ArrayList;
import java.util.List;

/** A grid coordinate. (0,0) is the top-left corner of the map. Safe to use as a HashMap key. */
public record Pos(int x, int y) {

    /** The neighbouring position in the given direction. */
    public Pos step(Direction d) { return new Pos(x + d.dx, y + d.dy); }

    /** Manhattan distance (number of moves on an empty map). */
    public int distanceTo(Pos o) { return Math.abs(x - o.x) + Math.abs(y - o.y); }

    /**
     * A direction that gets you closer to {@code o} (moves along the longer axis first).
     * Returns null if you are already there. Ignores obstacles.
     */
    public Direction directionTo(Pos o) {
        int dx = o.x - x, dy = o.y - y;
        if (dx == 0 && dy == 0) return null;
        if (Math.abs(dx) >= Math.abs(dy)) return dx > 0 ? Direction.EAST : Direction.WEST;
        return dy > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    /** The four orthogonal neighbours (may lie outside the map). */
    public List<Pos> neighbors() {
        List<Pos> out = new ArrayList<>(4);
        for (Direction d : Direction.values()) out.add(step(d));
        return out;
    }

    @Override
    public String toString() { return "(" + x + "," + y + ")"; }
}
