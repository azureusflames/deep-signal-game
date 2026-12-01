package deepsignal.gui;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Window;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Consumer;

/** Pick a font family from everything installed, each shown in its own typeface. "" means automatic. */
final class FontPicker {
    private FontPicker() {}

    static final String AUTO = "";

    static void show(Window owner, String title, String current, List<String> prefs, int style, String sample,
                     Consumer<String> onPick) {
        JDialog d = new JDialog(owner, title, JDialog.ModalityType.APPLICATION_MODAL);
        JPanel root = new JPanel(new BorderLayout(0, Theme.si(10)));
        root.setBackground(Theme.PANEL);
        root.setBorder(Theme.pad(16, 16, 16, 16));

        JLabel head = new JLabel(title);
        head.setFont(Theme.TITLE);
        head.setForeground(Theme.ACCENT);
        JTextField search = new JTextField();
        search.setFont(Theme.UI);
        search.setBackground(Theme.PANEL_2);
        search.setForeground(Theme.TEXT);
        search.setCaretColor(Theme.ACCENT);
        search.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.BUTTON_BORDER), Theme.pad(6, 8, 6, 8)));
        search.setToolTipText("Type to filter");
        JPanel top = new JPanel(new BorderLayout(0, Theme.si(8)));
        top.setOpaque(false);
        top.add(head, BorderLayout.NORTH);
        top.add(search, BorderLayout.SOUTH);
        root.add(top, BorderLayout.NORTH);

        DefaultListModel<String> model = new DefaultListModel<>();
        JList<String> list = new JList<>(model);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setBackground(Theme.PANEL);
        String autoLabel = "Automatic: " + String.join(" > ", prefs);
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean f) {
                String fam = (String) v;
                JLabel c = (JLabel) super.getListCellRendererComponent(l, "", i, sel, false);
                if (fam.equals(AUTO)) {
                    c.setText(autoLabel);
                    c.setFont(Theme.UI_BOLD);
                } else {
                    c.setText(fam + "    " + sample);
                    c.setFont(new Font(fam, style, Math.round(Theme.s(14f))));
                }
                c.setForeground(fam.equals(current) ? Theme.ACCENT : Theme.TEXT);
                c.setBackground(sel ? Theme.SELECTION : Theme.PANEL);
                c.setBorder(Theme.pad(6, 10, 6, 10));
                return c;
            }
        });
        Runnable filter = () -> {
            String q = search.getText().trim().toLowerCase();
            model.clear();
            if (q.isEmpty()) model.addElement(AUTO);
            for (String fam : Theme.installedFamilies()) if (fam.toLowerCase().contains(q)) model.addElement(fam);
            int at = model.indexOf(current);
            list.setSelectedIndex(at >= 0 ? at : 0);
            list.ensureIndexIsVisible(list.getSelectedIndex());
        };
        filter.run();
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filter.run(); }
            public void removeUpdate(DocumentEvent e) { filter.run(); }
            public void changedUpdate(DocumentEvent e) { filter.run(); }
        });
        JScrollPane sp = new JScrollPane(list);
        sp.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        sp.getVerticalScrollBar().setUnitIncrement(20);
        root.add(sp, BorderLayout.CENTER);

        Runnable choose = () -> {
            String v = list.getSelectedValue();
            if (v == null) return;
            d.dispose();
            onPick.accept(v);
        };
        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) choose.run();
            }
        });
        search.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int n = model.getSize();
                if (n == 0) return;
                if (e.getKeyCode() == KeyEvent.VK_DOWN) list.setSelectedIndex(Math.min(n - 1, list.getSelectedIndex() + 1));
                else if (e.getKeyCode() == KeyEvent.VK_UP) list.setSelectedIndex(Math.max(0, list.getSelectedIndex() - 1));
                else if (e.getKeyCode() == KeyEvent.VK_ENTER) choose.run();
                else return;
                list.ensureIndexIsVisible(list.getSelectedIndex());
                e.consume();
            }
        });

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, Theme.si(8), 0));
        buttons.setOpaque(false);
        FlatButton cancel = new FlatButton("Cancel", Theme.BUTTON);
        FlatButton use = new FlatButton("Use this font", Theme.ACCENT);
        cancel.addActionListener(e -> d.dispose());
        use.addActionListener(e -> choose.run());
        buttons.add(cancel);
        buttons.add(use);
        root.add(buttons, BorderLayout.SOUTH);

        d.getRootPane().registerKeyboardAction(e -> d.dispose(), KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.setContentPane(root);
        d.setSize(new Dimension(Theme.si(620), Theme.si(560)));
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
    }
}
