package deepsignal.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** The result of {@link Probe#scan()}: every tile in a square around the probe. */
public final class Scan {
    private final Pos center;
    private final int radius;
    private final Map<Pos, Tile> tiles;

    public Scan(Pos center, int radius, Map<Pos, Tile> tiles) {
        this.center = center;
        this.radius = radius;
        this.tiles = Collections.unmodifiableMap(tiles);
    }

    /** Tile at an absolute map position, or UNKNOWN if it was outside the scan. */
    public Tile at(Pos p) { return tiles.getOrDefault(p, Tile.UNKNOWN); }

    /** All scanned positions holding the given tile type. */
    public List<Pos> find(Tile type) {
        List<Pos> out = new ArrayList<>();
        for (Map.Entry<Pos, Tile> e : tiles.entrySet()) if (e.getValue() == type) out.add(e.getKey());
        return out;
    }

    /** Every scanned position and its tile. */
    public Map<Pos, Tile> tiles() { return tiles; }

    /** Where the probe was when it scanned. */
    public Pos center() { return center; }

    /** Half-width of the scanned square (3 normally, 1 in a dust storm). */
    public int radius() { return radius; }
}
