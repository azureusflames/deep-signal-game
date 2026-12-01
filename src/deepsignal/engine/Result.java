package deepsignal.engine;

/** Outcome of running a program on one landing site. */
public record Result(long seed, boolean success, String reason, int ticks, double energyUsed, World world) {
    /** True if the program had to be killed for looping without touching hardware. */
    public boolean hung() { return world.hung; }
}
