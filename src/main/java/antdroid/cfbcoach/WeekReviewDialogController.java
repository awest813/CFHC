package antdroid.cfbcoach;

import java.util.ArrayList;
import java.util.List;

import simulation.MatchupView;
import simulation.StatTable;
import simulation.Team;
import simulation.WeekReview;
import ui.LineList;

/** The page after a week is played ({@link WeekReview}). */
public final class WeekReviewDialogController {

    private WeekReviewDialogController() {
    }

    public static void show(MainActivity activity, WeekReview review, Team user) {
        LinesDialog dialog = new LinesDialog(activity, review.title)
                .page("", () -> lines(activity, review, user))
                .positive(R.string.review_continue, () -> { });
        if (review.game != null) {
            dialog.neutral(R.string.review_box_score, () -> GameDialogController.show(activity, review.game, user));
        }
        dialog.show();
    }

    private static List<LineList.Line> lines(MainActivity activity, WeekReview review, Team user) {
        List<LineList.Line> out = new ArrayList<>();
        if (!review.result.isEmpty()) {
            out.add(new LineList.Line("", review.result, String.join("\n", review.leaders),
                    user.getWins() + "-" + user.getLosses(), review.outcome > 0, false, null));
        }
        if (review.next != null) {
            MatchupView next = new MatchupView(review.next, user);
            out.add(LineList.Line.header(activity.getString(R.string.review_next)));
            out.add(new LineList.Line("", next.title(), next.note(), next.favorite().replace(" to win", ""), false, false,
                    () -> GameDialogController.show(activity, review.next, user)));
        }
        notes(out, activity.getString(R.string.review_headlines), review.headlines);
        notes(out, activity.getString(R.string.review_injuries), review.injuries);

        List<List<String>> rows = new ArrayList<>();
        for (WeekReview.Ranked r : review.poll) {
            rows.add(List.of(r.rank() + ". " + r.team().getName(), r.record(),
                    r.entered() ? activity.getString(R.string.review_new) : r.move() == 0 ? "" : (r.move() > 0 ? "+" : "\u2212") + Math.abs(r.move())));
        }
        out.add(LineList.Line.table(new StatTable(activity.getString(R.string.review_poll),
                List.of(activity.getString(R.string.review_record), activity.getString(R.string.review_move)), rows)));
        return out;
    }

    private static void notes(List<LineList.Line> out, String title, List<String> lines) {
        if (lines.isEmpty()) return;
        out.add(LineList.Line.header(title));
        for (String line : lines) out.add(LineList.Line.note(line));
    }
}
