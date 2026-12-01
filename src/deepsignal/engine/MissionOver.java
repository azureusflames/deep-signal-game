package deepsignal.engine;

/**
 * Unwinds the player's program when the mission ends (success or failure).
 * It extends Error so that a player's {@code catch (Exception e)} doesn't swallow it.
 */
public final class MissionOver extends Error {
    MissionOver() {
        super("mission over", null, false, false);
    }
}
