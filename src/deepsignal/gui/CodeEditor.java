package deepsignal.gui;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.AbstractDocument;
import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;
import javax.swing.undo.UndoManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The in-game Java editor. */
final class CodeEditor extends JPanel {

    private static final Set<String> KEYWORDS = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "continue",
            "default", "do", "double", "else", "enum", "extends", "final", "finally", "float", "for", "if",
            "implements", "import", "instanceof", "int", "interface", "long", "new", "null", "package", "private",
            "protected", "public", "record", "return", "short", "static", "super", "switch", "this", "throw",
            "throws", "true", "false", "try", "var", "void", "volatile", "while", "yield");
    private static final Set<String> API_NAMES = new HashSet<>();
    private static final Set<String> CONSTANTS = new HashSet<>();

    static {
        for (ApiDocs.Entry e : ApiDocs.PROBE) API_NAMES.add(e.name());
        CONSTANTS.addAll(ApiDocs.DIRECTION);
        CONSTANTS.addAll(ApiDocs.TILE);
    }

    private final Area area = new Area();
    private final Gutter gutter = new Gutter();
    private final UndoManager undo = new UndoManager();
    private final Timer restyle;
    private final Completion completion = new Completion();

    private Path file;
    private long loadedMtime;
    private boolean dirty, loading;
    private int execLine = -1;
    private final Map<Integer, String> errors = new HashMap<>();
    private Set<String> features = Set.of();
    private Runnable onRun = () -> {}, onDirtyChange = () -> {};

    CodeEditor() {
        super(new BorderLayout());
        area.setFont(Theme.MONO);
        area.setBackground(Theme.CODE_BG);
        area.setForeground(Theme.CODE_TEXT);
        area.setCaretColor(Theme.ACCENT);
        area.setSelectionColor(new Color(0x2f4a6d));
        area.setSelectedTextColor(null);
        area.setBorder(Theme.pad(6, 8, 6, 8));

        JPanel noWrap = new JPanel(new BorderLayout());
        noWrap.setBackground(Theme.CODE_BG);
        noWrap.add(area, BorderLayout.CENTER);
        JScrollPane scroll = new JScrollPane(noWrap);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setRowHeaderView(gutter);
        scroll.getViewport().setBackground(Theme.CODE_BG);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        add(scroll, BorderLayout.CENTER);

        restyle = new Timer(120, e -> highlight());
        restyle.setRepeats(false);

        area.getDocument().addUndoableEditListener(e -> {
            if (e.getEdit() instanceof AbstractDocument.DefaultDocumentEvent de
                    && de.getType() == DocumentEvent.EventType.CHANGE) return;   // styling, not typing
            undo.addEdit(e.getEdit());
        });
        area.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { changed(); }
            public void removeUpdate(DocumentEvent e) { changed(); }
            public void changedUpdate(DocumentEvent e) {}
        });
        area.addCaretListener(e -> area.repaint());
        installKeys();
    }

    // ------------------------------------------------------------------ public API

    void onRun(Runnable r) { onRun = r; }

    void onDirtyChange(Runnable r) { onDirtyChange = r; }

    void setFeatures(Set<String> f) { features = f; }

    Path file() { return file; }

    boolean isDirty() { return dirty; }

    void load(Path p) throws IOException {
        file = p;
        loading = true;
        area.setText(Files.readString(p, StandardCharsets.UTF_8));
        loading = false;
        loadedMtime = Files.getLastModifiedTime(p).toMillis();
        undo.discardAllEdits();
        area.setCaretPosition(0);
        errors.clear();
        execLine = -1;
        setDirty(false);
        highlight();
    }

    void save() throws IOException {
        if (file == null) return;
        Files.writeString(file, area.getText(), StandardCharsets.UTF_8);
        loadedMtime = Files.getLastModifiedTime(file).toMillis();
        setDirty(false);
    }

    /** Reloads the file if it was changed by an external editor and has no unsaved edits here. */
    boolean reloadIfChangedOnDisk() throws IOException {
        if (file == null || dirty || !Files.exists(file)) return false;
        if (Files.getLastModifiedTime(file).toMillis() == loadedMtime) return false;
        int caret = area.getCaretPosition();
        load(file);
        area.setCaretPosition(Math.min(caret, area.getDocument().getLength()));
        return true;
    }

    List<String> lines() { return List.of(area.getText().split("\n", -1)); }

    /** Highlights the line being executed in the replay (1-based, -1 to clear). */
    void setExecLine(int line) {
        if (line == execLine) return;
        execLine = line;
        if (line > 0) scrollToLine(line);
        area.repaint();
        gutter.repaint();
    }

    void setErrors(Map<Integer, String> lineErrors) {
        errors.clear();
        errors.putAll(lineErrors);
        if (!errors.isEmpty()) scrollToLine(errors.keySet().stream().min(Integer::compare).orElse(1));
        area.repaint();
        gutter.repaint();
    }

    void clearMarks() {
        errors.clear();
        execLine = -1;
        area.repaint();
        gutter.repaint();
    }

    void focusEditor() { area.requestFocusInWindow(); }

    /** Inserts a manual entry at the caret: "probe." + snippet, with the cursor at '|'. */
    void insertSnippet(String snippet) {
        String before = lineTextBeforeCaret();
        String text = (before.endsWith(".") ? "" : "probe.") + snippet;
        int cursor = text.indexOf('|');
        text = text.replace("|", "");
        int start = area.getSelectionStart();
        area.replaceSelection(text);
        area.setCaretPosition(start + (cursor >= 0 ? cursor : text.length()));
        area.requestFocusInWindow();
    }

    // ------------------------------------------------------------------ internals

    private void changed() {
        if (!loading) {
            setDirty(true);
            if (!errors.isEmpty()) {   // the code changed, so old error markers may be wrong
                errors.clear();
                gutter.repaint();
            }
        }
        restyle.restart();
        gutter.revalidate();
        gutter.repaint();
        if (completion.isVisible()) SwingUtilities.invokeLater(completion::refresh);
    }

    private void setDirty(boolean d) {
        if (dirty != d) {
            dirty = d;
            onDirtyChange.run();
        }
    }

    private void scrollToLine(int line) {
        Element root = area.getDocument().getDefaultRootElement();
        if (line < 1 || line > root.getElementCount()) return;
        try {
            Rectangle2D r = area.modelToView2D(root.getElement(line - 1).getStartOffset());
            if (r == null) return;
            Rectangle visible = area.getVisibleRect();
            if (r.getY() < visible.y || r.getMaxY() > visible.y + visible.height) {
                int y = (int) Math.max(0, r.getY() - visible.height / 3.0);
                area.scrollRectToVisible(new Rectangle(0, y, 1, visible.height));
            }
        } catch (BadLocationException ignored) {
            // line vanished while scrolling
        }
    }

    private int lineHeight() { return area.getFontMetrics(area.getFont()).getHeight(); }

    /** Y of the top of a 1-based line, or -1. */
    private int lineY(int line) {
        Element root = area.getDocument().getDefaultRootElement();
        if (line < 1 || line > root.getElementCount()) return -1;
        try {
            Rectangle2D r = area.modelToView2D(root.getElement(line - 1).getStartOffset());
            return r == null ? -1 : (int) r.getY();
        } catch (BadLocationException e) {
            return -1;
        }
    }

    private int lineAt(int y) {
        int off = area.viewToModel2D(new Point(0, y));
        return area.getDocument().getDefaultRootElement().getElementIndex(off) + 1;
    }

    // ------------------------------------------------------------------ syntax highlighting

    private static final Pattern TOKENS = Pattern.compile(
            "(//[^\\n]*)|(/\\*[\\s\\S]*?(?:\\*/|$))|(\"(?:\\\\.|[^\"\\\\\\n])*\"?)|('(?:\\\\.|[^'\\\\\\n])*'?)"
                    + "|(\\b\\d+(?:\\.\\d+)?[dDfFlL]?\\b)|(\\b[A-Za-z_][A-Za-z0-9_]*\\b)");

    private void highlight() {
        StyledDocument doc = area.getStyledDocument();
        String text;
        try {
            text = doc.getText(0, doc.getLength());
        } catch (BadLocationException e) {
            return;
        }
        doc.setCharacterAttributes(0, text.length(), style(Theme.CODE_TEXT, false, false), true);
        Matcher m = TOKENS.matcher(text);
        while (m.find()) {
            SimpleAttributeSet s = null;
            if (m.group(1) != null || m.group(2) != null) s = style(Theme.CODE_COMMENT, false, true);
            else if (m.group(3) != null || m.group(4) != null) s = style(Theme.CODE_STRING, false, false);
            else if (m.group(5) != null) s = style(Theme.CODE_NUMBER, false, false);
            else if (m.group(6) != null) {
                String w = m.group(6);
                boolean afterDot = m.start() > 0 && text.charAt(m.start() - 1) == '.';
                if (KEYWORDS.contains(w)) s = style(Theme.CODE_KEYWORD, true, false);
                else if (afterDot && API_NAMES.contains(w)) s = style(Theme.CODE_API, false, false);
                else if (CONSTANTS.contains(w) && afterDot) s = style(Theme.CODE_CONST, false, false);
                else if (Character.isUpperCase(w.charAt(0))) s = style(Theme.CODE_TYPE, false, false);
            }
            if (s != null) doc.setCharacterAttributes(m.start(), m.end() - m.start(), s, true);
        }
    }

    private static SimpleAttributeSet style(Color c, boolean bold, boolean italic) {
        SimpleAttributeSet s = new SimpleAttributeSet();
        StyleConstants.setForeground(s, c);
        StyleConstants.setBold(s, bold);
        StyleConstants.setItalic(s, italic);
        return s;
    }

    // ------------------------------------------------------------------ keys

    private void installKeys() {
        bind("ctrl S", () -> {
            try {
                save();
            } catch (IOException ex) {
                ex.printStackTrace();
            }
        });
        bind("ctrl ENTER", () -> onRun.run());
        bind("ctrl Z", () -> {
            try {
                if (undo.canUndo()) undo.undo();
            } catch (CannotUndoException ignored) {
                // nothing to undo
            }
        });
        Runnable redo = () -> {
            try {
                if (undo.canRedo()) undo.redo();
            } catch (CannotRedoException ignored) {
                // nothing to redo
            }
        };
        bind("ctrl Y", redo);
        bind("ctrl shift Z", redo);
        bind("ctrl SPACE", completion::showAtCaret);
        bind("ctrl SLASH", this::toggleComment);
        bind("TAB", () -> {
            if (completion.isVisible()) completion.accept();
            else indentSelection(true);
        });
        bind("shift TAB", () -> indentSelection(false));
        bind("ENTER", () -> {
            if (completion.isVisible()) completion.accept();
            else newlineWithIndent();
        });

        area.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (!completion.isVisible()) return;
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_UP -> { completion.move(-1); e.consume(); }
                    case KeyEvent.VK_DOWN -> { completion.move(1); e.consume(); }
                    case KeyEvent.VK_ESCAPE -> { completion.hide(); e.consume(); }
                    default -> { }
                }
            }

            @Override
            public void keyTyped(KeyEvent e) {
                char c = e.getKeyChar();
                if (c == '.' && (e.getModifiersEx() & InputEvent.CTRL_DOWN_MASK) == 0)
                    SwingUtilities.invokeLater(completion::showIfContext);
                if (c == '}') SwingUtilities.invokeLater(CodeEditor.this::dedentClosingBrace);
            }
        });
    }

    private void bind(String key, Runnable r) {
        String id = "ds-" + key;
        area.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key), id);
        area.getActionMap().put(id, new AbstractAction() {
            public void actionPerformed(ActionEvent e) { r.run(); }
        });
    }

    private String lineTextBeforeCaret() {
        try {
            int caret = area.getCaretPosition();
            Element line = area.getDocument().getDefaultRootElement().getElement(
                    area.getDocument().getDefaultRootElement().getElementIndex(caret));
            return area.getDocument().getText(line.getStartOffset(), caret - line.getStartOffset());
        } catch (BadLocationException e) {
            return "";
        }
    }

    private void newlineWithIndent() {
        String before = lineTextBeforeCaret();
        String indent = before.replaceAll("^(\\s*).*$", "$1");
        if (before.trim().endsWith("{")) indent += "    ";
        area.replaceSelection("\n" + indent);
    }

    private void dedentClosingBrace() {
        String before = lineTextBeforeCaret();
        if (!before.trim().equals("}") || !before.startsWith("    ")) return;
        try {
            int caret = area.getCaretPosition();
            area.getDocument().remove(caret - before.length(), 4);
        } catch (BadLocationException ignored) {
            // leave as typed
        }
    }

    private void indentSelection(boolean in) {
        int s = area.getSelectionStart(), e = area.getSelectionEnd();
        Element root = area.getDocument().getDefaultRootElement();
        int first = root.getElementIndex(s), last = root.getElementIndex(e);
        if (in && first == last) {
            area.replaceSelection("    ");
            return;
        }
        try {
            for (int i = last; i >= first; i--) {
                int start = root.getElement(i).getStartOffset();
                if (in) area.getDocument().insertString(start, "    ", null);
                else {
                    String head = area.getDocument().getText(start, Math.min(4, area.getDocument().getLength() - start));
                    int n = 0;
                    while (n < head.length() && head.charAt(n) == ' ') n++;
                    if (n > 0) area.getDocument().remove(start, n);
                }
            }
        } catch (BadLocationException ignored) {
            // selection changed underneath us
        }
    }

    private void toggleComment() {
        Element root = area.getDocument().getDefaultRootElement();
        int first = root.getElementIndex(area.getSelectionStart()), last = root.getElementIndex(area.getSelectionEnd());
        try {
            boolean allCommented = true;
            for (int i = first; i <= last; i++) {
                Element l = root.getElement(i);
                String t = area.getDocument().getText(l.getStartOffset(), l.getEndOffset() - l.getStartOffset());
                if (!t.trim().isEmpty() && !t.trim().startsWith("//")) allCommented = false;
            }
            for (int i = last; i >= first; i--) {
                Element l = root.getElement(i);
                String t = area.getDocument().getText(l.getStartOffset(), l.getEndOffset() - l.getStartOffset());
                int indent = t.length() - t.stripLeading().length();
                if (allCommented) {
                    int at = t.indexOf("//");
                    if (at >= 0) area.getDocument().remove(l.getStartOffset() + at, t.startsWith("// ", at) ? 3 : 2);
                } else if (!t.trim().isEmpty()) {
                    area.getDocument().insertString(l.getStartOffset() + indent, "// ", null);
                }
            }
        } catch (BadLocationException ignored) {
            // selection changed underneath us
        }
    }

    // ------------------------------------------------------------------ text area with line backgrounds

    private final class Area extends JTextPane {
        Area() { setOpaque(false); }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
            int h = lineHeight();
            int caretLine = getDocument().getDefaultRootElement().getElementIndex(getCaretPosition()) + 1;
            paintLine(g, caretLine, Theme.CODE_CURRENT_LINE, h);
            for (int l : errors.keySet()) paintLine(g, l, Theme.alpha(Theme.BAD, 45), h);
            if (execLine > 0) {
                paintLine(g, execLine, Theme.alpha(Theme.GOOD, 50), h);
                int y = lineY(execLine);
                if (y >= 0) {
                    g.setColor(Theme.GOOD);
                    g.fillRect(0, y, 3, h);
                }
            }
            super.paintComponent(g);
            g.setColor(Theme.BAD);
            for (int l : errors.keySet()) {     // squiggle under error lines
                int y = lineY(l);
                if (y < 0) continue;
                int base = y + h - 2;
                for (int x = 8; x < Math.min(getWidth(), 600); x += 4) g.drawLine(x, base, x + 2, base + ((x / 4) % 2 == 0 ? 2 : -0));
            }
        }

        private void paintLine(Graphics2D g, int line, Color c, int h) {
            int y = lineY(line);
            if (y < 0) return;
            g.setColor(c);
            g.fillRect(0, y, getWidth(), h);
        }
    }

    // ------------------------------------------------------------------ gutter

    private final class Gutter extends JComponent {
        Gutter() {
            setToolTipText("");
            setFont(Theme.MONO.deriveFont(Theme.MONO.getSize2D() * 0.85f));   // follows the code size, not the interface
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    int line = lineAt(e.getY());
                    Element el = area.getDocument().getDefaultRootElement().getElement(line - 1);
                    if (el != null) {
                        area.setCaretPosition(el.getStartOffset());
                        area.requestFocusInWindow();
                    }
                }
            });
        }

        @Override
        public Dimension getPreferredSize() {
            int lines = area.getDocument().getDefaultRootElement().getElementCount();
            int digits = Math.max(3, String.valueOf(lines).length());
            return new Dimension(digits * getFontMetrics(getFont()).charWidth('0') + 26, area.getPreferredSize().height);
        }

        @Override
        public String getToolTipText(MouseEvent e) {
            String err = errors.get(lineAt(e.getY()));
            return err == null ? null : "<html><body style='width:" + Theme.si(380) + "px'>" + escape(err) + "</body></html>";
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(Theme.CODE_GUTTER);
            g.fillRect(0, 0, getWidth(), getHeight());
            Rectangle clip = g.getClipBounds();
            int h = lineHeight();
            FontMetrics fm = g.getFontMetrics(getFont());
            g.setFont(getFont());
            int first = lineAt(clip.y), last = lineAt(clip.y + clip.height);
            for (int l = first; l <= last; l++) {
                int y = lineY(l);
                if (y < 0) continue;
                // the code font is larger than the gutter font: centre the number in the code line
                int baseline = y + (h + fm.getAscent() - fm.getDescent()) / 2;
                String s = String.valueOf(l);
                boolean hot = l == execLine;
                g.setColor(errors.containsKey(l) ? Theme.BAD : hot ? Theme.GOOD : Theme.TEXT_DIM);
                g.drawString(s, getWidth() - 10 - fm.stringWidth(s), baseline);
                if (errors.containsKey(l)) {
                    g.setColor(Theme.BAD);
                    g.fillOval(4, y + h / 2 - 4, 8, 8);
                } else if (hot) {
                    g.setColor(Theme.GOOD);
                    int cy = y + h / 2;
                    g.fillPolygon(new int[]{4, 12, 4}, new int[]{cy - 5, cy, cy + 5}, 3);
                }
            }
        }
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }

    // ------------------------------------------------------------------ autocomplete

    private record Item(String label, String detail, String insert, boolean locked) {}

    private final class Completion {
        private final JPopupMenu popup = new JPopupMenu();
        private final JList<Item> list = new JList<>();
        private int prefixStart = -1;
        private List<Item> all = List.of();

        Completion() {
            popup.setFocusable(false);
            popup.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
            list.setFocusable(false);
            list.setBackground(Theme.PANEL_2);
            list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            list.setCellRenderer(new DefaultListCellRenderer() {
                @Override
                public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean sel, boolean f) {
                    Item it = (Item) v;
                    JLabel c = (JLabel) super.getListCellRendererComponent(l, "", i, sel, false);
                    String color = it.locked() ? "#5c6577" : "" + Theme.hex(Theme.TEXT) + "";
                    c.setText("<html><span style='color:" + color + "'>" + escape(it.label())
                            + "</span>&nbsp;&nbsp;<span style='color:" + Theme.hex(Theme.TEXT_DIM) + "'>" + escape(it.detail()) + "</span></html>");
                    c.setFont(Theme.MONO_SMALL);
                    c.setBorder(Theme.pad(3, 8, 3, 12));
                    c.setBackground(sel ? new Color(0x2f4a6d) : Theme.PANEL_2);
                    return c;
                }
            });
            list.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() >= 1) accept();
                }
            });
            JScrollPane sp = new JScrollPane(list);
            sp.setBorder(BorderFactory.createEmptyBorder());
            popup.add(sp);
        }

        boolean isVisible() { return popup.isVisible(); }

        void hide() { popup.setVisible(false); }

        void showIfContext() { show(false); }

        void showAtCaret() { show(true); }

        private void show(boolean force) {
            String before = lineTextBeforeCaret();
            Matcher m = Pattern.compile("([A-Za-z_][A-Za-z0-9_]*)\\.([A-Za-z0-9_]*)$").matcher(before);
            if (!m.find()) {
                hide();
                return;
            }
            String owner = m.group(1);
            List<Item> items = itemsFor(owner);
            if (items.isEmpty()) {
                hide();
                return;
            }
            all = items;
            prefixStart = area.getCaretPosition() - m.group(2).length();
            refresh();
            if (!force && list.getModel().getSize() == 0) hide();
        }

        private List<Item> itemsFor(String owner) {
            List<Item> out = new ArrayList<>();
            if (owner.equals("Direction")) {
                for (String d : ApiDocs.DIRECTION) out.add(new Item(d, "Direction", d + "|", false));
            } else if (owner.equals("Tile")) {
                for (String t : ApiDocs.TILE) out.add(new Item(t, "Tile", t + "|", false));
            } else if (probeVariables().contains(owner)) {
                for (ApiDocs.Entry e : ApiDocs.PROBE) {
                    boolean locked = e.feature() != null && !features.contains(e.feature());
                    if (locked) continue;             // only suggest calls this probe can actually make
                    out.add(new Item(e.signature(), e.returns() + (locked ? "  (not fitted)" : "  " + e.cost()), e.insert(), locked));
                }
            }
            return out;
        }

        private Set<String> probeVariables() {
            Set<String> names = new HashSet<>(Set.of("probe"));
            Matcher m = Pattern.compile("\\bProbe\\s+([A-Za-z_][A-Za-z0-9_]*)").matcher(area.getText());
            while (m.find()) names.add(m.group(1));
            return names;
        }

        void refresh() {
            int caret = area.getCaretPosition();
            if (prefixStart < 0 || caret < prefixStart) {
                hide();
                return;
            }
            String prefix;
            try {
                prefix = area.getDocument().getText(prefixStart, caret - prefixStart);
            } catch (BadLocationException e) {
                hide();
                return;
            }
            if (!prefix.matches("[A-Za-z0-9_]*")) {
                hide();
                return;
            }
            List<Item> shown = new ArrayList<>();
            for (Item it : all) if (it.label().toLowerCase().startsWith(prefix.toLowerCase())) shown.add(it);
            list.setListData(shown.toArray(new Item[0]));
            if (shown.isEmpty()) {
                hide();
                return;
            }
            list.setSelectedIndex(0);
            list.setVisibleRowCount(Math.min(10, shown.size()));
            try {
                Rectangle2D r = area.modelToView2D(prefixStart);
                popup.pack();
                if (!popup.isVisible()) popup.show(area, (int) r.getX(), (int) r.getMaxY() + 2);
                else {
                    popup.pack();
                    popup.revalidate();
                }
            } catch (BadLocationException ignored) {
                // caret moved
            }
        }

        void move(int delta) {
            int n = list.getModel().getSize();
            if (n == 0) return;
            int i = Math.floorMod(list.getSelectedIndex() + delta, n);
            list.setSelectedIndex(i);
            list.ensureIndexIsVisible(i);
        }

        void accept() {
            Item it = list.getSelectedValue();
            hide();
            if (it == null) return;
            String text = it.insert();
            int cursor = text.indexOf('|');
            text = text.replace("|", "");
            try {
                int caret = area.getCaretPosition();
                area.getDocument().remove(prefixStart, caret - prefixStart);
                area.getDocument().insertString(prefixStart, text, null);
                area.setCaretPosition(prefixStart + (cursor >= 0 ? cursor : text.length()));
            } catch (BadLocationException ignored) {
                // document changed underneath us
            }
            if (text.startsWith("move(Direction.") || text.startsWith("look(Direction."))
                SwingUtilities.invokeLater(this::showIfContext);
        }
    }
}
