package desktop;

import simulation.League;
import simulation.LeagueLaunchCoordinator.LaunchRequest.PrestigeMode;
import simulation.LeagueSettingsOptions;
import simulation.PlatformLog;
import simulation.PlatformResourceProvider;
import simulation.Team;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;

/**
 * New-game wizard dialog.  Lets the user pick a prestige mode and then
 * select a team to control from the generated league.
 *
 * <p>Flow:
 * <ol>
 *   <li>Page 1 — choose prestige mode (Default / Randomize / Equalize).</li>
 *   <li>A temporary league is created in the background.</li>
 *   <li>Page 2 — pick a team from the conference/team list.</li>
 *   <li>The selected team is marked as user-controlled and the league is
 *       returned via {@link #getResult()}.</li>
 * </ol>
 */
public class NewGameWizard extends JDialog {

    private static final String TAG = "NewGameWizard";

    private final DesktopResourceProvider resources;
    private League resultLeague;
    private Team resultTeam;
    private boolean confirmed = false;

    public NewGameWizard(JFrame owner, DesktopResourceProvider resources) {
        super(owner, "New Game", true);
        DesktopTheme.applyWindowIcon(this);
        this.resources = resources;
        setSize(760, 660);
        setMinimumSize(new Dimension(720, 600));
        setLayout(new BorderLayout());
        getContentPane().setBackground(DesktopTheme.windowBackground());
        showPrestigeModePage();
    }

    // -------------------------------------------------------------------------
    // Page 1 — Prestige Mode
    // -------------------------------------------------------------------------

