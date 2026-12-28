package antdroid.cfbcoach;

import java.util.ArrayList;
import java.util.List;

import simulation.AwardsView;
import simulation.League;
import ui.LineList.Line;

/** The award races while they run, and the winners and honor teams afterwards ({@link AwardsView}). */
final class AwardsDialogController {

    private AwardsDialogController() {
    }

    static void show(MainActivity activity, League league) {
        AwardsView view = AwardsView.of(league);
        LinesDialog dialog = new LinesDialog(activity,
                activity.getString(view.decided() ? R.string.awards_title : R.string.awards_races_title)).subtitle(view.note());
        if (view.decided()) dialog.page(activity.getString(R.string.awards_winners), () -> winners(activity, view));
        for (AwardsView.Race race : view.races()) {
            dialog.page(race.title(), () -> lines(activity, race.candidates()));
        }
        for (AwardsView.HonorTeam team : view.teams()) {
            dialog.page(team.title(), () -> lines(activity, team.members()));
        }
        dialog.show();
    }

    private static List<Line> winners(MainActivity activity, AwardsView view) {
        List<Line> lines = new ArrayList<>();
        for (AwardsView.Race race : view.races()) {
            if (race.candidates().isEmpty()) continue;
            lines.add(Line.header(race.title()));
            lines.add(line(activity, race.candidates().get(0), race.candidates().get(0).position()));
        }
        return lines;
    }

    private static List<Line> lines(MainActivity activity, List<AwardsView.Candidate> candidates) {
        List<Line> lines = new ArrayList<>();
        for (AwardsView.Candidate c : candidates) lines.add(line(activity, c, c.rank() > 0 ? String.valueOf(c.rank()) : c.position()));
        return lines;
    }

    private static Line line(MainActivity activity, AwardsView.Candidate c, String lead) {
        String name = c.rank() > 0 && c.player() != null ? c.position() + " " + c.name() : c.name();
        return new Line(lead, name, c.school() + "\n" + c.line(), "", c.yours(), false, () -> {
            if (c.player() != null) PlayerProfileDialogController.showProfile(activity, c.player(), activity.userTeam);
            else activity.openCoachProfile(c.coach());
        });
    }
}
