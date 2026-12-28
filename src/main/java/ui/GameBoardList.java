package ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import antdroid.cfbcoach.R;
import simulation.Game;
import simulation.GameBoard;
import simulation.Team;

/**
 * Games under section headings ({@link GameBoard}): visitors over home, the winner in bold, the user's
 * game marked. A final opens its box score.
 */
public class GameBoardList extends RowAdapter<GameBoardList.Row> {

    /** A game, with its section's heading and note when it is the first one there. */
    public record Row(String heading, String note, GameBoard.Line game) {
    }

    private final Team userTeam;
    private final Consumer<Game> openGame;

    public GameBoardList(Context context, Team userTeam, Consumer<Game> openGame) {
        super(context, R.layout.game_line_list_item, new ArrayList<>());
        this.userTeam = userTeam;
        this.openGame = openGame;
    }

    /** Replaces the list; {@code empty} is shown when there are no games. */
    public void show(List<GameBoard.Section> sections, String empty) {
        List<Row> rows = new ArrayList<>();
        for (GameBoard.Section section : sections) {
            for (GameBoard.Line line : section.games()) {
                boolean first = line == section.games().get(0);
                rows.add(new Row(first ? section.title() : "", first ? section.note() : "", line));
            }
        }
        if (rows.isEmpty()) rows.add(new Row("", empty, null));
        clear();
        addAll(rows);
    }

    @Override
    protected void bind(RowHolder holder, int position) {
        Row row = getItem(position);
        text(holder.view(R.id.gameSection), row.heading());
        text(holder.view(R.id.gameNote), row.note());
        View card = holder.view(R.id.gameCard);
        GameBoard.Line line = row.game();
        card.setVisibility(line == null ? View.GONE : View.VISIBLE);
        if (line == null) return;

        text(holder.view(R.id.gameLabel), line.label());
        side(holder.view(R.id.gameAway), holder.view(R.id.gameAwayScore), line.away(), line.awayWon(), line.homeWon());
        side(holder.view(R.id.gameHome), holder.view(R.id.gameHomeScore), line.home(), line.homeWon(), line.awayWon());
        card.setBackgroundResource(line.involves(userTeam) ? R.drawable.bg_cf_card_accent : R.drawable.bg_cf_card);
        if (line.game() != null) {
            card.setForeground(ContextCompat.getDrawable(context, R.drawable.bg_cf_ripple));
            card.setOnClickListener(v -> openGame.accept(line.game()));
        } else {
            card.setForeground(null);
            card.setOnClickListener(null);
            card.setClickable(false);
        }
    }

    private void side(TextView name, TextView figure, GameBoard.Side side, boolean won, boolean lost) {
        name.setText(side.label());
        figure.setText(side.score() == null ? side.record() : String.valueOf(side.score()));
        int color = ContextCompat.getColor(context, lost ? R.color.cf_text_secondary : R.color.cf_text_primary);
        name.setTextColor(color);
        figure.setTextColor(side.score() == null ? ContextCompat.getColor(context, R.color.cf_text_secondary) : color);
        name.setTypeface(Typeface.create(name.getTypeface(), won ? Typeface.BOLD : Typeface.NORMAL));
        figure.setTypeface(Typeface.create(figure.getTypeface(), won ? Typeface.BOLD : Typeface.NORMAL));
    }

    private static void text(TextView view, String value) {
        view.setText(value);
        view.setVisibility(value.isEmpty() ? View.GONE : View.VISIBLE);
    }
}