    private void showPrestigeModePage() {
        getContentPane().removeAll();
        getContentPane().setBackground(DesktopTheme.windowBackground());

        JPanel page = new JPanel(new BorderLayout(10, 10));
        page.setOpaque(true);
        page.setBackground(DesktopTheme.windowBackground());
        page.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JLabel title = new JLabel("New Game Settings");
        title.setFont(DesktopTheme.font(Font.BOLD, 20));
        title.setForeground(DesktopTheme.textPrimary());
        JLabel subtitle = new JLabel("Choose your universe rules first, then pick a program.");
        subtitle.setFont(DesktopTheme.font(Font.PLAIN, 13));
        subtitle.setForeground(DesktopTheme.textSecondary());
        JPanel titleBlock = new JPanel(new BorderLayout(0, 4));
        titleBlock.setOpaque(false);
        titleBlock.add(title, BorderLayout.NORTH);
        titleBlock.add(subtitle, BorderLayout.SOUTH);
        page.add(titleBlock, BorderLayout.NORTH);

        JPanel optionsPanel = Hud.page();
        optionsPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
        JRadioButton defaultBtn = new JRadioButton("As in real life", true);
        JRadioButton randomBtn = new JRadioButton("Shuffled between schools");
        JRadioButton equalBtn = new JRadioButton("Every school starts equal");
        ButtonGroup group = new ButtonGroup();
        JPanel prestige = Hud.body(4);
        for (JRadioButton b : new JRadioButton[]{defaultBtn, randomBtn, equalBtn}) {
            b.setFont(DesktopTheme.font(Font.PLAIN, Hud.ROW));
            b.setOpaque(false);
            b.setForeground(DesktopTheme.textPrimary());
            group.add(b);
            prestige.add(b);
        }
        optionsPanel.add(Hud.card("Prestige", prestige));

        LeagueSettingsOptions defaults = new LeagueSettingsOptions();
        defaults.careerMode = true;
        defaults.enableTv = true;
        defaults.conferenceRealignment = true;
        LeagueRuleForm rules = new LeagueRuleForm(defaults, null, null);
        for (JPanel card : rules.cards()) optionsPanel.add(card);

        page.add(Hud.scroll(optionsPanel), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(true);
        buttons.setBackground(DesktopTheme.windowBackground());
        JButton cancelBtn = new JButton("Cancel");
        DesktopTheme.styleSecondaryButton(cancelBtn);
        cancelBtn.addActionListener(e -> dispose());

        JButton nextBtn = new JButton("Next: Select Team \u203A");
        DesktopTheme.stylePrimaryButton(nextBtn);
        nextBtn.setToolTipText("Create the league with these options and choose your school.");
        nextBtn.addActionListener(e -> {
            NewGameOptions options = new NewGameOptions();
            if (randomBtn.isSelected()) options.mode = PrestigeMode.RANDOMIZE;
            else if (equalBtn.isSelected()) options.mode = PrestigeMode.EQUALIZE;
            else options.mode = PrestigeMode.DEFAULT;
            rules.writeTo(options);
            createLeagueAndShowTeamPicker(options);
        });
        buttons.add(cancelBtn);
        buttons.add(nextBtn);
        page.add(buttons, BorderLayout.SOUTH);

        add(page, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    // -------------------------------------------------------------------------
    // Create League + Page 2 — Team Selection
    // -------------------------------------------------------------------------

    private void createLeagueAndShowTeamPicker(NewGameOptions options) {
        // Building a 130-team league takes seconds; run it off the EDT behind
        // a modal wait dialog instead of freezing the wizard.
        boolean randomize = options.mode == PrestigeMode.RANDOMIZE;
        boolean equalize = options.mode == PrestigeMode.EQUALIZE;

        java.util.concurrent.atomic.AtomicReference<League> built = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<Exception> failure = new java.util.concurrent.atomic.AtomicReference<>();
        javax.swing.JDialog wait = buildWaitDialog("Creating league…");

        new Thread(() -> {
            try {
                League league = new League(
                        resources.getString(PlatformResourceProvider.KEY_LEAGUE_PLAYER_NAMES),
                        resources.getString(PlatformResourceProvider.KEY_LEAGUE_LAST_NAMES),
                        resources.getString(PlatformResourceProvider.KEY_CONFERENCES),
                        resources.getString(PlatformResourceProvider.KEY_TEAMS),
                        resources.getString(PlatformResourceProvider.KEY_BOWLS),
                        randomize,
                        equalize
                );
                league.setPlatformResourceProvider(resources);
                options.applyTo(league, true, true, true);
                built.set(league);
            } catch (Exception ex) {
                PlatformLog.e(TAG, "Error creating league", ex);
                failure.set(ex);
            }
            javax.swing.SwingUtilities.invokeLater(() -> {
                wait.setVisible(false);
                wait.dispose();
                if (failure.get() != null) {
                    JOptionPane.showMessageDialog(this,
                            DesktopTheme.messageForDialog("Failed to create league:\n" + failure.get().getMessage()),
                            "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }
                resultLeague = built.get();
                showTeamPickerPage();
            });
        }, "cfhc-create-league").start();
        // Blocking call on the EDT, but modal dialogs pump a secondary event
        // loop: the worker's completion runnable still runs and hides the
        // dialog, which unblocks this dispatch. If the worker finishes first,
        // the dialog simply never becomes visible.
        wait.setVisible(true);
    }

    /** Small application-modal indeterminate progress dialog (EDT-only use). */
    private javax.swing.JDialog buildWaitDialog(String message) {
        java.awt.Window owner = javax.swing.SwingUtilities.getWindowAncestor(this);
        javax.swing.JDialog d = new javax.swing.JDialog(owner, "Working",
                java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        javax.swing.JProgressBar bar = new javax.swing.JProgressBar();
        bar.setIndeterminate(true);
        javax.swing.JPanel p = new javax.swing.JPanel(new java.awt.BorderLayout(12, 12));
        p.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 16, 16, 16));
        p.add(new javax.swing.JLabel(message), java.awt.BorderLayout.NORTH);
        p.add(bar, java.awt.BorderLayout.CENTER);
        d.setContentPane(p);
        d.setSize(340, 120);
        d.setLocationRelativeTo(owner);
        d.setDefaultCloseOperation(javax.swing.JDialog.DO_NOTHING_ON_CLOSE);
        return d;
    }

    private static final class NewGameOptions extends LeagueSettingsOptions {
        PrestigeMode mode = PrestigeMode.DEFAULT;
    }

    private void showTeamPickerPage() {
        getContentPane().removeAll();
        getContentPane().setBackground(DesktopTheme.windowBackground());

        JPanel page = new JPanel(new BorderLayout(10, 10));
        page.setOpaque(true);
        page.setBackground(DesktopTheme.windowBackground());
        page.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel title = new JLabel("Select Your Team");
        title.setFont(DesktopTheme.font(Font.BOLD, 20));
        title.setForeground(DesktopTheme.textPrimary());
        page.add(title, BorderLayout.NORTH);

        JButton startBtn = new JButton("Start Dynasty \u203A");
        DesktopTheme.stylePrimaryButton(startBtn);
        startBtn.setEnabled(false);
        TeamPicker picker = new TeamPicker(resultLeague, team -> startBtn.setEnabled(team != null), startBtn::doClick);
        page.add(picker, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        JButton backBtn = new JButton("\u2039 Back");
        DesktopTheme.styleSecondaryButton(backBtn);
        backBtn.addActionListener(e -> {
            resultLeague = null;
            showPrestigeModePage();
        });
        JButton cancelBtn = new JButton("Cancel");
        DesktopTheme.styleSecondaryButton(cancelBtn);
        cancelBtn.addActionListener(e -> {
            confirmed = false;
            resultLeague = null;
            resultTeam = null;
            dispose();
        });
        startBtn.addActionListener(e -> {
            Team sel = picker.selected();
            if (sel == null) return;
            resultTeam = sel;
            resultTeam.setUserControlled(true);
            if (resultTeam.getHeadCoach() != null) {
                resultTeam.getHeadCoach().user = true;
            }
            resultLeague.userTeam = resultTeam;
            confirmed = true;
            dispose();
        });

        buttons.add(backBtn);
        buttons.add(cancelBtn);
        buttons.add(startBtn);
        page.add(buttons, BorderLayout.SOUTH);

        add(page, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    // -------------------------------------------------------------------------
    // Result
    // -------------------------------------------------------------------------

    /** True if the user completed the wizard (not cancelled). */
    public boolean isConfirmed() {
        return confirmed;
    }

    /** The league that was created, or null if cancelled. */
    public League getLeague() {
        return confirmed ? resultLeague : null;
    }

    /** The team the user chose, or null if cancelled. */
    public Team getTeam() {
        return confirmed ? resultTeam : null;
    }

    /**
     * Shows the wizard and blocks until the user finishes or cancels.
     * @return the created League with userTeam set, or null if cancelled.
     */
    public static League showWizard(JFrame owner, DesktopResourceProvider resources) {
        NewGameWizard wizard = new NewGameWizard(owner, resources);
        wizard.setLocationRelativeTo(owner);
        wizard.setVisible(true);
        return wizard.getLeague();
    }
}
