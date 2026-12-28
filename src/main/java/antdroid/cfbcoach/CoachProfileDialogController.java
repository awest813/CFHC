package antdroid.cfbcoach;

import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import staff.Staff;
import ui.components.StatGridView;
import ui.components.StatTableView;

public final class CoachProfileDialogController {
    private CoachProfileDialogController() {}

    public static void showProfile(MainActivity activity, Staff p, Runnable onHistoryClick) {
        AlertDialog.Builder builder = Dialogs.builder(activity);
        builder.setTitle(p.getName())
                .setView(activity.getLayoutInflater().inflate(R.layout.coach_profile, null, false))
                .setPositiveButton(R.string.action_close, (dialog, which) -> {})
                .setNeutralButton(R.string.coach_profile_history, (dialog, which) -> onHistoryClick.run());
        if (activity.simLeague.isCareerMode() && activity.userTeam != null && p == activity.userTeam.getHeadCoach()) {
            builder.setNegativeButton(R.string.contract_open, (dialog, which) -> activity.showContract());
        }

        AlertDialog dialog = builder.create();
        dialog.setCancelable(false);
        activity.showImmersive(dialog);
        bindProfile(activity, dialog, p);
    }

    private static void bindProfile(MainActivity activity, AlertDialog dialog, Staff p) {
        boolean employed = p.team != null && !p.retired;
        text(dialog, R.id.cpPosition, p.position);
        text(dialog, R.id.cpClass, activity.getString(R.string.coach_profile_age, p.age));
        text(dialog, R.id.cpTeam, employed ? p.team.getName() : p.getCoachStatus());
        text(dialog, R.id.cpOverall, String.valueOf(p.ratOvr));

        StatGridView job = dialog.findViewById(R.id.cpJob);
        job.clear();
        job.addCell(activity.getString(R.string.dlg_coach_record), p.getWins() + "-" + p.getLosses());
        if (employed) {
            job.addCell(activity.getString(R.string.coach_profile_contract), activity.getString(
                    R.string.coach_profile_contract_year, p.contractYear + 1, p.contractLength));
            job.addCell(activity.getString(R.string.coach_profile_status), p.coachStatus());
        }

        // Coordinators carry no prestige of their own: only a head coach answers for the program's.
        boolean head = employed && p.team.getHeadCoach() == p;
        TextView prestige = dialog.findViewById(R.id.cpPrestige);
        prestige.setVisibility(head ? android.view.View.VISIBLE : android.view.View.GONE);
        if (head) {
            int now = p.team.getTeamPrestige();
            int change = now - p.baselinePrestige;
            prestige.setText(change == 0 ? activity.getString(R.string.coach_profile_prestige_same, now)
                    : activity.getString(R.string.coach_profile_prestige, now, change));
        }

        StatGridView ratings = dialog.findViewById(R.id.cpRatings);
        ratings.clear();
        ratings.addCell(activity.getString(R.string.coach_profile_offense), String.valueOf(p.ratOff));
        ratings.addCell(activity.getString(R.string.coach_profile_defense), String.valueOf(p.ratDef));
        ratings.addCell(activity.getString(R.string.coach_profile_recruiting), String.valueOf(p.ratTalent));
        ratings.addCell(activity.getString(R.string.coach_profile_discipline), String.valueOf(p.ratDiscipline));
        text(dialog, R.id.cpSchemes, activity.getString(R.string.coach_profile_schemes,
                p.offPlaybook[p.offStrat], p.defPlaybook[p.defStrat]));

        ((StatTableView) dialog.findViewById(R.id.cpPostseason)).show(p.getPostseasonTable());
        text(dialog, R.id.cpHonors, activity.getString(R.string.coach_profile_honors,
                p.getCoachHonors(), p.getPlayerHonors()));
    }

    private static void text(AlertDialog dialog, int id, String value) {
        ((TextView) dialog.findViewById(id)).setText(value);
    }
}
