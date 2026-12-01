package deepsignal.gui;

import javax.swing.JButton;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * A tab: unselected tabs look like raised buttons, the selected one is filled with an accent
 * underline. An optional dot marks "something new here".
 */
class TabButton extends JButton {
    private boolean selected, dot;

    TabButton(String text, Font font) {
        super(text);
        setFont(font);
        setFocusPainted(false);
        setBorderPainted(false);
        setContentAreaFilled(false);
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    void setSelectedTab(boolean s) {
        selected = s;
        repaint();
    }

    void setDot(boolean d) {
        if (dot != d) {
            dot = d;
            repaint();
        }
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(getText()) + Theme.si(26), Math.max(Theme.si(30), fm.getHeight() + Theme.si(12)));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight(), arc = Theme.si(9);
        boolean hover = getModel().isRollover();
        Color fill = selected ? Theme.mix(Theme.BUTTON, Theme.ACCENT, 0.22)
                : hover ? Theme.mix(Theme.BUTTON, Color.WHITE, 0.10) : Theme.BUTTON;
        g.setColor(fill);
        g.fillRoundRect(0, 0, w - 1, h - 1, arc, arc);
        g.setColor(selected ? Theme.ACCENT : hover ? Theme.mix(Theme.BUTTON_BORDER, Color.WHITE, 0.3) : Theme.BUTTON_BORDER);
        g.setStroke(new BasicStroke(selected ? 1.6f : 1.2f));
        g.drawRoundRect(0, 0, w - 1, h - 1, arc, arc);
        if (selected) g.fillRoundRect(Theme.si(8), h - Theme.si(4), w - Theme.si(16), Theme.si(3), 3, 3);
        g.setFont(getFont());
        FontMetrics fm = g.getFontMetrics();
        g.setColor(selected ? Theme.TEXT : Theme.mix(Theme.TEXT_DIM, Theme.TEXT, hover ? 0.7 : 0.35));
        g.drawString(getText(), (w - fm.stringWidth(getText())) / 2, (h + fm.getAscent() - fm.getDescent()) / 2 - (selected ? 1 : 0));
        if (dot) {
            g.setColor(Theme.ACCENT);
            int r = Theme.si(8);
            g.fillOval(w - r - Theme.si(4), Theme.si(4), r, r);
        }
        g.dispose();
    }
}
