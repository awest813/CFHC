package desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import positions.Player;
import simulation.CoachAgenda;
import simulation.Game;
import simulation.JobSecurity;
import simulation.League;
import simulation.ProgramSnapshot;
import simulation.RatingScale;
import simulation.RosterOutlook;
import simulation.Team;
import simulation.TeamHomeView;
import simulation.TeamMoraleSnapshot;
import simulation.WinChance;
import staff.HeadCoach;

/** The cards on the desktop home screen. Everything on them comes from the league. */
final class HomeCards {

    private HomeCards() {}

    private static CustomCardPanel card(String title, JComponent body) {
        CustomCardPanel c = new CustomCardPanel(title);
        c.getContentArea().add(body, BorderLayout.NORTH);
        return c;
    }

    private static CustomCardPanel card(String title, String link, Runnable open, JComponent body) {
        CustomCardPanel c = card(title, body);
        if (open != null) {
            JLabel l = Hud.text(link + " \u203A", Hud.LABEL, true, DesktopTheme.successGreen());
            c.getHeaderBar().add(Hud.click(l, link, open), BorderLayout.EAST);
        }
        return c;
    }

    // ---- what to do ------------------------------------------------------------

    static CustomCardPanel agenda(League league, Consumer<CoachAgenda.Target> open) {
        List<CoachAgenda.Item> items = CoachAgenda.of(league);
        JPanel list = Hud.body(2);
        for (CoachAgenda.Item item : items.subList(0, Math.min(5, items.size()))) {
            JPanel words = Hud.stack(1);
            words.add(Hud.text(item.title(), Hud.ROW, true, DesktopTheme.textPrimary()));
            words.add(Hud.muted(item.detail()));
            list.add(Hud.linkRow(Hud.text("\u2022", Hud.LEAD, true, DesktopTheme.warningText()), words,
                    Hud.text("\u203A", Hud.LEAD, true, DesktopTheme.textSecondary()),
                    item.title(), () -> open.accept(item.target())));
        }
        if (items.isEmpty()) {
            list.add(Hud.text("Nothing needs you", Hud.LEAD, true, DesktopTheme.textPrimary()));
            list.add(Hud.muted("The team is ready when you are."));
        }
        CustomCardPanel c = card("This Week", list);
        if (!items.isEmpty()) {
            c.getHeaderBar().add(Hud.text(String.valueOf(items.size()), 12, true, DesktopTheme.warningText()),
                    BorderLayout.EAST);
        }
        return c;
    }

    // ---- the team ---------------------------------------------------------------

