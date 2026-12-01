package deepsignal.gui;

import deepsignal.engine.Level;
import deepsignal.engine.Loadout;
import deepsignal.engine.Progress;
import deepsignal.engine.Research;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

/** The panel under the planet: Telemetry, Briefing, Manual and Loadout tabs. */
final class InfoTabs extends JPanel {
    static final String TELEMETRY = "telemetry", BRIEFING = "brief", MANUAL = "manual", LOADOUT = "loadout";

    private final JEditorPane briefing = new JEditorPane("text/html", "");
    private final DefaultListModel<ApiDocs.Entry> manualModel = new DefaultListModel<>();
    private final JList<ApiDocs.Entry> manual = new JList<>(manualModel);
    private final LoadoutPanel loadout;
    private final CardLayout cards = new CardLayout();
    private final JPanel cardPanel = new JPanel(cards);
    private final TabButton telemetryTab = new TabButton("Telemetry", Theme.UI_BOLD);
    private final TabButton briefTab = new TabButton("Briefing", Theme.UI_BOLD);
    private final TabButton manualTab = new TabButton("Manual", Theme.UI_BOLD);
    private final TabButton loadoutTab = new TabButton("Loadout", Theme.UI_BOLD);
    private Progress progress;
    private Level current;
    private Consumer<ApiDocs.Entry> onInsert = e -> {};
    private Runnable onLoadoutChange = () -> {};

    InfoTabs(Progress progress, JComponent console, JComponent status) {
        super(new BorderLayout());
        this.progress = progress;
        this.loadout = new LoadoutPanel(progress, () -> {
            refreshManual();
            onLoadoutChange.run();
        });
        setBackground(Theme.PANEL);

        JPanel head = new JPanel(new BorderLayout());
        head.setBackground(Theme.PANEL);
        head.setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, Theme.BORDER));
        JPanel tabs = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.si(6), Theme.si(5)));
        tabs.setOpaque(false);
        tabs.add(telemetryTab);
        tabs.add(briefTab);
        tabs.add(manualTab);
        tabs.add(loadoutTab);
        head.add(tabs, BorderLayout.CENTER);
        JPanel statusWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.si(10), Theme.si(10)));
        statusWrap.setOpaque(false);
        statusWrap.add(status);
        head.add(statusWrap, BorderLayout.EAST);
        add(head, BorderLayout.NORTH);

        briefing.setEditable(false);
        briefing.setBackground(Theme.PANEL);
        briefing.setBorder(Theme.pad(8, 16, 10, 14));
        briefing.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
        briefing.setFont(Theme.UI);

        manual.setBackground(Theme.PANEL);
        manual.setCellRenderer(new ManualRenderer());
        manual.setToolTipText("Double-click to insert at the cursor");
        manual.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && manual.getSelectedValue() != null) onInsert.accept(manual.getSelectedValue());
            }
        });

        cardPanel.add(console, TELEMETRY);
        cardPanel.add(scroll(briefing), BRIEFING);
        cardPanel.add(scroll(manual), MANUAL);
        cardPanel.add(scroll(loadout), LOADOUT);
        add(cardPanel, BorderLayout.CENTER);
        telemetryTab.addActionListener(e -> showTab(TELEMETRY));
        briefTab.addActionListener(e -> showTab(BRIEFING));
        manualTab.addActionListener(e -> showTab(MANUAL));
        loadoutTab.addActionListener(e -> showTab(LOADOUT));
        showTab(TELEMETRY);
    }

    private static JScrollPane scroll(JComponent c) {
        JScrollPane sp = new JScrollPane(c);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getVerticalScrollBar().setUnitIncrement(16);
        return sp;
    }

    void showTab(String name) {
        cards.show(cardPanel, name);
        telemetryTab.setSelectedTab(name.equals(TELEMETRY));
        briefTab.setSelectedTab(name.equals(BRIEFING));
        manualTab.setSelectedTab(name.equals(MANUAL));
        loadoutTab.setSelectedTab(name.equals(LOADOUT));
    }

    void showTab(boolean brief) { showTab(brief ? BRIEFING : MANUAL); }

    void onInsert(Consumer<ApiDocs.Entry> c) { onInsert = c; }

    void onLoadoutChange(Runnable r) { onLoadoutChange = r; }

    void setMission(Level l) {
        current = l;
        refresh();
    }

    void setProgress(Progress p) {
        progress = p;
        refresh();
    }

    boolean unlocked(Level l) { return progress.unlocked(l); }

    private void refresh() {
        refreshManual();
        if (current == null) return;
        loadout.show(progress, current);
        briefing.setText(Briefings.html(current, progress));
        briefing.setCaretPosition(0);
    }

    /** Only calls you've researched: no spoilers for hardware you haven't got yet. */
    private void refreshManual() {
        manualModel.clear();
        for (ApiDocs.Entry e : ApiDocs.PROBE) {
            Research.Node node = e.feature() == null ? null : Research.providing(e.feature());
            if (node == null || progress.owns(node.id())) manualModel.addElement(e);
        }
        manual.repaint();
    }

    private final class ManualRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean sel, boolean focus) {
            ApiDocs.Entry e = (ApiDocs.Entry) value;
            JLabel c = (JLabel) super.getListCellRendererComponent(list, "", index, sel, false);
            boolean fitted = e.feature() == null || current == null || Loadout.of(progress, current).has(e.feature());
            String code = fitted ? "#82aaff" : "#5c6577";
            String txt = fitted ? Theme.hex(Theme.TEXT) : "#5c6577";
            String dim = Theme.hex(Theme.TEXT_DIM);
            String extra = e.cost().toUpperCase() + (e.gives().isEmpty() ? "" : " &middot; " + e.gives())
                    + (fitted ? "" : " &middot; NOT IN THIS MISSION'S LOADOUT");
            c.setText("<html><body style='width:" + Theme.si(520) + "px'>"
                    + "<span style='color:" + code + "; font-family:" + Theme.codeFamily() + "'><b>" + esc(e.example()) + "</b></span><br>"
                    + "<span style='color:" + txt + "'>" + e.doc() + "</span><br>"
                    + "<span style='color:" + dim + "; font-size:" + Math.round(Theme.s(10f)) + "px'>" + extra + "</span></body></html>");
            c.setToolTipText("Java signature: " + e.returns() + " " + e.signature() + "   (double-click to insert)");
            c.setFont(Theme.UI);
            c.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER), Theme.pad(7, 16, 7, 8)));
            c.setBackground(sel ? Theme.SELECTION : Theme.PANEL);
            c.setOpaque(true);
            return c;
        }
    }

    private static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }
}
