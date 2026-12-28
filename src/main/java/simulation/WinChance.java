package simulation;

/**
 * How likely a team is to win a game, from the rating gap and home field.
 * Fitted to 10,203 simulated games over 12 seasons; in each tenth of the scale
 * the share won stayed within 4 points of the estimate. Refit it after changes
 * to {@link Game} that move how much talent or home field decide.
 */
public final class WinChance {

    private static final double PER_RATING_POINT = 0.315;
    private static final double HOME_FIELD = 0.44;

    private WinChance() {}

    /** Whole percent, 1 to 99. */
    public static int percent(Game game, Team team) {
        boolean home = game.homeTeam == team;
        Team opponent = home ? game.awayTeam : game.homeTeam;
        double gap = (team.teamOffTalent + team.teamDefTalent - opponent.teamOffTalent - opponent.teamDefTalent) / 2;
        double edge = PER_RATING_POINT * gap + (game.isNeutralSite() ? 0 : home ? HOME_FIELD : -HOME_FIELD);
        return (int) Math.max(1, Math.min(99, Math.round(100 / (1 + Math.exp(-edge)))));
    }
}
