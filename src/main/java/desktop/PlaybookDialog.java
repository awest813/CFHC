package desktop;

import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ItemEvent;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.JRadioButton;

import simulation.SchemeRoom;
import simulation.Team;

/** The scheme room ({@link SchemeRoom}): the staff's advice, then every offense and defense to choose from, the best first. */
final class PlaybookDialog {

    private static final int WIDTH = 1040;
    private static final int TEXT = 335;

    private PlaybookDialog() {
    }

    static void show(JFrame owner, Team team, Runnable onChanged) {
        Hud.showPage(owner, "Schemes", page(team, onChanged == null ? () -> {} : onChanged), WIDTH, 860);
    }

    static JPanel page(Team team, Runnable onChanged) {
        JPanel page = Hud.page();
        fill(page, team, onChanged);
        return page;
    }

    private static void fill(JPanel page, Team team, Runnable onChanged) {
        page.removeAll();
        SchemeRoom room = new SchemeRoom(team);
        page.add(staff(page, room, team, onChanged));
        JPanel sides = new JPanel(new GridLayout(1, 2, 12, 0));
        sides.setOpaque(false);
        for (boolean offense : new boolean[]{true, false}) {
            JPanel body = Hud.body(8);
            body.add(Hud.wrapped(room.against(offense), TEXT, DesktopTheme.textSecondary()));
            ButtonGroup group = new ButtonGroup();
            for (SchemeRoom.Option o : room.ranked(offense)) {
                JRadioButton button = new JRadioButton(o.name(), o.current());
                button.setName(offense ? "offense" : "defense");
                group.add(button);
                button.addItemListener(e -> {
                    if (e.getStateChange() != ItemEvent.SELECTED) return;
                    room.choose(offense, o.index());
                    changed(page, team, onChanged, button.getName());
                });
                body.add(Hud.divided(row(o, button)));
            }
            sides.add(Hud.card(offense ? "Offense" : "Defense", body));
        }
        page.add(sides);
    }

    /** Draws the page again and keeps the keyboard where it was. */
    private static void changed(JPanel page, Team team, Runnable onChanged, String focus) {
        onChanged.run();
        fill(page, team, onChanged);
        page.revalidate();
        page.repaint();
        Component next = find(page, focus);
        if (next != null) next.requestFocusInWindow();
    }

    /** The control of that name; of the schemes, the one that runs. */
    private static Component find(java.awt.Container in, String name) {
        for (Component c : in.getComponents()) {
            if (name.equals(c.getName()) && !(c instanceof JRadioButton b && !b.isSelected())) return c;
            Component inner = c instanceof java.awt.Container box ? find(box, name) : null;
            if (inner != null) return inner;
        }
        return null;
    }

    private static JComponent staff(JPanel page, SchemeRoom room, Team team, Runnable onChanged) {
        JPanel body = Hud.body(8);
        if (!room.advice().isEmpty()) {
            JButton use = new JButton("Use the staff's picks");
            DesktopTheme.stylePrimaryButton(use);
            use.setEnabled(room.staffWouldChange());
            use.addActionListener(e -> {
                room.useStaffPicks();
                changed(page, team, onChanged, "weekly");
            });
            body.add(Hud.line(null, Hud.wrapped(room.advice(), 560, DesktopTheme.textPrimary()), Hud.steady(use)));
        }
        JCheckBox weekly = new JCheckBox(SchemeRoom.STAFF_PICKS, room.staffChooses());
        weekly.setName("weekly");
        weekly.setOpaque(false);
        weekly.setFont(DesktopTheme.font(java.awt.Font.PLAIN, Hud.ROW));
        weekly.setForeground(DesktopTheme.textPrimary());
        weekly.addActionListener(e -> {
            room.setStaffChooses(weekly.isSelected());
            changed(page, team, onChanged, "weekly");
        });
        body.add(weekly);
        body.add(Hud.wrapped(SchemeRoom.POINTS_HELP, 760, DesktopTheme.textSecondary()));
        return Hud.card("Your staff's advice", body);
    }

    private static JComponent row(SchemeRoom.Option o, JRadioButton button) {
        button.setOpaque(false);
        button.setFont(DesktopTheme.font(java.awt.Font.BOLD, Hud.ROW + 1));
        button.setForeground(DesktopTheme.textPrimary());
        button.getAccessibleContext().setAccessibleName(String.join(", ", o.name(), o.verdict(), o.worthText()));
        button.getAccessibleContext().setAccessibleDescription(o.plan() + " " + o.profile() + " " + o.why());
        JPanel pills = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        pills.setOpaque(false);
        if (o.current()) pills.add(Hud.pill("Running", DesktopTheme.successGreen()));
        if (o.pick()) pills.add(Hud.pill("Staff pick", DesktopTheme.textPrimary()));
        JPanel worth = Hud.line(Hud.text(o.verdict(), Hud.ROW, false, DesktopTheme.textSecondary()), null,
                Hud.figure(o.worthText(), toneColor(o.worthTone())));
        JPanel words = Hud.stack(3);
        words.add(Hud.line(button, pills, worth));
        words.add(Hud.wrapped(o.plan(), TEXT, DesktopTheme.textPrimary()));
        words.add(Hud.wrapped(o.profile(), TEXT, DesktopTheme.textSecondary()));
        words.add(Hud.wrapped(o.why(), TEXT, DesktopTheme.textSecondary()));
        words.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 0, 4, 0));
        words.addMouseListener(new java.awt.event.MouseAdapter() { // the words choose it too
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                button.setSelected(true);
            }
        });
        return words;
    }

    static Color toneColor(int tone) {
        return tone > 0 ? DesktopTheme.successGreen() : tone < 0 ? DesktopTheme.dangerRed() : DesktopTheme.textSecondary();
    }
}
