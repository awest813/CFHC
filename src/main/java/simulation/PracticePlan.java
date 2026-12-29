package simulation;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

import positions.Player;

/** The practice page: what the team works on, which position gets the most of it, and how hard. */
public final class PracticePlan {

    /** One answer; {@code value} is the roster's average in what it works on, or empty. */
    public record Choice(String title, String detail, String value, boolean current, Runnable choose) {}

    /** One decision; {@code note} says what holds for every answer, or is empty. */
    public record Section(String title, String note, List<Choice> choices) {}

    private final Team team;

    public PracticePlan(Team team) {
        this.team = team;
    }

    /** "Football IQ and film, mostly for the QBs, at full intensity.", or what a balanced practice means. */
    public String summary() {
        PracticeFocus focus = focus();
        if (focus == PracticeFocus.BALANCED) return "Balanced practice. Pick a focus to steer how players grow.";
        String s = focus.displayName();
        if (group() != PracticeFocus.PositionGroup.ALL) s += ", mostly for the " + group().displayName() + "s";
        return s + (intensity() == PracticeFocus.FocusIntensity.INTENSE ? ", at full intensity." : ".");
    }

    /** The focus always; the group and the intensity only change something once there is one. */
    public List<Section> sections() {
        List<Section> out = new ArrayList<>();
        List<Choice> focus = new ArrayList<>();
        for (PracticeFocus f : PracticeFocus.values()) {
            focus.add(new Choice(f.displayName(), f.shortDescription(), average(f), f == focus(), () -> team.practiceFocus = f));
        }
        out.add(new Section("Focus", "", focus));
        if (focus() == PracticeFocus.BALANCED) return out;

        List<Choice> hard = new ArrayList<>();
        for (PracticeFocus.FocusIntensity i : PracticeFocus.FocusIntensity.values()) {
            hard.add(new Choice(i.displayName(), i.shortDescription(), "", i == intensity(), () -> team.focusIntensity = i));
        }
        out.add(new Section("Intensity", "", hard));

        List<Choice> group = new ArrayList<>();
        for (PracticeFocus.PositionGroup g : PracticeFocus.PositionGroup.values()) {
            boolean all = g == PracticeFocus.PositionGroup.ALL;
            group.add(new Choice(g.displayName(), "", all ? "" : mean(team.getPositionList(g.name()), p -> p.ratOvr) + " OVR", g == group(), () -> team.practicePositionGroup = g));
        }
        out.add(new Section("Who gets the most work", "A position you pick gets half again as much. Everyone else gets a third less.", group));
        return out;
    }

    private PracticeFocus focus() {
        return team.practiceFocus != null ? team.practiceFocus : PracticeFocus.BALANCED;
    }

    private PracticeFocus.PositionGroup group() {
        return team.practicePositionGroup != null ? team.practicePositionGroup : PracticeFocus.PositionGroup.ALL;
    }

    private PracticeFocus.FocusIntensity intensity() {
        return team.focusIntensity != null ? team.focusIntensity : PracticeFocus.FocusIntensity.NORMAL;
    }

    private String average(PracticeFocus f) {
        List<Player> all = team.getAllPlayers();
        return switch (f) {
            case BALANCED -> "";
            case FOOTBALL_IQ -> "Team average " + mean(all, p -> p.ratIntelligence);
            case FUNDAMENTALS -> "Team average " + mean(all, p -> (p.ratAttr1 + p.ratAttr2) / 2.0);
            case ATHLETICISM -> "Team average " + mean(all, p -> (p.ratAttr3 + p.ratAttr4) / 2.0);
            case PHYSICAL -> "Team average " + mean(all, p -> p.ratDurability);
        };
    }

    private static long mean(List<? extends Player> players, ToDoubleFunction<Player> rating) {
        double sum = 0;
        for (Player p : players) sum += rating.applyAsDouble(p);
        return players.isEmpty() ? 0 : Math.round(sum / players.size());
    }
}
