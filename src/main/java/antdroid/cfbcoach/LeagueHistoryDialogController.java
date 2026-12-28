package antdroid.cfbcoach;

import java.util.ArrayList;
import java.util.List;

import simulation.League;
import simulation.RecordBook;
import ui.LineList;
import ui.LineList.Line;

/** The league's past: champions, records, all-time leaders and the Hall of Fame, from {@link RecordBook}. */
final class LeagueHistoryDialogController {

    private LeagueHistoryDialogController() {
    }

    static void show(MainActivity activity, League league) {
        LinesDialog dialog = new LinesDialog(activity, activity.getString(R.string.history_title))
                .page(activity.getString(R.string.history_champions), () -> champions(activity, league))
                .page(activity.getString(R.string.history_records),
                        () -> records(activity, RecordBook.league(league)))
                .page(activity.getString(R.string.history_hall_of_fame),
                        () -> famers(activity, league, RecordBook.hallOfFame(league, league.getLeagueHoF())));
        for (RecordBook.SchoolStat stat : RecordBook.SchoolStat.values()) {
            dialog.page(activity.getString(R.string.history_schools, stat.toString()),
                    () -> leaders(activity, RecordBook.schools(league, stat)));
        }
        dialog.show();
    }

    static void showCoaches(MainActivity activity, League league) {
        LinesDialog dialog = new LinesDialog(activity, activity.getString(R.string.history_coaches));
        for (RecordBook.CoachStat stat : RecordBook.CoachStat.values()) {
            dialog.page(stat.toString(), () -> leaders(activity, RecordBook.coaches(league, stat)));
        }
        dialog.show();
    }

    private static List<Line> champions(MainActivity activity, League league) {
        List<Line> lines = new ArrayList<>();
        String user = league.userTeam == null ? "" : league.userTeam.getName();
        for (RecordBook.Season s : RecordBook.seasons(league)) {
            StringBuilder detail = new StringBuilder();
            if (!s.offense().isEmpty()) detail.append(activity.getString(R.string.history_offense, s.offense()));
            if (!s.defense().isEmpty()) detail.append('\n').append(activity.getString(R.string.history_defense, s.defense()));
            lines.add(new Line(String.valueOf(s.year()), s.champion(), detail.toString(), s.championRecord(),
                    s.champion().equals(user), false, () -> poll(activity, s)));
        }
        if (lines.isEmpty()) lines.add(Line.note(activity.getString(R.string.history_no_champions)));
        return lines;
    }

    private static void poll(MainActivity activity, RecordBook.Season season) {
        List<Line> lines = new ArrayList<>();
        for (RecordBook.Ranked r : season.top25()) {
            lines.add(new Line(String.valueOf(r.rank()), r.team(), "", r.record(), r.yours(), false, null));
        }
        String title = activity.getString(R.string.history_final_poll, season.year());
        new LinesDialog(activity, title).page(title, () -> lines).show();
    }

    static List<Line> records(MainActivity activity, List<RecordBook.Section> sections) {
        List<Line> lines = new ArrayList<>();
        for (RecordBook.Section section : sections) {
            lines.add(Line.header(section.title()));
            for (RecordBook.Entry e : section.entries()) {
                String where = e.team().isEmpty() ? e.year() : e.team() + ", " + e.year();
                lines.add(new Line("", e.label(), e.holder().isEmpty() ? where : e.holder() + ", " + where, e.value(),
                        e.yours(), false, null));
            }
        }
        if (lines.isEmpty()) lines.add(Line.note(activity.getString(R.string.history_no_records)));
        return lines;
    }

    static List<Line> famers(MainActivity activity, League league, List<RecordBook.Famer> famers) {
        List<Line> lines = new ArrayList<>();
        for (RecordBook.Famer f : famers) {
            lines.add(new Line(f.position(), f.name(), f.school() + "\n" + f.honors(), "", f.yours(), false,
                    () -> PlayerProfileDialogController.showProfile(activity, f.card(league), null)));
        }
        if (lines.isEmpty()) lines.add(Line.note(activity.getString(R.string.history_no_famers)));
        return lines;
    }

    private static List<Line> leaders(MainActivity activity, List<RecordBook.Leader> leaders) {
        List<Line> lines = new ArrayList<>();
        for (RecordBook.Leader l : leaders) {
            lines.add(new Line(String.valueOf(l.rank()), l.name(), l.detail(), l.value(), l.yours(), false,
                    l.coach() == null ? null : () -> activity.openCoachProfile(l.coach())));
        }
        if (lines.isEmpty()) lines.add(Line.note(activity.getString(R.string.history_no_leaders)));
        return lines;
    }

    /** The seasons of a school or a coach, the latest first. */
    static List<Line> campaigns(MainActivity activity, List<RecordBook.Campaign> seasons) {
        List<Line> lines = new ArrayList<>();
        for (RecordBook.Campaign s : seasons) {
            List<String> detail = new ArrayList<>();
            if (!s.honor().isEmpty()) detail.add(s.honor());
            String prestige = activity.getString(s.change() == 0 ? R.string.history_prestige_same : R.string.history_prestige,
                    s.prestige(), s.change());
            String rank = activity.getString(R.string.history_ranked, s.rank());
            boolean school = s.role().isEmpty(); // its name is in the title already
            detail.add(school ? prestige : rank + ", " + prestige.toLowerCase(java.util.Locale.ROOT));
            detail.addAll(s.games());
            String job = school || s.role().equals("HC") ? "" : " (" + s.role() + ")";
            lines.add(new Line(String.valueOf(s.year()), school ? rank : s.team() + job, String.join("\n", detail), s.record(),
                    false, false, null));
        }
        if (lines.isEmpty()) lines.add(Line.note(activity.getString(R.string.history_no_seasons)));
        return lines;
    }
}
