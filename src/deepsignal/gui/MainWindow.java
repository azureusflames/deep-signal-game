package deepsignal.gui;

import deepsignal.engine.Level;
import deepsignal.engine.Progress;
import deepsignal.engine.Research;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** The game window's content: a top bar with tabs, and one screen per tab. */
final class MainWindow extends JPanel implements GameScreen.Host {
    static final String CONTROL = "control", MISSIONS = "missions", LAB = "lab", STORY = "story", SETTINGS = "settings";

    private final Progress progress = Progress.load();
    private final GameScreen game;
    private final MissionsPanel missions;
    private final ResearchPanel lab;
    private final TransmissionsPanel story;
    private final CardLayout cards = new CardLayout();
    private final JPanel screens = new JPanel(cards);
    private final Map<String, TabButton> tabs = new LinkedHashMap<>();
    private final JComponent[] controlItems;
    private String current = CONTROL;

    MainWindow(Settings settings, float startupScale, String tab, String missionKey, Consumer<String> rebuild) {
        super(new BorderLayout());
        setBackground(Theme.BG);
        game = new GameScreen(progress, settings, this, missionKey);
        missions = new MissionsPanel(progress, l -> {
            game.openMission(l);
            showTab(CONTROL);
        });
        lab = new ResearchPanel(progress, () -> {
            game.progressChanged();
            progressChanged();
        });
        story = new TransmissionsPanel(progress);
        SettingsPanel settingsPanel = new SettingsPanel(settings, startupScale, () -> rebuild.accept(current));

        screens.add(game, CONTROL);
        screens.add(missions, MISSIONS);
        screens.add(lab, LAB);
        screens.add(story, STORY);
        screens.add(settingsPanel, SETTINGS);
        add(screens, BorderLayout.CENTER);

        controlItems = game.topBarItems();
        add(topBar(), BorderLayout.NORTH);
        showTab(tab == null ? CONTROL : tab);
        progressChanged();
    }

    private JPanel topBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Theme.BAR);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER), Theme.pad(8, 16, 8, 12)));
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.si(8), 0));
        left.setOpaque(false);
        JLabel logo = new JLabel("DEEP SIGNAL");
        logo.setFont(Theme.TITLE.deriveFont(Theme.s(18f)));
        logo.setForeground(Theme.ACCENT);
        logo.setBorder(Theme.pad(0, 0, 0, 14));
        left.add(logo);
        addTab(left, CONTROL, "Mission Control", "Write code, run it, watch the replay");
        addTab(left, MISSIONS, "Missions", "Every mission, your stars and anomalies");
        addTab(left, LAB, "R&D Lab", "Spend science on hardware and upgrades");
        addTab(left, STORY, "Transmissions", "Messages from Capcom so far");
        addTab(left, SETTINGS, "Settings", "Text size, scale, colours, sound");
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.si(10), 0));
        right.setOpaque(false);
        for (JComponent c : controlItems) right.add(c);
        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private void addTab(JPanel bar, String id, String label, String tip) {
        TabButton b = new TabButton(label, Theme.UI_BOLD);
        b.setToolTipText(tip);
        b.addActionListener(e -> showTab(id));
        tabs.put(id, b);
        bar.add(b);
    }

    @Override
    public void showTab(String tab) {
        current = tab;
        cards.show(screens, tab);
        tabs.forEach((id, b) -> b.setSelectedTab(id.equals(tab)));
        // the run button only makes sense in Mission Control; science and sound stay
        controlItems[0].setVisible(tab.equals(CONTROL));
        controlItems[3].setVisible(tab.equals(CONTROL));
        switch (tab) {
            case MISSIONS -> missions.refresh(game.currentLevel());
            case LAB -> {
                lab.refresh();
                java.util.List<String> affordable = new java.util.ArrayList<>();
                for (Research.Node n : Research.ALL) if (Research.canBuy(n, progress)) affordable.add(n.id());
                progress.markLabSeen(affordable);        // looked at it: the dot clears until something new is affordable
                progress.save();
                progressChanged();
            }
            case STORY -> story.refresh();
            default -> { }
        }
    }

    /** Called by Mission Control after a run pays out, and by the lab after a purchase. */
    @Override
    public void progressChanged() {
        TabButton labTab = tabs.get(LAB);
        boolean fresh = false;
        for (Research.Node n : Research.ALL) if (Research.canBuy(n, progress) && !progress.labSeen(n.id())) fresh = true;
        if (labTab != null) labTab.setDot(fresh);
    }

    GameScreen game() { return game; }

    String currentTab() { return current; }

    String currentMissionKey() {
        Level l = game.currentLevel();
        return l == null ? null : l.key;
    }

    void layoutDividers(int width, int height) { game.layoutDividers(width, height); }

    void saveAll() { game.windowClosing(); }

    /** This window is being replaced (Settings rebuild): stop its timers so they don't keep running. */
    void dispose() {
        game.dispose();
        lab.dispose();
    }
}
