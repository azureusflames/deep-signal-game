package deepsignal.gui;

import deepsignal.engine.Economy;
import deepsignal.engine.Frame;
import deepsignal.engine.Level;
import deepsignal.engine.Levels;
import deepsignal.engine.Loadout;
import deepsignal.engine.ProgramLoader;
import deepsignal.engine.Progress;
import deepsignal.engine.Research;
import deepsignal.engine.Result;
import deepsignal.engine.Runner;
import deepsignal.engine.Scoring;
import deepsignal.engine.World;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The whole game screen. Lives in a JFrame (GameApp), or offscreen for screenshots. */
final class GameScreen extends JPanel {

    /** Everything one upload produced. */
    record RunOutcome(Level level, ProgramLoader.Compiled compiled, List<Result> results, int lines) {
        boolean allPassed() {
            return compiled.ok() && results.size() == level.seeds.length && results.stream().allMatch(Result::success);
        }
    }

    private static final double[] SPEEDS = {2, 5, 10, 15, 25, 40, 60, 100, 200};

    /** What Mission Control needs from the window around it. */
    interface Host {
        void showTab(String tab);

        void progressChanged();
    }

    private final Progress progress;
    private final Settings settings;
    private final Host host;
    private final InfoTabs sidebar;
    private final MissionBadge badge = new MissionBadge();
    private final ScienceChip scienceChip;
    private Economy.Payout payout;
    private boolean payoutRevealed = true;
    private final CodeEditor editor = new CodeEditor();
    private final WorldView view = new WorldView();
    private final Console console = new Console();
    private final Timeline timeline = new Timeline();
    private final JLabel missionTitle = new JLabel();
    private final JPanel fileTabs = new JPanel(new WrapLayout(FlowLayout.LEFT, 4, 2));
    private final IconButton muteButton = new IconButton(IconButton.Kind.SOUND, "Sound on/off");
    private static final Path LIB = Path.of("player", "lib");
    private Path missionFile;
    private List<ProgramLoader.Diag> lastDiags = List.of();
    private final JLabel status = new JLabel(" ");
    private final JLabel speedLabel = new JLabel();
    private final FlatButton runButton = new FlatButton("UPLOAD & RUN", Theme.ACCENT);
    private final JPanel siteTabs = new JPanel(new WrapLayout(FlowLayout.LEFT, 6, 2));
    private final IconButton playButton = new IconButton(IconButton.Kind.PLAY, "Play / pause (Space)");
    private final JSplitPane mainSplit, rightSplit;

    private Level level;
    private RunOutcome outcome;
    private int site;
    private boolean running, resultsShown;
    private int speedIndex = 3;

    GameScreen(Progress progress, Settings settings, Host host, String startKey) {
        super(new BorderLayout());
        this.progress = progress;
        this.settings = settings;
        this.host = host;
        this.sidebar = new InfoTabs(progress, console, status);
        this.scienceChip = new ScienceChip(progress.science());
        setBackground(Theme.BG);
        setupTopBarItems();

        JPanel editorPanel = new JPanel(new BorderLayout());
        editorPanel.setBackground(Theme.CODE_BG);
        editorPanel.add(editorHeader(), BorderLayout.NORTH);
        editorPanel.add(editor, BorderLayout.CENTER);

        JPanel viewPanel = new JPanel(new BorderLayout());
        viewPanel.setBackground(Theme.BG);
        viewPanel.add(view, BorderLayout.CENTER);
        viewPanel.add(playbackBar(), BorderLayout.SOUTH);

        rightSplit = split(JSplitPane.VERTICAL_SPLIT, viewPanel, sidebar, 0.62);
        mainSplit = split(JSplitPane.HORIZONTAL_SPLIT, editorPanel, rightSplit, 0.45);
        add(mainSplit, BorderLayout.CENTER);

        wire();
        Level start = startKey == null ? null : Levels.byKey(startKey);
        if (start == null) {
            start = Levels.ALL.get(0);
            for (Level l : Levels.ALL) if (progress.unlocked(l)) start = l;   // resume at the newest open mission
        }
        openMission(start);
    }

