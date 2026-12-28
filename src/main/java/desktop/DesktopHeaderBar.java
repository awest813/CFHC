package desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import simulation.JobSecurity;
import simulation.League;
import simulation.SeasonPresentation;
import simulation.Team;
import staff.HeadCoach;

/** Strip across the top of {@link LeagueHomeView}: who you are, where the season is, and how safe the job is. */
public class DesktopHeaderBar extends JPanel {

    /** The header is dark in every theme, so it can't use the light theme's red. */
    private static final Color HEADER_RED = new Color(248, 113, 113);

    public DesktopHeaderBar(League league, Runnable onOpenNews) {
        super(new BorderLayout(16, 0));
        setOpaque(true);
        setBackground(DesktopTheme.headerBackground());
        setPreferredSize(new Dimension(1200, 64));
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, DesktopTheme.borderSubtle()),
                BorderFactory.createEmptyBorder(8, 20, 8, 20)));

        Team team = league.userTeam;
        String when = SeasonPresentation.getSeasonWeekChipText(league).split("\\s{2,}")[0]
                + "   \u00b7   " + SeasonPresentation.getSeasonCycleLabel(league);

        JPanel name = Hud.stack(1);
        name.add(Hud.text(team != null ? team.getName() + (team.nickname == null ? "" : " " + team.nickname)
                : "College Football", 20, true, DesktopTheme.headerText()));
        name.add(Hud.text((team != null ? team.getWins() + "-" + team.getLosses() + "   \u00b7   " : "")
                + league.getYear() + "   \u00b7   " + when, 12, false, DesktopTheme.headerSubtleText()));
        add(centered(team != null ? Hud.crest(team, 46) : null, name), BorderLayout.WEST);

        HeadCoach hc = team != null ? team.getHeadCoach() : null;
        JPanel coach = Hud.stack(1);
        coach.add(right(Hud.text(hc != null ? hc.name : "No head coach", 14, true, DesktopTheme.headerText())));
        if (hc != null) {
            coach.add(right(Hud.text("Career " + hc.getWins() + "-" + hc.getLosses(), 12, false,
                    DesktopTheme.headerSubtleText())));
        }
        add(centered(coach, hc != null ? jobPill(JobSecurity.of(team)) : null, mail(league, onOpenNews)), BorderLayout.EAST);
    }

    private static JLabel right(JLabel l) {
        l.setHorizontalAlignment(JLabel.RIGHT);
        return l;
    }

    /** Parts side by side, each centred on the bar's middle line. */
    private static JPanel centered(JComponent... parts) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = 0;
        for (JComponent part : parts) {
            if (part == null) continue;
            c.insets = new Insets(0, p.getComponentCount() == 0 ? 0 : 14, 0, 0);
            p.add(part, c);
        }
        return p;
    }

    private static JLabel jobPill(JobSecurity job) {
        Color color = switch (job) {
            case SECURE, STABLE -> DesktopTheme.headerAccentGreen();
            case UNEASY -> DesktopTheme.headerAccentGold();
            case HOT_SEAT -> HEADER_RED;
        };
        JLabel pill = Hud.pill("Job: " + job.label(), color);
        pill.setToolTipText(job.note());
        return pill;
    }

    private static JLabel mail(League league, Runnable onOpenNews) {
        int count = league.getNewsHeadlines() != null ? league.getNewsHeadlines().size() : 0;
        JLabel l = new JLabel(String.valueOf(count), UiIcons.of(UiIcons.Glyph.MAIL, 16), JLabel.LEADING) {
            @Override
            protected void paintComponent(Graphics g) {
                java.awt.Graphics2D g2 = Hud.smooth(g);
                g2.setColor(DesktopTheme.headerChipFill());
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                g2.setColor(DesktopTheme.headerChipBorder());
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        l.setIconTextGap(7);
        l.setFont(DesktopTheme.font(Font.BOLD, 12));
        l.setForeground(count > 0 ? DesktopTheme.headerAccentGold() : DesktopTheme.headerSubtleText());
        l.setBorder(BorderFactory.createEmptyBorder(7, 11, 7, 12));
        return Hud.click(l, simulation.AwardText.count(count, "headline") + ". Open News", onOpenNews);
    }
}
