package desktop;

import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;

import simulation.PracticePlan;
import simulation.Team;

/** What the team works on in practice ({@link PracticePlan}); a click picks an answer. */
final class PracticeDialog {

    private static final int WRAP = 290;

    private PracticeDialog() {
    }

    static void show(JFrame owner, Team team, Runnable onChanged) {
        if (team == null) return;
        Hud.showPage(owner, "Practice", page(team, onChanged), 960, 640);
    }

    static JPanel page(Team team, Runnable onChanged) {
        JPanel page = Hud.page();
        fill(page, team, onChanged);
        return page;
    }

    private static void fill(JPanel page, Team team, Runnable onChanged) {
        page.removeAll();
        PracticePlan plan = new PracticePlan(team);
        page.add(Hud.muted(plan.summary()));
        java.util.List<JPanel> cards = new java.util.ArrayList<>();
        for (PracticePlan.Section section : plan.sections()) {
            JPanel body = Hud.body(0);
            if (!section.note().isEmpty()) body.add(Hud.wrapped(section.note(), WRAP, DesktopTheme.textSecondary()));
            for (PracticePlan.Choice c : section.choices()) {
                body.add(row(c, () -> {
                    c.choose().run();
                    onChanged.run();
                    fill(page, team, onChanged);
                }));
            }
            cards.add(Hud.card(section.title(), body));
        }
        page.add(Hud.columns(cards));
        page.revalidate();
        page.repaint();
    }

    private static JPanel row(PracticePlan.Choice c, Runnable choose) {
        JPanel words = Hud.stack(2);
        JLabel name = Hud.text(c.title(), Hud.ROW, true, c.current() ? DesktopTheme.successGreen() : DesktopTheme.textPrimary());
        words.add(Hud.line(null, name, c.current() ? Hud.pill("Current", DesktopTheme.successGreen())
                : c.value().isEmpty() ? null : Hud.muted(c.value())));
        if (!c.detail().isEmpty()) words.add(Hud.wrapped(c.detail(), WRAP, DesktopTheme.textSecondary()));
        return Hud.linkRow(null, words, null, c.current() ? "Your team does this" : "Choose " + c.title(), c.current() ? null : choose);
    }
}
