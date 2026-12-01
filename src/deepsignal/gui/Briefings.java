package deepsignal.gui;

import deepsignal.engine.Economy;
import deepsignal.engine.Level;
import deepsignal.engine.Levels;
import deepsignal.engine.Loadout;
import deepsignal.engine.Progress;
import deepsignal.engine.Research;

/** The mission briefing as HTML, shared by the sidebar and the Missions screen. */
final class Briefings {
    private Briefings() {}

    static String html(Level l, Progress progress) {
        String text = Theme.hex(Theme.TEXT), dim = Theme.hex(Theme.TEXT_DIM), accent = Theme.hex(Theme.ACCENT);
        StringBuilder hw = new StringBuilder();
        Loadout gear = Loadout.of(progress, l);
        for (Research.Node n : Research.nodesFor(l.features)) {
            if (n.id().equals("drive")) continue;
            boolean has = gear.missingFor(l).stream().noneMatch(m -> m.id().equals(n.id()));
            hw.append("<span style='color:").append(has ? "#66d17a" : "#ff5f5f").append("'>")
                    .append(has ? "[x] " : "[ ] ").append(n.name()).append(has ? "" : " (" + n.cost() + " sci)")
                    .append("</span><br>");
        }
        if (hw.length() == 0) hw.append("<span style='color:").append(dim).append("'>nothing beyond the wheels</span>");
        String lock = "";
        if (!progress.unlocked(l)) {
            Level prev = Levels.previous(l);
            lock = prev != null && !progress.cleared(prev)
                    ? "<p style='color:#ff5f5f'><b>Locked</b>: clear " + prev.name + " first.</p>"
                    : "<p style='color:#ff5f5f'><b>Locked</b>: needs " + l.requiresStars + " stars (you have " + progress.totalStars() + ").</p>";
        }
        String best = progress.cleared(l)
                ? "<p style='color:" + dim + "'>Best: " + Economy.fmt(progress.best(l, "ticks")) + " ticks, "
                + Economy.fmt(progress.best(l, "energy")) + " energy, " + Economy.fmt(progress.best(l, "lines")) + " lines</p>" : "";
        String star = "<p><span style='color:" + dim + "'>Stars:</span> "
                + starLine("clear", progress.star(l, "clear"))
                + " &middot; " + starLine("speed: avg ticks &le; " + l.parTicks, progress.star(l, "speed"))
                + " &middot; " + starLine("elegance: &le; " + l.parLines + " lines", progress.star(l, "elegant")) + "</p>";
        int found = progress.anomaliesFound(l);
        String intro = progress.storySeen(l) && !l.intro.isBlank()
                ? "<p style='color:#4fc3f7'><i>&ldquo;" + l.intro + "&rdquo;</i></p>" : "";
        int base = Math.round(Theme.s(11.5f));
        return "<html><body style='color:" + text + "; font-size:" + base + "px'>"
                + "<div style='color:" + dim + "; font-size:" + Math.round(base * 0.8) + "px'>" + l.chapter() + " &middot; MISSION " + l.id + "</div>"
                + "<div style='color:" + accent + "; font-size:" + Math.round(base * 1.3) + "px'><b>" + l.name.toUpperCase() + "</b></div>"
                + lock + best + star
                + "<p><b>Objective:</b> " + l.objectiveText + "</p>"
                + "<p>" + l.briefing.replace("\n", " ") + "</p>"
                + intro
                + "<p style='color:" + dim + "'>Required hardware:</p><p>" + hw + "</p>"
                + "<p style='color:#d07dff'>Anomalies sampled: " + found + "/" + l.seeds.length
                + " <span style='color:" + dim + "'>(+" + Economy.anomalyValue(l) + " science each. One hides at every site.)</span></p>"
                + "<p style='color:" + dim + "'>Clock " + l.maxTicks + " ticks &middot; battery " + Economy.fmt(l.maxEnergy)
                + " &middot; payload " + l.payload + "kg &middot; delay " + l.delay + " &middot; " + l.seeds.length + " site"
                + (l.seeds.length > 1 ? "s" : "") + "</p>"
                + "</body></html>";
    }

    private static String starLine(String text, boolean got) {
        return "<span style='color:" + (got ? "#ffc857" : Theme.hex(Theme.TEXT_DIM)) + "'>" + text + "</span>";
    }
}
