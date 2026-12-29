package desktop;

import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;

import simulation.SchemeRoom;
import simulation.Team;

/** The scheme room ({@link SchemeRoom}): every offense and defense, and a click to run it. */
final class PlaybookDialog {

    private static final int WIDTH = 1020;

    private PlaybookDialog() {
    }

    static void show(JFrame owner, Team team, Runnable onChanged) {
        Hud.showPage(owner, "Schemes", page(team, onChanged == null ? () -> {} : onChanged), WIDTH, 820);
    }

    static JPanel page(Team team, Runnable onChanged) {
        JPanel page = Hud.page();
        fill(page, team, onChanged);
        return page;
    }

    private static void fill(JPanel page, Team team, Runnable onChanged) {
        page.removeAll();
        SchemeRoom room = new SchemeRoom(team);
        JPanel sides = new JPanel(new GridLayout(1, 2, 12, 0));
        sides.setOpaque(false);
        for (boolean offense : new boolean[]{true, false}) {
            JPanel body = Hud.body(8);
            body.add(Hud.wrapped(room.against(offense), 340, DesktopTheme.textSecondary()));
            for (SchemeRoom.Option o : room.options(offense)) {
                body.add(Hud.divided(row(o, () -> {
                    room.choose(offense, o.index());
                    onChanged.run();
                    fill(page, team, onChanged);
                    page.revalidate();
                    page.repaint();
                })));
            }
            sides.add(Hud.card(offense ? "Offense" : "Defense", body));
        }
        page.add(sides);
    }

    private static JComponent row(SchemeRoom.Option o, Runnable choose) {
        JPanel words = Hud.stack(3);
        JLabel name = Hud.text(o.name(), Hud.ROW + 1, true, o.current() ? DesktopTheme.successGreen() : DesktopTheme.textPrimary());
        JLabel worth = Hud.figure(o.worthText(), toneColor(o.worthTone()));
        words.add(Hud.line(name, o.current() ? left(Hud.pill("Running", DesktopTheme.successGreen())) : null, worth));
        words.add(Hud.wrapped(o.plan(), 320, DesktopTheme.textPrimary()));
        StringBuilder traits = new StringBuilder();
        for (SchemeRoom.Trait t : o.traits()) {
            if (traits.length() > 0) traits.append(", ");
            traits.append(traits.length() == 0 ? t.text() : Character.toLowerCase(t.text().charAt(0)) + t.text().substring(1));
        }
        words.add(Hud.wrapped(traits + ".", 320, DesktopTheme.textSecondary()));
        words.add(Hud.wrapped(o.staff(), 320, fitColor(o.tone())));
        return Hud.linkRow(null, words, null, o.current() ? "Your team runs this" : "Run " + o.name(), o.current() ? null : choose);
    }

    private static JComponent left(JComponent c) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        p.setOpaque(false);
        p.add(c);
        return p;
    }

    static Color toneColor(int tone) {
        return tone > 0 ? DesktopTheme.successGreen() : tone < 0 ? DesktopTheme.dangerRed() : DesktopTheme.textSecondary();
    }

    private static Color fitColor(Team.SchemeFitTone tone) {
        return switch (tone) {
            case GOOD -> DesktopTheme.successGreen();
            case CAUTION -> DesktopTheme.warningText();
            case BAD -> DesktopTheme.dangerRed();
            case NEUTRAL -> DesktopTheme.textSecondary();
        };
    }
}
