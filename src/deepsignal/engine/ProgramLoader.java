package deepsignal.engine;

import deepsignal.api.ProbeProgram;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Compiles a player's .java file at runtime ("uploading flight software") and loads the class. */
public final class ProgramLoader {
    private ProgramLoader() {}

    /** One compiler message. Line is 1-based, or -1 if unknown. */
    public record Diag(String file, int line, int column, String message, boolean error) {}

    /** Outcome of a compile: either a loaded class, or a problem plus diagnostics. */
    public record Compiled(Class<? extends ProbeProgram> programClass, List<Diag> diagnostics, String problem) {
        public boolean ok() { return programClass != null; }
    }

    public static Compiled compile(Path source) { return compile(source, null); }

    /** Compiles the mission file together with every module in libDir (if given). */
    public static Compiled compile(Path source, Path libDir) {
        List<Diag> diags = new ArrayList<>();
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        if (javac == null)
            return new Compiled(null, diags, "No Java compiler available. Deep Signal needs a full JDK 17+, not just a JRE.");
        String file = source.getFileName().toString();
        if (!file.endsWith(".java")) return new Compiled(null, diags, "Expected a .java file, got " + file);
        String className = file.substring(0, file.length() - ".java".length());
        Path out = Path.of("build", "programs", className);
        try {
            deleteRecursively(out);
            Files.createDirectories(out);
        } catch (IOException e) {
            return new Compiled(null, diags, "Couldn't prepare build folder: " + e.getMessage());
        }

        DiagnosticCollector<JavaFileObject> collector = new DiagnosticCollector<>();
        boolean ok;
        try (StandardJavaFileManager fm = javac.getStandardFileManager(collector, Locale.ENGLISH, StandardCharsets.UTF_8)) {
            List<String> options = List.of("-d", out.toString(), "-cp", System.getProperty("java.class.path"), "-g");
            List<Path> sources = new ArrayList<>();
            sources.add(source);
            sources.addAll(Scoring.libraryFiles(libDir));
            ok = javac.getTask(null, fm, collector, options, null, fm.getJavaFileObjectsFromPaths(sources)).call();
        } catch (IOException e) {
            return new Compiled(null, diags, "Compiler error: " + e.getMessage());
        }
        for (Diagnostic<? extends JavaFileObject> d : collector.getDiagnostics()) {
            if (d.getKind() == Diagnostic.Kind.NOTE) continue;
            String dfile = d.getSource() == null ? "" : Path.of(d.getSource().toUri()).getFileName().toString();
            diags.add(new Diag(dfile, (int) d.getLineNumber(), (int) d.getColumnNumber(),
                    d.getMessage(Locale.ENGLISH), d.getKind() == Diagnostic.Kind.ERROR));
        }
        if (!ok) return new Compiled(null, diags, libDir == null ? file + " does not compile." : "Your code does not compile (see the file names below).");

        try {
            URLClassLoader loader = new URLClassLoader(new URL[]{out.toUri().toURL()}, ProgramLoader.class.getClassLoader());
            Class<?> cls = loader.loadClass(className);
            if (!ProbeProgram.class.isAssignableFrom(cls))
                return new Compiled(null, diags, className + " must implement ProbeProgram.");
            return new Compiled(cls.asSubclass(ProbeProgram.class), diags, null);
        } catch (ClassNotFoundException e) {
            return new Compiled(null, diags, "Couldn't find class " + className + " in " + file
                    + ". The class name must match the file name, and the file must not have a package line.");
        } catch (IOException e) {
            return new Compiled(null, diags, e.getMessage());
        }
    }

    /** Terminal front-end: compile, print any problems, return the class or null. */
    public static Class<? extends ProbeProgram> load(Path source, Path libDir) throws IOException {
        Compiled c = compile(source, libDir);
        for (Diag d : c.diagnostics()) {
            String tag = d.error() ? Ansi.red("error") : Ansi.yellow("warning");
            System.out.println(d.file() + ":" + d.line() + ": " + tag + ": " + d.message());
            Path src = d.file().equals(source.getFileName().toString()) ? source
                    : libDir == null ? null : libDir.resolve(d.file());
            List<String> lines = src != null && Files.exists(src) ? Files.readAllLines(src) : List.of();
            if (d.line() >= 1 && d.line() <= lines.size()) {
                System.out.println("    " + lines.get(d.line() - 1));
                if (d.column() >= 1) System.out.println("    " + " ".repeat(d.column() - 1) + "^");
            }
        }
        if (!c.ok()) {
            System.out.println(Ansi.red(Ansi.bold("UPLOAD REJECTED")) + ": " + c.problem());
            return null;
        }
        return c.programClass();
    }

    private static void deleteRecursively(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
