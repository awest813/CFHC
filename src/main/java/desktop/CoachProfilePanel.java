package desktop;

import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JPanel;

import simulation.League;
import simulation.RecordBook;
import simulation.StatTable;
import staff.HeadCoach;
import staff.Staff;

/** A coach's career, ratings and past seasons: yours on the My Coach page, anyone's in a dialog. */
public class CoachProfilePanel implements LeagueScreen {

    @Override
    public String title() {
        return "My Coach";
    }

    @Override
    public JPanel build(LeagueScreenContext ctx) {
        League league = ctx.league();
        HeadCoach coach = league.userTeam == null ? null : league.userTeam.getHeadCoach();
        List<JComponent> cards = new ArrayList<>();
        if (coach == null) {
            JPanel body = Hud.body(4);
            body.add(Hud.muted(league.userTeam == null ? "Start or load a career with a team to see your coach here."
                    : "Your program has no head coach."));
            cards.add(Hud.card("No coach", body));
        } else {
            cards.addAll(cards(coach));
            if (league.isCareerMode()) cards.add(1, ContractDialog.contractCard(league.userTeam, 420));
        }
        return Hud.screen("My Coach", "Your career, contract and ratings.", null, Hud.columns(cards));
    }

    /** Any coach, active or retired. */
    static void show(Window owner, Staff coach) {
        JPanel page = Hud.page();
        for (JComponent card : cards(coach)) page.add(card);
        Hud.showPage(owner, coach.name, page, 560, 760);
    }

    private static List<JComponent> cards(Staff c) {
        List<JComponent> cards = new ArrayList<>();
        boolean employed = c.team != null && !c.retired;
        JPanel career = Hud.body(12);
        career.add(Hud.line(Hud.crest(employed ? c.team : null, 44), Hud.twoLines(c.name,
                role(c) + (employed ? ", " + c.team.getName() : ", " + (c.retired ? "retired" : "between jobs")) + ", age " + c.age, false), null));
        int games = c.getWins() + c.getLosses();
        career.add(Hud.facts(3,
                "Record", c.getWins() + "-" + c.getLosses(),
                "Winning percentage", games == 0 ? "\u2014" : String.format(java.util.Locale.US, "%.1f%%", c.getWinPCT()),
                "Seasons", String.valueOf(c.year)));
        StatTable postseason = c.getPostseasonTable();
        JPanel table = PlayerDetailView.buildStatTable(postseason);
        if (table != null) career.add(table);
        career.add(Hud.stat("Coaching awards", Hud.row(c.getCoachHonors())));
        career.add(Hud.muted("Players' awards: " + c.getPlayerHonors()));
        cards.add(Hud.card("Career", career));

        JPanel ratings = Hud.body(6);
        rating(ratings, "Overall", c.ratOvr);
        rating(ratings, "Offense", c.ratOff);
        rating(ratings, "Defense", c.ratDef);
        rating(ratings, "Recruiting", c.ratTalent);
        rating(ratings, "Discipline", c.ratDiscipline);
        ratings.add(Hud.divided(Hud.stat("Offensive scheme", Hud.row(c.offPlaybook[c.offStrat]))));
        ratings.add(Hud.stat("Defensive scheme", Hud.row(c.defPlaybook[c.defStrat])));
        cards.add(Hud.card("Ratings", ratings));

        cards.add(campaigns("Season by season", RecordBook.campaigns(c), "The first season is still being played."));
        return cards;
    }

    private static String role(Staff c) {
        return switch (c.position == null ? "" : c.position) {
            case "OC" -> "Offensive coordinator";
            case "DC" -> "Defensive coordinator";
            default -> "Head coach";
        };
    }

    private static void rating(JPanel body, String label, int value) {
        JPanel row = Hud.line(Hud.fixed(Hud.muted(label), 90), Hud.meter(value, Hud.ratingColor(value)),
                Hud.fixed(Hud.figure(String.valueOf(value), Hud.ratingColor(value)), 30));
        body.add(row);
    }

    /** Past seasons, the latest first. */
    static JPanel campaigns(String title, List<RecordBook.Campaign> seasons, String none) {
        JPanel body = Hud.body(6);
        for (RecordBook.Campaign s : seasons) {
            JPanel words = Hud.stack(1);
            String job = s.role().isEmpty() || s.role().equals("HC") ? "" : " (" + s.role() + ")";
            words.add(Hud.text(s.team() + job + ", " + s.record() + ", ranked #" + s.rank(), 13, true, DesktopTheme.textPrimary()));
            if (!s.honor().isEmpty()) words.add(Hud.text(s.honor(), 12, true, DesktopTheme.successGreen()));
            for (String game : s.games()) words.add(Hud.muted(game));
            JPanel row = Hud.line(Hud.figure(String.valueOf(s.year()), DesktopTheme.warningText()), words,
                    Hud.text("Prestige " + s.prestige() + (s.change() == 0 ? "" : String.format(" (%+d)", s.change())), 12, false,
                            s.change() > 0 ? DesktopTheme.successGreen() : s.change() < 0 ? DesktopTheme.dangerRed() : DesktopTheme.textSecondary()));
            body.add(body.getComponentCount() == 0 ? row : Hud.divided(row));
        }
        if (seasons.isEmpty()) body.add(Hud.muted(none));
        return Hud.card(title, body);
    }
}
