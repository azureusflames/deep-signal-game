package deepsignal.gui;

import javax.imageio.ImageIO;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;

/** Window entry point. Also has an offscreen screenshot mode used for testing. */
public final class GameApp {
    private GameApp() {}

    private static JFrame frame;
    private static MainWindow window;
    private static Settings settings;
    private static float startupScale = 1f;
    private static String startupRenderer = "standard";

    public static void launch() {
        settings = Settings.load();
        startupScale = settings.uiScale;
        if (Math.abs(startupScale - 1f) > 0.01) {          // must be set before any AWT class loads
            System.setProperty("sun.java2d.uiScale.enabled", "true");
            System.setProperty("sun.java2d.uiScale", String.valueOf(startupScale));
        }
        System.setProperty("awt.useSystemAAFontSettings", "on");
        // drawing pipeline (also must be chosen before AWT starts); a -Dsun.java2d.* on the command line wins
        startupRenderer = settings.renderer;
        if (System.getProperty("sun.java2d.opengl") == null && System.getProperty("sun.java2d.xrender") == null) {
            if (settings.renderer.equals("opengl")) System.setProperty("sun.java2d.opengl", "true");
            if (settings.renderer.equals("software")) System.setProperty("sun.java2d.xrender", "false");
        }
        SwingUtilities.invokeLater(() -> {
            Theme.apply(settings);
            Theme.install();
            frame = new JFrame("Deep Signal");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setMinimumSize(new Dimension(1100, 680));
            frame.setSize(1600, 940);
            frame.setLocationRelativeTo(null);
            window = new MainWindow(settings, startupScale, MainWindow.CONTROL, null, GameApp::rebuild);
            frame.setContentPane(window);
            window.layoutDividers(frame.getWidth(), frame.getHeight());
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosed(WindowEvent e) { window.dispose(); }
            });
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowActivated(WindowEvent e) { window.game().windowActivated(); }

                @Override
                public void windowClosing(WindowEvent e) { window.saveAll(); }
            });
            frame.setVisible(true);
            SwingUtilities.invokeLater(() -> window.game().showStoryIfNew());   // the first mission's transmission
        });
    }

    /** Settings changed: rebuild the whole UI with the new theme, keeping the tab and mission. */
    private static void rebuild(String tab) {
        String mission = window.currentMissionKey();
        window.saveAll();
        window.dispose();
        Theme.apply(settings);
        Theme.install();
        window = new MainWindow(settings, startupScale, tab, mission, GameApp::rebuild);
        frame.setContentPane(window);
        window.layoutDividers(frame.getWidth(), frame.getHeight());
        frame.revalidate();
        frame.repaint();
    }

    /**
     * Renders the game offscreen to a PNG.
     * Args: out.png mission [program.java|-] [site] [fraction 0..1] [view] [uiFont]
     * where view is control, manual, loadout, missions, lab, story or settings.
     */
    public static void screenshot(String[] args) throws Exception {
        String out = args[0];
        int mission = Integer.parseInt(args[1]);
        String program = args.length > 2 && !args[2].equals("-") ? args[2] : null;
        int site = args.length > 3 ? Integer.parseInt(args[3]) : 0;
        double frac = args.length > 4 ? Double.parseDouble(args[4]) : 0.5;
        String view = args.length > 5 ? args[5] : "control";
        float font = args.length > 6 ? Float.parseFloat(args[6]) : -1;
        int w = 1600, h = 940;
        SwingUtilities.invokeAndWait(() -> {
            try {
                settings = Settings.load();
                if (font > 0) settings.uiFont = font;
                Theme.apply(settings);
                Theme.install();
                String tab = switch (view) {
                    case "missions" -> MainWindow.MISSIONS;
                    case "lab" -> MainWindow.LAB;
                    case "story" -> MainWindow.STORY;
                    case "settings" -> MainWindow.SETTINGS;
                    default -> MainWindow.CONTROL;
                };
                MainWindow mw = new MainWindow(settings, 1f, MainWindow.CONTROL, null, t -> { });
                mw.setSize(w, h);
                mw.layoutDividers(w, h);
                GameScreen screen = mw.game();
                screen.selectMission(mission);
                if (program != null) {
                    screen.loadIntoEditor(Path.of(program));
                    screen.runNow(Path.of(program));
                    screen.selectSite(site);
                    screen.seekFraction(frac);
                }
                if (view.equals("manual")) screen.showManual();
                if (view.equals("loadout")) screen.showLoadout();
                if (frac >= 1) screen.revealNow();
                mw.showTab(tab);
                layout(mw);
                layout(mw);
                BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = img.createGraphics();
                mw.paint(g);
                g.dispose();
                ImageIO.write(img, "png", new File(out));
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        System.exit(0);
    }

    private static void layout(Component c) {
        if (c instanceof Container k) {
            k.doLayout();
            for (Component child : k.getComponents()) layout(child);
        }
    }
}
