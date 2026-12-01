package deepsignal.gui;

import deepsignal.engine.Economy;
import deepsignal.engine.Level;
import deepsignal.engine.Levels;
import deepsignal.engine.Loadout;
import deepsignal.engine.Progress;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

/** The campaign at a glance: mission cards by chapter, with details for the selected one. */
final class MissionsPanel extends JPanel {
    private final Progress progress;
    private final Consumer<Level> onOpen;
    private final JPanel list = new JPanel();
    private final JEditorPane detail = new JEditorPane("text/html", "");
    private final FlatButton open = new FlatButton("OPEN IN MISSION CONTROL", Theme.ACCENT);
    private final JLabel summary = new JLabel();
    private Level selected;

    MissionsPanel(Progress progress, Consumer<Level> onOpen) {
        super(new BorderLayout());
        this.progress = progress;
        this.onOpen = onOpen;
        setBackground(Theme.BG);

        JPanel left = new JPanel(new BorderLayout());
        left.setBackground(Theme.BG);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.setBorder(Theme.pad(18, 24, 8, 24));
        JLabel title = new JLabel("MISSIONS");
        title.setFont(Theme.HUD.deriveFont(Theme.s(20f)));
        title.setForeground(Theme.ACCENT);
        summary.setFont(Theme.UI);
        summary.setForeground(Theme.TEXT_DIM);
        head.add(title, BorderLayout.NORTH);
        head.add(summary, BorderLayout.SOUTH);
        left.add(head, BorderLayout.NORTH);

        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setBackground(Theme.BG);
        list.setBorder(Theme.pad(4, 24, 24, 24));
        JScrollPane sp = new JScrollPane(list);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(Theme.BG);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        left.add(sp, BorderLayout.CENTER);
        add(left, BorderLayout.CENTER);

        JPanel right = new JPanel(new BorderLayout());
        right.setBackground(Theme.PANEL);
        right.setPreferredSize(new Dimension(Theme.si(420), 400));
        right.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 1, 0, 0, Theme.BORDER), Theme.pad(20, 20, 20, 20)));
        detail.setEditable(false);
        detail.setOpaque(false);
        detail.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
        detail.setFont(Theme.UI);
        JScrollPane ds = new JScrollPane(detail);
        ds.setBorder(BorderFactory.createEmptyBorder());
        ds.setOpaque(false);
        ds.getViewport().setOpaque(false);
        right.add(ds, BorderLayout.CENTER);
        open.setPreferredSize(new Dimension(Theme.si(300), Theme.si(44)));
        open.addActionListener(e -> {
            if (selected != null && progress.unlocked(selected)) onOpen.accept(selected);
        });
        right.add(open, BorderLayout.SOUTH);
        add(right, BorderLayout.EAST);
    }

    /** Rebuild from current progress; select the given mission (or keep the selection). */
    void refresh(Level current) {
        if (current != null) selected = current;
        if (selected == null) selected = Levels.ALL.get(0);
        list.removeAll();
        String chapter = "";
        for (Level l : Levels.ALL) {
            if (!l.chapter().equals(chapter)) {
                chapter = l.chapter();
                list.add(Box.createVerticalStrut(Theme.si(chapter.equals("MARS") ? 4 : 18)));
                list.add(chapterHeader(l));
                list.add(Box.createVerticalStrut(Theme.si(8)));
            }
            list.add(new Card(l));
            list.add(Box.createVerticalStrut(Theme.si(8)));
        }
        list.add(Box.createVerticalGlue());
        int stars = progress.totalStars(), cleared = 0;
        for (Level l : Levels.ALL) if (progress.cleared(l)) cleared++;
        summary.setText(cleared + " of " + Levels.ALL.size() + " missions cleared   -   " + stars + " / " + Levels.ALL.size() * 3
                + " stars   -   " + progress.science() + " science");
        showDetail();
        list.revalidate();
        list.repaint();
    }

    private JComponent chapterHeader(Level l) {
        JLabel h = new JLabel(l.chapter() + (l.requiresStars > 0 ? "     needs " + l.requiresStars + " stars" : ""));
        h.setFont(Theme.UI_BOLD.deriveFont(Theme.s(12f)));
        h.setForeground(l.planet == Level.Planet.MARS ? Theme.ACCENT : Theme.ACCENT_2);
        h.setAlignmentX(LEFT_ALIGNMENT);
        return h;
    }

    private void showDetail() {
        detail.setText(Briefings.html(selected, progress));
        detail.setCaretPosition(0);
        boolean ok = progress.unlocked(selected);
        open.setEnabled(ok);
        open.setText(ok ? "OPEN IN MISSION CONTROL" : "LOCKED");
    }

    private final class Card extends JComponent {
        private final Level level;
        private boolean hover;

        Card(Level l) {
            this.level = l;
            setAlignmentX(LEFT_ALIGNMENT);
            int h = cardHeight();
            setPreferredSize(new Dimension(Theme.si(560), h));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, h));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setToolTipText(progress.unlocked(l) ? "Click to see details, double-click to open" : "Locked");
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    selected = level;
                    showDetail();
                    list.repaint();
                    if (e.getClickCount() == 2 && progress.unlocked(level)) onOpen.accept(level);
                }

                @Override
                public void mouseEntered(MouseEvent e) { hover = true; repaint(); }

                @Override
                public void mouseExited(MouseEvent e) { hover = false; repaint(); }
            });
        }

        /** Height from the fonts: padding + title line + gap + subtitle line. */
        private int cardHeight() {
            java.awt.FontMetrics ft = getFontMetrics(Theme.TITLE), fs = getFontMetrics(Theme.UI_SMALL);
            return Theme.si(12) * 2 + ft.getHeight() + Theme.si(4) + fs.getHeight();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            boolean open = progress.unlocked(level), cleared = progress.cleared(level), sel = level == selected;
            int w = getWidth() - 1, h = getHeight() - 1, arc = Theme.si(12), pad = Theme.si(12);
            Color fill = sel ? Theme.SELECTION : hover ? Theme.mix(Theme.PANEL_2, Color.WHITE, 0.04) : Theme.PANEL;
            g.setColor(fill);
            g.fillRoundRect(0, 0, w, h, arc, arc);
            g.setColor(level.planet == Level.Planet.MARS ? Theme.ACCENT : Theme.ACCENT_2);
            if (!open) g.setColor(Theme.alpha(g.getColor(), 80));
            g.fillRoundRect(0, 0, Theme.si(6), h, Theme.si(6), Theme.si(6));
            g.setColor(sel ? Theme.ACCENT : Theme.BORDER);
            g.setStroke(new BasicStroke(sel ? 2f : 1.2f));
            g.drawRoundRect(0, 0, w, h, arc, arc);

            java.awt.FontMetrics ft = g.getFontMetrics(Theme.TITLE), fs = g.getFontMetrics(Theme.UI_SMALL);
            int titleBase = pad + ft.getAscent();
            int subBase = titleBase + ft.getDescent() + Theme.si(4) + fs.getAscent();
            int titleMid = pad + ft.getHeight() / 2, subMid = subBase - fs.getAscent() / 2 + fs.getDescent() / 2;

            // mission number, centred vertically
            Font numFont = Theme.HUD.deriveFont(Theme.s(18f));
            java.awt.FontMetrics fn = g.getFontMetrics(numFont);
            int x = Theme.si(20);
            g.setFont(numFont);
            g.setColor(Theme.TEXT_DIM);
            g.drawString(String.valueOf(level.id), x, (h + fn.getAscent() - fn.getDescent()) / 2);
            x += fn.stringWidth("00") + Theme.si(16);

            // status chip, top right
            String chip;
            Color chipColor;
            if (!open) {
                chip = "LOCKED";
                chipColor = Theme.TEXT_DIM;
            } else if (cleared) {
                chip = "CLEARED";
                chipColor = Theme.GOOD;
            } else if (!Loadout.of(progress, level).missingFor(level).isEmpty()) {
                chip = "NEEDS R&D";
                chipColor = Theme.ACCENT;
            } else {
                chip = "READY";
                chipColor = Theme.WARN;
            }
            Font chipFont = Theme.UI_BOLD.deriveFont(Theme.s(10.5f));
            java.awt.FontMetrics fc = g.getFontMetrics(chipFont);
            int cw = fc.stringWidth(chip) + Theme.si(16), ch = fc.getHeight() + Theme.si(4);
            int cx = w - Theme.si(14) - cw, cy = titleMid - ch / 2;
            g.setColor(Theme.alpha(chipColor, 40));
            g.fillRoundRect(cx, cy, cw, ch, ch, ch);
            g.setColor(chipColor);
            g.drawRoundRect(cx, cy, cw, ch, ch, ch);
            g.setFont(chipFont);
            g.drawString(chip, cx + Theme.si(8), cy + (ch + fc.getAscent() - fc.getDescent()) / 2);

            // stars beside the chip; anomaly pips and best time on the second line
            float starR = Theme.s(7.5f);
            int starStep = Math.round(starR * 2.6f);
            int sx = cx - Theme.si(14) - starStep * 3 + starStep / 2;
            for (int k = 0; k < Progress.STARS.length; k++)
                Icons.star(g, sx + k * starStep, titleMid, starR, progress.star(level, Progress.STARS[k]), Theme.WARN);
            float dr = Theme.s(5f);
            int dStep = Math.round(dr * 2.4f);
            int ax = w - Theme.si(14) - dStep * (level.seeds.length - 1) - Math.round(dr);
            for (int k = 0; k < level.seeds.length; k++)
                Icons.diamond(g, ax + k * dStep, subMid, dr, progress.anomaly(level, level.seeds[k]), Theme.ANOMALY);
            int rightEdge = sx - starStep / 2 - Theme.si(16);
            if (cleared) {
                String best = "best " + Economy.fmt(progress.best(level, "ticks")) + " ticks";
                g.setFont(Theme.UI_SMALL);
                g.setColor(Theme.TEXT_DIM);
                int bx = ax - Math.round(dr) - Theme.si(12) - fs.stringWidth(best);
                g.drawString(best, bx, subBase);
                rightEdge = Math.min(rightEdge, bx - Theme.si(16));
            }

            // name and objective, truncated to fit what's left
            g.setFont(Theme.TITLE);
            g.setColor(open ? Theme.TEXT : Theme.TEXT_DIM);
            g.drawString(level.name, x, titleBase);
            if (!open) Icons.lock(g, x + ft.stringWidth(level.name) + Theme.si(10), titleMid - Theme.si(6), Theme.TEXT_DIM);
            g.setFont(Theme.UI_SMALL);
            g.setColor(Theme.TEXT_DIM);
            String sub = level.objectiveText;
            int maxSub = rightEdge - x;
            while (sub.length() > 6 && fs.stringWidth(sub) > maxSub) sub = sub.substring(0, sub.length() - 4) + "...";
            g.drawString(sub, x, subBase);
        }
    }
}
