package deepsignal.engine;

/** Tiny ANSI colour helper. */
public final class Ansi {
    private Ansi() {}

    public static final String RESET = "\033[0m";
    public static final String BOLD = "\033[1m";
    public static final String DIM = "\033[2m";

    public static String bold(String s) { return BOLD + s + RESET; }
    public static String dim(String s) { return DIM + s + RESET; }
    public static String red(String s) { return "\033[31m" + s + RESET; }
    public static String green(String s) { return "\033[32m" + s + RESET; }
    public static String yellow(String s) { return "\033[33m" + s + RESET; }
    public static String cyan(String s) { return "\033[36m" + s + RESET; }
}
