package deepsignal.engine;

import deepsignal.api.ProbeProgram;

import java.lang.reflect.Constructor;

/** Lands a probe on one site and runs the player's program to completion. */
public final class Runner {
    private static final long WALL_TIMEOUT_MS = 3_000;

    private Runner() {}

    /** A freshly landed world (no program run): for showing the map before the first upload. */
    public static World preview(Level level, long seed) {
        return new World(level, seed, Loadout.base(level));
    }

    public static Result run(Level level, long seed, Class<? extends ProbeProgram> programClass, Loadout loadout) {
        World world = new World(level, seed, loadout);
        ProbeImpl probe = new ProbeImpl(world);

        Thread cpu = new Thread(() -> {
            try {
                Constructor<? extends ProbeProgram> ctor = programClass.getDeclaredConstructor();
                ctor.setAccessible(true);
                ProbeProgram program = ctor.newInstance();
                program.run(probe);
                world.programEnded();
            } catch (MissionOver over) {
                // outcome already recorded by the world
            } catch (Throwable ex) {
                world.crash(ex);
            }
        }, "probe-cpu");
        cpu.setDaemon(true);
        cpu.start();
        try {
            cpu.join(WALL_TIMEOUT_MS);
            if (cpu.isAlive()) {
                world.killed = true;      // next hardware call unwinds the program
                cpu.join(1000);
                world.hang();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return new Result(seed, world.outcome == World.Outcome.SUCCESS, world.reason,
                world.tick, world.energyUsed, world);
    }
}
