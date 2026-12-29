package antdroid.cfbcoach;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import simulation.GameCoachPlan.FourthDownCall;
import simulation.GameCoachPlan.HalftimeFocus;
import simulation.GamedayPlan;
import simulation.League;
import ui.LineList;

/**
 * Interactive gameday coaching on Android. Desktop pauses the sim for a live
 * dialog at each checkpoint; Android simulates the week on the UI thread and
 * cannot block, so the coach sets a {@link GamedayPlan} before kickoff (fourth
 * downs, halftime if trailing / leading, crunch time if trailing / leading)
 * and the engine applies it at each checkpoint of every user game.
 */
final class GamedayPlanDialogController {

    private static final String PREFS = "cfhc_home";
    private static final String KEY_PLAN = "cfhc_gameday_plan";

    private GamedayPlanDialogController() {
    }

    /** Reads the saved plan and installs it on the league (or clears the hook when empty). */
    static void install(Context context, League league) {
        if (league == null) {
            return;
        }
        GamedayPlan plan = load(context);
        league.setGameCoachListener(plan.isEmpty() ? null : plan);
    }

    static GamedayPlan load(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return GamedayPlan.decode(prefs.getString(KEY_PLAN, null));
    }

    private static void save(Context context, GamedayPlan plan) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_PLAN, plan.encode()).apply();
    }

    /** Every choice on one page; each is kept as soon as it is made. */
    static void show(MainActivity activity, League league) {
        new LinesDialog(activity, activity.getString(R.string.menu_gameday_plan))
                .subtitle(activity.getString(R.string.gameday_subtitle))
                .page("", () -> lines(activity, league))
                .show();
    }

    private static List<LineList.Line> lines(MainActivity activity, League league) {
        GamedayPlan plan = load(activity);
        List<LineList.Line> out = new ArrayList<>();
        Choices fourth = new Choices(activity, league, plan, out, R.string.gameday_fourth_title);
        fourth.add(R.string.gameday_staff, R.string.gameday_fourth_staff_body, plan.fourthDownBias == 0, () -> plan.fourthDownBias = 0);
        fourth.add(R.string.gameday_fourth_aggressive, R.string.gameday_fourth_aggressive_body, plan.fourthDownBias > 0, () -> plan.fourthDownBias = 1);
        fourth.add(R.string.gameday_fourth_cautious, R.string.gameday_fourth_cautious_body, plan.fourthDownBias < 0, () -> plan.fourthDownBias = -1);

        half(new Choices(activity, league, plan, out, R.string.gameday_half_trailing_title), plan.halftimeIfTrailing, f -> plan.halftimeIfTrailing = f);
        half(new Choices(activity, league, plan, out, R.string.gameday_half_leading_title), plan.halftimeIfLeading, f -> plan.halftimeIfLeading = f);

        Choices behind = new Choices(activity, league, plan, out, R.string.gameday_crunch_trailing_title);
        FourthDownCall was = plan.crunchIfTrailing;
        behind.add(R.string.gameday_staff, R.string.gameday_crunch_staff_body, was == FourthDownCall.AUTO, () -> plan.crunchIfTrailing = FourthDownCall.AUTO);
        behind.add(R.string.gameday_crunch_go, R.string.gameday_crunch_go_body, was == FourthDownCall.GO_FOR_IT, () -> plan.crunchIfTrailing = FourthDownCall.GO_FOR_IT);
        behind.add(R.string.gameday_crunch_fg, R.string.gameday_crunch_fg_body, was == FourthDownCall.FIELD_GOAL, () -> plan.crunchIfTrailing = FourthDownCall.FIELD_GOAL);

        Choices ahead = new Choices(activity, league, plan, out, R.string.gameday_crunch_leading_title);
        FourthDownCall now = plan.crunchIfLeading;
        ahead.add(R.string.gameday_staff, R.string.gameday_crunch_staff_body, now == FourthDownCall.AUTO, () -> plan.crunchIfLeading = FourthDownCall.AUTO);
        ahead.add(R.string.gameday_crunch_go, R.string.gameday_crunch_go_body, now == FourthDownCall.GO_FOR_IT, () -> plan.crunchIfLeading = FourthDownCall.GO_FOR_IT);
        ahead.add(R.string.gameday_crunch_punt, R.string.gameday_crunch_punt_body, now == FourthDownCall.PUNT, () -> plan.crunchIfLeading = FourthDownCall.PUNT);
        return out;
    }

    private static void half(Choices choices, HalftimeFocus was, Consumer<HalftimeFocus> set) {
        choices.add(R.string.gameday_staff, R.string.gameday_half_staff_body, was == HalftimeFocus.NONE, () -> set.accept(HalftimeFocus.NONE));
        choices.add(R.string.gameday_half_attack, R.string.gameday_half_attack_body, was == HalftimeFocus.AGGRESSIVE, () -> set.accept(HalftimeFocus.AGGRESSIVE));
        choices.add(R.string.gameday_half_control, R.string.gameday_half_control_body, was == HalftimeFocus.CONSERVATIVE, () -> set.accept(HalftimeFocus.CONSERVATIVE));
    }

    /** One decision: a heading, then a line for each answer. */
    private static final class Choices {
        private final MainActivity activity;
        private final League league;
        private final GamedayPlan plan;
        private final List<LineList.Line> lines;

        Choices(MainActivity activity, League league, GamedayPlan plan, List<LineList.Line> lines, int title) {
            this.activity = activity;
            this.league = league;
            this.plan = plan;
            this.lines = lines;
            lines.add(LineList.Line.header(activity.getString(title)));
        }

        void add(int title, int body, boolean current, Runnable choose) {
            LineList.Line line = new LineList.Line("", activity.getString(title), activity.getString(body), "", current, false, null);
            lines.add(current ? line : line.withButton(activity.getString(R.string.gameday_choose), () -> {
                choose.run();
                save(activity, plan);
                install(activity, league);
            }));
        }
    }
}
