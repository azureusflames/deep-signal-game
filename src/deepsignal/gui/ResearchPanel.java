package deepsignal.gui;

import deepsignal.engine.Levels;
import deepsignal.engine.Progress;
import deepsignal.engine.Research;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.RoundRectangle2D;
import java.util.HashMap;
import java.util.Map;

/** The R&D Lab: a research tree you spend science in. */
final class ResearchPanel extends JPanel {

    private static final int CARD_W = 150, CARD_H = 60, COL_W = 172, ROW_H = 84, MARGIN = 24;

    private final Progress progress;
    private final Runnable onPurchase;
    private final Tree tree = new Tree();
    private final ScienceChip chip;
    private final JLabel detailTitle = new JLabel();
    private final JLabel detailBranch = new JLabel();
    private final JEditorPane detailBody = new JEditorPane("text/html", "");
    private final FlatButton buyButton = new FlatButton("RESEARCH", Theme.ACCENT);
    private Research.Node selected, hovered;
    private final Map<String, Long> purchasedAt = new HashMap<>();
    private Timer pulse;

    /** Stops the pulse animation (the window is closing or being rebuilt). */
    void dispose() { if (pulse != null) pulse.stop(); }

    static void show(Window owner, Progress progress, Runnable onPurchase) {
        JDialog d = new JDialog(owner, "R&D Lab", JDialog.ModalityType.APPLICATION_MODAL);
        ResearchPanel panel = new ResearchPanel(progress, onPurchase);
        d.setContentPane(panel);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(), KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.setSize(1600, 740);
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
    }