    /** Fixed pixel divider positions, for when the screen has a known size. */
    void layoutDividers(int width, int height) {
        mainSplit.setDividerLocation((int) (width * 0.45));
        rightSplit.setDividerLocation((int) ((height - 60) * 0.60));
    }

    private static JSplitPane split(int orientation, java.awt.Component a, java.awt.Component b, double weight) {
        JSplitPane s = new JSplitPane(orientation, a, b);
        s.setResizeWeight(weight);
        s.setBorder(BorderFactory.createEmptyBorder());
        s.setContinuousLayout(true);
        // the divider is transparent, so the split pane's own background is what shows in the gap:
        // that's where the accent colour goes
        s.setUI(new javax.swing.plaf.basic.BasicSplitPaneUI());
        s.setBackground(Theme.mix(Theme.ACCENT, Theme.BG, 0.3));
        s.setBorder(BorderFactory.createEmptyBorder());
        s.setDividerSize(Math.max(4, Theme.si(4)));
        return s;
    }

    // ------------------------------------------------------------------ layout pieces

    private void setupTopBarItems() {
        status.setFont(Theme.UI_SMALL);
        status.setForeground(Theme.TEXT_DIM);
        runButton.setToolTipText("Save, compile and run your code at every landing site (Ctrl+Enter)");
        status.setBorder(Theme.pad(0, 8, 0, 4));
        SoundFx.setEnabled(settings.sound);
        muteButton.setKind(settings.sound ? IconButton.Kind.SOUND : IconButton.Kind.MUTED);
        muteButton.addActionListener(e -> {
            settings.sound = !settings.sound;
            settings.save();
            SoundFx.setEnabled(settings.sound);
            muteButton.setKind(settings.sound ? IconButton.Kind.SOUND : IconButton.Kind.MUTED);
        });
    }

    /** Sound toggle, science and the run button, for the window's top bar. */
    JComponent[] topBarItems() { return new JComponent[]{badge, muteButton, scienceChip, runButton}; }

