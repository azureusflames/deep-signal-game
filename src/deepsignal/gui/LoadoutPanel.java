package deepsignal.gui;

import deepsignal.engine.Level;
import deepsignal.engine.Loadout;
import deepsignal.engine.Progress;
import deepsignal.engine.Research;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/** Pick what the probe carries on a mission, within its payload budget. */
final class LoadoutPanel extends JPanel implements javax.swing.Scrollable {
    // pinned to the scroll area's width, so the kg column is never hidden behind the scrollbar
    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(java.awt.Rectangle r, int o, int d) { return 16; }
    @Override public int getScrollableBlockIncrement(java.awt.Rectangle r, int o, int d) { return r.height - 16; }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }

    private Progress progress;
    private Level level;
    private final Runnable onChange;

    LoadoutPanel(Progress progress, Runnable onChange) {
        this.progress = progress;
        this.onChange = onChange;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBackground(Theme.PANEL);
        setBorder(Theme.pad(6, 14, 10, 12));
    }

    void show(Progress p, Level l) {
        progress = p;
        level = l;
        rebuild();
    }

    private void rebuild() {
        removeAll();
        if (level == null) return;
        Loadout lo = Loadout.of(progress, level);
        add(new MassBar(lo.mass(), lo.capacity()));
        add(Box.createVerticalStrut(10));
        add(caption("REQUIRED"));
        for (Research.Node n : Research.nodesFor(level.features)) {
            if (n.id().equals("drive")) continue;
            boolean owned = progress.owns(n.id());
            add(new Row(n, true, owned, owned ? "required" : "not researched: " + n.cost() + " sci", false));
        }
        add(Box.createVerticalStrut(10));
        List<Research.Node> optional = Loadout.optional(progress, level);
        add(caption("OPTIONAL  (click to fit or remove)"));
        if (optional.isEmpty()) add(note("Nothing extra yet. Upgrades and spare hardware from the R&D Lab show up here."));
        for (Research.Node n : optional) {
            boolean fitted = lo.fitted().contains(n.id());
            boolean fits = fitted || lo.mass() + n.mass() <= lo.capacity();
            add(new Row(n, fitted, true, fits ? n.description() : "too heavy: " + (lo.capacity() - lo.mass()) + "kg free", !fits && !fitted));
        }
        add(Box.createVerticalStrut(10));
        add(note("Hardware you leave behind can't be called: probe." + "scan() without a scanner throws an error."));
        add(Box.createVerticalGlue());
        revalidate();
        repaint();
    }

    private void toggle(Research.Node n) {
        List<String> choice = new ArrayList<>(Loadout.of(progress, level).fitted());
        if (choice.contains(n.id())) choice.remove(n.id());
        else choice.add(n.id());
        progress.setLoadoutChoice(level, choice);
        progress.save();
        rebuild();
        onChange.run();
    }

    private static JLabel caption(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.UI_BOLD.deriveFont(Theme.s(10.5f)));
        l.setForeground(Theme.TEXT_DIM);
        l.setBorder(Theme.pad(2, 0, 4, 0));
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    private static JLabel note(String text) {
        JLabel l = new JLabel("<html><body style='width:" + Theme.si(420) + "px'>" + text + "</body></html>");
        l.setFont(Theme.UI_SMALL);
        l.setForeground(Theme.TEXT_DIM);
        l.setAlignmentX(LEFT_ALIGNMENT);
        return l;
    }

    private static final class MassBar extends JComponent {
        private final int mass, capacity;

        MassBar(int mass, int capacity) {
            this.mass = mass;
            this.capacity = capacity;
            setAlignmentX(LEFT_ALIGNMENT);
            int h = getFontMetrics(Theme.HUD).getHeight() + Theme.si(20);
            setPreferredSize(new Dimension(200, h));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, h));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            java.awt.FontMetrics fm = g.getFontMetrics(Theme.HUD);
            int base = fm.getAscent();
            g.setFont(Theme.UI_BOLD.deriveFont(Theme.s(11f)));
            g.setColor(Theme.TEXT_DIM);
            g.drawString("PAYLOAD", 0, base);
            g.setFont(Theme.HUD);
            g.setColor(mass > capacity ? Theme.BAD : Theme.TEXT);
            String t = mass + " / " + capacity + " kg";
            g.drawString(t, getWidth() - fm.stringWidth(t) - 2, base);
            int w = getWidth() - 2, by = fm.getHeight() + Theme.si(4), bh = Theme.si(12);
            g.setColor(Theme.PANEL_2);
            g.fillRoundRect(0, by, w, bh, 8, 8);
            double frac = Math.min(1, mass / (double) Math.max(1, capacity));
            g.setColor(frac > 0.9 ? Theme.WARN : Theme.ACCENT_2);
            g.fillRoundRect(0, by, (int) (w * frac), bh, 8, 8);
        }
    }

    private final class Row extends JComponent {
        private final Research.Node node;
        private final boolean on, owned, dim;
        private final String detail;
        private final boolean clickable;
        private boolean hover;

        Row(Research.Node n, boolean on, boolean owned, String detail, boolean dim) {
            this.node = n;
            this.on = on;
            this.owned = owned;
            this.detail = detail;
            this.dim = dim;
            this.clickable = Loadout.optional(progress, level).contains(n);
            setAlignmentX(LEFT_ALIGNMENT);
            int h = getFontMetrics(Theme.UI_BOLD).getHeight() + getFontMetrics(Theme.UI_SMALL).getHeight() + Theme.si(10);
            setPreferredSize(new Dimension(200, h));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, h));
            setToolTipText(n.description());
            if (clickable) {
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) { toggle(node); }

                    @Override
                    public void mouseEntered(MouseEvent e) { hover = true; repaint(); }

                    @Override
                    public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                });
            }
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            if (hover) {
                g.setColor(Theme.PANEL_2);
                g.fillRoundRect(0, 1, getWidth() - 1, getHeight() - 2, 8, 8);
            }
            java.awt.FontMetrics fb = g.getFontMetrics(Theme.UI_BOLD), fs = g.getFontMetrics(Theme.UI_SMALL);
            int line1 = Theme.si(5) + fb.getAscent(), line2 = line1 + fb.getDescent() + fs.getAscent();
            int box = Math.round(Theme.s(14f)), bx = Theme.si(4), byTop = line1 - fb.getAscent() / 2 - box / 2 - 1;
            Color boxColor = !owned ? Theme.BAD : !clickable ? Theme.TEXT_DIM : on ? Theme.ACCENT : Theme.BUTTON_BORDER;
            g.setColor(boxColor);
            g.drawRoundRect(bx, byTop, box, box, 4, 4);
            if (on) g.fillRoundRect(bx + 3, byTop + 3, box - 5, box - 5, 3, 3);
            int tx = bx + box + Theme.si(10);
            g.setFont(Theme.UI_BOLD);
            g.setColor(dim ? Theme.TEXT_DIM : !owned ? Theme.BAD : Theme.TEXT);
            g.drawString(node.name(), tx, line1);
            g.setFont(Theme.HUD.deriveFont(Theme.s(11f)));
            String kg = node.mass() + "kg";
            g.setColor(Theme.TEXT_DIM);
            g.drawString(kg, getWidth() - g.getFontMetrics().stringWidth(kg) - 4, line1);
            g.setFont(Theme.UI_SMALL);
            String d = detail;
            while (d.length() > 4 && fs.stringWidth(d) > getWidth() - tx - 4) d = d.substring(0, d.length() - 4) + "...";
            g.drawString(d, tx, line2);
        }
    }
}
