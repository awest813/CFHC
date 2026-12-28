package antdroid.cfbcoach;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;

import staff.Staff;
import simulation.AthleticDepartment;
import simulation.BudgetPlan;
import simulation.CoachSkills;
import simulation.Team;

/**
 * The coach's skills, the budget plan, and what the athletic department has built.
 */
public final class CoachProgramDialogController {

    private CoachProgramDialogController() {
    }

    public static void show(final MainActivity activity, final Team userTeam) {
        if (userTeam == null || userTeam.getHeadCoach() == null) {
            return;
        }
        final Staff hc = userTeam.getHeadCoach();

        AlertDialog.Builder builder = Dialogs.builder(activity);
        // No builder title: the layout's header card already shows it.
        builder.setView(activity.getLayoutInflater().inflate(R.layout.coach_program_dialog, null, false));
        final AlertDialog dialog = builder.create();
        PlatformUiHelper.showImmersive(dialog);

        ((TextView) dialog.findViewById(R.id.textCoachProgramTitle)).setText(CoachSkills.PROGRAM_DIALOG_TITLE);
        ((TextView) dialog.findViewById(R.id.textCoachProgramHint)).setText(CoachSkills.PROGRAM_DIALOG_FOOTER_HINT);
        showSkills(activity, dialog, hc);

        simulation.NilCollectiveStatus nil = simulation.NilCollectiveStatus.of(userTeam);
        ((TextView) dialog.findViewById(R.id.textNilTier)).setText(nil.tierLabel());
        ((android.widget.ProgressBar) dialog.findViewById(R.id.progressNilNextTier)).setProgress(nil.progressPercent());
        ((TextView) dialog.findViewById(R.id.textNilEffects)).setText(nil.effectsLine());
        ((TextView) dialog.findViewById(R.id.textNilNext)).setText(nil.nextTierLine());

        ui.components.StatGridView department = dialog.findViewById(R.id.gridDepartment);
        department.clear();
        department.addCell(activity.getString(R.string.program_facilities),
                activity.getString(R.string.program_facilities_level, userTeam.getTeamFacilities()));
        department.addCell(activity.getString(R.string.program_stadium), AthleticDepartment.stadiumLabel(userTeam));

        Spinner planSpinner = dialog.findViewById(R.id.spinnerBudgetPlan);
        TextView planText = dialog.findViewById(R.id.textBudgetPlan);
        if (planSpinner != null && planText != null) {
            BudgetPlan[] plans = BudgetPlan.values();
            String[] planLabels = new String[plans.length];
            for (int i = 0; i < plans.length; i++) {
                planLabels[i] = plans[i].displayName();
            }
            ArrayAdapter<String> planAdapter = new ArrayAdapter<>(activity,
                    android.R.layout.simple_spinner_item, planLabels);
            planAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            planSpinner.setAdapter(planAdapter);
            planSpinner.setSelection(userTeam.getBudgetPlan().ordinal());
            Runnable describePlan = () -> planText.setText(userTeam.getBudgetPlan().shortDescription()
                    + "\n" + AthleticDepartment.outlook(userTeam));
            describePlan.run();
            planSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    userTeam.setBudgetPlan(plans[position]);
                    describePlan.run();
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {
                }
            });
        }

        dialog.findViewById(R.id.buttonCoachProgramClose).setOnClickListener(v -> dialog.dismiss());
    }

    /** One row per skill. Buying a rank redraws them all, since it spends the shared XP. */
    private static void showSkills(MainActivity activity, AlertDialog dialog, Staff coach) {
        ((TextView) dialog.findViewById(R.id.textCoachSkillXp))
                .setText(activity.getString(R.string.program_skill_xp_format, coach.coachSkillXp));
        ViewGroup list = dialog.findViewById(R.id.listCoachSkills);
        list.removeAllViews();
        for (CoachSkills.Skill skill : CoachSkills.skills(coach)) {
            View row = activity.getLayoutInflater().inflate(R.layout.coach_skill_row, list, false);
            ((TextView) row.findViewById(R.id.skillTitle)).setText(skill.title());
            ((TextView) row.findViewById(R.id.skillEffect)).setText(skill.effect());
            TextView rank = row.findViewById(R.id.skillRank);
            rank.setText(activity.getString(R.string.program_skill_rank, skill.rank(), CoachSkills.MAX_RANK));
            rank.setTextColor(ContextCompat.getColor(activity,
                    skill.rank() > 0 ? R.color.cf_emerald : R.color.cf_text_secondary));

            Button buy = row.findViewById(R.id.skillUpgrade);
            boolean affordable = skill.affordable(coach.coachSkillXp);
            buy.setText(skill.maxed() ? activity.getString(R.string.program_skill_max)
                    : activity.getString(R.string.program_skill_xp_format, skill.cost()));
            buy.setEnabled(affordable);
            buy.setTextColor(ContextCompat.getColor(activity, affordable ? R.color.cf_emerald : R.color.cf_text_muted));
            buy.setContentDescription(activity.getString(R.string.program_skill_upgrade_desc, skill.title(), buy.getText()));
            buy.setOnClickListener(v -> {
                if (coach.tryPurchaseCoachSkillRank(skill.branch())) showSkills(activity, dialog, coach);
            });
            list.addView(row);
        }
    }
}
