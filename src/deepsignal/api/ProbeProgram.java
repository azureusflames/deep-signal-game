package deepsignal.api;

/**
 * Your flight software. The game creates one instance per landing site and calls run().
 * Once run() starts, mission control can't step in. Your code is on its own.
 */
public interface ProbeProgram {
    void run(Probe probe);
}
