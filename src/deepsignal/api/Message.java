package deepsignal.api;

/**
 * An uplink from mission control. It was sent at {@code sentTick} and only reached the
 * probe at {@code receivedTick}, because of the signal delay.
 *
 * @param type what Earth is telling you, e.g. "SAMPLE"
 * @param pos  the map position the message is about
 */
public record Message(String type, Pos pos, int sentTick, int receivedTick) {
    @Override
    public String toString() { return type + " " + pos + " (sent T+" + sentTick + ")"; }
}
