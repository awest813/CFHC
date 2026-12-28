package antdroid.cfbcoach;

import androidx.appcompat.app.AlertDialog;
import android.view.View;
import android.widget.TextView;

import positions.Player;
import simulation.Team;

public final class PlayerProfileDialogController {
    private PlayerProfileDialogController() {}

    public static void showProfile(MainActivity activity, Player p, Team userTeam) {
        AlertDialog.Builder builder = Dialogs.builder(activity);
        builder.setView(activity.getLayoutInflater().inflate(R.layout.player_profile, null, false))
                .setPositiveButton(R.string.action_close, (dialog, which) -> {});

        if (userTeam != null && p.team == userTeam) {
            builder.setNegativeButton(R.string.profile_dev_plan, (dialog, which) -> PlayerDevelopmentDialogController.show(activity, p, userTeam));
            builder.setNeutralButton(R.string.profile_cut, (dialog, which) -> showCutDialog(activity, p, userTeam));
        }

        AlertDialog dialog = builder.create();
        dialog.setCancelable(false);
        activity.showImmersive(dialog);
        bindProfile(dialog, p);
    }

    static void showCutDialog(MainActivity activity, Player p, Team userTeam) {
        AlertDialog.Builder builder = Dialogs.builder(activity);
        builder.setTitle(R.string.profile_cut_title)
                .setMessage(activity.getString(R.string.profile_cut_message_format, p.position, p.getName()))
                .setPositiveButton(R.string.profile_cut_action, (dialog, which) -> {
                    userTeam.cutPlayer(p);
                    activity.resetUI();
                })
                .setNegativeButton(R.string.action_cancel, (dialog, which) -> {});
        AlertDialog dialog = builder.create();
        dialog.setCancelable(false);
        activity.showImmersive(dialog);
    }

    static void bindProfile(AlertDialog dialog, Player p) {
        final TextView ppPlayerName = dialog.findViewById(R.id.ppPlayerName);
        final TextView ppPosition = dialog.findViewById(R.id.ppPosition);
        final TextView ppClass = dialog.findViewById(R.id.ppClass);
        final TextView ppTeam = dialog.findViewById(R.id.ppTeam);
        final ui.components.StarGaugeView ppStars = dialog.findViewById(R.id.ppStars);
        final TextView ppHome = dialog.findViewById(R.id.ppHome);
        final TextView ppHeight = dialog.findViewById(R.id.ppHeight);
        final TextView ppWeight = dialog.findViewById(R.id.ppWeight);
        final TextView ppOverall = dialog.findViewById(R.id.ppOverall);

        final TextView ppAwarenessName = dialog.findViewById(R.id.ppAwarenessName);
        final TextView ppCharacterName = dialog.findViewById(R.id.ppCharacterName);
        final TextView ppDurabilityName = dialog.findViewById(R.id.ppDurabilityName);
        final TextView ppStatusName = dialog.findViewById(R.id.ppStatusName);
        final TextView ppAwareness = dialog.findViewById(R.id.ppAwarness);
        final TextView ppCharacter = dialog.findViewById(R.id.ppCharacter);
        final TextView ppDurability = dialog.findViewById(R.id.ppDurability);
        final TextView ppStatus = dialog.findViewById(R.id.ppStatus);

        final TextView ppAttr1Name = dialog.findViewById(R.id.ppAttr1Name);
        final TextView ppAttr1 = dialog.findViewById(R.id.ppAttr1);
        final TextView ppAttr2Name = dialog.findViewById(R.id.ppAttr2Name);
        final TextView ppAttr2 = dialog.findViewById(R.id.ppAttr2);
        final TextView ppAttr3Name = dialog.findViewById(R.id.ppAttr3Name);
        final TextView ppAttr3 = dialog.findViewById(R.id.ppAttr3);
        final TextView ppAttr4Name = dialog.findViewById(R.id.ppAttr4Name);
        final TextView ppAttr4 = dialog.findViewById(R.id.ppAttr4);

        final TextView ppDevPlan = dialog.findViewById(R.id.ppDevPlan);

        ppPlayerName.setText(p.getName());
        String[] a = p.getProfileBasics().split(",", -1);
        ppPosition.setText(PlatformUiHelper.valueAt(a, 0));
        final android.widget.ImageView ppAvatar = dialog.findViewById(R.id.ppAvatar);
        if (ppAvatar != null) {
            ppAvatar.setImageResource(PlayerSprites.avatarFor(PlatformUiHelper.valueAt(a, 0)));
        }
        ppClass.setText(PlatformUiHelper.valueAt(a, 1));
        ppTeam.setText(PlatformUiHelper.valueAt(a, 2));
        ppHome.setText(PlatformUiHelper.valueAt(a, 3));
        ppStars.setStars(simulation.RatingScale.parseStars(PlatformUiHelper.valueAt(a, 4)));
        ppHeight.setText(PlatformUiHelper.valueAt(a, 5));
        ppWeight.setText(PlatformUiHelper.valueAt(a, 6));
        ppOverall.setText(PlatformUiHelper.valueAt(a, 7));
        ppCharacter.setText(PlatformUiHelper.valueAt(a, 8));
        ppAwareness.setText(PlatformUiHelper.valueAt(a, 9));
        ppStatus.setText(PlatformUiHelper.valueAt(a, 10));
        ppDurability.setText(PlatformUiHelper.valueAt(a, 11));
        ppDevPlan.setText(PlatformUiHelper.valueAt(a, 12));

        String[] b = p.getPlayerRatings().split(",", -1);
        ppAttr1Name.setText(PlatformUiHelper.valueAt(b, 0));
        ppAttr1.setText(PlatformUiHelper.valueAt(b, 1));
        ppAttr2Name.setText(PlatformUiHelper.valueAt(b, 2));
        ppAttr2.setText(PlatformUiHelper.valueAt(b, 3));
        ppAttr3Name.setText(PlatformUiHelper.valueAt(b, 4));
        ppAttr3.setText(PlatformUiHelper.valueAt(b, 5));
        ppAttr4Name.setText(PlatformUiHelper.valueAt(b, 6));
        ppAttr4.setText(PlatformUiHelper.valueAt(b, 7));

        android.widget.LinearLayout tables = dialog.findViewById(R.id.ppStatTables);
        tables.removeAllViews();
        java.util.List<simulation.StatTable> stats = p.getStatTables();
        dialog.findViewById(R.id.ppCareerCard).setVisibility(stats.isEmpty() ? View.GONE : View.VISIBLE);
        for (simulation.StatTable table : stats) {
            ui.components.StatTableView view = new ui.components.StatTableView(tables.getContext());
            view.show(table);
            android.widget.LinearLayout.LayoutParams lp = new android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = tables.getResources().getDimensionPixelSize(R.dimen.cf_space_sm);
            tables.addView(view, lp);
        }
        ((ui.components.StatTableView) dialog.findViewById(R.id.ppRates)).show(p.getRateTable());
        ((TextView) dialog.findViewById(R.id.ppHonors)).setText(
                dialog.getContext().getString(R.string.profile_honors, p.getHonors()));
    }

    public static int checkAward(Team currentTeam, String player) {
        Player p = currentTeam.findTeamPlayer(player);
        if (p == null) return 0;
        if (p.wonHeisman) return 3;
        if (p.wonAllAmerican) return 2;
        if (p.wonAllConference) return 1;
        return 0;
    }

}
