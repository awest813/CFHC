package desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import positions.Player;
import simulation.AwardText;
import simulation.StatTable;

/** The player card: who he is, his ratings, and every season's numbers on one page. */
public final class PlayerDetailView {

    private static final int WIDTH = 860;

    private PlayerDetailView() {
    }

    public static void show(JFrame owner, Player player) {
        show((Window) owner, player);
    }

    public static void show(Window owner, Player player) {
        String school = player.team != null ? player.team.getName() : "No school";
        Hud.showPage(owner, player.position + " " + player.name + " \u2014 " + school, page(player), WIDTH, 760);
    }

    static JPanel page(Player player) {
        JPanel page = Hud.page();
        page.add(header(player));

        JPanel middle = new JPanel(new GridLayout(1, 2, 12, 0));
        middle.setOpaque(false);
        middle.add(Hud.card("Ratings", ratings(player)));
        middle.add(Hud.card("Profile", profile(player)));
        page.add(middle);

        List<StatTable> tables = player.getStatTables();
        if (tables.isEmpty()) {
            page.add(Hud.card("Statistics", with(Hud.body(0), Hud.muted("No games played yet."))));
        } else {
            JPanel stats = Hud.body(12);
            stats.add(buildStatTable(player.getRateTable()));
            for (StatTable table : tables) stats.add(buildStatTable(table));
            page.add(Hud.card("Statistics", stats));
        }
        return page;
    }

    private static JPanel with(JPanel body, JPanel row) {
        body.add(row);
        return body;
    }

    private static JPanel with(JPanel body, javax.swing.JLabel row) {
        body.add(row);
        return body;
    }

    private static JPanel header(Player player) {
        JPanel names = Hud.stack(4);
        JPanel title = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        title.setOpaque(false);
        title.add(Hud.text(player.name, 22, true, DesktopTheme.textPrimary()));
        if (player.recruitRating > 0) {
            title.add(javax.swing.Box.createHorizontalStrut(12));
            title.add(Hud.text(Hud.stars(player.recruitRating), 14, false, DesktopTheme.warningText()));
        }
        names.add(title);
        names.add(Hud.muted(player.position + ", " + player.getArchetypeDisplayName() + "  \u00b7  " + yearName(player)
                + (player.team != null ? "  \u00b7  " + player.team.getName() : "")));

        JPanel figures = new JPanel(new FlowLayout(FlowLayout.RIGHT, 20, 0));
        figures.setOpaque(false);
        figures.add(figure("Overall", player.ratOvr));
        if (potentialShown(player)) figures.add(figure("Potential", player.ratPot));

        CustomCardPanel card = new CustomCardPanel(null);
        JPanel line = Hud.line(Hud.crest(player.team, 52), names, figures);
        line.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, Hud.BLEED, 0, Hud.BLEED));
        card.getContentArea().add(line, BorderLayout.CENTER);
        return card;
    }

    private static JPanel figure(String label, int value) {
        JPanel p = Hud.stack(0);
        javax.swing.JLabel number = Hud.text(String.valueOf(value), 28, true, Hud.ratingColor(value));
        number.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        javax.swing.JLabel name = Hud.muted(label);
        name.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        p.add(number);
        p.add(name);
        return p;
    }

    private static JPanel ratings(Player player) {
        JPanel body = Hud.body(8);
        // "Pass Strength,82,Pass Accuracy,79,..."
        String[] parts = player.getPlayerRatings().split(",");
        for (int i = 0; i + 1 < parts.length; i += 2) {
            if (parts[i + 1].trim().matches("\\d+")) body.add(rating(parts[i].trim(), Integer.parseInt(parts[i + 1].trim())));
        }
        body.add(rating("Awareness", player.ratIntelligence));
        body.add(rating("Character", player.character));
        body.add(rating("Durability", player.ratDurability));
        return body;
    }

    private static JPanel rating(String label, int value) {
        Color color = Hud.ratingColor(value);
        return Hud.line(Hud.fixed(Hud.row(label), 130), Hud.meter(value, color), Hud.fixed(Hud.figure(String.valueOf(value), color), 28));
    }

    private static JPanel profile(Player player) {
        JPanel body = Hud.body(8);
        body.add(fact("Class", yearName(player)));
        body.add(fact("Size", height(player.height) + ", " + player.weight + " lbs"));
        body.add(fact("Home state", player.getHomeState(player.homeState)));
        body.add(fact("Recruited as", player.isWalkOn || player.recruitRating <= 0 ? "Walk-on" : AwardText.count(player.recruitRating, "star")));
        body.add(fact("Status", status(player)));
        body.add(fact("Honors", player.getHonors()));
        return body;
    }

    private static JPanel fact(String label, String value) {
        // Wraps: a decorated senior has a long list of honors.
        return Hud.line(Hud.fixed(Hud.muted(label), 96), Hud.wrapped(value, 200, DesktopTheme.textPrimary()), null);
    }

    static String status(Player player) {
        if (player.injury != null) return player.injury.getDescription() + (player.isMedicalRS ? ", medical redshirt" : player.injury.isSeasonEnding() ? ", out for the season"
                : player.isInjured ? ", " + AwardText.count(player.injury.getDuration(), "week") + " left" : ", playing hurt");
        return player.isSuspended ? "Suspended, " + AwardText.count(player.weeksSuspended, "week") + " left" : player.getStatus();
    }

    private static String yearName(Player player) {
        return player.getProfileBasics().split(",", -1)[1].replaceFirst("^RS ", "Redshirt ").replace("5th Yr Sr", "fifth-year senior");
    }

    private static String height(int inches) {
        return inches <= 0 ? "Unknown" : inches / 12 + "'" + inches % 12 + "\"";
    }

    /** Potential follows the league's "Show player potential" setting. */
    static boolean potentialShown(Player player) {
        return player.team == null || player.team.league == null || player.team.league.showPotential;
    }

    static JPanel buildStatTable(StatTable stats) {
        return buildStatTable(stats, 160);
    }

    static JPanel buildStatTable(StatTable stats, int labelWidth) {
        List<String> headers = new ArrayList<>(stats.columns());
        headers.add(0, stats.title());
        DefaultTableModel model = new DefaultTableModel(headers.toArray(), 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        for (List<String> row : stats.rows()) {
            model.addRow(row.toArray());
        }

        JTable table = new JTable(model);
        table.setRowHeight(24);
        StripedRowRenderer.install(table);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(true);
        wrapper.setBackground(DesktopTheme.windowBackground());
        JScrollPane tableScroll = new JScrollPane(table);
        DesktopTheme.styleDataTableInScroll(tableScroll, table, "Player season stats");
        wrapper.add(tableScroll, BorderLayout.CENTER);
        table.getColumnModel().getColumn(0).setPreferredWidth(labelWidth);
        // The rest share the width by their longest value, so "14/31" is not cut off beside single digits.
        for (int c = 1; c < headers.size(); c++) {
            int longest = headers.get(c).length();
            for (List<String> row : stats.rows()) longest = Math.max(longest, row.get(c).length());
            table.getColumnModel().getColumn(c).setPreferredWidth(26 + 9 * longest);
        }
        java.awt.Insets edge = tableScroll.getInsets();
        int height = table.getTableHeader().getPreferredSize().height
                + table.getRowHeight() * table.getRowCount() + edge.top + edge.bottom + 2;
        wrapper.setAlignmentX(java.awt.Component.LEFT_ALIGNMENT);
        wrapper.setPreferredSize(new Dimension(600, height));
        wrapper.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
        return wrapper;
    }
}
