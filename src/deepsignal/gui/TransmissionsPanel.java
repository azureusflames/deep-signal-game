package deepsignal.gui;

import deepsignal.engine.Level;
import deepsignal.engine.Levels;
import deepsignal.engine.Progress;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;

/** Every transmission received so far, in order: the story of the deep signal. */
final class TransmissionsPanel extends JPanel {
    private final Progress progress;
    private final JPanel list = new JPanel();

    TransmissionsPanel(Progress progress) {
        super(new BorderLayout());
        this.progress = progress;
        setBackground(Theme.BG);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.setBorder(Theme.pad(18, 24, 10, 24));
        JLabel title = new JLabel("TRANSMISSIONS");
        title.setFont(Theme.HUD.deriveFont(Theme.s(20f)));
        title.setForeground(Theme.ACCENT_2);
        JLabel sub = new JLabel("Everything Capcom has told you so far. New messages arrive when you open and clear missions.");
        sub.setFont(Theme.UI);
        sub.setForeground(Theme.TEXT_DIM);
        head.add(title, BorderLayout.NORTH);
        head.add(sub, BorderLayout.SOUTH);
        add(head, BorderLayout.NORTH);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.setBackground(Theme.BG);
        list.setBorder(Theme.pad(6, 24, 24, 24));
        JScrollPane sp = new JScrollPane(list);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(Theme.BG);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        add(sp, BorderLayout.CENTER);
    }

    void refresh() {
        list.removeAll();
        int width = Theme.si(720);
        for (Level l : Levels.ALL) {
            if (!progress.storySeen(l) && !progress.cleared(l)) {
                list.add(message(l.id + ". " + l.name, "[ signal not yet received ]", Theme.TEXT_DIM, width, false));
                break;
            }
            list.add(message(l.id + ". " + l.name + "  -  CAPCOM to DS-" + (l.planet == Level.Planet.MARS ? "1" : "2"), l.intro,
                    new Color(0xbfe9ff), width, true));
            if (progress.cleared(l))
                list.add(message(l.id + ". " + l.name + "  -  after the mission", l.outro, new Color(0xbfe9ff), width, true));
        }
        list.add(Box.createVerticalGlue());
        list.revalidate();
        list.repaint();
    }

    private Component message(String head, String body, Color color, int width, boolean italic) {
        JPanel p = new JPanel(new BorderLayout(0, Theme.si(6)));
        p.setBackground(new Color(0x0b0f14));
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, Theme.si(3), 0, 0, Theme.ACCENT_2), Theme.pad(12, 16, 12, 16)));
        JLabel h = new JLabel(">> " + head);
        h.setFont(Theme.HUD.deriveFont(Theme.s(12f)));
        h.setForeground(Theme.ACCENT_2);
        JLabel b = new JLabel("<html><body style='width:" + width + "px'>" + (italic ? "<i>" : "") + body + (italic ? "</i>" : "") + "</body></html>");
        b.setFont(Theme.MONO);
        b.setForeground(color);
        p.add(h, BorderLayout.NORTH);
        p.add(b, BorderLayout.CENTER);
        p.setAlignmentX(LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height));
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setAlignmentX(LEFT_ALIGNMENT);
        wrap.setBorder(Theme.pad(0, 0, 10, 0));
        wrap.add(p);
        wrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, p.getPreferredSize().height + Theme.si(10)));
        return wrap;
    }
}
