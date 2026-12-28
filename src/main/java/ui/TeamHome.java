package ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import antdroid.cfbcoach.MainActivity;
import antdroid.cfbcoach.R;
import simulation.CoachAgenda;
import simulation.Game;
import simulation.Team;
import simulation.TeamHomeView;
import simulation.WinChance;

/** A team's home page: the next game, what the coach has to decide, then how the team stands. */
public class TeamHome extends RowAdapter<Team> {

    private static final int HEADLINES = 4;

    private final MainActivity mainAct;
    private final Team team;
    private final boolean mine;

    public TeamHome(MainActivity mainAct, Team team, boolean mine) {
        super(mainAct, R.layout.team_home, new Team[]{team});
        this.mainAct = mainAct;
        this.team = team;
        this.mine = mine;
    }

    @Override
    protected void bind(RowHolder holder, final int position) {
        View row = holder.itemView;
        TeamHomeView view = new TeamHomeView(team);
        bindGames(holder, view);
        bindAgenda(row);
        bindOverall(holder);

        text(holder, R.id.home_injuries, view.injuries()).setOnClickListener(v -> mainAct.onInjuriesTapped());
        text(holder, R.id.home_suspensions, view.suspensions()).setOnClickListener(v -> mainAct.viewRoster());
        text(holder, R.id.home_news, view.headlines(HEADLINES)).setOnClickListener(v -> mainAct.showNewsStoriesDialog());
        bindSpotlight(row);
        bindMorale(row);
        bindProgram(row);
    }

    private static TextView text(RowHolder holder, int id, String text) {
        TextView v = holder.view(id);
        v.setText(text);
        return v;
    }

    private void bindGames(RowHolder holder, TeamHomeView view) {
        Game next = view.nextGame();
        View card = holder.view(R.id.home_next_card);
        View odds = holder.view(R.id.home_next_odds);
        TextView ratings = holder.view(R.id.home_next_ratings);
        odds.setVisibility(next == null ? View.GONE : View.VISIBLE);
        ratings.setVisibility(next == null ? View.GONE : View.VISIBLE);
        if (next == null) {
            text(holder, R.id.home_next_label, context.getString(R.string.dash_title_next_game));
            text(holder, R.id.home_nextgame, context.getString(R.string.dash_next_none));
            card.setClickable(false);
        } else {
            Team opp = view.opponent(next);
            int rank = opp.getRankTeamPollScore();
            String name = (rank >= 1 && rank <= 25 ? "#" + rank + " " : "") + opp.getName();
            text(holder, R.id.home_next_label, context.getString(R.string.dash_next_week, view.week(next)));
            text(holder, R.id.home_nextgame,
                    context.getString(next.homeTeam == team ? R.string.dash_next_vs : R.string.dash_next_at, name));
            ratings.setText(context.getString(R.string.dash_next_ratings, opp.getWins() + "-" + opp.getLosses(),
                    (int) opp.teamOffTalent, (int) opp.teamDefTalent));
            int chance = WinChance.percent(next, team);
            text(holder, R.id.home_next_chance, context.getString(R.string.dash_win_chance, chance))
                    .setTextColor(color(chance >= 60 ? R.color.cf_positive : chance >= 40 ? R.color.cf_warning : R.color.cf_negative));
            card.setOnClickListener(v -> mainAct.showGameDialog(next));
        }
        String result = view.lastResult();
        TextView last = holder.view(R.id.home_lastgame);
        last.setVisibility(result == null ? View.GONE : View.VISIBLE);
        if (result != null) {
            last.setText(context.getString(R.string.dash_last_game, result));
            last.setOnClickListener(v -> mainAct.showGameDialog(view.lastGame()));
        }
    }

    /** What needs a decision, on the user's own page only. Each row opens its screen. */
    private void bindAgenda(View row) {
        row.findViewById(R.id.home_agenda_card).setVisibility(mine ? View.VISIBLE : View.GONE);
        ViewGroup rows = row.findViewById(R.id.home_agenda_rows);
        rows.removeAllViews();
        if (!mine) return;
        for (CoachAgenda.Item item : CoachAgenda.of(team.league)) {
            View line = LayoutInflater.from(context).inflate(R.layout.home_agenda_row, rows, false);
            ((TextView) line.findViewById(R.id.agendaTitle)).setText(item.title());
            ((TextView) line.findViewById(R.id.agendaDetail)).setText(item.detail());
            line.setOnClickListener(v -> mainAct.openAgendaItem(item.target()));
            rows.addView(line);
        }
        if (rows.getChildCount() == 0) {
            TextView none = new TextView(context);
            none.setTextAppearance(R.style.TextAppearance_Cfhc_Cf_Caption);
            none.setText(R.string.dash_agenda_empty);
            rows.addView(none);
        }
    }

    private void bindOverall(RowHolder holder) {
        ui.components.RatingBadgeView overall = holder.view(R.id.home_overall);
        overall.setRating((int) ((team.teamOffTalent + team.teamDefTalent) / 2f));
        text(holder, R.id.home_rank, rankLabel(team)).setOnClickListener(v -> mainAct.updateRankings());
        ui.components.StatGridView grid = holder.view(R.id.home_teamRatings);
        grid.clear();
        grid.addCell(context.getString(R.string.dash_lbl_offense), String.valueOf((int) team.teamOffTalent));
        grid.addCell(context.getString(R.string.dash_lbl_defense), String.valueOf((int) team.teamDefTalent));
        grid.addCell(context.getString(R.string.dash_lbl_kicking),
                team.getTeamKs().isEmpty() ? "-" : String.valueOf(team.getTeamKs().get(0).ratOvr));
        grid.setOnClickListener(v -> mainAct.updateTeamStats());
    }

