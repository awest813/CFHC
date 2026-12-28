package antdroid.cfbcoach;

import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import positions.Player;
import simulation.AudioEvent;
import simulation.InjuryReportView;
import simulation.Team;

/** The user's injury report, where hurt players are asked to play or told to sit. */
public final class InjuryReportDialogController {

    private InjuryReportDialogController() {}

    public static void show(final MainActivity activity, final Team userTeam) {
        if (activity == null || userTeam == null) return;
        View root = activity.getLayoutInflater().inflate(R.layout.injury_report_dialog, null, false);
        AlertDialog dialog = Dialogs.builder(activity).setView(root).create();
        dialog.setOnDismissListener(d -> activity.refreshHomePage());
        activity.showImmersive(dialog);

        final InjuryReportView view = new InjuryReportView(userTeam);
        final TextView summary = root.findViewById(R.id.textInjurySummary);
        final RecyclerView list = root.findViewById(R.id.listInjuries);
        final View empty = root.findViewById(R.id.textInjuryEmpty);
        final List<Player> players = new ArrayList<>();
        final TransferDialogController.TransferPlayerAdapter adapter = new TransferDialogController.TransferPlayerAdapter(
                activity, players, InjuryReportView::injury, InjuryReportView::status);
        ui.RecyclerLists.setAdapter(list, adapter);

        final Runnable refresh = () -> {
            players.clear();
            players.addAll(view.players());
            adapter.notifyDataSetChanged();
            summary.setText(view.summary());
            empty.setVisibility(players.isEmpty() ? View.VISIBLE : View.GONE);
            list.setVisibility(players.isEmpty() ? View.GONE : View.VISIBLE);
        };
        ui.RecyclerLists.setOnItemClickListener(list, (parent, row, position, id) -> {
            if (position < 0 || position >= players.size()) return;
            activity.uiSounds().play(AudioEvent.UI_CLICK);
            showPlayer(activity, view, players.get(position), userTeam, refresh);
        });
        Button close = root.findViewById(R.id.buttonCloseInjuries);
        close.setOnClickListener(v -> {
            activity.uiSounds().play(AudioEvent.UI_BACK);
            dialog.dismiss();
        });
        refresh.run();
    }

    private static void showPlayer(MainActivity activity, InjuryReportView view, Player p, Team userTeam,
                                   Runnable refresh) {
        AlertDialog.Builder builder = Dialogs.builder(activity);
        builder.setTitle(p.position + " " + p.name)
                .setMessage(view.details(p))
                .setNeutralButton("Profile", (d, which) ->
                        PlayerProfileDialogController.showProfile(activity, p, userTeam))
                .setNegativeButton(R.string.dlg_close, null);
        String action = view.action(p);
        if (action != null) {
            builder.setPositiveButton(action, (d, which) -> {
                activity.uiSounds().play(AudioEvent.UI_TOGGLE);
                view.toggle(p);
                refresh.run();
                activity.resetUI();
            });
        }
        activity.showImmersive(builder.create());
    }
}