    ResearchPanel(Progress progress, Runnable onPurchase) {
        super(new BorderLayout());
        this.progress = progress;
        this.onPurchase = onPurchase;
        this.chip = new ScienceChip(progress.science());
        setBackground(Theme.BG);

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.BAR);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER), Theme.pad(14, 20, 14, 20)));
        JPanel titles = new JPanel(new BorderLayout());
        titles.setOpaque(false);
        JLabel title = new JLabel("R&D LAB");
        title.setFont(Theme.HUD.deriveFont(Theme.s(22f)));
        title.setForeground(Theme.ACCENT);
        JLabel sub = new JLabel("Spend science on hardware and upgrades. Drag to pan around the tree. Choose what each mission carries in the Loadout tab.");
        sub.setFont(Theme.UI);
        sub.setForeground(Theme.TEXT_DIM);
        titles.add(title, BorderLayout.NORTH);
        titles.add(sub, BorderLayout.SOUTH);
        header.add(titles, BorderLayout.WEST);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 6));
        right.setOpaque(false);
        right.add(chip);
        chip.setVisible(false);       // the window's top bar already shows science
        header.add(right, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(tree);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(Theme.BG);
        add(sp, BorderLayout.CENTER);
        add(detailPanel(), BorderLayout.EAST);

        for (Research.Node n : Research.ALL) if (Research.canBuy(n, progress)) { selected = n; break; }
        if (selected == null)
            for (Research.Node n : Research.ALL) if (!progress.owns(n.id())) { selected = n; break; }
        if (selected == null) selected = Research.ALL.get(0);
        refreshDetail();

        pulse = new Timer(50, e -> {            // pulses affordable cards; only while the lab is on screen
            if (tree.isShowing()) tree.repaint();
        });
        pulse.start();
    }

    /** Called when the tab is shown: science may have changed since. */
    void refresh() {
        chip.setValue(progress.science(), false);
        refreshDetail();
        tree.repaint();
    }

    private JPanel detailPanel() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Theme.PANEL);
        p.setPreferredSize(new Dimension(Theme.si(330), 400));
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 1, 0, 0, Theme.BORDER), Theme.pad(20, 20, 20, 20)));
        JPanel top = new JPanel(new BorderLayout(0, 4));
        top.setOpaque(false);
        detailBranch.setFont(Theme.UI_BOLD.deriveFont(Theme.s(11f)));
        detailTitle.setFont(Theme.TITLE.deriveFont(Theme.s(18f)));
        detailTitle.setForeground(Theme.TEXT);
        top.add(detailBranch, BorderLayout.NORTH);
        top.add(detailTitle, BorderLayout.CENTER);
        p.add(top, BorderLayout.NORTH);
        detailBody.setEditable(false);
        detailBody.setOpaque(false);
        detailBody.setBorder(Theme.pad(12, 0, 12, 0));
        detailBody.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
        detailBody.setFont(Theme.UI);
        p.add(detailBody, BorderLayout.CENTER);
        buyButton.setPreferredSize(new Dimension(Theme.si(260), Theme.si(42)));
        buyButton.addActionListener(e -> buy(selected));
        p.add(buyButton, BorderLayout.SOUTH);
        return p;
    }

    private void buy(Research.Node n) {
        if (n == null || !progress.buy(n)) return;
        progress.save();
        purchasedAt.put(n.id(), System.currentTimeMillis());
        SoundFx.play(SoundFx.Sfx.BUY);
        chip.setValue(progress.science(), true);
        onPurchase.run();
        refreshDetail();
        tree.repaint();
    }

    private static Color branchColor(Research.Branch b) {
        return switch (b) {
            case CORE -> new Color(0x9fb3d1);
            case SENSORS -> Theme.ACCENT_2;
            case POWER -> Theme.GOOD;
            case MOBILITY -> Theme.ACCENT;
            case SCIENCE -> Theme.ANOMALY;
        };
    }

    private void refreshDetail() {
        Research.Node n = selected;
        boolean owned = progress.owns(n.id());
        boolean prereq = Research.prerequisitesMet(n, progress);
        detailTitle.setText(n.name());
        detailBranch.setText(n.branch() + (n.isHardware() ? "  -  HARDWARE" : "  -  UPGRADE"));
        detailBranch.setForeground(branchColor(n.branch()));
        StringBuilder html = new StringBuilder("<html><body style='color:" + Theme.hex(Theme.TEXT) + "; font-size:" + Math.round(Theme.s(11)) + "px'>");
        html.append("<p>").append(n.description()).append("</p>");
        if (n.isHardware()) {
            int mission = -1;
            for (String f : n.features()) {
                int m = Levels.firstMissionWith(f);
                if (m > 0 && (mission < 0 || m < mission)) mission = m;
            }
            if (mission > 0) html.append("<p style='color:" + Theme.hex(Theme.TEXT_DIM) + "'>Required from Mission ").append(mission).append(".</p>");
        }
        if (!n.requires().isEmpty()) {
            html.append("<p style='color:" + Theme.hex(Theme.TEXT_DIM) + "'>Requires:</p><p>");
            for (String r : n.requires()) {
                boolean has = progress.owns(r);
                html.append("<span style='color:").append(has ? "#66d17a" : "#ff5f5f").append("'>")
                        .append(has ? "[x] " : "[ ] ").append(Research.get(r).name()).append("</span><br>");
            }
            html.append("</p>");
        }
        html.append("</body></html>");
        detailBody.setText(html.toString());

        if (owned) {
            buyButton.setText("OWNED");
            buyButton.setEnabled(false);
        } else if (!prereq) {
            buyButton.setText("LOCKED: research prerequisites first");
            buyButton.setEnabled(false);
        } else if (progress.science() < n.cost()) {
            buyButton.setText("NEED " + n.cost() + " SCIENCE (have " + progress.science() + ")");
            buyButton.setEnabled(false);
        } else {
            buyButton.setText("RESEARCH FOR " + n.cost() + " SCIENCE");
            buyButton.setEnabled(true);
        }
    }

    // ------------------------------------------------------------------ the tree

    private final class Tree extends JComponent {
        Tree() {
            int cols = 0, rows = 0;
            for (Research.Node n : Research.ALL) {
                cols = Math.max(cols, n.col());
                rows = Math.max(rows, n.row());
            }
            double k = Theme.scale();
            setPreferredSize(new Dimension((int) ((MARGIN * 2 + cols * COL_W + CARD_W) * k), (int) ((MARGIN * 2 + rows * ROW_H + CARD_H) * k)));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            MouseAdapter m = new MouseAdapter() {
                private java.awt.Point pressScreen, pressView;
                private boolean dragged;

                @Override
                public void mouseMoved(MouseEvent e) {
                    hovered = nodeAt(e.getX(), e.getY());
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    pressScreen = e.getLocationOnScreen();
                    javax.swing.JViewport vp = (javax.swing.JViewport) SwingUtilities.getAncestorOfClass(javax.swing.JViewport.class, Tree.this);
                    pressView = vp == null ? null : vp.getViewPosition();
                    dragged = false;
                }

                @Override
                public void mouseDragged(MouseEvent e) {          // hold and drag to pan around the tree
                    javax.swing.JViewport vp = (javax.swing.JViewport) SwingUtilities.getAncestorOfClass(javax.swing.JViewport.class, Tree.this);
                    if (vp == null || pressView == null) return;
                    java.awt.Point now = e.getLocationOnScreen();
                    int dx = pressScreen.x - now.x, dy = pressScreen.y - now.y;
                    if (!dragged && Math.abs(dx) + Math.abs(dy) < 5) return;
                    dragged = true;
                    setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                    int maxX = Math.max(0, getWidth() - vp.getWidth()), maxY = Math.max(0, getHeight() - vp.getHeight());
                    vp.setViewPosition(new java.awt.Point(Math.max(0, Math.min(maxX, pressView.x + dx)), Math.max(0, Math.min(maxY, pressView.y + dy))));
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                }

                @Override
                public void mouseClicked(MouseEvent e) {
                    if (dragged) return;
                    Research.Node n = nodeAt(e.getX(), e.getY());
                    if (n == null) return;
                    selected = n;
                    if (e.getClickCount() == 2) buy(n);
                    refreshDetail();
                }
            };
            addMouseListener(m);
            addMouseMotionListener(m);
        }

        private int x(Research.Node n) { return MARGIN + n.col() * COL_W; }

        private int y(Research.Node n) { return MARGIN + n.row() * ROW_H; }

        private Research.Node nodeAt(int sx, int sy) {
            int px = (int) (sx / Theme.scale()), py = (int) (sy / Theme.scale());
            for (Research.Node n : Research.ALL)
                if (px >= x(n) && px <= x(n) + CARD_W && py >= y(n) && py <= y(n) + CARD_H) return n;
            return null;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(Theme.BG);
            g.fillRect(0, 0, getWidth(), getHeight());
            g.scale(Theme.scale(), Theme.scale());      // the whole tree scales with the text size
            g.setColor(new Color(255, 255, 255, 14));
            for (int gx = 0; gx < getWidth(); gx += 22)
                for (int gy = 0; gy < getHeight(); gy += 22) g.fillRect(gx, gy, 1, 1);

            // links
            for (Research.Node n : Research.ALL) {
                for (String rid : n.requires()) {
                    Research.Node r = Research.get(rid);
                    boolean lit = progress.owns(r.id());
                    boolean both = lit && progress.owns(n.id());
                    g.setColor(both ? Theme.alpha(Theme.GOOD, 170) : lit ? Theme.alpha(Theme.ACCENT, 140) : Theme.BORDER);
                    g.setStroke(new BasicStroke(both ? 2.5f : 2f));
                    double x1 = x(r) + CARD_W, y1 = y(r) + CARD_H / 2.0, x2 = x(n), y2 = y(n) + CARD_H / 2.0;
                    double mx = (x1 + x2) / 2;
                    g.draw(new CubicCurve2D.Double(x1, y1, mx, y1, mx, y2, x2, y2));
                }
            }
            double pulse = 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 300.0);
            for (Research.Node n : Research.ALL) paintCard(g, n, pulse);
            g.dispose();
        }

        private void paintCard(Graphics2D g, Research.Node n, double pulse) {
            int x = x(n), y = y(n);
            boolean owned = progress.owns(n.id());
            boolean prereq = Research.prerequisitesMet(n, progress);
            boolean affordable = !owned && prereq && progress.science() >= n.cost();
            Color stripe = branchColor(n.branch());

            if (affordable) {          // pulsing glow: "you can buy this"
                g.setColor(Theme.alpha(Theme.ACCENT, (int) (40 + 50 * pulse)));
                g.fill(new RoundRectangle2D.Double(x - 4, y - 4, CARD_W + 8, CARD_H + 8, 16, 16));
            }
            Long bought = purchasedAt.get(n.id());
            if (bought != null) {      // purchase burst
                double k = (System.currentTimeMillis() - bought) / 700.0;
                if (k < 1) {
                    g.setColor(Theme.alpha(Theme.GOOD, (int) (200 * (1 - k))));
                    g.setStroke(new BasicStroke(3f));
                    double grow = 18 * k;
                    g.draw(new RoundRectangle2D.Double(x - grow, y - grow, CARD_W + grow * 2, CARD_H + grow * 2, 16, 16));
                }
            }
            Color fill = owned ? new Color(0x1c3326) : prereq ? Theme.PANEL_2 : Theme.mix(Theme.PANEL, Theme.BG, 0.5);
            g.setColor(fill);
            g.fill(new RoundRectangle2D.Double(x, y, CARD_W, CARD_H, 12, 12));
            g.setColor(prereq || owned ? stripe : Theme.alpha(stripe, 70));
            g.fill(new RoundRectangle2D.Double(x, y, 5, CARD_H, 4, 4));

            Color border = n == selected ? Theme.ACCENT : n == hovered ? Theme.TEXT_DIM
                    : owned ? Theme.alpha(Theme.GOOD, 160) : affordable ? Theme.ACCENT : Theme.BORDER;
            g.setColor(border);
            g.setStroke(new BasicStroke(n == selected ? 2.5f : 1.3f));
            g.draw(new RoundRectangle2D.Double(x, y, CARD_W, CARD_H, 12, 12));

            g.setFont(Theme.F_UI_BOLD.deriveFont(12f));
            int room = CARD_W - (n.isHardware() ? 46 : 22);
            if (g.getFontMetrics().stringWidth(n.name()) > room) g.setFont(Theme.F_UI_BOLD.deriveFont(10.5f));
            g.setColor(owned || prereq ? Theme.TEXT : Theme.TEXT_DIM);
            g.drawString(fit(g, n.name(), room), x + 14, y + 23);
            if (n.isHardware()) {
                g.setFont(Theme.F_UI_BOLD.deriveFont(9f));
                g.setColor(Theme.alpha(stripe, owned || prereq ? 255 : 90));
                g.drawString("API", x + CARD_W - 26, y + 18);
            }
            g.setFont(Theme.F_HUD.deriveFont(11f));
            if (owned) {
                g.setColor(Theme.GOOD);
                g.drawString("OWNED", x + 14, y + 45);
            } else if (!prereq) {
                g.setColor(Theme.TEXT_DIM);
                g.drawString("LOCKED  " + n.cost(), x + 14, y + 45);
            } else {
                ScienceChip.paintIcon(g, x + 20, y + 41, 6);
                g.setFont(Theme.F_HUD.deriveFont(12f));
                g.setColor(affordable ? Theme.TEXT : Theme.BAD);
                g.drawString(String.valueOf(n.cost()), x + 32, y + 45);
            }
        }

        private String fit(Graphics2D g, String s, int width) {
            FontMetrics fm = g.getFontMetrics();
            if (fm.stringWidth(s) <= width) return s;
            while (s.length() > 3 && fm.stringWidth(s + "...") > width) s = s.substring(0, s.length() - 1);
            return s + "...";
        }
    }
}
