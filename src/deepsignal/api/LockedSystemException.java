package deepsignal.api;

/** Thrown when your code calls hardware this probe doesn't carry yet. */
public class LockedSystemException extends RuntimeException {
    public LockedSystemException(String message) { super(message); }
}
