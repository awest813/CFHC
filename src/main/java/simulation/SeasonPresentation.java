package simulation;

/**
 * Platform-agnostic presentation logic for season-level information.
 * Week/phase boundaries come from {@link SeasonFlowOrder}.
 */
public final class SeasonPresentation {
    private SeasonPresentation() {
    }

    public static final class SeasonStatus {
        public final String badge;
        public final String title;
        public final String subtitle;
        public final String yearChip;
        public final String weekChip;
        public final String phaseChip;

        public SeasonStatus(String badge, String title, String subtitle, String yearChip, String weekChip, String phaseChip) {
            this.badge = badge;
            this.title = title;
            this.subtitle = subtitle;
            this.yearChip = yearChip;
            this.weekChip = weekChip;
            this.phaseChip = phaseChip;
        }
    }

    public static SeasonStatus getStatus(Team currentTeam, League simLeague, int season) {
        return new SeasonStatus(
                getSeasonBadgeText(season),
                getSeasonTitleText(currentTeam, season),
                getSeasonSubtitleText(),
                getSeasonYearChipText(season),
                getSeasonWeekChipText(simLeague),
                getSeasonPhaseChipText(simLeague)
        );
    }

    /**
     * One-line team summary for the navigation drawer header, e.g.
     * {@code "#4 Alabama (11-1) CC NCW"}. Empty honors are skipped so the
     * line never carries stray double spaces.
     */
    public static String getDrawerTeamLine(Team team) {
        StringBuilder sb = new StringBuilder();
        sb.append('#').append(team.getRankTeamPollScore()).append(' ')
                .append(team.getName())
                .append(" (").append(team.getWins()).append('-').append(team.getLosses()).append(')');
        for (String honor : new String[]{team.getConfChampion(), team.semiFinalWL, team.natChampWL}) {
            if (honor != null && !honor.trim().isEmpty()) {
                sb.append(' ').append(honor.trim());
            }
        }
        return sb.toString();
    }

    public static String getSeasonBadgeText(int season) {
        return season + " Season";
    }

    public static String getSeasonTitleText(Team currentTeam, int season) {
        return currentTeam.getName() + " " + season;
    }

    /** Short next-action line under the hub header (kept under 60 chars). */
    public static String getSeasonSubtitleText() {
        return "Scout any team below or play the next week.";
    }

    public static String getSeasonYearChipText(int season) {
        return "Year " + season;
    }

    /**
     * The date to put beside a record: "2026 preseason", "Week 5, 2026", "Second Round, 2026", or
     * "After the 2026 season", when the year has moved on but the record has not.
     */
    public static String getWhenText(League l) {
        int week = l.currentWeek;
        int r = l.regSeasonWeeks;
        if (week <= 0) return l.getYear() + " preseason";
        if (week < SeasonFlowOrder.seasonSummaryWeek(r)) return getWeekPageName(week + 1, r, l.playoffFormat) + ", " + l.getYear();
        return "After the " + (week == SeasonFlowOrder.seasonSummaryWeek(r) ? l.getYear() : l.lastSeason()) + " season";
    }

    public static String getSeasonWeekChipText(League simLeague) {
        int week = SeasonFlowOrder.clampWeek(simLeague.currentWeek);
        SeasonFlowOrder.Phase phase = SeasonFlowOrder.phaseAt(simLeague);
        switch (phase) {
            case PRESEASON:
                // Phase chip already says "Preseason" — repeating it here
                // rendered as two identical chips on the dashboard.
                return "Week 0";
            case REGULAR_SEASON:
                return "Week " + week;
            case CONFERENCE_CHAMPIONSHIP:
                return "Week " + week + "  CCG";
            case POSTSEASON:
                return "Week " + week + "  Bowls";
            case NATIONAL_CHAMPIONSHIP:
                return "Week " + week + "  NCG";
            case RECRUITING:
                return "Week " + week + "  Recruiting";
            case OFFSEASON:
            default:
                return "Week " + week + "  Offseason";
        }
    }

    public static String getSeasonPhaseChipText(League simLeague) {
        SeasonFlowOrder.Phase phase = SeasonFlowOrder.phaseAt(simLeague);
        switch (phase) {
            case PRESEASON:
                return "Phase  Preseason";
            case REGULAR_SEASON:
                return "Phase  Regular Season";
            case CONFERENCE_CHAMPIONSHIP:
                return "Phase  Championship Week";
            case POSTSEASON:
                return "Phase  Postseason";
            case NATIONAL_CHAMPIONSHIP:
                return "Phase  National Championship";
            case RECRUITING:
                return "Phase  Recruiting";
            case OFFSEASON:
            default:
                return "Phase  Offseason";
        }
    }

