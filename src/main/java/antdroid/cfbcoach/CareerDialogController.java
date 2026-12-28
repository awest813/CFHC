package antdroid.cfbcoach;

import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import simulation.CoachMarket;
import simulation.CoachReview;
import simulation.ContractView;
import simulation.League;
import simulation.StaffSearch;
import simulation.StatTable;
import simulation.Team;
import staff.HeadCoach;

/** The coach's career on the phone: contract, job offers, coordinator hires, retirement and the season goals. */
public final class CareerDialogController {
    private CareerDialogController() {}

    /** The user's contract and how the school would judge the coach today; also opened from the coach's own profile. */
    public static void showContract(MainActivity activity, Team team, Runnable onNews) {
        ContractView v = ContractView.of(team);
        if (v == null) return;
        List<List<String>> rows = new ArrayList<>();
        for (CoachReview.Factor f : v.factors()) rows.add(List.of(f.text(), ContractView.points(f.points())));
        new FactsDialog(activity, v.headline())
                .lead(v.fired() ? "" : v.status().note())
                .fact(R.string.contract_years_left, v.years())
                .fact(R.string.contract_salary, v.salary())
                .fact(R.string.contract_approval, v.approval() + "%")
                .fact(R.string.contract_status, v.fired() ? activity.getString(R.string.contract_let_go) : v.status().label())
                .note(v.fired() ? "" : v.due() + ".")
                .table(new StatTable(v.fired() ? v.asOf() : v.asOf() + ": " + v.outlook(), List.of(""), rows))
                .positive(R.string.action_ok, () -> {})
                .negative(R.string.contract_news, onNews)
                .show();
    }

    public static void showRetirementQuestion(MainActivity activity, HeadCoach coach, Runnable onContinue,
                                               Runnable onReincarnate, Runnable onRetire) {
        career(activity, coach, activity.getString(R.string.retire_title))
                .lead(activity.getString(R.string.retire_question, coach.age))
                .positive(R.string.retire_continue, onContinue)
                .neutral(R.string.retire_new_coach, onReincarnate)
                .negative(R.string.retire_now, onRetire)
                .show();
    }

    public static void showRetireSummary(MainActivity activity, HeadCoach coach, Runnable onExit) {
        career(activity, coach, coach.name).positive(R.string.retire_exit, onExit).show();
    }

    /** Where the next coach starts: here, or at one of the schools that are hiring. */
    public static void showNewCoach(MainActivity activity, HeadCoach old, Team team, Runnable onStay, Runnable onLook) {
        career(activity, old, activity.getString(R.string.retire_new_coach_title))
                .lead(activity.getString(R.string.retire_new_coach_lead, old.name, team.getName()))
                .positive(R.string.retire_new_coach_stay, onStay)
                .neutral(R.string.retire_new_coach_look, onLook)
                .show();
    }

    private static FactsDialog career(MainActivity activity, HeadCoach c, String title) {
        return new FactsDialog(activity, title)
                .fact(R.string.dlg_coach_record, c.getWins() + "-" + c.getLosses())
                .fact(R.string.retire_win_pct, String.format(Locale.ROOT, "%.0f%%", c.getWinPCT()))
                .fact(R.string.retire_titles, String.valueOf(c.getNCWins()))
                .fact(R.string.retire_conf_titles, String.valueOf(c.getConfWins()))
                .fact(R.string.retire_bowls, String.valueOf(c.getBowlWins()))
                .fact(R.string.retire_seasons, String.valueOf(c.year));
    }

    /**
     * The head coaching jobs on offer; a tap opens one before anything is signed.
     *
     * @param onStay turning them all down, or null for a coach who has been let go
     */
    public static void showJobOffers(MainActivity activity, String subtitle, List<CoachMarket.Offer> offers,
                                      Consumer<CoachMarket.Offer> onTake, Runnable onStay) {
        List<ChoiceCardDialog.Choice> choices = new ArrayList<>();
        for (CoachMarket.Offer o : offers) {
            choices.add(new ChoiceCardDialog.Choice(o.name(), o.stepText(), activity.getString(R.string.offer_line,
                    o.conference(), o.prestige(), o.prestigeRank(), o.record(), o.opening())));
        }
        showChoiceList(activity, activity.getString(R.string.offer_title), subtitle,
                onStay == null ? null : activity.getString(R.string.offer_stay), onStay, choices, item -> {
            CoachMarket.Offer o = offers.get(item);
            new FactsDialog(activity, o.name())
                    .lead(activity.getString(R.string.offer_lead, o.conference(), o.record(), o.opening()))
                    .fact(R.string.offer_prestige, o.prestige() + " (#" + o.prestigeRank() + ")")
                    .fact(R.string.offer_step, o.stepText())
                    .fact(R.string.offer_contract, activity.getString(R.string.offer_years, o.years()))
                    .fact(R.string.contract_salary, o.salary())
                    .note(o.goal() + ".\n" + o.roster() + ".")
                    .positive(R.string.offer_take, () -> onTake.accept(o))
                    .negative(R.string.offer_back, () -> showJobOffers(activity, subtitle, offers, onTake, onStay))
                    .show();
        });
    }

