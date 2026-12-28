package desktop;

import staff.Staff;
import simulation.AthleticDepartment;
import simulation.BudgetPlan;
import simulation.CoachSkills;
import simulation.NilCollectiveStatus;
import simulation.Team;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;

/** The coach's skills, the budget plan, and what the athletic department has built. */
public final class CoachProgramDialog {

    private CoachProgramDialog() {
    }

    public static void show(JFrame owner, Team userTeam) {
        show(owner, userTeam, null);
    }

    public static void show(JFrame owner, Team userTeam, Runnable onChanged) {
        Runnable changed = onChanged != null ? onChanged : () -> {};
        if (userTeam == null || userTeam.getHeadCoach() == null) {
            JOptionPane.showMessageDialog(owner,
                    DesktopTheme.messageForDialog(
                            "Coach Program requires a user team with a head coach."),
                    "Coach Program",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        JDialog d = new JDialog(owner, CoachSkills.PROGRAM_DIALOG_TITLE, true);
        d.setLayout(new BorderLayout());
        DesktopTheme.styleDialogContentPane(d.getContentPane());
        DesktopTheme.applyWindowIcon(d);

        JScrollPane scroll = new JScrollPane(buildContent(userTeam, changed),
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(DesktopTheme.windowBackground());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        d.add(scroll, BorderLayout.CENTER);

        JButton close = new JButton("Close");
        DesktopTheme.styleSecondaryButton(close);
        close.addActionListener(e -> d.dispose());
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createEmptyBorder(8, 16, 12, 16));
        footer.add(close, BorderLayout.EAST);
        d.add(footer, BorderLayout.SOUTH);

        DesktopTheme.installDialogKeys(d, null);
        d.setSize(620, 760);
        d.setLocationRelativeTo(owner);
        d.setVisible(true);
    }

    /** Everything above the Close button. */
    static JPanel buildContent(Team team, Runnable changed) {
        JPanel page = Hud.stack(0);
        page.setOpaque(true);
        page.setBackground(DesktopTheme.windowBackground());
        page.setBorder(BorderFactory.createEmptyBorder(16, 16, 8, 16));
        page.add(skillsCard(team.getHeadCoach(), changed));
        page.add(Box.createVerticalStrut(12));
        page.add(budgetPlanCard(team, changed));
        page.add(Box.createVerticalStrut(12));
        page.add(nilCard(team));
        page.add(Box.createVerticalStrut(12));
        page.add(departmentCard(team));
        return page;
    }

    private static CustomCardPanel card(String title, JPanel body) {
        CustomCardPanel card = new CustomCardPanel(title);
        card.getContentArea().add(body, BorderLayout.CENTER);
        return card;
    }

    /** One line per skill, each with its own upgrade button. */
    private static CustomCardPanel skillsCard(Staff coach, Runnable changed) {
        JPanel body = Hud.body(0);
        CustomCardPanel card = card("Coach skills", body);
        JLabel xp = Hud.figure("", DesktopTheme.warningText());
        card.getHeaderBar().add(xp, BorderLayout.EAST);
        Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            xp.setText(coach.coachSkillXp + " XP");
            body.removeAll();
            for (CoachSkills.Skill skill : CoachSkills.skills(coach)) {
                JPanel text = Hud.stack(2);
                text.add(Hud.row(skill.title()));
                text.add(Hud.muted(skill.effect()));

                JButton buy = new JButton(skill.maxed() ? "Max" : skill.cost() + " XP");
                if (skill.affordable(coach.coachSkillXp)) DesktopTheme.stylePrimaryButton(buy);
                else DesktopTheme.styleSecondaryButton(buy);
                buy.setEnabled(skill.affordable(coach.coachSkillXp));
                buy.setPreferredSize(new Dimension(84, 30));
                buy.getAccessibleContext().setAccessibleName("Upgrade " + skill.title() + " for " + skill.cost() + " XP");
                buy.addActionListener(e -> {
                    if (!coach.tryPurchaseCoachSkillRank(skill.branch())) return;
                    fill[0].run();
                    changed.run();
                });
                JPanel east = new JPanel(new BorderLayout(14, 0));
                east.setOpaque(false);
                east.add(Hud.figure(skill.rank() + "/" + CoachSkills.MAX_RANK,
                        skill.rank() > 0 ? DesktopTheme.successGreen() : DesktopTheme.textSecondary()), BorderLayout.WEST);
                east.add(buy, BorderLayout.EAST);

                JPanel line = Hud.line(null, text, east);
                line.setBorder(BorderFactory.createEmptyBorder(7, 0, 7, 0));
                body.add(line);
            }
            body.add(Box.createVerticalStrut(6));
            body.add(Hud.muted(CoachSkills.PROGRAM_DIALOG_FOOTER_HINT));
            body.revalidate();
            body.repaint();
        };
        fill[0].run();
        return card;
    }

    /** What the athletic department saves for, and how close it is. */
    private static CustomCardPanel budgetPlanCard(Team team, Runnable changed) {
        JComboBox<BudgetPlan> picker = new JComboBox<>(BudgetPlan.values());
        picker.setSelectedItem(team.getBudgetPlan());
        picker.getAccessibleContext().setAccessibleName("Budget plan");
        DesktopTheme.styleFormControl(picker);
        picker.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof BudgetPlan plan) setText(plan.displayName());
                return this;
            }
        });

        JLabel about = Hud.row("");
        JLabel outlook = Hud.muted("");
        Runnable refresh = () -> {
            about.setText(wrap(team.getBudgetPlan().shortDescription()));
            outlook.setText(wrap(AthleticDepartment.outlook(team)));
        };
        refresh.run();
        picker.addActionListener(e -> {
            BudgetPlan plan = (BudgetPlan) picker.getSelectedItem();
            if (plan != null && plan != team.getBudgetPlan()) {
                team.setBudgetPlan(plan);
                refresh.run();
                changed.run();
            }
        });

        JPanel body = Hud.body(8);
        JPanel pick = new JPanel(new BorderLayout());
        pick.setOpaque(false);
        pick.add(picker, BorderLayout.CENTER);
        body.add(pick);
        body.add(about);
        body.add(outlook);
        return card("Budget plan", body);
    }

    /** The collective's tier, what it does in the sim, and the way to the next tier. */
    private static CustomCardPanel nilCard(Team team) {
        NilCollectiveStatus nil = NilCollectiveStatus.of(team);
        JPanel body = Hud.body(8);
        body.add(Hud.meter(nil.progressPercent(), nil.canAffordNextTier() || nil.isMaxed()
                ? DesktopTheme.successGreen() : DesktopTheme.warningText()));
        JLabel effects = Hud.row("");
        effects.setText(wrap(nil.effectsLine()));
        body.add(effects);
        JLabel next = Hud.muted("");
        next.setText(wrap(nil.nextTierLine()));
        body.add(next);
        CustomCardPanel card = card("NIL collective", body);
        card.getHeaderBar().add(Hud.figure(nil.tierLabel(), DesktopTheme.warningText()), BorderLayout.EAST);
        return card;
    }

    private static CustomCardPanel departmentCard(Team team) {
        JPanel body = Hud.body(8);
        body.add(Hud.stat("Training facilities", Hud.figure("Level " + team.getTeamFacilities(), DesktopTheme.textPrimary())));
        body.add(Hud.stat("Stadium", Hud.figure(AthleticDepartment.stadiumLabel(team), DesktopTheme.textPrimary())));
        return card("Athletic department", body);
    }

    /** Labels only wrap as HTML; the fixed width keeps them inside the card. */
    private static String wrap(String s) {
        return "<html><div style='width:400px'>"
                + s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</div></html>";
    }
}
