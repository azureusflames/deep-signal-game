package deepsignal.api;

/** Compass directions. NORTH is up (y decreases), EAST is right (x increases). */
public enum Direction {
    NORTH(0, -1), EAST(1, 0), SOUTH(0, 1), WEST(-1, 0);

    public final int dx, dy;

    Direction(int dx, int dy) {
        this.dx = dx;
        this.dy = dy;
    }

    public Direction opposite() { return values()[(ordinal() + 2) % 4]; }

    /** 90 degrees clockwise. */
    public Direction right() { return values()[(ordinal() + 1) % 4]; }

    /** 90 degrees counter-clockwise. */
    public Direction left() { return values()[(ordinal() + 3) % 4]; }
}
