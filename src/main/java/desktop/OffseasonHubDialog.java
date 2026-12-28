package desktop;

import simulation.League;
import simulation.SeasonFlowOrder;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Frame;

/**
 * One screen for the ten offseason steps instead of an unlabeled advance chain. "Advance One Step"
 * drives the same week-advance callback as Play Week, so decision steps open their own dialogs on top.
 */
final class OffseasonHubDialog {

    private OffseasonHubDialog() {}

    static void show(Frame owner, League league, Runnable advanceOneStep) {
        JDialog dialog = new JDialog(owner, league.getYear() + " Offseason", true);
        DesktopTheme.applyWindowIcon(dialog);
        DesktopTheme.styleDialogContentPane(dialog.getContentPane());
        dialog.setLayout(new BorderLayout());

        JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        JButton advance = new JButton("Advance One Step");
        advance.setMnemonic(java.awt.event.KeyEvent.VK_A);
        DesktopTheme.stylePrimaryButton(advance);
        Runnable refresh = () -> {
            holder.removeAll();
            holder.add(buildSteps(league), BorderLayout.CENTER);
            holder.revalidate();
            holder.repaint();
            advance.setEnabled(step(league) >= 0);
        };
        advance.addActionListener(e -> {
            advanceOneStep.run();
            refresh.run();
        });
        refresh.run();
        JButton close = new JButton("Close");
        DesktopTheme.styleSecondaryButton(close);
        close.addActionListener(e -> dialog.dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        buttons.setBorder(BorderFactory.createEmptyBorder(8, 16, 14, 8));
        buttons.add(close);
        buttons.add(advance);
        dialog.add(holder, BorderLayout.CENTER);
        dialog.add(buttons, BorderLayout.SOUTH);
        DesktopTheme.installDialogKeys(dialog, advance);

        dialog.pack();
        dialog.setSize(460, dialog.getPreferredSize().height + 20);
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private static int step(League league) {
        return SeasonFlowOrder.offseasonStepIndex(league.currentWeek, league.regSeasonWeeks);
    }

    /** Done steps step back, the next one says what it does. */
    static JPanel buildSteps(League league) {
        int next = step(league);
        String[] names = SeasonFlowOrder.offseasonSteps();
        String[] hints = SeasonFlowOrder.offseasonStepHints();
        JPanel page = Hud.stack(9);
        page.setBorder(BorderFactory.createEmptyBorder(16, 18, 8, 18));
        for (int i = 0; i < names.length; i++) {
            boolean done = next < 0 || i < next;
            boolean now = i == next;
            Color color = now ? DesktopTheme.warningText() : done ? DesktopTheme.successGreen() : DesktopTheme.textSecondary();
            JLabel number = Hud.fixed(Hud.figure(String.valueOf(i + 1), color), 22);
            JPanel text = Hud.stack(2);
            text.add(Hud.text(names[i], now ? 15 : Hud.ROW, now, now ? DesktopTheme.textPrimary() : DesktopTheme.textSecondary()));
            if (now) text.add(Hud.muted(hints[i]));
            page.add(Hud.line(number, text, done || now ? pill(now ? "Next" : "Done", color) : null));
        }
        if (next < 0) page.add(Hud.row("The offseason is complete. Recruiting is underway."));
        return page;
    }

    /** Keeps its own height beside a two-line step. */
    private static JPanel pill(String s, Color color) {
        JPanel p = new JPanel(new java.awt.GridBagLayout());
        p.setOpaque(false);
        p.add(Hud.pill(s, color));
        return p;
    }
}
