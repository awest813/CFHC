package antdroid.cfbcoach.recruiting;

import android.annotation.SuppressLint;
import android.content.Context;
import android.text.SpannableStringBuilder;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import antdroid.cfbcoach.PlayerSprites;
import antdroid.cfbcoach.R;
import recruiting.RecruitingBoard;
import recruiting.RecruitingPlayerRecord;

/** The board's rows. A tap opens the prospect's report below his row and closes the one that was open. */
final class ProspectRows extends RecyclerView.Adapter<ProspectRows.Holder> {

    static final class Holder extends RecyclerView.ViewHolder {
        Holder(View view) {
            super(view);
        }

        TextView text(int id) {
            return itemView.findViewById(id);
        }
    }

    private final RecruitingActivity screen;
    private List<RecruitingBoard.Row> rows = new ArrayList<>();
    /** Index of the row whose report is open, or -1. */
    private int open = -1;

    ProspectRows(RecruitingActivity screen) {
        this.screen = screen;
    }

    List<RecruitingBoard.Row> rows() {
        return rows;
    }

    @SuppressLint("NotifyDataSetChanged") // a signing can change any row
    void show(List<RecruitingBoard.Row> next, boolean closeAll) {
        RecruitingPlayerRecord was = open >= 0 && !closeAll ? rows.get(open).recruit() : null;
        rows = next;
        open = -1;
        for (int i = 0; was != null && i < rows.size(); i++) if (rows.get(i).recruit().equals(was)) open = i;
        notifyDataSetChanged();
    }

    void toggle(int row) {
        if (open >= 0) {
            int was = open;
            open = -1;
            notifyItemRemoved(was + 1);
            if (was == row) return;
        }
        open = row;
        notifyItemInserted(row + 1);
    }

    private boolean isReport(int position) {
        return open >= 0 && position == open + 1;
    }

    private int rowAt(int position) {
        return open >= 0 && position > open ? position - 1 : position;
    }

    @Override
    public int getItemCount() {
        return rows.size() + (open >= 0 ? 1 : 0);
    }

    @Override
    public int getItemViewType(int position) {
        return isReport(position) ? R.layout.recruit_report : R.layout.recruit_row;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int layout) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(layout, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int position) {
        if (isReport(position)) report(h, screen.board.report(rows.get(open).recruit()));
        else row(h, rows.get(rowAt(position)));
    }

    private void row(Holder h, RecruitingBoard.Row row) {
        Context context = h.itemView.getContext();
        RecruitingPlayerRecord r = row.recruit();
        boolean gone = row.state() == RecruitingBoard.State.COMMITTED;
        h.text(R.id.recruitPosition).setText(r.position());
        h.text(R.id.recruitName).setText(r.name());
        SpannableStringBuilder detail = new SpannableStringBuilder(RecruitingActivity.stars(context, r.stars()));
        if (!row.status().isEmpty()) detail.append("  ").append(row.status());
        h.text(R.id.recruitDetail).setText(detail);
        h.text(R.id.recruitDetail).setContentDescription(
                context.getString(R.string.rec_cd_star_grade, r.stars()) + (row.status().isEmpty() ? "" : ", " + row.status()));
        h.text(R.id.recruitPrice).setText(gone ? "" : context.getString(R.string.rec_money, r.cost()));
        // Gone, or out of reach for now: still listed, but dimmed.
        h.itemView.setAlpha(gone ? 0.55f : row.canSign() ? 1f : 0.75f);
        h.itemView.setOnClickListener(v -> {
            int at = h.getBindingAdapterPosition();
            if (at != RecyclerView.NO_POSITION) toggle(rowAt(at));
        });
    }

    private void report(Holder h, RecruitingBoard.Report report) {
        Context context = h.itemView.getContext();
        RecruitingPlayerRecord r = report.recruit();
        ((ImageView) h.itemView.findViewById(R.id.recruitAvatar)).setImageResource(PlayerSprites.avatarFor(r.position()));
        h.text(R.id.recruitLine).setText(report.overall() > 0
                ? context.getString(R.string.rec_line_overall, report.line(), report.overall()) : report.line());
        text(h.text(R.id.recruitStatus), report.status());
        h.text(R.id.recruitFit).setText(report.fit());

        List<RecruitingBoard.Grade> grades = new ArrayList<>(report.ratings());
        grades.addAll(report.traits());
        StringBuilder names = new StringBuilder();
        SpannableStringBuilder values = new SpannableStringBuilder();
        for (RecruitingBoard.Grade g : grades) {
            if (names.length() > 0) {
                names.append('\n');
                values.append('\n');
            }
            names.append(g.name());
            if (g.exact() > 0) values.append(String.valueOf(g.exact()));
            else if (g.stars() > 0) values.append(RecruitingActivity.stars(context, g.stars()));
            else values.append(context.getString(R.string.rec_unknown));
        }
        h.text(R.id.recruitGradeNames).setText(names);
        h.text(R.id.recruitGradeValues).setText(values);

        Button scout = h.itemView.findViewById(R.id.buttonScoutPlayer);
        scout.setText(report.scouted() ? context.getString(R.string.rec_scouted)
                : context.getString(R.string.rec_scout_for, report.scoutCost()));
        scout.setEnabled(report.canScout() && report.scoutCost() <= screen.session.recruitingBudget);
        scout.setOnClickListener(v -> screen.scout(r));
        Button sign = h.itemView.findViewById(R.id.buttonRecruitPlayer);
        sign.setText(context.getString(R.string.rec_sign_for, r.cost()));
        sign.setEnabled(report.blocked() == null);
        sign.setOnClickListener(v -> screen.sign(r));
        text(h.text(R.id.recruitBlocked), report.blocked() == null || report.state() == RecruitingBoard.State.COMMITTED
                ? "" : report.blocked() + ".");
    }

    private static void text(TextView view, String text) {
        view.setText(text);
        view.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }
}
