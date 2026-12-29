package simulation;

/** The league's on/off settings: what each is called and what it changes, for every settings page. */
public enum LeagueRule {
    CAREER("Your job is on the line", "Your school can fire you and other schools can hire you."),
    NEVER_DECLINE("Your coach never declines with age", "Without this, your ratings slip a little each season after 60."),
    POTENTIAL("Show player potential", "Shows how good a player could become, as your staff sees it."),
    FULL_LOG("Detailed play-by-play", "Adds first downs, timeouts and other small moments to the game log."),
    TV("TV contracts", "Conferences sign television deals that pay their schools."),
    EXPANDED_PLAYOFF("Twelve-team playoff", "Four teams make it without this."),
    REALIGNMENT("Conference realignment", "Some years schools trade places between conferences."),
    WIDE_REALIGNMENT("Wider realignment", "Independents join conferences, new ones form and lower-division schools move up."),
    PROMOTION("Promotion and relegation", "Schools move up and down between conferences every season. Replaces realignment.");

    public final String title;
    public final String detail;

    LeagueRule(String title, String detail) {
        this.title = title;
        this.detail = detail;
    }

    public boolean isOn(LeagueSettingsOptions o) {
        return switch (this) {
            case CAREER -> o.careerMode;
            case NEVER_DECLINE -> o.neverRetire;
            case POTENTIAL -> o.showPotential;
            case FULL_LOG -> o.fullGameLog;
            case TV -> o.enableTv;
            case EXPANDED_PLAYOFF -> o.expandedPlayoffs;
            case REALIGNMENT -> o.conferenceRealignment;
            case WIDE_REALIGNMENT -> o.advancedRealignment;
            case PROMOTION -> o.universalProRel;
        };
    }

    public void set(LeagueSettingsOptions o, boolean on) {
        switch (this) {
            case CAREER -> o.careerMode = on;
            case NEVER_DECLINE -> o.neverRetire = on;
            case POTENTIAL -> o.showPotential = on;
            case FULL_LOG -> o.fullGameLog = on;
            case TV -> o.enableTv = on;
            case EXPANDED_PLAYOFF -> o.expandedPlayoffs = on;
            case REALIGNMENT -> o.conferenceRealignment = on;
            case WIDE_REALIGNMENT -> o.advancedRealignment = on;
            case PROMOTION -> o.universalProRel = on;
        }
    }

    /** Why it cannot change right now, or null when it can. */
    public String lockedReason(League l) {
        if (this == EXPANDED_PLAYOFF && l.currentWeek >= l.regSeasonWeeks) return "Can change again next season.";
        if (this == PROMOTION && l.currentWeek != 0) return "Can only change in the preseason.";
        return null;
    }
}
