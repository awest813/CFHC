package antdroid.cfbcoach;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import positions.Player;
import simulation.AudioEvent;
import simulation.League;
import simulation.Team;
import simulation.TransferPortalView;
import simulation.TransferSummaryLine;

/**
 * Modern controller for the Transfer Portal and Redshirt Registry on Android.
 * Features an interactive transfer browser matching desktop functionality with tap-to-inspect profiles.
 */
public final class TransferDialogController {

    private static final String[] TRANSFER_MODES = {
            "Portal Registry",
            "Your Program Transfers",
            "League Transfer Summary"
    };

    private TransferDialogController() {}

    public static void showTransfers(final MainActivity activity, final League simLeague, final Team userTeam) {
        if (activity == null || simLeague == null) return;

        AlertDialog.Builder builder = Dialogs.builder(activity);
        View dialogView = activity.getLayoutInflater().inflate(R.layout.transfer_portal_dialog, null, false);
        builder.setView(dialogView);

        final AlertDialog dialog = builder.create();
        dialog.setCancelable(true);
        activity.showImmersive(dialog);

        final TransferPortalView view = new TransferPortalView(simLeague);
        final Spinner spinnerMode = dialogView.findViewById(R.id.spinnerTransferMode);
        final Spinner spinnerPos = dialogView.findViewById(R.id.spinnerTransferPos);
        final View layoutStatus = dialogView.findViewById(R.id.layoutTransferStatus);
        final View layoutRegistry = dialogView.findViewById(R.id.layoutTransferRegistry);
        final ScrollView scrollSummary = dialogView.findViewById(R.id.scrollTransferSummary);
        final TextView textCount = dialogView.findViewById(R.id.textTransferCount);
        final TextView textHint = dialogView.findViewById(R.id.textTransferTapHint);
        final TextView textEmpty = dialogView.findViewById(R.id.textTransferEmpty);
        final androidx.recyclerview.widget.RecyclerView listPlayers = dialogView.findViewById(R.id.listTransferPlayers);
        final Button buttonClose = dialogView.findViewById(R.id.buttonCloseTransfer);

        PlatformUiHelper.avoidSpinnerDropdownFocus(spinnerMode);
        PlatformUiHelper.avoidSpinnerDropdownFocus(spinnerPos);

        // Populate Mode Adapter
        ArrayAdapter<String> modeAdapter = new ArrayAdapter<>(activity,
                android.R.layout.simple_spinner_item, TRANSFER_MODES);
        modeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerMode.setAdapter(modeAdapter);

        // Populate Position Filter Adapter
        ArrayAdapter<String> posAdapter = new ArrayAdapter<>(activity,
                android.R.layout.simple_spinner_item, view.filters());
        posAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerPos.setAdapter(posAdapter);

        final List<Player> displayedPlayers = new ArrayList<>();
        final TransferPlayerAdapter playerAdapter = new TransferPlayerAdapter(activity, displayedPlayers, view::statusLine);
        ui.RecyclerLists.setAdapter(listPlayers, playerAdapter);

        final Runnable updateRegistryList = () -> {
            displayedPlayers.clear();
            displayedPlayers.addAll(view.players((String) spinnerPos.getSelectedItem()));
            playerAdapter.notifyDataSetChanged();
            textCount.setText(activity.getString(R.string.dlg_portal_count, displayedPlayers.size()));
            if (textHint != null) {
                textHint.setText(view.open() || view.hasRequests() ? view.offersLine() : activity.getString(R.string.player_search_tap_hint));
            }
            if (displayedPlayers.isEmpty()) {
                textEmpty.setText(view.players(null).isEmpty() ? R.string.dlg_portal_empty : R.string.dlg_portal_no_match);
                textEmpty.setVisibility(View.VISIBLE);
                listPlayers.setVisibility(View.GONE);
            } else {
                textEmpty.setVisibility(View.GONE);
                listPlayers.setVisibility(View.VISIBLE);
            }
        };

        final AdapterView.OnItemClickListener openPlayer = (parent, itemView, index, itemId) -> {
            activity.uiSounds().play(AudioEvent.UI_CLICK);
            if (index < 0 || index >= displayedPlayers.size()) return;
            Player p = displayedPlayers.get(index);
            if (view.isRequest(p)) {
                showRequestPrompt(activity, simLeague, view, p, userTeam, updateRegistryList);
            } else if (view.open()) {
                showOfferPrompt(activity, view, p, userTeam, updateRegistryList);
            } else {
                PlayerProfileDialogController.showProfile(activity, p, userTeam);
            }
        };

        spinnerPos.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateRegistryList.run();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        spinnerMode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                activity.uiSounds().play(AudioEvent.UI_TOGGLE);
                if (position == 0) {
                    // Portal Registry
                    spinnerPos.setVisibility(View.VISIBLE);
                    layoutStatus.setVisibility(View.VISIBLE);
                    if (textHint != null) textHint.setVisibility(View.VISIBLE);
                    layoutRegistry.setVisibility(View.VISIBLE);
                    scrollSummary.setVisibility(View.GONE);
                    ui.RecyclerLists.setOnItemClickListener(listPlayers, openPlayer);
                    ui.RecyclerLists.setAdapter(listPlayers, playerAdapter);
                    updateRegistryList.run();
                } else if (position == 1) {
                    showSummary(activity, simLeague.userTransfers,
                            "No transfers involving your program this cycle.",
                            spinnerPos, layoutStatus, textHint, layoutRegistry, scrollSummary,
                            listPlayers, textCount, textEmpty);
                } else {
                    showSummary(activity, simLeague.sumTransfers,
                            "No league-wide transfer summary available yet.",
                            spinnerPos, layoutStatus, textHint, layoutRegistry, scrollSummary,
                            listPlayers, textCount, textEmpty);
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        ui.RecyclerLists.setOnItemClickListener(listPlayers, openPlayer);

        buttonClose.setOnClickListener(v -> {
            activity.uiSounds().play(AudioEvent.UI_BACK);
            dialog.dismiss();
        });

        // Initialize view. A portal that has resolved is empty: open on the results.
        updateRegistryList.run();
        if (view.players(null).isEmpty() && simLeague.sumTransfers != null && !simLeague.sumTransfers.trim().isEmpty()) {
            boolean mine = TransferSummaryLine.playerCount(TransferSummaryLine.parse(simLeague.userTransfers)) > 0;
            spinnerMode.setSelection(mine ? 1 : 2);
        }
    }

    /** Answers a player who asked to join: the requests left open when the game was last closed. */
    private static void showRequestPrompt(MainActivity activity, League league, TransferPortalView view, Player p,
                                          Team userTeam, Runnable refresh) {
        AlertDialog.Builder builder = Dialogs.builder(activity);
        builder.setTitle("Transfer Request")
                .setMessage(TransferPortalView.requestText(league, p))
                .setNeutralButton("Profile", (d, which) ->
                        PlayerProfileDialogController.showProfile(activity, p, userTeam))
                .setNegativeButton("Decline", (d, which) -> {
                    view.answer(p, false);
                    refresh.run();
                })
                .setPositiveButton("Accept", (d, which) -> {
                    view.answer(p, true);
                    refresh.run();
                    activity.resetUI();
                });
        activity.showImmersive(builder.create());
    }

    /** Offer, withdraw or read more about one portal player. */
    private static void showOfferPrompt(MainActivity activity, TransferPortalView view, Player p, Team userTeam,
                                        Runnable refresh) {
        AlertDialog.Builder builder = Dialogs.builder(activity);
        builder.setTitle(p.position + " " + p.name)
                .setMessage(view.details(p))
                .setNeutralButton("Profile", (d, which) ->
                        PlayerProfileDialogController.showProfile(activity, p, userTeam))
                .setNegativeButton(R.string.dlg_close, null);
        String action = view.offerAction(p);
        if (action != null) {
            builder.setPositiveButton(action, (d, which) -> {
                activity.uiSounds().play(AudioEvent.UI_TOGGLE);
                view.toggleOffer(p);
                refresh.run();
            });
        }
        activity.showImmersive(builder.create());
    }

    public static void showRedshirtList(final MainActivity activity, final League simLeague, final Team userTeam) {
        if (activity == null || userTeam == null) return;

        List<Player> redshirtPlayers = new ArrayList<>();
        for (Player p : userTeam.getAllPlayers()) {
            if (p.isRedshirt) {
                redshirtPlayers.add(p);
            }
        }

        AlertDialog.Builder builder = Dialogs.builder(activity);
        View dialogView = activity.getLayoutInflater().inflate(R.layout.player_search_dialog, null, false);
        builder.setView(dialogView);

        final AlertDialog dialog = builder.create();
        dialog.setCancelable(true);
        activity.showImmersive(dialog);

        // Customize player search shell for redshirt review
        final TextView titleView = dialogView.findViewById(R.id.editPlayerSearchName);
        titleView.setVisibility(View.GONE);
        final View spinnerRow = dialogView.findViewById(R.id.spinnerSearchPos).getRootView();
        dialogView.findViewById(R.id.spinnerSearchPos).setVisibility(View.GONE);
        dialogView.findViewById(R.id.spinnerSearchClass).setVisibility(View.GONE);
        dialogView.findViewById(R.id.spinnerSearchOvr).setVisibility(View.GONE);
        dialogView.findViewById(R.id.spinnerSearchTeam).setVisibility(View.GONE);

        final TextView textCount = dialogView.findViewById(R.id.textSearchResultCount);
        final TextView textEmpty = dialogView.findViewById(R.id.textSearchEmpty);
        final androidx.recyclerview.widget.RecyclerView listResults = dialogView.findViewById(R.id.listSearchResults);
        final Button buttonClose = dialogView.findViewById(R.id.buttonCloseSearch);

        textCount.setText(String.format(Locale.ROOT, "%d Active Redshirts", redshirtPlayers.size()));

        if (redshirtPlayers.isEmpty()) {
            textEmpty.setText("No players are currently redshirted for this season.");
            textEmpty.setVisibility(View.VISIBLE);
            listResults.setVisibility(View.GONE);
        } else {
            textEmpty.setVisibility(View.GONE);
            listResults.setVisibility(View.VISIBLE);
            final TransferPlayerAdapter adapter = new TransferPlayerAdapter(activity, redshirtPlayers, p -> "Redshirt");
            ui.RecyclerLists.setAdapter(listResults, adapter);
            ui.RecyclerLists.setOnItemClickListener(listResults, (parent, view, position, id) -> {
                activity.uiSounds().play(AudioEvent.UI_CLICK);
                if (position >= 0 && position < redshirtPlayers.size()) {
                    Player p = redshirtPlayers.get(position);
                    PlayerProfileDialogController.showProfile(activity, p, userTeam);
                }
            });
        }

        buttonClose.setOnClickListener(v -> {
            activity.uiSounds().play(AudioEvent.UI_BACK);
            dialog.dismiss();
        });
    }

    private static void showSummary(MainActivity activity, String raw, String emptyCopy,
                                     Spinner spinnerPos, View layoutStatus, TextView textHint,
                                     View layoutRegistry, ScrollView scrollSummary, androidx.recyclerview.widget.RecyclerView listPlayers,
                                     TextView textCount, TextView textEmpty) {
        spinnerPos.setVisibility(View.GONE);
        layoutStatus.setVisibility(View.VISIBLE);
        if (textHint != null) textHint.setVisibility(View.GONE);
        scrollSummary.setVisibility(View.GONE);
        layoutRegistry.setVisibility(View.VISIBLE);
        List<TransferSummaryLine> rows = TransferSummaryLine.parse(raw);
        int players = TransferSummaryLine.playerCount(rows);
        textCount.setText(activity.getResources().getQuantityString(R.plurals.dlg_portal_summary_count, players, players));
        ui.RecyclerLists.setOnItemClickListener(listPlayers, null);
        if (players == 0) {
            textEmpty.setText(emptyCopy);
            textEmpty.setVisibility(View.VISIBLE);
            listPlayers.setVisibility(View.GONE);
        } else {
            textEmpty.setVisibility(View.GONE);
            listPlayers.setVisibility(View.VISIBLE);
            ui.RecyclerLists.setAdapter(listPlayers, new TransferSummaryAdapter(activity, rows));
        }
    }

    private static class TransferSummaryAdapter extends ArrayAdapter<TransferSummaryLine> {
        private final Context context;
        private final List<TransferSummaryLine> rows;

        TransferSummaryAdapter(Context context, List<TransferSummaryLine> rows) {
            super(context, R.layout.transfer_summary_row, rows);
            this.context = context;
            this.rows = rows;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View row = convertView;
            if (row == null) {
                row = LayoutInflater.from(context).inflate(R.layout.transfer_summary_row, parent, false);
            }
            TransferSummaryLine line = rows.get(position);
            TextView section = row.findViewById(R.id.transferSection);
            View card = row.findViewById(R.id.transferSummaryCard);
            if (line.section) {
                section.setVisibility(View.VISIBLE);
                section.setText(line.sectionTitle);
                card.setVisibility(View.GONE);
                return row;
            }
            section.setVisibility(View.GONE);
            card.setVisibility(View.VISIBLE);
            ((TextView) row.findViewById(R.id.transferSummaryPos)).setText(line.position);
            ((TextView) row.findViewById(R.id.transferSummaryName)).setText(line.name);
            String meta = line.year.isEmpty() ? line.destination
                    : line.destination.isEmpty() ? line.year
                    : line.year + "  ·  " + line.destination;
            TextView dest = row.findViewById(R.id.transferSummaryDest);
            dest.setText(meta);
            dest.setVisibility(meta.isEmpty() ? View.GONE : View.VISIBLE);
            TextView overall = row.findViewById(R.id.transferSummaryOvr);
            overall.setText(line.overall);
            overall.setVisibility(line.overall.isEmpty() ? View.GONE : View.VISIBLE);
            overall.setTextColor(ContextCompat.getColor(context, overallColor(line.overall)));
            return row;
        }

        private static int overallColor(String overall) {
            try {
                int rating = Integer.parseInt(overall);
                if (rating > 90) return R.color.cf_emerald;
                if (rating > 80) return R.color.cf_positive;
            } catch (NumberFormatException ignored) {
            }
            return R.color.cf_text_primary;
        }
    }

    /** Player rows: position, class, a tag (his school by default), rating, name and a status. */
    static class TransferPlayerAdapter extends ArrayAdapter<Player> {
        private final Context context;
        private final List<Player> players;
        private final java.util.function.Function<Player, String> tag;
        private final java.util.function.Function<Player, String> status;

        /** @param status the text beside the name */
        TransferPlayerAdapter(Context context, List<Player> players,
                              java.util.function.Function<Player, String> status) {
            this(context, players, p -> p.team != null ? p.team.getName() : "Transfer Portal", status);
        }

        TransferPlayerAdapter(Context context, List<Player> players, java.util.function.Function<Player, String> tag,
                              java.util.function.Function<Player, String> status) {
            super(context, R.layout.player_search_row, players);
            this.context = context;
            this.players = players;
            this.tag = tag;
            this.status = status;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View row = convertView;
            if (row == null) {
                LayoutInflater inflater = LayoutInflater.from(context);
                row = inflater.inflate(R.layout.player_search_row, parent, false);
            }

            Player p = players.get(position);
            TextView textPos = row.findViewById(R.id.textSearchRowPos);
            TextView textClass = row.findViewById(R.id.textSearchRowClass);
            TextView textTeam = row.findViewById(R.id.textSearchRowTeam);
            TextView textOvr = row.findViewById(R.id.textSearchRowOvr);
            TextView textName = row.findViewById(R.id.textSearchRowName);
            TextView textStatus = row.findViewById(R.id.textSearchRowStatus);

            textPos.setText(p.position);
            textClass.setText(yearToAbbr(p.year));
            textTeam.setText(tag.apply(p));
            textOvr.setText(p.ratOvr + " OVR");
            textName.setText(p.name);

            textStatus.setText(status.apply(p));

            return row;
        }

        private static String yearToAbbr(int yr) {
            switch (yr) {
                case 1: return "FR";
                case 2: return "SO";
                case 3: return "JR";
                case 4: return "SR";
                default: return "GR";
            }
        }
    }
}
