package desktop;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import simulation.League;
import simulation.NewsPage;
import simulation.SeasonPresentation;

/** A week's news ({@link NewsPage}) as two columns of cards, your team's first. */
public class NewsPanel implements LeagueScreen {

    private static final int GAP = 12;

    @Override
    public String title() {
        return "News";
    }

    @Override
    public JPanel build(LeagueScreenContext ctx) {
        return new View(ctx.league());
    }

    private static final class View extends JPanel {
        private final League league;
        private final List<Integer> pages;
        private int at;
        /** Lists the reader has opened in full, by section and headline. */
        private final Set<String> opened = new HashSet<>();

        private final JLabel weekLabel = new JLabel();
        private final JButton prev = new JButton("\u2039 Earlier");
        private final JButton next = new JButton("Later \u203A");
        private final JButton latest = new JButton("Latest");
        private final JPanel columns = new JPanel(new BorderLayout());
        private final JScrollPane scroll;
        private int drawnWidth;

        View(League league) {
            super(new BorderLayout(0, 6));
            this.league = league;
            pages = NewsPage.pages(league);
            at = pages.size() - 1;
            DesktopTheme.styleTabRoot(this);
            setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

            ScoreboardPanel.styleWeekNavButtons(prev, next, latest);
            prev.setToolTipText("Earlier news");
            next.setToolTipText("Later news");
            latest.setToolTipText("Jump to the latest news");
            prev.addActionListener(e -> open(at - 1));
            next.addActionListener(e -> open(at + 1));
            latest.addActionListener(e -> open(pages.size() - 1));
            weekLabel.setFont(DesktopTheme.font(Font.BOLD, 15));
            weekLabel.setForeground(DesktopTheme.textPrimary());

            JPanel nav = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
            nav.add(prev);
            nav.add(weekLabel);
            nav.add(next);
            nav.add(latest);
            DesktopTheme.styleToolbar(nav);
            JPanel top = new JPanel(new BorderLayout(0, 4));
            top.setOpaque(false);
            top.add(DesktopTheme.buildScreenHeader("News", "What happened around the league, your team first."), BorderLayout.NORTH);
            top.add(nav, BorderLayout.SOUTH);
            add(top, BorderLayout.NORTH);

            columns.setBackground(DesktopTheme.windowBackground());
            scroll = new JScrollPane(columns, JScrollPane.VERTICAL_SCROLLBAR_ALWAYS, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            scroll.setBorder(null);
            scroll.getViewport().setBackground(DesktopTheme.windowBackground());
            scroll.getVerticalScrollBar().setUnitIncrement(24);
            add(scroll, BorderLayout.CENTER);
            // Text wraps at a set width, so the cards are drawn again when the window changes.
            scroll.getViewport().addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    if (scroll.getViewport().getWidth() != drawnWidth) draw();
                }
            });
            open(at);
        }

        private void open(int index) {
            at = Math.max(0, Math.min(index, pages.size() - 1));
            opened.clear();
            draw();
            javax.swing.SwingUtilities.invokeLater(() -> scroll.getVerticalScrollBar().setValue(0));
        }

        private void draw() {
            drawnWidth = scroll.getViewport().getWidth();
            int page = pages.isEmpty() ? 0 : pages.get(at);
            weekLabel.setText(SeasonPresentation.getWeekPageName(page, league.regSeasonWeeks, league.playoffFormat));
            prev.setEnabled(at > 0);
            next.setEnabled(at < pages.size() - 1);
            latest.setEnabled(at < pages.size() - 1);

            JPanel left = Hud.stack(GAP);
            JPanel right = Hud.stack(GAP);
            int textWidth = Math.max(240, (Math.max(drawnWidth, 600) - GAP) / 2 - 48);
            for (NewsPage.Section section : NewsPage.of(league, page)) {
                // Reading order runs down whichever column is shorter so far.
                JPanel column = left.getPreferredSize().height <= right.getPreferredSize().height ? left : right;
                column.add(card(section, textWidth));
            }
            if (left.getComponentCount() == 0) left.add(Hud.muted("No news yet."));

            JPanel both = new JPanel(new GridLayout(1, 2, GAP, 0));
            both.setOpaque(false);
            both.add(left);
            both.add(right);
            columns.removeAll();
            columns.add(both, BorderLayout.NORTH);
            columns.revalidate();
            columns.repaint();
        }

        private CustomCardPanel card(NewsPage.Section section, int width) {
            JPanel body = Hud.body(4);
            boolean first = true;
            for (NewsPage.Story story : section.stories()) {
                JLabel title = Hud.wrapped(story.title(), DesktopTheme.htmlWrapWidth(width), DesktopTheme.textPrimary());
                title.setFont(DesktopTheme.font(Font.BOLD, 14));
                title.setBorder(BorderFactory.createEmptyBorder(first ? 0 : 10, 0, 2, 0));
                body.add(title);
                first = false;
                if (!story.text().isEmpty()) body.add(text(story.text(), width, false));

                String key = section.title() + ">" + story.title();
                List<NewsPage.Line> lines = opened.contains(key) ? story.lines() : story.shortList();
                for (NewsPage.Line line : lines) body.add(text(line.text(), width, line.yours()));
                if (story.isLong()) {
                    boolean open = opened.contains(key);
                    JLabel more = Hud.text(open ? "Show less" : "Show all " + story.lines().size(), 12, true, DesktopTheme.successGreen());
                    body.add(Hud.linkRow(null, more, null, open ? "Show the short list" : "Show the whole list", () -> {
                        if (!opened.remove(key)) opened.add(key);
                        draw();
                    }));
                }
            }
            return Hud.card(section.title(), body);
        }

        private static JLabel text(String s, int width, boolean yours) {
            JLabel l = Hud.wrapped(s, DesktopTheme.htmlWrapWidth(width),
                    yours ? DesktopTheme.successGreen() : DesktopTheme.textPrimary());
            if (yours) l.setFont(DesktopTheme.font(Font.BOLD, Hud.ROW));
            return l;
        }
    }
}
