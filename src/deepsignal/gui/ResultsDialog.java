package deepsignal.gui;

import deepsignal.engine.Economy;
import deepsignal.engine.Level;
import deepsignal.engine.Result;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.List;

/** "Mission complete" card: scores, personal bests, and the science you earned. */
final class ResultsDialog {
    private ResultsDialog() {}

    static void show(Window owner, Level level, List<Result> results, Economy.Payout pay, Level next, boolean nextOpen,
                     Runnable goNext, Runnable openLab) {
        JDialog d = new JDialog(owner, "Mission complete", JDialog.ModalityType.APPLICATION_MODAL);
        d.setUndecorated(true);
        JPanel root = new JPanel();
        root.setLayout(new BoxLayout(root, BoxLayout.Y_AXIS));
        root.setBackground(Theme.PANEL);
        root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.GOOD, 2), Theme.pad(22, 28, 20, 28)));

        root.add(label("MISSION COMPLETE", Theme.HUD.deriveFont(Theme.s(22f)), Theme.GOOD));
        root.add(label("Mission " + level.id + ": " + level.name, Theme.UI, Theme.TEXT_DIM));
        root.add(Box.createVerticalStrut(10));
        root.add(new StarRow(level, pay));
        root.add(Box.createVerticalStrut(10));
        for (Result r : results)
            root.add(label(String.format("Site #%d   %d ticks   %.1f energy", r.seed(), r.ticks(), r.energyUsed()),
                    Theme.MONO_SMALL, Theme.TEXT));
        root.add(Box.createVerticalStrut(14));

        JPanel grid = new JPanel(new GridLayout(1, 3, 12, 0));
        grid.setOpaque(false);
        grid.setAlignmentX(Component.LEFT_ALIGNMENT);
        String[] names = {"TICKS", "ENERGY", "LINES"};
        for (int i = 0; i < 3; i++) grid.add(scoreCard(names[i], pay.values()[i], pay.bests()[i], pay.records()[i]));
        root.add(grid);

        // science earned
        root.add(Box.createVerticalStrut(16));
        JPanel sci = new JPanel();
        sci.setLayout(new BoxLayout(sci, BoxLayout.Y_AXIS));
        sci.setBackground(new Color(0x16222c));
        sci.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.alpha(Theme.SCIENCE, 90)), Theme.pad(10, 14, 10, 14)));
        sci.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (pay.items().isEmpty()) {
            sci.add(label("No new science this run.", Theme.UI_BOLD, Theme.TEXT_DIM));
            sci.add(label("Beat a personal best, or find an anomaly (%) at a site you haven't sampled.", Theme.UI_SMALL, Theme.TEXT_DIM));
        } else {
            for (Economy.Item it : pay.items())
                sci.add(label(String.format("+%-4d  %s", it.science(), it.label()), Theme.MONO_SMALL, Theme.SCIENCE));
            sci.add(Box.createVerticalStrut(6));
            sci.add(label("+" + pay.total() + " SCIENCE", Theme.HUD.deriveFont(Theme.s(15f)), Theme.TEXT));
        }
        sci.setMaximumSize(new Dimension(Integer.MAX_VALUE, sci.getPreferredSize().height));
        root.add(sci);

        if (pay.firstClear() && !level.outro.isBlank()) {
            root.add(Box.createVerticalStrut(14));
            root.add(label(">> TRANSMISSION FROM CAPCOM", Theme.HUD.deriveFont(Theme.s(12f)), Theme.ACCENT_2));
            JLabel story = new JLabel("<html><body style='width:" + Theme.si(430) + "px; color:#bfe9ff'><i>" + level.outro + "</i></body></html>");
            story.setFont(Theme.UI);
            story.setAlignmentX(Component.LEFT_ALIGNMENT);
            root.add(story);
        }
        if (pay.firstClear() && next != null) {
            root.add(Box.createVerticalStrut(12));
            root.add(label(nextOpen ? "Mission " + next.id + " unlocked: " + next.name
                    : next.name + " needs " + next.requiresStars + " stars. Earn more by beating the speed and elegance targets.",
                    Theme.UI_BOLD, nextOpen ? Theme.ACCENT_2 : Theme.WARN));
        }
        root.add(Box.createVerticalStrut(18));
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        buttons.setAlignmentX(Component.LEFT_ALIGNMENT);
        FlatButton lab = new FlatButton("R&D Lab", Theme.BUTTON);
        lab.addActionListener(e -> {
            d.dispose();
            openLab.run();
        });
        FlatButton stay = new FlatButton("Keep optimizing", Theme.BUTTON);
        stay.addActionListener(e -> d.dispose());
        buttons.add(lab);
        buttons.add(stay);
        if (next != null && nextOpen) {
            FlatButton go = new FlatButton("Next mission  >", Theme.ACCENT);
            go.addActionListener(e -> {
                d.dispose();
                goNext.run();
            });
            buttons.add(go);
            d.getRootPane().setDefaultButton(go);
        }
        root.add(buttons);

        d.getRootPane().registerKeyboardAction(e -> d.dispose(), KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.setContentPane(root);
        d.pack();
        d.setMinimumSize(new Dimension(500, d.getHeight()));
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
    }

    /** Three big stars: clear, speed, elegance, with the targets. New ones glow. */
    private static final class StarRow extends JComponent {
        private final Level level;
        private final Economy.Payout pay;

        StarRow(Level level, Economy.Payout pay) {
            this.level = level;
            this.pay = pay;
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setPreferredSize(new Dimension(460, 62));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
        }

        @Override
        protected void paintComponent(java.awt.Graphics g0) {
            java.awt.Graphics2D g = (java.awt.Graphics2D) g0;
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            String[] names = {"CLEAR", "SPEED", "ELEGANCE"};
            String[] subs = {"all sites", "<= " + level.parTicks + " ticks", "<= " + level.parLines + " lines"};
            for (int k = 0; k < 3; k++) {
                int x = 20 + k * 150;
                boolean got = pay.stars()[k], fresh = pay.newStars()[k];
                if (fresh) {
                    g.setColor(Theme.alpha(Theme.WARN, 60));
                    g.fillOval(x - 18, 4, 36, 36);
                }
                Icons.star(g, x, 22, 15, got, Theme.WARN);
                g.setFont(Theme.UI_BOLD.deriveFont(Theme.s(11f)));
                g.setColor(got ? Theme.WARN : Theme.TEXT_DIM);
                g.drawString(names[k] + (fresh ? "  NEW" : ""), x + 24, 20);
                g.setFont(Theme.UI_SMALL);
                g.setColor(Theme.TEXT_DIM);
                g.drawString(subs[k], x + 24, 36);
            }
        }
    }

    private static JPanel scoreCard(String name, double value, double best, boolean record) {
        JPanel c = new JPanel(new BorderLayout());
        c.setBackground(Theme.PANEL_2);
        c.setBorder(Theme.pad(10, 12, 10, 12));
        boolean beat = record && !Double.isNaN(best);
        c.add(label(name, Theme.UI_BOLD.deriveFont(Theme.s(11f)), Theme.TEXT_DIM), BorderLayout.NORTH);
        c.add(label(Economy.fmt(value), Theme.HUD.deriveFont(Theme.s(24f)), beat ? Theme.WARN : Theme.TEXT), BorderLayout.CENTER);
        String sub = Double.isNaN(best) ? "first clear" : beat ? "NEW BEST (was " + Economy.fmt(best) + ")" : "best " + Economy.fmt(best);
        c.add(label(sub, Theme.UI_SMALL, beat ? Theme.WARN : Theme.TEXT_DIM), BorderLayout.SOUTH);
        return c;
    }

    private static JLabel label(String text, java.awt.Font f, Color c) {
        JLabel l = new JLabel(text);
        l.setFont(f);
        l.setForeground(c);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }
}