    /** Fills or renews the given coordinator jobs, one list after another. */
    public static void showStaffSearch(MainActivity activity, League league, List<StaffSearch.Side> sides, Runnable onDone) {
        if (sides.isEmpty()) {
            onDone.run();
            return;
        }
        Team team = league.userTeam;
        StaffSearch.Side side = sides.get(0);
        List<StaffSearch.Candidate> list = StaffSearch.candidates(league, team, side);
        List<ChoiceCardDialog.Choice> choices = new ArrayList<>();
        for (StaffSearch.Candidate c : list) {
            choices.add(new ChoiceCardDialog.Choice(c.name(), String.valueOf(c.rating()), activity.getString(
                    c.fits() ? R.string.staff_line_fits : R.string.staff_line, c.background(), c.age(), c.scheme())));
        }
        showChoiceList(activity, side.title(), activity.getString(R.string.staff_subtitle), null, null, choices, item -> {
            StaffSearch.choose(league, team, side, list.get(item));
            showStaffSearch(activity, league, sides.subList(1, sides.size()), onDone);
        });
    }

    public static void showSeasonGoalsDialog(MainActivity activity, String goals, int projectedRank,
                                             String projectedRecord, String conferenceFinish,
                                             Runnable onSave) {
        android.view.View content = android.view.LayoutInflater.from(activity)
                .inflate(R.layout.season_goals_dialog, null, false);
        ((android.widget.TextView) content.findViewById(R.id.goalsPill))
                .setText(activity.getString(R.string.goals_pill, activity.simLeague.getYear()));
        ((android.widget.TextView) content.findViewById(R.id.goalsRank))
                .setText(projectedRank > 0 ? "#" + projectedRank : "\u2014");
        ((android.widget.TextView) content.findViewById(R.id.goalsRecord))
                .setText(projectedRecord == null || projectedRecord.isEmpty() ? "\u2014" : projectedRecord);
        ((android.widget.TextView) content.findViewById(R.id.goalsConference))
                .setText(conferenceFinish == null ? "" : conferenceFinish);
        ((android.widget.TextView) content.findViewById(R.id.goalsBody))
                .setText(goals == null ? "" : goals.trim());

        AlertDialog.Builder builder = Dialogs.builder(activity)
                .setView(content)
                .setPositiveButton(R.string.goals_continue, (dialog, which) -> {})
                .setNegativeButton(R.string.goals_save, (dialog, which) -> {
                    if (onSave != null) onSave.run();
                });
        builder.setCancelable(false);
        AlertDialog dialog = builder.create();
        dialog.setCancelable(false);
        activity.showImmersive(dialog);
    }

    /** One card per choice; a tap picks it. */
    private static void showChoiceList(MainActivity activity, String title, String subtitle,
                                        String negative, Runnable onNegative,
                                        java.util.List<ChoiceCardDialog.Choice> choices,
                                        Consumer<Integer> onSelect) {
        android.view.View content = activity.getLayoutInflater()
                .inflate(R.layout.simple_list_dialog, null, false);
        AlertDialog.Builder builder = Dialogs.builder(activity)
                .setView(content)
                .setCancelable(false);
        if (negative != null) {
            builder.setNegativeButton(negative, (dialog, which) -> {
                if (onNegative != null) onNegative.run();
            });
        }
        AlertDialog dialog = builder.create();
        dialog.setCancelable(false);
        activity.showImmersive(dialog);
        PlatformUiHelper.bindSimpleListDialogShell(dialog, title, subtitle);
        androidx.recyclerview.widget.RecyclerView list = dialog.findViewById(R.id.listViewDialog);
        ui.RecyclerLists.setAdapter(list, new android.widget.ArrayAdapter<ChoiceCardDialog.Choice>(
                activity, R.layout.choice_card_row, choices) {
            @Override
            public android.view.View getView(int position, android.view.View convertView,
                                              android.view.ViewGroup parent) {
                android.view.View row = convertView != null ? convertView
                        : android.view.LayoutInflater.from(getContext())
                        .inflate(R.layout.choice_card_row, parent, false);
                ChoiceCardDialog.Choice choice = getItem(position);
                TextView rowTitle = row.findViewById(R.id.choiceRowTitle);
                TextView badge = row.findViewById(R.id.choiceRowBadge);
                TextView body = row.findViewById(R.id.choiceRowBody);
                rowTitle.setText(choice != null ? choice.title : "");
                bindChoiceText(badge, choice != null ? choice.badge : null);
                bindChoiceText(body, choice != null ? choice.body : null);
                return row;
            }
        });
        ui.RecyclerLists.setOnItemClickListener(list, (parent, view, position, id) -> {
            dialog.dismiss();
            if (onSelect != null) onSelect.accept(position);
        });
    }

    private static void bindChoiceText(TextView view, String text) {
        if (view == null) return;
        if (text == null || text.trim().isEmpty()) {
            view.setVisibility(android.view.View.GONE);
            view.setText("");
        } else {
            view.setVisibility(android.view.View.VISIBLE);
            view.setText(text.trim());
        }
    }

    public static void showSimpleMessage(MainActivity activity, String title, String message) {
        AlertDialog.Builder builder = Dialogs.builder(activity);
        builder.setMessage(message)
                .setTitle(title)
                .setPositiveButton(R.string.action_ok, (dialog, which) -> {});
        AlertDialog dialog = builder.create();
        dialog.setCancelable(false);
        activity.showImmersive(dialog);
        setDialogMessageTextSize(dialog);
    }

    static void setDialogMessageTextSize(AlertDialog dialog) {
        TextView textView = dialog.findViewById(android.R.id.message);
        if (textView != null) {
            textView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
        }
    }
}
