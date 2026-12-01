package deepsignal.engine;

import deepsignal.api.Direction;
import deepsignal.api.Message;
import deepsignal.api.Pos;
import deepsignal.api.Probe;
import deepsignal.api.Scan;
import deepsignal.api.Tile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The hardware the player's code talks to. Every method goes through World's gates. */
final class ProbeImpl implements Probe {
    private final World w;

    ProbeImpl(World w) { this.w = w; }

    @Override
    public boolean move(Direction d) {
        w.call("move");
        if (d == null) throw new IllegalArgumentException("move(null): no direction given");
        w.facing = d;
        Pos next = w.probe.step(d);
        Tile first = w.tileAt(next);
        World.Slide s = w.slide(w.probe, d);
        w.markSeen(next);
        if (s.blocked()) {
            w.act("bump");
            w.spend(0.5);
            w.advance(1);
            return false;
        }
        if (s.fell()) {
            w.probe = s.end();
            w.markSeen(s.end());
            w.act("crater");
            w.fail((w.tileAt(s.end()) == Tile.CRACK ? "Fell into a crack in the ice at " : "Drove into a crater at ")
                    + s.end() + ". Signal lost.");
            return false;
        }
        boolean sand = first == Tile.SAND;
        if (s.slid() > 0 || first == Tile.ICE) {
            // drive onto the ice, then glide: each slid tile takes a tick but no energy
            w.probe = s.end();
            for (int k = 1; k <= s.slid() + 1; k++) w.markSeen(new Pos(next.x() + d.dx * (k - 1), next.y() + d.dy * (k - 1)));
            w.markSeen(s.end().step(d));
            w.act("slide");
            w.spend(1);
            w.advance(1 + s.slid());
            return true;
        }
        w.probe = next;
        if (sand) {
            w.act("sand");
            w.spend(w.loadout.sandEnergy());
            w.advance(w.loadout.sandTicks());
        } else {
            w.act("move");
            w.spend(1);
            w.advance(1);
        }
        return true;
    }

    @Override
    public void idle() {
        w.call(null);
        w.act("idle");
        w.advance(1);
    }

    @Override
    public void idle(int ticks) {
        for (int i = 0; i < ticks; i++) idle();
    }

    @Override
    public int tick() {
        w.free(null);
        return w.tick;
    }

    @Override
    public int missionLength() {
        w.free(null);
        return w.level.maxTicks;
    }

    @Override
    public void log(String message) {
        w.free(null);
        w.playerLog(String.valueOf(message));
    }

    @Override
    public Tile look(Direction d) {
        w.free("look");
        if (d == null) throw new IllegalArgumentException("look(null): no direction given");
        Pos p = w.probe.step(d);
        w.markSeen(p);
        return w.tileAt(p);
    }

    @Override
    public Tile here() {
        w.free("look");
        return w.tileAt(w.probe);
    }

    @Override
    public Pos position() {
        w.free("nav");
        return w.probe;
    }

    @Override
    public int mapWidth() {
        w.free("nav");
        return w.width;
    }

    @Override
    public int mapHeight() {
        w.free("nav");
        return w.height;
    }

    @Override
    public List<Pos> targets() {
        w.free("targets");
        return List.copyOf(w.targets);
    }

    @Override
    public boolean drill() {
        w.call("drill");
        Tile under = w.tileAt(w.probe);
        String action = "drill-miss";
        if (under == Tile.SAMPLE) {
            w.set(w.probe, Tile.GROUND);
            w.samplesHeld++;
            w.samplesDrilled++;
            w.event("Core sample extracted at " + w.probe);
            action = "drill";
        } else if (under == Tile.ANOMALY) {
            w.set(w.probe, Tile.GROUND);
            w.anomalyDrilled(w.probe);
            w.event("ANOMALY sampled at " + w.probe + ": bonus science if this site succeeds");
            action = "drill-anomaly";
        }
        w.act(action);
        w.spend(w.loadout.drillEnergy());
        w.advance(w.loadout.drillTicks());
        return !action.equals("drill-miss");
    }

    @Override
    public int samplesHeld() {
        w.free("drill");
        return w.samplesHeld;
    }

    @Override
    public Scan scan() {
        w.call("scan");
        int r = w.stormNow() ? 1 : w.level.scanRadius + w.loadout.scanBonus();
        Map<Pos, Tile> m = new HashMap<>();
        for (int dy = -r; dy <= r; dy++)
            for (int dx = -r; dx <= r; dx++) {
                Pos q = new Pos(w.probe.x() + dx, w.probe.y() + dy);
                if (!w.inBounds(q)) continue;
                m.put(q, w.tileAt(q));
                w.markSeen(q);
            }
        Scan s = new Scan(w.probe, r, m);
        w.act("scan");
        w.spend(2);
        w.advance(1);
        return s;
    }

    @Override
    public double energy() {
        w.free("power");
        return Math.round(w.energy * 100) / 100.0;
    }

    @Override
    public double maxEnergy() {
        w.free("power");
        return w.maxEnergy;
    }

    @Override
    public double light() {
        w.free("solar");
        return w.lightNow();
    }

    @Override
    public boolean dustStorm() {
        w.free("solar");
        return w.stormNow();
    }

    @Override
    public boolean commWindowOpen() {
        w.free("comms");
        return w.commNow();
    }

    @Override
    public boolean transmit() {
        w.call("comms");
        if (!w.commNow() || w.samplesHeld == 0) {
            w.act("transmit-fail");
            w.spend(0.5);
            w.advance(1);
            return false;
        }
        w.samplesHeld--;
        w.samplesTransmitted++;
        w.event("Sample data received by Earth (" + w.samplesTransmitted + "/" + w.level.transmitGoal + ")");
        w.act("transmit");
        w.spend(3);
        w.advance(w.loadout.transmitTicks());
        return true;
    }

    @Override
    public Tile[][] orbitalMap() {
        w.free("map");
        return w.orbitalMap();
    }

    @Override
    public int ticksUntilEruption() {
        w.free("thermal");
        return w.ticksUntilEruption();
    }

    @Override
    public int ticksUntilCalm() {
        w.free("thermal");
        return w.ticksUntilCalm();
    }

    @Override
    public double signal() {
        w.free("signal");
        return w.signalStrength();
    }

    @Override
    public Message receive() {
        w.free("uplink");
        return w.inbox.poll();
    }
}