    /**
     * Label for the main "advance" action at {@code week}: what the next press
     * will do. Single source for the controller status, desktop menu/dashboard
     * and Android button so they never disagree. At week {@code w} in the
     * regular season the next press plays Week {@code w} (schedule slot w-1).
     */
    public static String getPlayWeekLabel(int week, int regSeasonWeeks, PlayoffFormat format,
                                          boolean recruitingActive) {
        int r = Math.max(1, regSeasonWeeks);
        if (SeasonFlowOrder.isRecruitingGate(week, r)) {
            return recruitingActive ? "Complete Recruiting" : "Begin Recruiting";
        }
        int step = SeasonFlowOrder.offseasonStepIndex(week, r);
        if (step >= 0) {
            return "Offseason: " + SeasonFlowOrder.offseasonSteps()[step];
        }
        if (week <= 0) return "Begin Season";
        if (week == SeasonFlowOrder.nationalChampionshipWeek(r)) return "Play National Championship";
        PlayoffFormat.Round round = format.roundAt(week, r);
        if (round != null) return "Play " + round.weekName();
        if (week >= SeasonFlowOrder.bowlWeek1(r)) return "Play Bowl Week " + (week - r + 1);
        if (week == SeasonFlowOrder.conferenceChampionshipWeek(r)) return "Play Conf Championships";
        return "Play Week " + week;
    }

    /** {@link #getPlayWeekLabel(int, int, boolean, boolean)} for the league's current state. */
    public static String getPlayWeekLabel(League league) {
        if (league == null) return "Begin Season";
        return getPlayWeekLabel(league.currentWeek, league.regSeasonWeeks, league.playoffFormat,
                league.recruitingPhaseActive);
    }

    /** Format-agnostic overload kept for callers without a league (bowl wording). */
    public static String getPlayWeekLabel(int week, int regSeasonWeeks) {
        return getPlayWeekLabel(week, regSeasonWeeks, PlayoffFormat.FOUR, false);
    }

    /**
     * Coarse season cycle label for timeline/status UI:
     * Preseason → Regular Season → Postseason → Offseason → Recruiting.
     */
    public static String getSeasonCycleLabel(League simLeague) {
        return SeasonFlowOrder.cycleLabel(SeasonFlowOrder.phaseAt(simLeague));
    }

    /** Short next-action hint for dashboards (one vocabulary with cycle labels). */
    public static String getNextActionHint(League simLeague) {
        int week = simLeague.currentWeek;
        int regWeeks = simLeague.regSeasonWeeks;
        if (week < 0) week = 0;
        if (week <= 0) {
            return "Preseason setup. Review your roster and set schemes before kickoff.";
        }
        if (week < regWeeks - 1) {
            return "Play the next regular-season game and manage injuries, depth, and practice focus.";
        }
        if (week <= regWeeks + 3) return postseasonHint(simLeague, week == regWeeks - 1);
        if (week >= regWeeks + 13) {
            return "Recruiting — fill roster needs and finish your class.";
        }
        return "Offseason — handle contracts, staff, and roster decisions.";
    }

    /** Where the user's own team stands from championship week to the title game. */
    private static String postseasonHint(League l, boolean titleWeek) {
        Team team = l.userTeam;
        if (team == null) return "Postseason in progress.";
        TeamHomeView view = new TeamHomeView(team);
        Game next = view.nextGame();
        if (next != null) {
            if (next.gameName.endsWith(" CCG")) return "You play " + view.opponent(next).getName() + " for the conference title.";
            return "Next for you: " + view.opponent(next).getName() + " in " + gameTitle(l, next) + ".";
        }
        String bye = l.bowlManager.byeNote(team);
        if (bye != null) return bye;
        return titleWeek && l.playoffFormat.hasTitleGames() ? "You have no game this week. Bowl and playoff teams are named after it."
                : "Your games are done. The postseason goes on without you.";
    }

    private static String gameTitle(League l, Game g) {
        if (g == l.ncg) return "the national championship";
        if (g == l.semiG14 || g == l.semiG23 || "Semifinal".equals(g.gameName)) return "the semifinals";
        if ("Quarterfinal".equals(g.gameName)) return "the quarterfinals";
        if (g.gameName.endsWith("Round")) return "the " + g.gameName.toLowerCase(java.util.Locale.ROOT);
        return "the " + g.gameName;
    }

    /**
     * Name of a page of {@link League#getWeeklyScores()} or {@link League#getNewsStories()}. What happens
     * in week {@code w} is filed on page {@code w + 1}, so page 2 is "Week 1".
     */
    public static String getWeekPageName(int page, int regWeeks, PlayoffFormat format) {
        if (page <= 0) return "Preseason";
        if (page == 1) return "Opening Week";
        if (page < regWeeks) return "Week " + (page - 1);
        PlayoffFormat.Round round = format.roundAt(page - 1, regWeeks);
        if (round != null) return round.weekName();
        switch (page - regWeeks) {
            case 0: return "Conference Championships";
            case 1: return "Bowl Week 1";
            case 2: return "Bowl Week 2";
            case 3: return "Bowl Week 3";
            case 4: return "National Championship";
            case 5: return "Season Summary";
            case 6: return "Coaching Contracts";
            case 8: return "Head Coach Hirings";
            case 9: return "Coordinator Hirings";
            case 10: return "Transfer News";
            case 12: return "Recruiting News";
            default: return "Offseason News";
        }
    }

    /**
     * Scoreboard week-type badge aligned with CCG / bowls / NCG boundaries
     * used by {@link #getSeasonWeekChipText}.
     */
    public static String getScoreboardWeekType(int week, int regWeeks) {
        if (week < 0) week = 0;
        if (week <= 0) return "Preseason";
        if (week < regWeeks - 1) return "Regular Season";
        if (week == regWeeks - 1) return "Conference Championship";
        if (week <= regWeeks + 2) return "Bowl Season";
        if (week == regWeeks + 3) return "National Championship";
        return "Offseason";
    }
}