    private JPanel editorHeader() {
        JPanel h = new JPanel(new BorderLayout());
        h.setBackground(Theme.PANEL);
        h.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER), Theme.pad(5, 8, 5, 12)));
        fileTabs.setOpaque(false);
        ((FlowLayout) fileTabs.getLayout()).setHgap(Theme.si(6));
        // the header grows a row when the tabs wrap
        fileTabs.setToolTipText("Ctrl+Enter run, Ctrl+Space autocomplete, Ctrl+/ comment, Ctrl+S save, Tab/Shift+Tab indent");
        h.add(fileTabs, BorderLayout.CENTER);
        return h;
    }

    private static JLabel sectionHeader(String text) {
        JLabel l = new JLabel(text);
        l.setOpaque(true);
        l.setBackground(Theme.PANEL);
        l.setFont(Theme.UI_BOLD.deriveFont(Theme.s(11f)));
        l.setForeground(Theme.TEXT_DIM);
        l.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 1, 0, Theme.BORDER), Theme.pad(5, 12, 5, 12)));
        return l;
    }

    private JPanel playbackBar() {
        JPanel bar = new JPanel();
        bar.setLayout(new BoxLayout(bar, BoxLayout.Y_AXIS));
        bar.setBackground(Theme.PANEL);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER), Theme.pad(6, 10, 6, 10)));

        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        controls.setOpaque(false);
        IconButton restart = new IconButton(IconButton.Kind.RESTART, "Back to landing");
        IconButton back = new IconButton(IconButton.Kind.STEP_BACK, "Step back one tick");
        IconButton fwd = new IconButton(IconButton.Kind.STEP_FWD, "Step forward one tick");
        IconButton end = new IconButton(IconButton.Kind.END, "Skip to the end");
        restart.addActionListener(e -> { view.seek(0); view.pause(); });
        back.addActionListener(e -> view.step(-1));
        playButton.addActionListener(e -> view.togglePlay());
        fwd.addActionListener(e -> view.step(1));
        end.addActionListener(e -> { view.pause(); view.seek(view.frameCount() - 1); view.step(0); });
        controls.add(restart);
        controls.add(back);
        controls.add(playButton);
        controls.add(fwd);
        controls.add(end);
        row.add(controls, BorderLayout.WEST);
        row.add(timeline, BorderLayout.CENTER);

        JPanel speed = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        speed.setOpaque(false);
        IconButton slower = new IconButton(IconButton.Kind.MINUS, "Slower");
        IconButton faster = new IconButton(IconButton.Kind.PLUS, "Faster");
        speedLabel.setFont(Theme.HUD.deriveFont(Theme.s(12f)));
        speedLabel.setForeground(Theme.TEXT);
        speedLabel.setPreferredSize(new Dimension(76, 20));
        speedLabel.setHorizontalAlignment(JLabel.CENTER);
        slower.addActionListener(e -> setSpeed(speedIndex - 1));
        faster.addActionListener(e -> setSpeed(speedIndex + 1));
        speed.add(slower);
        speed.add(speedLabel);
        speed.add(faster);
        row.add(speed, BorderLayout.EAST);
        setSpeed(speedIndex);

        siteTabs.setOpaque(false);
        JPanel sites = new JPanel(new BorderLayout());
        sites.setOpaque(false);
        JLabel sl = new JLabel("SITES  ");
        sl.setFont(Theme.UI_BOLD.deriveFont(Theme.s(11f)));
        sl.setForeground(Theme.TEXT_DIM);
        sites.add(sl, BorderLayout.WEST);
        sites.add(siteTabs, BorderLayout.CENTER);
        sites.setBorder(Theme.pad(0, 4, 6, 0));

        bar.add(sites);
        bar.add(row);
        return bar;
    }

    private void setSpeed(int idx) {
        speedIndex = Math.max(0, Math.min(SPEEDS.length - 1, idx));
        view.setSpeed(SPEEDS[speedIndex]);
        speedLabel.setText((int) SPEEDS[speedIndex] + " t/s");
    }

    // ------------------------------------------------------------------ behaviour

    private void wire() {
        sidebar.onInsert(e -> editor.insertSnippet(e.insert()));
        sidebar.onLoadoutChange(() -> {
            editor.setFeatures(loadout().features());
            rebuildFileTabs();
            Loadout lo = loadout();
            console.system("Loadout: " + lo.mass() + "/" + lo.capacity() + " kg" + (lo.fitted().isEmpty() ? "" : "  +" + String.join(", ", lo.fitted())), Theme.TEXT_DIM);
        });
        editor.onRun(this::runMission);
        editor.onDirtyChange(this::updateFileLabel);
        runButton.addActionListener(e -> runMission());
        timeline.onSeek(v -> {
            view.pause();
            view.seek(v);
        });

        view.setListener(new WorldView.Listener() {
            @Override
            public void frameChanged(int index, Frame f) {
                timeline.setPos(index);
                console.syncTo(f.tick());
                if (view.hasRun()) editor.setExecLine(isOpen(f.file()) ? f.line() : -1);
                playButton.setKind(view.isPlaying() ? IconButton.Kind.PAUSE : IconButton.Kind.PLAY);
            }

            @Override
            public void finished() {
                playButton.setKind(IconButton.Kind.PLAY);
                if (!view.hasRun()) return;
                World w = view.world();
                if (w.outcome() == World.Outcome.FAILURE && w.crashLine() > 0 && isOpen(w.crashFile()))
                    editor.setErrors(Map.of(w.crashLine(), w.reason()));
                SoundFx.play(w.outcome() == World.Outcome.SUCCESS ? SoundFx.Sfx.SUCCESS : SoundFx.Sfx.FAIL);
                if (w.outcome() == World.Outcome.SUCCESS) view.celebrate();
                else view.shake();
                revealPayout(true);
            }
        });

        // Space toggles playback when the editor doesn't have focus.
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(javax.swing.KeyStroke.getKeyStroke("ctrl ENTER"), "run");
        getActionMap().put("run", new javax.swing.AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) { runMission(); }
        });
        view.setFocusable(true);
        view.getInputMap(WHEN_FOCUSED).put(javax.swing.KeyStroke.getKeyStroke("SPACE"), "toggle");
        view.getActionMap().put("toggle", new javax.swing.AbstractAction() {
            public void actionPerformed(java.awt.event.ActionEvent e) { view.togglePlay(); }
        });
        view.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mousePressed(java.awt.event.MouseEvent e) { view.requestFocusInWindow(); }
        });
    }

    Level currentLevel() { return level; }

    void openMission(Level l) {
        if (editor.isDirty()) saveQuietly();
        level = l;
        outcome = null;
        sidebar.setMission(l);
        sidebar.showTab(InfoTabs.BRIEFING);
        badge.revalidate();
        badge.repaint();
        editor.setFeatures(loadout().features());
        missionFile = Path.of("player", l.className + ".java");
        lastDiags = List.of();
        openFile(missionFile);
        console.clear();
        console.system("Mission " + l.id + ": " + l.name, Theme.ACCENT, true);
        console.system(l.objectiveText, Theme.TEXT);
        boolean open = sidebar.unlocked(l);
        if (!open) {
            Level prev = Levels.previous(l);
            console.system(prev != null && !progress.cleared(prev) ? "Locked. Clear " + prev.name + " first."
                    : "Locked. Needs " + l.requiresStars + " stars; you have " + progress.totalStars() + ".", Theme.BAD);
        }
        else if (!loadout().missingFor(l).isEmpty()) explainMissingHardware(l);
        else console.system("Edit the code, then press UPLOAD & RUN (Ctrl+Enter).", Theme.TEXT_DIM);
        runButton.setEnabled(open && !running);
        siteTabs.removeAll();
        for (int i = 0; i < l.seeds.length; i++) siteTabs.add(siteTab(i, null));
        siteTabs.revalidate();
        siteTabs.repaint();
        view.showPreview(Runner.preview(l, l.seeds[0]));
        timeline.setWorld(null);
        status.setText(" ");
        showStoryIfNew();
    }

    /** Shows the mission's incoming transmission the first time it's opened (needs the window to be up). */
    void showStoryIfNew() {
        Level l = level;
        if (l == null || !progress.unlocked(l) || progress.storySeen(l) || SwingUtilities.getWindowAncestor(this) == null) return;
        progress.setStorySeen(l);
        progress.save();
        SwingUtilities.invokeLater(() -> {
            TransmissionDialog.show(SwingUtilities.getWindowAncestor(this),
                    "CAPCOM  ->  DS-" + (l.planet == Level.Planet.MARS ? "1" : "2") + "   |   " + l.name, l.intro);
            sidebar.setProgress(progress);
        });
    }

    // ------------------------------------------------------------------ files (mission + library modules)

    private boolean isOpen(String fileName) {
        return fileName != null && editor.file() != null && editor.file().getFileName().toString().equals(fileName);
    }

    private void openFile(Path p) {
        if (editor.isDirty()) saveQuietly();
        try {
            editor.load(p);
        } catch (IOException e) {
            console.system("Couldn't open " + p + ": " + e.getMessage(), Theme.BAD);
        }
        applyMarksForOpenFile();
        rebuildFileTabs();
    }

    private void applyMarksForOpenFile() {
        Map<Integer, String> marks = new HashMap<>();
        for (ProgramLoader.Diag d : lastDiags)
            if (d.error() && d.line() > 0 && isOpen(d.file())) marks.merge(d.line(), d.message(), (a, b) -> a + "\n" + b);
        if (!marks.isEmpty()) editor.setErrors(marks);
    }

    private void rebuildFileTabs() {
        fileTabs.removeAll();
        if (missionFile == null) return;
        List<Path> files = new ArrayList<>(List.of(missionFile));
        boolean lib = level != null && loadout().library();
        if (lib) {
            try {
                files.addAll(Scoring.libraryFiles(LIB));
            } catch (IOException ignored) {
                // no library folder yet
            }
        }
        for (Path f : files) {
            boolean active = editor.file() != null && editor.file().equals(f);
            String name = (f.equals(missionFile) ? "" : "lib/") + f.getFileName() + (active && editor.isDirty() ? " *" : "");
            TabButton b = new TabButton(name, Theme.MONO_SMALL);
            b.setSelectedTab(active);
            b.addActionListener(e -> openFile(f));
            fileTabs.add(b);
        }
        FlatButton add = new FlatButton(lib ? "+ module" : "+ module (R&D)", Theme.BUTTON);
        add.setFont(Theme.UI_SMALL.deriveFont(java.awt.Font.BOLD));
        add.setForeground(lib ? Theme.ACCENT_2 : Theme.TEXT);
        add.setToolTipText(lib ? "Create a shared module in player/lib/ that every mission can use"
                : "Research the SOFTWARE LIBRARY to share code between missions");
        add.addActionListener(e -> {
            if (lib) newModule();
            else openLab();
        });
        fileTabs.add(add);
        fileTabs.revalidate();
        fileTabs.repaint();
    }

    private void newModule() {
        String name = javax.swing.JOptionPane.showInputDialog(this, "Module class name (e.g. Navigator):", "New library module",
                javax.swing.JOptionPane.PLAIN_MESSAGE);
        if (name == null) return;
        name = name.trim();
        if (!name.matches("[A-Z][A-Za-z0-9_]*")) {
            console.system("Module names are Java class names: start with a capital letter, letters and digits only.", Theme.WARN);
            return;
        }
        Path f = LIB.resolve(name + ".java");
        try {
            java.nio.file.Files.createDirectories(LIB);
            if (!java.nio.file.Files.exists(f))
                java.nio.file.Files.writeString(f, "import deepsignal.api.*;\nimport java.util.*;\n\n"
                        + "/** Shared code: any mission can call " + name + ".something(probe, ...). */\n"
                        + "public class " + name + " {\n\n    public static void example(Probe probe) {\n        probe.log(\"Hello from " + name + "\");\n    }\n}\n");
        } catch (IOException e) {
            console.system("Couldn't create " + f + ": " + e.getMessage(), Theme.BAD);
            return;
        }
        openFile(f);
    }

    private void updateFileLabel() { rebuildFileTabs(); }

    private void saveQuietly() {
        try {
            editor.save();
        } catch (IOException e) {
            console.system("Couldn't save: " + e.getMessage(), Theme.BAD);
        }
    }

    /** Called when the window regains focus: pick up edits made in an external editor. */
    void windowActivated() {
        try {
            if (editor.reloadIfChangedOnDisk()) console.system("Reloaded " + editor.file() + " (changed on disk).", Theme.TEXT_DIM);
        } catch (IOException ignored) {
            // keep the editor's copy
        }
    }

    /** Stops background timers; called when Settings rebuilds the window or the game closes. */
    void dispose() { view.dispose(); }

    void windowClosing() {
        if (editor.isDirty()) saveQuietly();
    }

    void runMission() {
        if (running || level == null) return;
        if (!sidebar.unlocked(level)) {
            console.system("Mission " + level.id + " is locked.", Theme.BAD);
            return;
        }
        if (!loadout().missingFor(level).isEmpty()) {
            explainMissingHardware(level);
            openLab();
            return;
        }
        saveQuietly();
        Level lv = level;
        Path file = missionFile;
        Loadout gear = loadout();
        beginRun(lv, file);
        new SwingWorker<RunOutcome, Void>() {
            @Override
            protected RunOutcome doInBackground() { return GameScreen.execute(lv, file, gear); }

            @Override
            protected void done() {
                try {
                    applyOutcome(get());
                } catch (Exception e) {
                    running = false;
                    runButton.setEnabled(true);
                    console.system("Internal error: " + e, Theme.BAD);
                }
            }
        }.execute();
    }

    /** Synchronous run, for screenshots and tests. */
    void runNow(Path file) {
        beginRun(level, file);
        applyOutcome(execute(level, file, loadout()));
    }

    private void beginRun(Level lv, Path file) {
        revealPayout(false);
        sidebar.showTab(InfoTabs.TELEMETRY);
        running = true;
        resultsShown = false;
        runButton.setEnabled(false);
        editor.clearMarks();
        console.clear();
        console.system("Uploading " + file.getFileName() + (loadout().library() ? " + player/lib/" : "") + " to the probe...", Theme.ACCENT_2);
        SoundFx.play(SoundFx.Sfx.UPLOAD);
        status.setText("Compiling...");
    }

    static RunOutcome execute(Level lv, Path file, Loadout gear) {
        Path lib = gear.library() ? LIB : null;
        ProgramLoader.Compiled c = ProgramLoader.compile(file, lib);
        List<Result> results = new ArrayList<>();
        int lines = 0;
        if (c.ok()) {
            for (long s : lv.seeds) {
                Result r = Runner.run(lv, s, c.programClass(), gear);
                results.add(r);
                if (r.hung()) break;
            }
            try {
                lines = Scoring.countLines(file, lib);
            } catch (IOException ignored) {
                // score without line count
            }
        }
        return new RunOutcome(lv, c, results, lines);
    }

    private void applyOutcome(RunOutcome o) {
        running = false;
        runButton.setEnabled(true);
        if (o.level() != level) return;            // player switched missions meanwhile
        outcome = o;
        lastDiags = List.of();
        if (!o.compiled().ok()) {
            status.setText("Upload rejected");
            console.system("UPLOAD REJECTED: " + o.compiled().problem(), Theme.BAD, true);
            lastDiags = o.compiled().diagnostics();
            for (ProgramLoader.Diag d : lastDiags)
                console.system("  " + d.file() + ":" + d.line() + ": " + d.message(), d.error() ? Theme.BAD : Theme.WARN);
            applyMarksForOpenFile();
            SoundFx.play(SoundFx.Sfx.FAIL);
            return;
        }
        console.system("Upload OK. " + o.results().size() + " landing site" + (o.results().size() > 1 ? "s" : "") + ":", Theme.ACCENT_2);
        for (Result r : o.results()) {
            if (r.success()) console.system(String.format("  site #%d  SUCCESS  %d ticks, %.1f energy", r.seed(), r.ticks(), r.energyUsed()), Theme.GOOD);
            else console.system(String.format("  site #%d  FAILED at T+%d: %s", r.seed(), r.ticks(), r.reason()), Theme.BAD);
        }
        long passed = o.results().stream().filter(Result::success).count();
        status.setText(passed + "/" + o.level().seeds.length + " sites passed");
        payout = Economy.settle(o.level(), o.results(), o.lines(), progress, true);
        progress.save();
        payoutRevealed = false;         // shown when the replay finishes

        siteTabs.removeAll();
        for (int i = 0; i < o.level().seeds.length; i++)
            siteTabs.add(siteTab(i, i < o.results().size() ? o.results().get(i) : null));
        siteTabs.revalidate();
        int first = 0;
        for (int i = 0; i < o.results().size(); i++)
            if (!o.results().get(i).success()) {
                first = i;
                break;
            }
        showSite(first, true);
    }

    private void showSite(int i, boolean intro) {
        if (outcome == null || i >= outcome.results().size()) return;
        site = i;
        World w = outcome.results().get(i).world();
        console.setTelemetry("-- telemetry from site #" + w.seed() + " --", w.logs());
        timeline.setWorld(w);
        editor.clearMarks();
        view.play(w, intro);
        view.requestFocusInWindow();
        for (int k = 0; k < siteTabs.getComponentCount(); k++) siteTabs.getComponent(k).repaint();
    }

    private JButton siteTab(int i, Result r) {
        String label = "Site #" + level.seeds[i] + (r == null ? "" : r.success() ? "  PASS" : "  FAIL");
        Color base = r == null ? Theme.PANEL_2 : r.success() ? new Color(0x23402c) : new Color(0x4a2326);
        FlatButton b = new FlatButton(label, base) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (outcome != null && site == i) {
                    Graphics2D g2 = (Graphics2D) g;
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(Theme.ACCENT);
                    g2.setStroke(new BasicStroke(1.5f));
                    g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 10, 10);
                }
            }
        };
        b.setFont(Theme.UI_SMALL.deriveFont(java.awt.Font.BOLD));
        b.setEnabled(r != null);
        b.addActionListener(e -> showSite(i, false));
        return b;
    }

    /** Shows what the last run earned: console lines, the science counter, and the results card. */
    private void revealPayout(boolean withDialog) {
        if (payout == null || payoutRevealed) return;
        payoutRevealed = true;
        Economy.Payout pay = payout;
        Level lv = outcome != null ? outcome.level() : level;
        for (Economy.Item it : pay.items()) console.system("+" + it.science() + " science  " + it.label(), Theme.SCIENCE);
        if (pay.cleared()) console.system("MISSION COMPLETE", Theme.GOOD, true);
        else if (pay.items().isEmpty() && outcome != null && outcome.results().stream().anyMatch(Result::success)
                && outcome.results().stream().anyMatch(r -> !r.success()))
            console.system("Science is paid when every site passes (anomalies count per site).", Theme.TEXT_DIM);
        scienceChip.setValue(progress.science(), true);
        sidebar.setProgress(progress);
        badge.repaint();
        host.progressChanged();
        Level next = Levels.get(lv.id + 1);
        if (pay.firstClear() && next != null)
            console.system("Mission " + next.id + " unlocked: " + next.name + ". Check the R&D Lab for the hardware it needs.", Theme.ACCENT_2);
        Window owner = SwingUtilities.getWindowAncestor(this);
        if (!withDialog || !pay.cleared() || owner == null) return;
        ResultsDialog.show(owner, lv, outcome.results(), pay, next, next != null && progress.unlocked(next),
                () -> {
                    openMission(next);
                    host.showTab("control");
                }, this::openLab);
    }

    private Loadout loadout() { return Loadout.of(progress, level); }

    private void explainMissingHardware(Level l) {
        console.system("Your probe is missing hardware this mission needs:", Theme.WARN);
        for (Research.Node n : loadout().missingFor(l))
            console.system("  " + n.name() + "  (" + n.cost() + " science)", Theme.WARN);
        console.system("Research it in the R&D LAB tab. You have " + progress.science() + " science.", Theme.TEXT_DIM);
    }

    void openLab() { host.showTab("lab"); }

    /** Science or research changed elsewhere (the R&D Lab): refresh what depends on it. */
    void progressChanged() {
        scienceChip.setValue(progress.science(), false);
        sidebar.setProgress(progress);
        if (level == null) return;
        editor.setFeatures(loadout().features());
        rebuildFileTabs();
        if (level != null && sidebar.unlocked(level) && loadout().missingFor(level).isEmpty())
            console.system("Probe refitted. Mission " + level.id + " is ready to fly.", Theme.GOOD);
    }

    // ------------------------------------------------------------------ small painted icon buttons

    static final class IconButton extends JButton {
        enum Kind { PLAY, PAUSE, STEP_BACK, STEP_FWD, RESTART, END, PLUS, MINUS, SOUND, MUTED }

        private Kind kind;

        IconButton(Kind kind, String tip) {
            this.kind = kind;
            setToolTipText(tip);
            setPreferredSize(new Dimension(30, 26));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        void setKind(Kind k) {
            if (kind != k) {
                kind = k;
                repaint();
            }
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(getModel().isRollover() ? Theme.BORDER : Theme.PANEL_2);
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
            g.setColor(kind == Kind.PLAY || kind == Kind.PAUSE ? Theme.ACCENT : Theme.TEXT);
            int cx = getWidth() / 2, cy = getHeight() / 2;
            switch (kind) {
                case PLAY -> g.fillPolygon(new int[]{cx - 4, cx + 6, cx - 4}, new int[]{cy - 6, cy, cy + 6}, 3);
                case PAUSE -> {
                    g.fillRect(cx - 5, cy - 6, 3, 12);
                    g.fillRect(cx + 2, cy - 6, 3, 12);
                }
                case STEP_FWD -> {
                    g.fillPolygon(new int[]{cx - 5, cx + 3, cx - 5}, new int[]{cy - 5, cy, cy + 5}, 3);
                    g.fillRect(cx + 3, cy - 5, 2, 10);
                }
                case STEP_BACK -> {
                    g.fillPolygon(new int[]{cx + 5, cx - 3, cx + 5}, new int[]{cy - 5, cy, cy + 5}, 3);
                    g.fillRect(cx - 5, cy - 5, 2, 10);
                }
                case RESTART -> {
                    g.fillRect(cx - 6, cy - 5, 2, 10);
                    g.fillPolygon(new int[]{cx + 6, cx - 3, cx + 6}, new int[]{cy - 5, cy, cy + 5}, 3);
                }
                case END -> {
                    g.fillPolygon(new int[]{cx - 6, cx + 3, cx - 6}, new int[]{cy - 5, cy, cy + 5}, 3);
                    g.fillRect(cx + 4, cy - 5, 2, 10);
                }
                case PLUS -> {
                    g.fillRect(cx - 5, cy - 1, 10, 2);
                    g.fillRect(cx - 1, cy - 5, 2, 10);
                }
                case MINUS -> g.fillRect(cx - 5, cy - 1, 10, 2);
                case SOUND, MUTED -> {
                    g.fillPolygon(new int[]{cx - 7, cx - 3, cx + 1, cx + 1, cx - 3, cx - 7}, new int[]{cy - 3, cy - 3, cy - 7, cy + 7, cy + 3, cy + 3}, 6);
                    g.setStroke(new BasicStroke(1.5f));
                    if (kind == Kind.SOUND) {
                        g.drawArc(cx - 2, cy - 4, 7, 8, -50, 100);
                        g.drawArc(cx - 2, cy - 7, 11, 14, -50, 100);
                    } else {
                        g.setColor(Theme.BAD);
                        g.drawLine(cx + 3, cy - 4, cx + 9, cy + 4);
                        g.drawLine(cx + 9, cy - 4, cx + 3, cy + 4);
                    }
                }
            }
            g.dispose();
        }
    }

    // ------------------------------------------------------------------ for screenshots/tests

    void selectMission(int id) { openMission(Levels.get(id)); }

    void loadIntoEditor(Path file) throws IOException { editor.load(file); }

    void selectSite(int i) { showSite(i, false); }

    void seekFraction(double frac) {
        view.pause();
        view.seek(frac * (view.frameCount() - 1));
        if (frac >= 1) view.step(0);
    }

    void showManual() { sidebar.showTab(false); }

    void showLoadout() { sidebar.showTab(InfoTabs.LOADOUT); }

    /** Current mission name and stars, for the top bar. */
    private final class MissionBadge extends JComponent {
        @Override
        public Dimension getPreferredSize() {
            java.awt.FontMetrics a = getFontMetrics(Theme.UI_SMALL), t = getFontMetrics(Theme.UI_BOLD);
            String name = level == null ? "" : level.name;
            int w = Math.max(a.stringWidth(level == null ? "" : level.chapter() + "  -  MISSION 00"), t.stringWidth(name) + Math.round(Theme.s(60f)));
            return new Dimension(w + Theme.si(8), a.getHeight() + t.getHeight());
        }

        @Override
        protected void paintComponent(Graphics g0) {
            if (level == null) return;
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            java.awt.FontMetrics a = g.getFontMetrics(Theme.UI_SMALL), t = g.getFontMetrics(Theme.UI_BOLD);
            g.setFont(Theme.UI_SMALL);
            g.setColor(level.planet == Level.Planet.MARS ? Theme.ACCENT : Theme.ACCENT_2);
            g.drawString(level.chapter() + "  -  MISSION " + level.id, 0, a.getAscent());
            int y = a.getHeight() + t.getAscent();
            g.setFont(Theme.UI_BOLD);
            g.setColor(Theme.TEXT);
            g.drawString(level.name, 0, y);
            float r = Theme.s(5.5f);
            int x = t.stringWidth(level.name) + Theme.si(12), cy = y - t.getAscent() / 2 + 1;
            for (int k = 0; k < Progress.STARS.length; k++)
                Icons.star(g, x + r + k * Math.round(r * 2.5f), cy, r, progress.star(level, Progress.STARS[k]), Theme.WARN);
        }
    }

    void revealNow() { revealPayout(false); }
}
