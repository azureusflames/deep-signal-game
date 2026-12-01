package deepsignal.gui;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

/** "INCOMING TRANSMISSION": story text typed out like a teletype. Click or press a key to finish. */
final class TransmissionDialog {
    private TransmissionDialog() {}

    static void show(Window owner, String from, String text) {
        if (owner == null || text == null || text.isBlank()) return;
        JDialog d = new JDialog(owner, "Incoming transmission", JDialog.ModalityType.APPLICATION_MODAL);
        d.setUndecorated(true);
        Screen screen = new Screen(from, text);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(new Color(0x0b0f14));
        root.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.ACCENT_2, 2), Theme.pad(18, 22, 16, 22)));
        root.add(screen, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        buttons.setOpaque(false);
        FlatButton ok = new FlatButton("Acknowledge", Theme.ACCENT_2.darker().darker());
        ok.addActionListener(e -> {
            if (!screen.done()) screen.finish();
            else d.dispose();
        });
        buttons.add(ok);
        root.add(buttons, BorderLayout.SOUTH);
        d.getRootPane().setDefaultButton(ok);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.setContentPane(root);
        d.setSize(620, 300);
        d.setLocationRelativeTo(owner);
        SoundFx.play(SoundFx.Sfx.UPLOAD);
        d.setVisible(true);
    }

    private static final class Screen extends JComponent {
        private final String from, text;
        private int shown;
        private final Timer timer;

        Screen(String from, String text) {
            this.from = from;
            this.text = text;
            setPreferredSize(new Dimension(560, 220));
            timer = new Timer(18, e -> {
                shown = Math.min(text.length(), shown + 2);
                if (shown % 12 == 0) SoundFx.play(SoundFx.Sfx.BLIP);
                repaint();
                if (shown >= text.length()) ((Timer) e.getSource()).stop();
            });
            timer.start();
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) { finish(); }
            });
        }

        boolean done() { return shown >= text.length(); }

        void finish() {
            shown = text.length();
            timer.stop();
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean blink = (System.currentTimeMillis() / 400) % 2 == 0;
            g.setFont(Theme.HUD.deriveFont(Theme.s(13f)));
            g.setColor(Theme.ACCENT_2);
            g.drawString((blink ? ">> " : "   ") + "INCOMING TRANSMISSION", 0, 16);
            g.setFont(Theme.UI_SMALL);
            g.setColor(Theme.TEXT_DIM);
            g.drawString(from, 0, 36);
            g.setFont(Theme.MONO.deriveFont(Theme.s(14f)));
            g.setColor(new Color(0xbfe9ff));
            FontMetrics fm = g.getFontMetrics();
            List<String> lines = wrap(text.substring(0, shown), fm, getWidth());
            int y = 66;
            for (String l : lines) {
                g.drawString(l, 0, y);
                y += fm.getHeight() + 2;
            }
            if (!done() || blink) {
                String last = lines.isEmpty() ? "" : lines.get(lines.size() - 1);
                g.fillRect(fm.stringWidth(last) + 2, y - fm.getHeight() - 2 - fm.getAscent() + 4, 8, fm.getAscent());
            }
        }

        private static List<String> wrap(String s, FontMetrics fm, int width) {
            List<String> out = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String w : s.split(" ", -1)) {
                if (line.length() > 0 && fm.stringWidth(line + " " + w) > width) {
                    out.add(line.toString());
                    line.setLength(0);
                }
                if (line.length() > 0) line.append(' ');
                line.append(w);
            }
            out.add(line.toString());
            return out;
        }
    }
}
