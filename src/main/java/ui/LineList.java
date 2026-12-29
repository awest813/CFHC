package ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

import antdroid.cfbcoach.R;
import simulation.StatTable;
import ui.components.StatTableView;

/** A list of plain lines: a lead (rank, year, position), a title over a detail, and a figure. Any part may be empty. */
public class LineList extends RowAdapter<LineList.Line> {

    /**
     * @param yours marks the user's own school, player or coach
     * @param open  runs on a tap; null when there is nothing to open
     * @param button what the row's button says, "" for a row without one
     * @param press  what the button does; null shows it greyed out
     * @param table  figures under the title; null for none
     */
    public record Line(String lead, String title, String detail, String value, boolean yours, boolean header, Runnable open,
                       String button, Runnable press, StatTable table) {

        public Line(String lead, String title, String detail, String value, boolean yours, boolean header, Runnable open) {
            this(lead, title, detail, value, yours, header, open, "", null, null);
        }

        public Line withButton(String label, Runnable action) {
            return new Line(lead, title, detail, value, yours, header, open, label, action, table);
        }

        /** A heading over the lines that follow. */
        public static Line header(String title) {
            return new Line("", title, "", "", false, true, null);
        }

        /** A card that holds a table. */
        public static Line table(StatTable table) {
            return new Line("", "", "", "", false, false, null, "", null, table);
        }

        /** A sentence, for a list with nothing in it yet. */
        public static Line note(String text) {
            return new Line("", "", text, "", false, false, null);
        }
    }

    private static final float BIG_TYPE = 1.3f;

    private Runnable pressed = () -> { };

    /** Runs after any row's button did its work, to show what changed. */
    public void afterPress(Runnable refresh) {
        pressed = refresh;
    }

    public LineList(Context context, List<Line> lines) {
        super(context, R.layout.line_list_item, new ArrayList<>(lines));
    }

    @Override
    protected void bind(RowHolder holder, int position) {
        Line line = getItem(position);
        text(holder.view(R.id.lineLead), line.lead());
        text(holder.view(R.id.lineTitle), line.title());
        text(holder.view(R.id.lineDetail), line.detail());
        text(holder.view(R.id.lineValue), line.value());

        StatTableView table = holder.view(R.id.lineTable);
        table.setVisibility(line.table() == null ? View.GONE : View.VISIBLE);
        if (line.table() != null) table.show(line.table());

        Button button = holder.view(R.id.lineButton);
        text(button, line.button());
        button.setEnabled(line.press() != null);
        button.setContentDescription(line.button() + ", " + line.title());
        button.setOnClickListener(line.press() == null ? null : v -> {
            line.press().run();
            pressed.run();
        });

        TextView title = holder.view(R.id.lineTitle);
        title.setTextAppearance(line.header() ? R.style.TextAppearance_Cfhc_Cf_Micro : R.style.TextAppearance_Cfhc_Cf_Title);
        title.setAllCaps(line.header());
        int accent = ContextCompat.getColor(context, line.yours() ? R.color.cf_emerald : R.color.cf_text_primary);
        if (!line.header()) title.setTextColor(accent);
        ((TextView) holder.view(R.id.lineValue)).setTextColor(accent);

        LinearLayout row = (LinearLayout) holder.itemView;
        stack(row, holder.view(R.id.lineText), !line.button().isEmpty() && row.getResources().getConfiguration().fontScale >= BIG_TYPE);
        int side = row.getPaddingLeft();
        int edge = row.getPaddingTop();
        row.setMinimumHeight(line.header() ? 0 : context.getResources().getDimensionPixelSize(R.dimen.cf_touch_target_lg));
        if (line.header()) row.setBackground(null);
        else row.setBackgroundResource(line.yours() ? R.drawable.bg_cf_card_accent : R.drawable.bg_cf_card);
        row.setPadding(side, edge, side, edge); // a new background can bring its own padding
        row.setForeground(line.open() == null ? null : ContextCompat.getDrawable(context, R.drawable.bg_cf_ripple));
        row.setOnClickListener(line.open() == null ? null : v -> line.open().run());
        row.setClickable(line.open() != null);
    }

    /** With large type a button leaves no room beside the words, so it goes under them. */
    private static void stack(LinearLayout row, View words, boolean stacked) {
        row.setOrientation(stacked ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        row.setGravity(stacked ? Gravity.START : Gravity.CENTER_VERTICAL);
        words.setLayoutParams(stacked ? new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                : new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
    }

    private static void text(TextView view, String text) {
        view.setText(text);
        view.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }
}
