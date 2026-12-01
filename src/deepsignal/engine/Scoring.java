package deepsignal.engine;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Shared scoring helpers for the terminal and GUI front-ends. */
public final class Scoring {
    private Scoring() {}

    /** Lines of code: non-blank, non-comment, ignoring imports and lone braces. */
    public static int countLines(Path file) throws IOException {
        return countLines(Files.readAllLines(file));
    }

    /**
     * Mission file plus the library modules it uses, directly or through other modules. Library code
     * counts, so moving code there isn't a free win, but modules a mission never touches don't.
     */
    public static int countLines(Path file, Path libDir) throws IOException {
        int n = countLines(file);
        List<Path> lib = libraryFiles(libDir);
        java.util.Set<Path> used = new java.util.LinkedHashSet<>();
        java.util.Deque<String> scan = new java.util.ArrayDeque<>(List.of(Files.readString(file)));
        while (!scan.isEmpty()) {
            String src = scan.pop();
            for (Path p : lib) {
                String cls = p.getFileName().toString().replace(".java", "");
                if (!used.contains(p) && java.util.regex.Pattern.compile("\\b" + cls + "\\b").matcher(src).find()) {
                    used.add(p);
                    scan.push(Files.readString(p));
                }
            }
        }
        for (Path p : used) n += countLines(p);
        return n;
    }

    public static List<Path> libraryFiles(Path libDir) throws IOException {
        List<Path> out = new ArrayList<>();
        if (libDir == null || !Files.isDirectory(libDir)) return out;
        try (Stream<Path> s = Files.list(libDir)) {
            s.filter(p -> p.toString().endsWith(".java")).sorted().forEach(out::add);
        }
        return out;
    }

    public static int countLines(List<String> source) {
        int n = 0;
        boolean inBlock = false;
        for (String raw : source) {
            String s = raw.trim();
            if (inBlock) {
                int end = s.indexOf("*/");
                if (end < 0) continue;
                s = s.substring(end + 2).trim();
                inBlock = false;
            }
            if (s.startsWith("/*")) {
                int end = s.indexOf("*/", 2);
                if (end < 0) {
                    inBlock = true;
                    continue;
                }
                s = s.substring(end + 2).trim();
            }
            if (s.isEmpty() || s.startsWith("//") || s.startsWith("import ") || s.equals("}") || s.equals("{")) continue;
            n++;
        }
        return n;
    }
}
