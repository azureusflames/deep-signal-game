package deepsignal.gui;

import javax.swing.JButton;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * A rounded button that always looks like a button: solid fill, visible border, a slight top
 * highlight, and a clear hover/pressed state. Pass {@link Theme#BUTTON} for secondary buttons
 * and an accent colour for primary ones.
 */
class FlatButton extends JButton {
    private final Color base;

    FlatButton(String text, Color base) {
        super(text);
        this.base = base;
        setFont(Theme.UI_BOLD);
        setForeground(isLight(base) ? new Color(0x14161c) : Theme.TEXT);
        setFocusPainted(false);
        setBorderPainted(false);
        setContentAreaFilled(false);
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private static boolean isLight(Color c) {
        return (c.getRed() * 299 + c.getGreen() * 587 + c.getBlue() * 114) / 1000 > 150;
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(getText()) + Theme.si(28), Math.max(Theme.si(30), fm.getHeight() + Theme.si(12)));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight(), arc = Theme.si(10);
        Color fill = !isEnabled() ? Theme.mix(Theme.PANEL_2, Theme.BG, 0.3)
                : getModel().isPressed() ? Theme.mix(base, Color.BLACK, 0.25)
                : getModel().isRollover() ? Theme.mix(base, Color.WHITE, 0.14) : base;
        g.setPaint(new GradientPaint(0, 0, Theme.mix(fill, Color.WHITE, isEnabled() ? 0.07 : 0), 0, h, fill));
        g.fillRoundRect(0, 0, w - 1, h - 1, arc, arc);
        Color border = !isEnabled() ? Theme.BORDER
                : getModel().isRollover() ? Theme.mix(base, Color.WHITE, 0.45)
                : base == Theme.BUTTON ? Theme.BUTTON_BORDER : Theme.mix(base, Color.WHITE, 0.25);
        g.setColor(border);
        g.setStroke(new BasicStroke(1.2f));
        g.drawRoundRect(0, 0, w - 1, h - 1, arc, arc);
        g.setFont(getFont());
        FontMetrics fm = g.getFontMetrics();
        g.setColor(isEnabled() ? getForeground() : Theme.TEXT_DIM);
        g.drawString(getText(), (w - fm.stringWidth(getText())) / 2, (h + fm.getAscent() - fm.getDescent()) / 2);
        g.dispose();
    }
}
