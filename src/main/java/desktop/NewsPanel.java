package desktop;

import javax.swing.DefaultListModel;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.List;

public class NewsPanel implements LeagueScreen {

    /** A headline and what it is about. Many share a headline ("Injury Report"), so rows carry their own text. */
    private record Story(String title, String body) {
        static Story of(String raw) {
            String[] parts = raw.split(">", 2);
            return new Story(parts[0].trim(), parts.length > 1 ? parts[1].trim() : "");
        }

        /** Start of the story, for the line under the headline. */
        String teaser() {
            String line = body.replaceAll("\\s+", " ");
            return line.length() > 90 ? line.substring(0, 88).trim() + "\u2026" : line;
        }
    }

    @Override
    public String title() {
        return "News";
    }

    @Override
    public JPanel build(LeagueScreenContext ctx) {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        DesktopTheme.styleTabRoot(panel);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        DefaultListModel<Story> headlineModel = new DefaultListModel<>();

        JTextArea storyArea = new JTextArea();
        storyArea.setEditable(false);
        storyArea.setLineWrap(true);
        storyArea.setWrapStyleWord(true);
        DesktopTheme.styleTextContent(storyArea);
        storyArea.setFont(DesktopTheme.font(Font.PLAIN, 14));
        storyArea.setMargin(new java.awt.Insets(12, 14, 12, 14));

        // Track the viewport width so long headlines wrap instead of forcing a
        // horizontal scrollbar.
        JList<Story> headlineList = new JList<>(headlineModel) {
            @Override
            public boolean getScrollableTracksViewportWidth() {
                return true;
            }
        };
        headlineList.setFont(DesktopTheme.font(Font.PLAIN, 13));
        DesktopTheme.styleListShell(headlineList);
        headlineList.setCellRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                JLabel l = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                l.setBorder(BorderFactory.createEmptyBorder(7, 10, 7, 10));
                String fg = isSelected ? "rgb(255,255,255)" : DesktopTheme.cssRgb(DesktopTheme.textPrimary());
                int wrapWidth = DesktopTheme.htmlWrapWidth(Math.max(120, list.getWidth() - 24));
                Story story = (Story) value;
                String muted = isSelected ? "rgb(226,232,240)" : DesktopTheme.cssRgb(DesktopTheme.textSecondary());
                l.setText("<html><div style='width:" + wrapWidth + "px;color:" + fg + ";'><b>"
                        + DesktopTheme.escapeForHtml(story.title()) + "</b>"
                        + (story.teaser().isEmpty() ? "" : "<br><span style='color:" + muted + ";'>"
                                + DesktopTheme.escapeForHtml(story.teaser()) + "</span>")
                        + "</div></html>");
                DesktopTheme.decorateListCellLabel(l, index, isSelected, null);
                return l;
            }
        });

        JPanel topPanel = new JPanel(new BorderLayout(0, 4));
        topPanel.setOpaque(false);
        topPanel.add(DesktopTheme.buildScreenHeader("News", "Review weekly headlines and league storylines."), BorderLayout.NORTH);

        JPanel navPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        JButton prevBtn = new JButton("\u2039 Prev Week");
        JButton nextBtn = new JButton("Next Week \u203A");
        JButton latestBtn = new JButton("Current Week");
        ScoreboardPanel.styleWeekNavButtons(prevBtn, nextBtn, latestBtn);
        latestBtn.setToolTipText("Jump to the current week");
        prevBtn.setToolTipText("Previous week");
        nextBtn.setToolTipText("Next week");
        JLabel weekLabel = new JLabel();
        weekLabel.setFont(DesktopTheme.font(Font.BOLD, 14));
        weekLabel.setForeground(DesktopTheme.textPrimary());

        final int[] newsWeek = { Math.max(0, ctx.league().currentWeek) };

        Runnable loadNewsForWeek = () -> {
            headlineModel.clear();
            weekLabel.setText(simulation.SeasonPresentation.getWeekPageName(
                    newsWeek[0], ctx.league().regSeasonWeeks, ctx.league().expPlayoffs));
            List<List<String>> stories = ctx.league().getNewsStories();
            if (stories != null && newsWeek[0] >= 0 && newsWeek[0] < stories.size()) {
                List<String> weekStories = stories.get(newsWeek[0]);
                if (weekStories != null) {
                    for (String s : weekStories) {
                        headlineModel.addElement(Story.of(s));
                    }
                }
            }
            if (headlineModel.isEmpty()) {
                headlineModel.addElement(new Story("No news on this page.", ""));
            }
            headlineList.setSelectedIndex(0);
            headlineList.ensureIndexIsVisible(0);
            prevBtn.setEnabled(newsWeek[0] > 0);
            nextBtn.setEnabled(newsWeek[0] < ctx.league().currentWeek);
        };

        prevBtn.addActionListener(e -> {
            if (newsWeek[0] > 0) { newsWeek[0]--; loadNewsForWeek.run(); }
        });
        nextBtn.addActionListener(e -> {
            if (newsWeek[0] < ctx.league().currentWeek) { newsWeek[0]++; loadNewsForWeek.run(); }
        });
        latestBtn.addActionListener(e -> {
            newsWeek[0] = Math.max(0, ctx.league().currentWeek);
            loadNewsForWeek.run();
        });

        navPanel.add(prevBtn);
        navPanel.add(weekLabel);
        navPanel.add(nextBtn);
        navPanel.add(latestBtn);
        DesktopTheme.styleToolbar(navPanel);
        topPanel.add(navPanel, BorderLayout.SOUTH);
        panel.add(topPanel, BorderLayout.NORTH);

        headlineList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                Story story = headlineList.getSelectedValue();
                if (story != null) {
                    storyArea.setText(story.body().isEmpty() ? story.title() : story.title() + "\n\n" + story.body());
                    storyArea.setCaretPosition(0);
                }
            }
        });

        JScrollPane headScroll = new JScrollPane(headlineList,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        headScroll.setBorder(DesktopTheme.titledBorder("Headlines"));
        headScroll.getViewport().setBackground(DesktopTheme.textAreaEditorBackground());
        headScroll.setOpaque(true);
        JScrollPane storyScroll = new JScrollPane(storyArea);
        storyScroll.setBorder(DesktopTheme.titledBorder("Story"));
        storyScroll.getViewport().setBackground(DesktopTheme.textAreaEditorBackground());
        storyScroll.setOpaque(true);
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, headScroll, storyScroll);
        // ~40% for headlines; the old fixed 320px clipped most headlines.
        split.setResizeWeight(0.4);
        split.setDividerLocation(560);
        split.addComponentListener(new java.awt.event.ComponentAdapter() {
            private boolean placed;

            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                if (!placed && split.getWidth() > 0) {
                    placed = true;
                    split.setDividerLocation(0.4);
                }
            }
        });
        // Wrapped rows change height with the width: drop the cached cell
        // sizes whenever the headlines pane is resized.
        headScroll.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                headlineList.setFixedCellHeight(10);
                headlineList.setFixedCellHeight(-1);
            }
        });
        split.setOpaque(true);
        split.setBackground(DesktopTheme.windowBackground());
        panel.add(split, BorderLayout.CENTER);

        loadNewsForWeek.run();
        return panel;
    }
}
