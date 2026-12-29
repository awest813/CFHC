package desktop;

import java.awt.Font;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JToggleButton;

import simulation.AudioEvent;
import simulation.AudioManager;
import simulation.League;
import simulation.LeagueRule;
import simulation.LeagueSettingsOptions;
import simulation.PlayoffFormat;

/** The league's rules as cards of check boxes, for the new-game page and the settings dialog. */
final class LeagueRuleForm {

    static final Map<String, List<LeagueRule>> GROUPS = new java.util.LinkedHashMap<>();
    static {
        GROUPS.put("Your career", List.of(LeagueRule.CAREER, LeagueRule.NEVER_DECLINE));
        GROUPS.put("The season", List.of(LeagueRule.TV, LeagueRule.POTENTIAL, LeagueRule.FULL_LOG));
        GROUPS.put("Conferences", List.of(LeagueRule.REALIGNMENT, LeagueRule.WIDE_REALIGNMENT, LeagueRule.PROMOTION));
    }

    private final Map<LeagueRule, JCheckBox> boxes = new EnumMap<>(LeagueRule.class);
    private final Map<PlayoffFormat, JRadioButton> formats = new EnumMap<>(PlayoffFormat.class);
    private final FcsPromotionControl fcs;
    private final AudioManager sounds;
    private final League league;

    /** @param league the league being changed, for what is locked right now; null for a new one */
    LeagueRuleForm(LeagueSettingsOptions start, League league, AudioManager sounds) {
        this.league = league;
        this.sounds = sounds;
        for (LeagueRule rule : LeagueRule.values()) {
            JCheckBox box = box(rule.title, rule.isOn(start));
            box.setEnabled(league == null || rule.lockedReason(league) == null);
            boxes.put(rule, box);
        }
        ButtonGroup onlyOne = new ButtonGroup();
        for (PlayoffFormat format : PlayoffFormat.values()) {
            JRadioButton pick = style(new JRadioButton(format.title, format == start.playoffFormat));
            pick.setEnabled(league == null || PlayoffFormat.lockedReason(league) == null);
            onlyOne.add(pick);
            formats.put(format, pick);
        }
        fcs = new FcsPromotionControl(start.fcsPromotionMode, start.fcsPromotionCap,
                league == null ? 0 : league.fcsPromotionsUsed, DesktopTheme.font(Font.PLAIN, Hud.ROW));
        // Promotion replaces realignment, and wider realignment builds on the plain kind.
        exclude(LeagueRule.WIDE_REALIGNMENT, true, LeagueRule.REALIGNMENT);
        exclude(LeagueRule.WIDE_REALIGNMENT, false, LeagueRule.PROMOTION);
        exclude(LeagueRule.REALIGNMENT, false, LeagueRule.PROMOTION);
        exclude(LeagueRule.PROMOTION, false, LeagueRule.REALIGNMENT, LeagueRule.WIDE_REALIGNMENT);
        boxes.get(LeagueRule.REALIGNMENT).addActionListener(e -> {
            if (!isOn(LeagueRule.REALIGNMENT)) boxes.get(LeagueRule.WIDE_REALIGNMENT).setSelected(false);
        });
        boxes.get(LeagueRule.WIDE_REALIGNMENT).addItemListener(e -> fcs.setEnabled(isOn(LeagueRule.WIDE_REALIGNMENT)));
        fcs.setEnabled(isOn(LeagueRule.WIDE_REALIGNMENT));
        // A league that already plays promotion stays that way once the season starts.
        if (!boxes.get(LeagueRule.PROMOTION).isEnabled() && isOn(LeagueRule.PROMOTION)) {
            boxes.get(LeagueRule.REALIGNMENT).setEnabled(false);
            boxes.get(LeagueRule.WIDE_REALIGNMENT).setEnabled(false);
        }
    }

    List<JPanel> cards() {
        List<JPanel> cards = new ArrayList<>();
        GROUPS.forEach((title, rules) -> {
            JPanel body = Hud.body(8);
            for (LeagueRule rule : rules) {
                String locked = league == null ? null : rule.lockedReason(league);
                body.add(withDetail(boxes.get(rule), locked == null ? rule.detail : rule.detail + " " + locked));
                if (rule == LeagueRule.WIDE_REALIGNMENT) {
                    JPanel indent = Hud.line(null, fcs, null);
                    indent.setBorder(BorderFactory.createEmptyBorder(0, INDENT, 4, 0));
                    body.add(indent);
                }
            }
            cards.add(Hud.card(title, body));
        });
        cards.add(1, playoffCard());
        return cards;
    }

    private JPanel playoffCard() {
        JPanel body = Hud.body(8);
        formats.forEach((format, pick) -> body.add(withDetail(pick, format.detail)));
        String locked = league == null ? null : PlayoffFormat.lockedReason(league);
        if (locked != null) body.add(Hud.muted(locked));
        return Hud.card("Playoff", body);
    }

    JRadioButton buttonFor(PlayoffFormat format) {
        return formats.get(format);
    }

    boolean isOn(LeagueRule rule) {
        return boxes.get(rule).isSelected();
    }

    JCheckBox boxFor(LeagueRule rule) {
        return boxes.get(rule);
    }

    void writeTo(LeagueSettingsOptions options) {
        for (LeagueRule rule : LeagueRule.values()) rule.set(options, isOn(rule));
        formats.forEach((format, pick) -> {
            if (pick.isSelected()) options.playoffFormat = format;
        });
        options.fcsPromotionMode = fcs.selectedMode();
        options.fcsPromotionCap = fcs.selectedCap();
    }

    private void exclude(LeagueRule picked, boolean then, LeagueRule... others) {
        boxes.get(picked).addActionListener(e -> {
            if (isOn(picked)) for (LeagueRule other : others) boxes.get(other).setSelected(then);
        });
    }

    private static final int INDENT = 24;

    JCheckBox box(String title, boolean on) {
        return style(new JCheckBox(title, on));
    }

    private <T extends JToggleButton> T style(T box) {
        box.setFont(DesktopTheme.font(Font.BOLD, Hud.ROW));
        box.setForeground(DesktopTheme.textPrimary());
        box.setOpaque(false);
        box.setBorder(BorderFactory.createEmptyBorder());
        box.setIconTextGap(8);
        if (sounds != null) box.addActionListener(e -> sounds.play(AudioEvent.UI_TOGGLE));
        return box;
    }

    /** A check box or radio button over a muted line on what it does. */
    static JPanel withDetail(JToggleButton box, String detail) {
        JPanel p = Hud.stack(2);
        p.add(box);
        javax.swing.JLabel words = Hud.wrapped(detail, 350, DesktopTheme.textSecondary());
        words.setBorder(BorderFactory.createEmptyBorder(0, INDENT, 0, 0));
        p.add(words);
        box.getAccessibleContext().setAccessibleDescription(detail);
        return p;
    }
}
