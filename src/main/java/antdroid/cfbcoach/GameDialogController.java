package antdroid.cfbcoach;

import java.util.ArrayList;
import java.util.List;

import simulation.BoxScoreView;
import simulation.Game;
import simulation.MatchupView;
import simulation.StatTable;
import simulation.Team;
import ui.LineList;

/** One game: the box score ({@link BoxScoreView}) once it is played, the scouting report ({@link MatchupView}) before. */
final class GameDialogController {

    private GameDialogController() {
    }

    static void show(MainActivity activity, Game g, Team userTeam) {
        if (g.hasPlayed) showSummary(activity, g);
        else showScout(activity, g, userTeam);
    }

    private static void showSummary(MainActivity activity, Game g) {
        BoxScoreView view = new BoxScoreView(g);
        new LinesDialog(activity, view.headline())
                .subtitle(view.note())
                .page(activity.getString(R.string.box_summary), () -> summary(activity, g, view))
                .page(activity.getString(R.string.box_stats, g.awayTeam.getName()), () -> tables(view.players(false)))
                .page(activity.getString(R.string.box_stats, g.homeTeam.getName()), () -> tables(view.players(true)))
                .page(activity.getString(R.string.box_plays), () -> plays(activity, view))
                .show();
    }

    private static List<LineList.Line> summary(MainActivity activity, Game g, BoxScoreView view) {
        List<LineList.Line> out = new ArrayList<>();
        out.add(LineList.Line.table(view.score()));
        out.add(LineList.Line.header(activity.getString(R.string.box_scoring)));
        for (BoxScoreView.Score s : view.scoring()) {
            out.add(new LineList.Line("", s.team() + ", " + s.clock(), s.text(), s.away() + "-" + s.home(), false, false, null));
        }
        if (view.scoring().isEmpty()) out.add(LineList.Line.note(activity.getString(R.string.box_no_log)));
        out.add(LineList.Line.header(activity.getString(R.string.box_team_stats)));
        out.add(LineList.Line.table(compare(g, view.teams())));
        out.add(LineList.Line.header(activity.getString(R.string.box_leaders)));
        for (BoxScoreView.Compare c : view.leaders()) {
            out.add(new LineList.Line("", c.label(), leader(g.awayTeam, c.away()) + "\n" + leader(g.homeTeam, c.home()), "", false, false, null));
        }
        return out;
    }

    private static String leader(Team team, String line) {
        return team.getAbbr() + ": " + line.replace("\n", ", ");
    }

    /** Two teams side by side as a table, one column each. */
    private static StatTable compare(Game g, List<BoxScoreView.Compare> lines) {
        List<List<String>> rows = new ArrayList<>();
        for (BoxScoreView.Compare c : lines) rows.add(List.of(c.label(), c.away(), c.home()));
        return new StatTable("", List.of(g.awayTeam.getAbbr(), g.homeTeam.getAbbr()), rows);
    }

    private static List<LineList.Line> tables(List<StatTable> tables) {
        List<LineList.Line> out = new ArrayList<>();
        for (StatTable t : tables) out.add(LineList.Line.table(t));
        return out;
    }

    private static List<LineList.Line> plays(MainActivity activity, BoxScoreView view) {
        List<LineList.Line> out = new ArrayList<>();
        for (BoxScoreView.Period period : view.plays()) {
            out.add(LineList.Line.header(period.title()));
            for (BoxScoreView.Play p : period.plays()) {
                String title = p.score().isEmpty() ? p.situation() : p.score();
                out.add(new LineList.Line(p.clock(), title, p.text(), "", !p.score().isEmpty(), false, null));
            }
        }
        if (out.isEmpty()) out.add(LineList.Line.note(activity.getString(R.string.box_no_log)));
        return out;
    }

    private static void showScout(MainActivity activity, Game g, Team userTeam) {
        MatchupView view = new MatchupView(g, userTeam);
        LinesDialog dialog = new LinesDialog(activity, view.title())
                .subtitle(view.note())
                .page("", () -> scout(activity, g, view));
        if (view.isUsers()) dialog.neutral(R.string.scheme_title, () -> TeamStrategyDialogController.show(activity, userTeam));
        dialog.show();
    }

    private static List<LineList.Line> scout(MainActivity activity, Game g, MatchupView view) {
        List<LineList.Line> out = new ArrayList<>();
        out.add(new LineList.Line("", view.favorite(), "", "", false, false, null));
        List<String> advice = view.advice();
        if (!advice.isEmpty()) out.add(LineList.Line.header(activity.getString(R.string.scout_staff)));
        for (String line : advice) out.add(LineList.Line.note(line));
        out.add(LineList.Line.header(activity.getString(R.string.scout_compare)));
        out.add(LineList.Line.table(compare(g, view.teams())));
        for (boolean home : new boolean[]{false, true}) {
            List<String> hurt = view.injuries(home);
            if (hurt.isEmpty()) continue;
            out.add(LineList.Line.header(activity.getString(R.string.scout_injuries, (home ? g.homeTeam : g.awayTeam).getName())));
            for (String line : hurt) out.add(LineList.Line.note(line));
        }
        return out;
    }
}
