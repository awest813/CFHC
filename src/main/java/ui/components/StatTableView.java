package ui.components;

import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.widget.HorizontalScrollView;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;

import java.util.List;

import antdroid.cfbcoach.R;
import simulation.StatTable;

/**
 * Draws a {@link StatTable}: one line per row, figures lined up on the right.
 * It fills the card, and scrolls sideways when large text makes it wider.
 */
public class StatTableView extends HorizontalScrollView {

    public StatTableView(Context context) {
        this(context, null);
    }

    public StatTableView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setFillViewport(true);
        setHorizontalFadingEdgeEnabled(true);
    }

    public void show(StatTable table) {
        removeAllViews();
        TableLayout grid = new TableLayout(getContext());
        grid.setStretchAllColumns(true);
        addView(grid, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        grid.addView(row(table.title(), table.columns(), true));
        for (List<String> r : table.rows()) {
            grid.addView(row(r.get(0), r.subList(1, r.size()), false));
        }
    }

    private TableRow row(String label, List<String> values, boolean heading) {
        TableRow row = new TableRow(getContext());
        row.setMinimumHeight(getResources().getDimensionPixelSize(R.dimen.cf_table_row));
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(cell(label, heading ? R.style.TextAppearance_Cfhc_Cf_Micro : R.style.TextAppearance_Cfhc_Cf_Caption,
                Gravity.START, 0));
        int gap = getResources().getDimensionPixelSize(R.dimen.cf_space_sm);
        for (String value : values) {
            row.addView(cell(value, heading ? R.style.TextAppearance_Cfhc_Cf_Micro : R.style.TextAppearance_Cfhc_Cf_Stat,
                    Gravity.END, gap));
        }
        return row;
    }

    private TextView cell(String text, int style, int side, int gap) {
        TextView v = new TextView(getContext());
        v.setTextAppearance(style);
        v.setText(text);
        v.setSingleLine(true);
        v.setGravity(side);
        v.setPaddingRelative(gap, 0, 0, 0);
        return v;
    }
}
