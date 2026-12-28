package ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.LeadingMarginSpan;
import android.text.style.StyleSpan;
import android.view.View;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import antdroid.cfbcoach.R;
import simulation.NewsPage;

/** A week's news ({@link NewsPage}): a card per story, long lists cut short until tapped. */
public class NewsPageList extends RowAdapter<NewsPageList.Row> {

    /** A story, with its section's heading when it is the first one there. */
    public record Row(String heading, NewsPage.Story story, boolean yours) {
    }

    private final Set<NewsPage.Story> opened = new HashSet<>();

    public NewsPageList(Context context) {
        super(context, R.layout.news_story_list_item, new ArrayList<>());
    }

    public void show(List<NewsPage.Section> sections, String yourTeam) {
        List<Row> rows = new ArrayList<>();
        for (NewsPage.Section section : sections) {
            for (NewsPage.Story story : section.stories()) {
                rows.add(new Row(story == section.stories().get(0) ? section.title() : "", story,
                        section.title().equals(yourTeam)));
            }
        }
        opened.clear();
        clear();
        addAll(rows);
    }

    @Override
    protected void bind(RowHolder holder, int position) {
        Row row = getItem(position);
        NewsPage.Story story = row.story();
        text(holder.view(R.id.newsSection), row.heading());
        text(holder.view(R.id.textNewsTitle), story.title());
        text(holder.view(R.id.textNewsContent), story.text());

        boolean open = opened.contains(story);
        text(holder.view(R.id.newsLines), lines(open ? story.lines() : story.shortList()));
        TextView more = holder.view(R.id.newsMore);
        more.setVisibility(story.isLong() ? View.VISIBLE : View.GONE);
        more.setText(open ? context.getString(R.string.news_show_less)
                : context.getString(R.string.news_show_all, story.lines().size()));

        View card = holder.view(R.id.newsCard);
        card.setBackgroundResource(row.yours() ? R.drawable.bg_cf_card_accent : R.drawable.bg_cf_card);
        if (story.isLong()) {
            card.setForeground(ContextCompat.getDrawable(context, R.drawable.bg_cf_ripple));
            card.setOnClickListener(v -> {
                if (!opened.remove(story)) opened.add(story);
                int at = holder.getBindingAdapterPosition();
                if (at != RecyclerView.NO_POSITION) notifyItemChanged(at);
            });
        } else {
            card.setForeground(null);
            card.setOnClickListener(null);
            card.setClickable(false);
        }
    }

    /** One paragraph per line, wrapped text indented, your team's lines marked. */
    private CharSequence lines(List<NewsPage.Line> lines) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        int indent = context.getResources().getDimensionPixelSize(R.dimen.cf_space_md);
        int accent = ContextCompat.getColor(context, R.color.cf_emerald);
        for (NewsPage.Line line : lines) {
            if (out.length() > 0) out.append('\n');
            int from = out.length();
            out.append(line.text());
            out.setSpan(new LeadingMarginSpan.Standard(0, indent), from, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (line.yours()) {
                out.setSpan(new StyleSpan(Typeface.BOLD), from, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.setSpan(new ForegroundColorSpan(accent), from, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
        return out;
    }

    private static void text(TextView view, CharSequence value) {
        view.setText(value);
        view.setVisibility(value.length() == 0 ? View.GONE : View.VISIBLE);
    }
}