    private int color(int id) {
        return ContextCompat.getColor(context, id);
    }

    /** Top 25 as #12. The engine rank is the full league size until a team is ranked. */
    private String rankLabel(Team current) {
        int rank = current.getRankTeamPollScore();
        if (rank >= 1 && rank <= 25) {
            return context.getString(R.string.page_poll_rank, rank);
        }
        return context.getString(R.string.page_unranked);
    }

    /** Roster Spotlight: the two highest-rated players, each opening its profile. */
    private void bindSpotlight(View rowView) {
        View card = rowView.findViewById(R.id.home_spotlight_card);
        if (card == null) return;
        java.util.List<positions.Player> top = new java.util.ArrayList<>();
        if (team != null && team.getAllPlayers() != null) {
            top.addAll(team.getAllPlayers());
            top.sort((a, b) -> Integer.compare(b.ratOvr, a.ratOvr));
        }
        if (top.isEmpty()) {
            card.setVisibility(View.GONE);
            return;
        }
        card.setVisibility(View.VISIBLE);
        int[] ids = {R.id.home_spotlight_1, R.id.home_spotlight_2};
        for (int i = 0; i < ids.length; i++) {
            ui.components.PlayerSpriteCardView slot = rowView.findViewById(ids[i]);
            if (i >= top.size()) {
                slot.setVisibility(View.GONE);
                continue;
            }
            final positions.Player p = top.get(i);
            slot.setVisibility(View.VISIBLE);
            slot.bind(p.position, p.name, p.position + " \u00b7 " + p.getYrStr(), p.ratOvr);
            slot.setOnClickListener(v -> mainAct.examinePlayer(p.name));
        }
    }

    /** Locker Room card: status word, the three morale values, and the factor lines. */
    private void bindMorale(View rowView) {
        simulation.TeamMoraleSnapshot snap = team.getTeamMoraleSnapshot();
        TextView status = rowView.findViewById(R.id.home_morale_status);
        status.setText(snap.label());
        int tone = snap.tone();
        status.setTextColor(ContextCompat.getColor(context,
                tone > 0 ? R.color.cf_positive : (tone == 0 ? R.color.cf_warning : R.color.cf_negative)));
        ui.components.StatGridView grid = rowView.findViewById(R.id.home_morale_grid);
        grid.clear();
        grid.addCell(context.getString(R.string.dash_lbl_chemistry), String.valueOf(snap.chemistry()));
        grid.addCell(context.getString(R.string.dash_lbl_leadership), String.valueOf(snap.leadership()));
        grid.addCell(context.getString(R.string.dash_lbl_buyin), String.valueOf(snap.buyIn()));
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        for (simulation.TeamMoraleSnapshot.Factor f : snap.factors(team)) {
            if (sb.length() > 0) sb.append('\n');
            int start = sb.length();
            sb.append(f.text());
            sb.setSpan(new android.text.style.ForegroundColorSpan(ContextCompat.getColor(context,
                    f.positive() ? R.color.cf_positive : R.color.cf_warning)),
                    start, sb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        ((TextView) rowView.findViewById(R.id.home_morale_factors)).setText(sb);
    }

    /** Program card: prestige trend, finances and how many players come back. */
    private void bindProgram(View rowView) {
        simulation.ProgramSnapshot p = simulation.ProgramSnapshot.of(team);
        TextView trend = rowView.findViewById(R.id.home_program_trend);
        int label;
        int color;
        switch (p.trend()) {
            case RISING -> { label = R.string.dash_program_rising; color = R.color.cf_positive; }
            case DECLINING -> { label = R.string.dash_program_declining; color = R.color.cf_negative; }
            default -> { label = R.string.dash_program_stable; color = R.color.cf_text_secondary; }
        }
        trend.setText(label);
        trend.setTextColor(ContextCompat.getColor(context, color));
        ui.components.StatGridView grid = rowView.findViewById(R.id.home_program_grid);
        grid.clear();
        grid.addCell(context.getString(R.string.dash_lbl_prestige),
                context.getString(R.string.dash_val_prestige, p.prestige(), p.prestigeDelta()));
        grid.addCell(context.getString(R.string.dash_lbl_budget), simulation.ProgramSnapshot.formatMoney(p.budget()));
        grid.addCell(context.getString(R.string.dash_lbl_nil),
                context.getString(R.string.dash_val_tier, p.nilTier(), simulation.League.NIL_MAX_TIER));
        grid.addCell(context.getString(R.string.dash_lbl_facilities), context.getString(R.string.dash_val_level, p.facilities()));
        grid.addCell(context.getString(R.string.dash_lbl_discipline), context.getString(R.string.dash_val_percent, p.discipline()));
        grid.addCell(context.getString(R.string.dash_lbl_returning), context.getString(R.string.dash_val_returning,
                simulation.RosterOutlook.returning(team), team.getAllPlayers().size()));
    }
}
