package simulation;

import java.util.List;

/**
 * Maps a line of the league scoreboard ({@link League#getWeeklyScores()}) back to
 * the {@link Game} it describes, so a shell can open that game's box score.
 *
 * <p>Played-game lines look like {@code "<header>>#12 Alabama 35\n#4 Georgia 31"}
 * (away team first). Lines for games not yet played carry records instead of
 * scores and resolve to {@code null}.
 */
public final class ScoreboardLookup {

    private ScoreboardLookup() {
    }

    /**
     * @param weekIndex the scoreboard week the line came from (index into
     *                  {@link League#getWeeklyScores()})
     * @return the played game, or {@code null} if the line is not a played game
     */
    public static Game findPlayedGame(League league, int weekIndex, String scoreLine) {
        if (league == null || scoreLine == null) {
            return null;
        }
        int gt = scoreLine.indexOf('>');
        String body = gt >= 0 ? scoreLine.substring(gt + 1) : scoreLine;
        String[] sides = body.split("\n");
        if (sides.length < 2) {
            return null;
        }
        String away = teamName(sides[0]);
        String home = teamName(sides[1]);
        // A lower-division opponent is not in the league's list; the other team's schedule has the game.
        Team host = league.findTeam(home);
        Team listed = host != null ? host : league.findTeam(away);
        if (listed == null || away.equals(home)) {
            return null;
        }

        // Teams can meet twice in a season (conference rematches, title games), so the
        // line's own scores pick the meeting; slot/week order only breaks ties.
        Integer awayScore = trailingInt(sides[0]);
        Integer homeScore = trailingInt(sides[1]);
        if (awayScore == null || homeScore == null) {
            return null; // not played yet, even if the two already met this season
        }
        Game byIndex = null;
        Game byWeekField = null;
        Game latest = null;
        List<Game> schedule = listed.getGameSchedule();
        for (int i = 0; i < schedule.size(); i++) {
            Game g = schedule.get(i);
            if (g == null || !g.hasPlayed) {
                continue;
            }
            if (!g.awayTeam.getName().equals(away) || !g.homeTeam.getName().equals(home)) {
                continue;
            }
            if (g.awayScore != awayScore || g.homeScore != homeScore) {
                continue; // a different meeting between the same two teams
            }
            latest = g;
            // Week w's game sits in schedule slot w - 1 and is posted to scoreboard index w + 1.
            if (byIndex == null && i + 2 == weekIndex) {
                byIndex = g;
            }
            if (byWeekField == null && g.week == weekIndex) {
                byWeekField = g;
            }
        }
        if (byIndex != null) {
            return byIndex;
        }
        if (byWeekField != null) {
            return byWeekField;
        }
        return latest;
    }

    /** The score at the end of "#12 Texas A&M 35", or null when the line has none. */
    static Integer trailingInt(String side) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\s(-?\\d+)\\s*$").matcher(side);
        return m.find() ? Integer.valueOf(m.group(1)) : null;
    }

    /** "#12 Texas A&M 35" → "Texas A&M". */
    static String teamName(String side) {
        String s = side.trim();
        s = s.replaceFirst("^#\\d+\\s+", "");
        s = s.replaceFirst("\\s+-?\\d+$", "");
        return s.trim();
    }
}