    static CustomCardPanel overall(Team t, Runnable open) {
        int off = (int) t.teamOffTalent;
        int def = (int) t.teamDefTalent;
        int ovr = (off + def) / 2;
        JPanel side = Hud.stack(3);
        side.add(stars(RatingScale.stars(ovr)));
        side.add(Hud.muted("Grade " + RatingScale.grade(ovr)));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        top.setOpaque(false);
        JLabel big = Hud.text(String.valueOf(ovr), Hud.BIG, true, DesktopTheme.successGreen());
        big.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 0, 14));
        top.add(big);
        top.add(side);

        JPanel body = Hud.body(7);
        body.add(top);
        body.add(rating("Offense", off));
        body.add(rating("Defense", def));
        body.add(rating("Kicking", t.getTeamKs().isEmpty() ? 0 : t.getTeamKs().get(0).ratOvr));
        int rank = t.getRankTeamPollScore();
        body.add(Hud.divided(Hud.stat("National rank", Hud.figure(rank > 0 ? "#" + rank : "\u2014", DesktopTheme.textPrimary()))));
        return card("Team Overall", "Team", open, body);
    }

    private static JLabel stars(int n) {
        return Hud.text("\u2605".repeat(n) + "\u2606".repeat(Math.max(0, 5 - n)), 14, false, DesktopTheme.warningText());
    }

    private static JPanel rating(String name, int value) {
        return Hud.line(Hud.fixed(Hud.muted(name), 74), Hud.meter(value, Hud.ratingColor(value)),
                Hud.fixed(Hud.figure(value > 0 ? String.valueOf(value) : "\u2014", DesktopTheme.textPrimary()), 28));
    }

    static CustomCardPanel morale(Team t) {
        TeamMoraleSnapshot m = t.getTeamMoraleSnapshot();
        JPanel body = Hud.body(7);
        body.add(Hud.text(m.label(), Hud.LEAD, true, tone(m.tone())));
        body.add(rating("Chemistry", m.chemistry()));
        body.add(rating("Leadership", m.leadership()));
        body.add(rating("Buy-in", m.buyIn()));
        JPanel why = Hud.stack(3);
        for (TeamMoraleSnapshot.Factor f : m.factors(t)) {
            // The shared text opens with a tick or an arrow; the colour says the same here.
            String words = f.text().replaceFirst("^\\W+", "");
            why.add(Hud.text(words, 12, false, f.positive() ? DesktopTheme.textSecondary() : DesktopTheme.warningText()));
        }
        body.add(Hud.divided(why));
        return card("Team Morale", body);
    }

    private static Color tone(int tone) {
        return tone > 0 ? DesktopTheme.successGreen() : tone == 0 ? DesktopTheme.warningText() : DesktopTheme.dangerRed();
    }

    static CustomCardPanel bestPlayers(Team t, Runnable open, Consumer<Player> onPlayer) {
        List<Player> best = new ArrayList<>(t.getAllPlayers());
        best.sort((a, b) -> Integer.compare(b.ratOvr, a.ratOvr));
        JPanel body = Hud.body(0);
        for (Player p : best.subList(0, Math.min(6, best.size()))) {
            JLabel name = Hud.row(p.name);
            JPanel right = Hud.line(p.injury == null ? null : Hud.text("Hurt", 12, false, DesktopTheme.dangerRed()),
                    Hud.fixed(Hud.muted(p.getYrStr()), 24), Hud.figure(String.valueOf(p.ratOvr), Hud.ratingColor(p.ratOvr)));
            body.add(Hud.linkRow(Hud.fixed(Hud.text(p.position, 12, true, DesktopTheme.textSecondary()), 26), name, right,
                    "Open " + p.name, () -> onPlayer.accept(p)));
        }
        return card("Best Players", "Roster", open, body);
    }

    static CustomCardPanel leaders(Team t, Runnable open, Consumer<Player> onPlayer) {
        JPanel body = Hud.body(0);
        leader(body, t, "Passing", "QB", "yds", Player::getPassYards, onPlayer);
        leader(body, t, "Rushing", "RB QB", "yds", Player::getRushYards, onPlayer);
        leader(body, t, "Receiving", "WR TE RB", "yds", Player::getRecYards, onPlayer);
        leader(body, t, "Tackles", "DL LB CB S", "", Player::getTackles, onPlayer);
        leader(body, t, "Sacks", "DL LB CB S", "", Player::getSacks, onPlayer);
        leader(body, t, "Interceptions", "DL LB CB S", "", Player::getInterceptions, onPlayer);
        if (body.getComponentCount() == 0) {
            body.add(Hud.wrapped(simulation.Leaderboards.emptyNote(t.league), 260, DesktopTheme.textSecondary()));
        }
        return card("Season Leaders", "Stats", open, body);
    }

    /** Only positions that record a stat are asked for it: the others keep a shorter stat line. */
    private static void leader(JPanel body, Team t, String what, String positions, String unit,
                               ToIntFunction<Player> stat, Consumer<Player> onPlayer) {
        List<String> who = List.of(positions.split(" "));
        Player best = t.getAllPlayers().stream().filter(p -> who.contains(p.position))
                .max(Comparator.comparingInt(stat)).orElse(null);
        if (best == null || stat.applyAsInt(best) <= 0) return;
        String value = String.format(Locale.ROOT, "%,d", stat.applyAsInt(best)) + (unit.isEmpty() ? "" : " " + unit);
        body.add(Hud.linkRow(Hud.fixed(Hud.muted(what), 88), Hud.row(best.name),
                Hud.figure(value, DesktopTheme.textPrimary()), "Open " + best.name, () -> onPlayer.accept(best)));
    }

    // ---- the season --------------------------------------------------------------

    static CustomCardPanel schedule(Team t, Runnable open, Consumer<Team> onTeam) {
        JPanel body = Hud.body(0);
        int shown = 0;
        for (Game g : t.getGameSchedule()) {
            if (g.hasPlayed || g.isByeWeek() || shown == 6) continue;
            Team opp = g.homeTeam == t ? g.awayTeam : g.homeTeam;
            if (opp == null) continue;
            shown++;
            int week = g.week > 0 ? g.week : t.getGameSchedule().indexOf(g) + 1;
            int chance = WinChance.percent(g, t);
            JLabel odds = Hud.figure(chance + "%", chanceColor(chance));
            odds.setToolTipText("Chance to win");
            body.add(Hud.linkRow(Hud.fixed(Hud.muted("Wk " + week), 42),
                    Hud.row((g.homeTeam == t ? "vs " : "at ") + ranked(opp)),
                    Hud.line(Hud.muted(record(opp)), Hud.fixed(odds, 44), null),
                    "Open " + opp.getName(), () -> onTeam.accept(opp)));
        }
        if (shown == 0) body.add(Hud.wrapped(new TeamHomeView(t).noGameNote(), 260, DesktopTheme.textSecondary()));
        return card("Upcoming Games", "Schedule", open, body);
    }

    static Color chanceColor(int percent) {
        return percent >= 60 ? DesktopTheme.successGreen() : percent >= 40 ? DesktopTheme.warningText() : DesktopTheme.dangerRed();
    }

    static CustomCardPanel standings(Team t, Runnable open, Consumer<Team> onTeam) {
        List<Team> teams = conference(t);
        JPanel body = Hud.body(0);
        JPanel head = Hud.line(Hud.fixed(Hud.label("#"), 22), Hud.label("Team"),
                pair(Hud.label("Conf"), Hud.label("All")));
        head.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 2, 0));
        body.add(head);
        int mine = teams.indexOf(t);
        for (int i = 0; i < teams.size(); i++) {
            // The top of the table, and always the user's own line.
            if (i < (mine > 5 ? 5 : 6) || i == mine) {
                Team x = teams.get(i);
                boolean me = x == t;
                Color c = me ? DesktopTheme.successGreen() : DesktopTheme.textPrimary();
                body.add(Hud.linkRow(Hud.fixed(Hud.muted(String.valueOf(i + 1)), 22),
                        Hud.text(ranked(x), Hud.ROW, me, c),
                        pair(Hud.figure(x.getConfWins() + "-" + x.getConfLosses(), c),
                                Hud.figure(record(x), DesktopTheme.textSecondary())),
                        "Open " + x.getName(), () -> onTeam.accept(x)));
            }
        }
        return card(t.getConference() + " Standings", "Standings", open, body);
    }

    private static JPanel pair(JLabel a, JLabel b) {
        a.setHorizontalAlignment(JLabel.RIGHT);
        b.setHorizontalAlignment(JLabel.RIGHT);
        return Hud.line(Hud.fixed(a, 44), null, Hud.fixed(b, 44));
    }

    /** Conference record, then overall record, then the poll. */
    static final Comparator<Team> CONFERENCE_ORDER =
            Comparator.comparingInt((Team x) -> x.getConfLosses() - x.getConfWins())
                    .thenComparingInt(x -> -x.getConfWins())
                    .thenComparingInt(x -> x.getLosses() - x.getWins())
                    .thenComparingInt(Team::getRankTeamPollScore);

    private static List<Team> conference(Team t) {
        List<Team> teams = new ArrayList<>();
        for (Team x : t.league.getTeamList()) {
            if (t.getConference() != null && t.getConference().equals(x.getConference())) teams.add(x);
        }
        teams.sort(CONFERENCE_ORDER);
        return teams;
    }

    static CustomCardPanel poll(League l, Runnable open, Consumer<Team> onTeam) {
        List<Team> teams = new ArrayList<>(l.getTeamList());
        teams.sort(Comparator.comparingInt(Team::getRankTeamPollScore));
        JPanel body = Hud.body(0);
        for (Team x : teams.subList(0, Math.min(6, teams.size()))) {
            boolean me = x == l.userTeam;
            body.add(Hud.linkRow(Hud.fixed(Hud.text(String.valueOf(x.getRankTeamPollScore()), Hud.ROW, true,
                            DesktopTheme.warningText()), 22),
                    Hud.text(x.getName(), Hud.ROW, me, me ? DesktopTheme.successGreen() : DesktopTheme.textPrimary()),
                    Hud.figure(record(x), DesktopTheme.textSecondary()), "Open " + x.getName(), () -> onTeam.accept(x)));
        }
        return card("National Poll", "Full Poll", open, body);
    }

    static CustomCardPanel news(League l, Runnable open) {
        JPanel body = Hud.body(0);
        List<String> headlines = l.getNewsHeadlines() != null ? l.getNewsHeadlines() : List.of();
        for (String h : headlines.subList(0, Math.min(6, headlines.size()))) {
            String title = h.split(">", 2)[0].trim();
            JLabel text = Hud.row(title);
            text.setToolTipText(title);
            body.add(Hud.linkRow(null, text, null, title, open));
        }
        if (headlines.isEmpty()) body.add(Hud.muted("No headlines yet."));
        return card("Headlines", "All News", open, body);
    }

    // ---- the program ---------------------------------------------------------------

    /** Next year's class: money, room, and the positions running short. */
    static CustomCardPanel recruiting(Team t, JLabel budget, Runnable open) {
        JPanel body = Hud.body(7);
        body.add(Hud.stat("Recruiting budget", budget));
        int back = RosterOutlook.returning(t);
        body.add(Hud.stat("Players returning", Hud.figure(back + " of " + t.getAllPlayers().size(), DesktopTheme.textPrimary())));
        JPanel needs = Hud.stack(5);
        needs.add(Hud.label("Thin next season"));
        int shown = 0;
        for (RosterOutlook.Need n : RosterOutlook.of(t)) {
            if (n.missing() == 0 || shown == 4) break;
            shown++;
            needs.add(Hud.line(Hud.fixed(Hud.text(n.position(), Hud.ROW, true, DesktopTheme.textPrimary()), 30),
                    Hud.muted(n.returning() + " back"),
                    Hud.figure("needs " + n.missing(), n.missing() >= 3 ? DesktopTheme.dangerRed() : DesktopTheme.warningText())));
        }
        if (shown == 0) needs.add(Hud.muted("Every position has enough players coming back."));
        body.add(Hud.divided(needs));
        return card("Recruiting", "Board", open, body);
    }

    static CustomCardPanel program(Team t, Runnable open) {
        ProgramSnapshot p = ProgramSnapshot.of(t);
        JPanel body = Hud.body(8);
        String change = p.prestigeDelta() == 0 ? "" : String.format(Locale.ROOT, " (%+d)", p.prestigeDelta());
        body.add(Hud.stat("Prestige", Hud.figure(p.prestige() + change,
                p.prestigeDelta() < 0 ? DesktopTheme.dangerRed() : p.prestigeDelta() > 0
                        ? DesktopTheme.successGreen() : DesktopTheme.textPrimary())));
        body.add(Hud.stat("Budget", Hud.figure(DesktopRecruitingBudget.format(p.budget()), DesktopTheme.textPrimary())));
        body.add(Hud.stat("NIL collective", Hud.figure("Tier " + p.nilTier() + "/" + League.NIL_MAX_TIER, DesktopTheme.textPrimary())));
        body.add(Hud.stat("Facilities", Hud.figure("Level " + p.facilities(), DesktopTheme.textPrimary())));
        body.add(Hud.stat("Discipline", Hud.figure(p.discipline() + "%", Hud.ratingColor(p.discipline()))));
        return card("Program", "Program", open, body);
    }

    static CustomCardPanel coach(Team t, Runnable open) {
        HeadCoach hc = t.getHeadCoach();
        JPanel body = Hud.body(8);
        if (hc == null) {
            body.add(Hud.muted("The job is open."));
            return card("Head Coach", body);
        }
        body.add(Hud.line(Hud.text(hc.name, Hud.LEAD, true, DesktopTheme.textPrimary()), null,
                Hud.pill(JobSecurity.of(t).label(), jobColor(JobSecurity.of(t)))));
        JPanel tiles = new JPanel(new GridLayout(1, 4, 6, 0));
        tiles.setOpaque(false);
        tiles.add(tile("Offense", hc.ratOff));
        tiles.add(tile("Defense", hc.ratDef));
        tiles.add(tile("Talent", hc.ratTalent));
        tiles.add(tile("Discipline", hc.ratDiscipline));
        body.add(tiles);
        body.add(Hud.divided(Hud.stat("Career record", Hud.figure(hc.getWins() + "-" + hc.getLosses(), DesktopTheme.textPrimary()))));
        body.add(Hud.stat("Contract", Hud.figure("Year " + Math.min(hc.contractYear + 1, hc.contractLength) + " of "
                + hc.contractLength, DesktopTheme.textPrimary())));
        body.add(Hud.stat("Skill points", Hud.figure(hc.coachSkillXp + " XP", DesktopTheme.textPrimary())));
        return card("Head Coach", "Profile", open, body);
    }

    /** What is expected, while the season has not started. */
    static CustomCardPanel outlook(League l) {
        simulation.SeasonOutlook o = simulation.SeasonOutlook.of(l);
        JPanel body = Hud.body(8);
        body.add(Hud.text(o.goal(), Hud.LEAD, true, DesktopTheme.textPrimary()));
        body.add(Hud.stat("Projected rank", Hud.figure("#" + o.rank(), DesktopTheme.textPrimary())));
        body.add(Hud.stat("Projected record", Hud.figure(o.record(), DesktopTheme.textPrimary())));
        body.add(Hud.stat("Conference finish", Hud.figure(o.conference(), DesktopTheme.textPrimary())));
        for (String note : o.notes()) body.add(Hud.muted(note));
        return card(o.year() + " Outlook", body);
    }

    static Color jobColor(JobSecurity job) {
        return switch (job) {
            case SECURE, STABLE -> DesktopTheme.successGreen();
            case UNEASY -> DesktopTheme.warningText();
            case HOT_SEAT -> DesktopTheme.dangerRed();
        };
    }

    private static JPanel tile(String label, int value) {
        JPanel p = Hud.stack(1);
        JLabel v = Hud.text(String.valueOf(value), 18, true, Hud.ratingColor(value));
        JLabel l = Hud.text(label, Hud.LABEL, false, DesktopTheme.textSecondary());
        p.add(v);
        p.add(l);
        return p;
    }

    // ---- words -------------------------------------------------------------------

    static String record(Team t) {
        return t.getWins() + "-" + t.getLosses();
    }

    /** "#12 Clemson" for ranked teams, the name for the rest. */
    static String ranked(Team t) {
        int r = t.getRankTeamPollScore();
        return (r > 0 && r <= 25 ? "#" + r + " " : "") + t.getName();
    }
}
