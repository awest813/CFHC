package simulation;

import java.io.Serializable;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import comparator.CompGamePlayerPicker;
import comparator.CompPlayerPosition;
import comparator.CompPlayerReturners;
import comparator.CompPlayerSTSpeed;
import positions.Archetypes;
import positions.Player;
import positions.PlayerCB;
import positions.PlayerDL;
import positions.PlayerK;
import positions.PlayerLB;
import positions.PlayerOL;
import positions.PlayerQB;
import positions.PlayerRB;
import positions.PlayerReturner;
import positions.PlayerS;
import positions.PlayerST;
import positions.PlayerTE;
import positions.PlayerWR;
import staff.HeadCoach;
import staff.OC;
import staff.DC;


public class Game implements Serializable {

    private final GameNewsService newsService;
    private final GameStatRecorder statRecorder;
    private final DecimalFormat df2 = new DecimalFormat("#.##");
    private static final DecimalFormat DF2_DOT = new DecimalFormat(".##");
    private GameBoxScore boxScore;

    private GameBoxScore getBoxScore() {
        if (boxScore == null) boxScore = new GameBoxScore(this);
        return boxScore;
    }

    public final Team homeTeam;
    public final Team awayTeam;

    public boolean hasPlayed;
    private boolean QT1;
    private boolean QT2;
    private boolean QT3;

    public String gameName;
    public int week;

    /** Canonical name for bye placeholders on a team's schedule. */
    public static final String BYE_WEEK_NAME = "BYE WEEK";

    /** True when this schedule slot is a bye (no real opponent). */
    public boolean isByeWeek() {
        return BYE_WEEK_NAME.equals(gameName);
    }

    /**
     * Conference / division / OOC / bye slots — everything that is not a bowl or playoff game.
     * Used when counting postseason appearances for prestige.
     */
    public boolean isRegularSeasonSlot() {
        return "Conference".equals(gameName)
                || "Division".equals(gameName)
                || "OOC".equals(gameName)
                || isByeWeek();
    }

    public int homeScore;
    public final int[] homeQScore;
    public int awayScore;
    public final int[] awayQScore;
    int homeYards;
    int awayYards;

    public int numOT;
    int homeTurnovers;
    int awayTurnovers;

    //GAME ENVIRONMENT (weather / momentum / crowd / penalties / timeouts)
    Weather weather = Weather.CLEAR;
    //Interactive gameday: opt-in coaching checkpoints for the user team's games.
    private GameCoachListener coachListener;
    private Team coachedTeam;
    private int fourthDownBias;
    /** How the coached team plays from halftime on. */
    private GameCoachPlan.HalftimeFocus approach = GameCoachPlan.HalftimeFocus.NONE;
    private boolean crunchActive;
    private GameCoachPlan.FourthDownCall crunchFourthDownCall = GameCoachPlan.FourthDownCall.AUTO;
    //Marquee-game pageantry flags (session-only, re-tagged on each schedule build)
    boolean rivalryGame;
    boolean seniorDay;
    boolean homecomingGame;
    private final Momentum momentum = new Momentum();
    int homePenalties;
    int awayPenalties;
    int homePenaltyYards;
    int awayPenaltyYards;
    int homeTimeouts = 3;
    int awayTimeouts = 3;
    private boolean twoMinuteWarned;
    /** Coin toss: whether the home team receives the opening kickoff (the other side gets the second half's). */
    private boolean homeReceivesOpening;
    /** Clock when the last touchdown was scored: the try after it counts in that quarter. */
    private int touchdownPeriod;
    private boolean homeHalfAdjustment;
    private boolean awayHalfAdjustment;

    /**
     * Per-team tally of the coaching calls made in this game: fourth-down
     * decisions, field-goal tries and timeouts. Read by the AI decision tests
     * and tuning harnesses; nothing in the sim reads it back.
     */
    static final class CallStats {
        int fourthDowns;
        int goAttempts;
        int goConversions;
        int punts;
        int fgAttempts;
        int fgMade;
        int fgYards;
        int fgAttempts50;
        int timeouts;
    }
    final CallStats homeCalls = new CallStats();
    final CallStats awayCalls = new CallStats();

    CallStats calls(Team t) {
        return t == homeTeam ? homeCalls : awayCalls;
    }

    public int getHomeTimeouts() { return homeTimeouts; }
    public int getAwayTimeouts() { return awayTimeouts; }

    PlayerReturner homeKickReturner;
    PlayerReturner awayKickReturner;
    private ArrayList<PlayerST> teamST;
    private PlayerST playerST;

    ArrayList<String> homePassingStats;
    ArrayList<String> homeRushingStats;
    ArrayList<String> homeReceivingStats;
    ArrayList<String> homeDefenseStats;
    ArrayList<String> homeKickingStats;
    ArrayList<String> awayPassingStats;
    ArrayList<String> awayRushingStats;
    ArrayList<String> awayReceivingStats;
    ArrayList<String> awayDefenseStats;
    ArrayList<String> awayKickingStats;

    ArrayList<PlayerOL> teamOLs;
    private ArrayList<PlayerDL> teamDLs;

    int homePassYards;
    int awayPassYards;
    int homeRushYards;
    int awayRushYards;

    final StringBuilder gameEventLog = new StringBuilder(4096);
    /** Play records for a screen that draws the game; off unless {@link #recordPlays} is called. */
    private final transient PlayTape tape = new PlayTape(this);
    /** The user's play calls; null in a game nobody calls. */
    private transient CallSheet sheet;
    /** The calls behind the snap being played. */
    private transient CallMatchup calls = CallMatchup.NONE;
    /** Where a timeout after the last snap would put the clock; 0 when it is stopped. */
    private int timeoutClock;
    String tdInfo;

    //private variables used when simming games
    int gameTime;
    boolean gamePoss;
    int gameYardLine;
    private int gameYardLinePlay;
    int gameDown;
    int gameYardsNeed;
    boolean playingOT;
    private boolean bottomOT;

    /**
     * Seconds a snap takes (a play burns this to twice this; an incompletion up to
     * this). At 18 teams ran ~66 plays a game once they ran as often as college
     * offenses do (FBS ~70).
     */
    final int timePerPlay = 20;
    /** League-average pressure on a dropback (2 x pass rush - protection). */
    static final int LEAGUE_PRESSURE = 80;
    /** Pick chance for a QB of {@link #INT_QB_PIVOT} skill under league-average pressure. */
    static final double INT_BASE_CHANCE = 0.0205;
    /** QB skill ((2 x accuracy + football IQ) / 3) at which the base pick chance applies. */
    static final int INT_QB_PIVOT = 84;
    static final double INT_QB_SLOPE = 0.00065;
    static final double INT_PRESSURE_SLOPE = 0.00015;
    static final int INT_SAFETY_PIVOT = 78;
    static final double INT_SAFETY_SLOPE = 0.00015;
    /**
     * Per point of the defense's pass-rush book against the offense's protection
     * book. At 0.0026 (carried over from the old risk score) Air Raid's -2
     * protection added ~0.6% to every throw, and its QBs were 8 of the top 10 in
     * interceptions with 20-29 a season.
     */
    static final double INT_SCHEME_SLOPE = 0.0013;
    /** Chance an interception return breaks into the open field. */
    static final double PICK_RETURN_BREAKAWAY = 0.15;
    /** Coverage rating of the defender on the target (corner on a wideout, linebacker on a tight end). */
    static final int INT_COVERAGE_PIVOT = 82;
    static final double INT_COVERAGE_SLOPE = 0.0002;
    static final double INT_MIN_CHANCE = 0.005;
    static final double INT_MAX_CHANCE = 0.06;
    /** Sack chance per dropback at league-average pressure. */
    static final double SACK_RATE = 0.050;
    /** Pressure points that multiply the sack chance by e. */
    static final double SACK_PRESSURE_SCALE = 28;
    /** Below this pressure the pocket is clean (the pocket passer's completion bonus). */
    static final int CLEAN_POCKET_PRESSURE = 72;
    /** Share of runs stuffed at or behind the line when blocking and the front are even. */
    static final double RUN_STUFF_CHANCE = 0.11;
    /** Change in that share per point of blocking advantage. */
    static final double RUN_STUFF_PER_BLOCK = 0.005;
    /** Added to the run preference on first and second down. */
    static final double EARLY_DOWN_RUN_LEAN = 0.07;
    /**
     * How strongly a book's run/pass preference sets its early-down calls. At full
     * strength a 2-to-1 preference made Power Spread run 82% of early downs and
     * Air Raid pass 75%; at half, run-first books run 72-77% (with the down,
     * distance and score leans) and Air Raid passes ~57%.
     */
    static final double BOOK_LEAN_SCALE = 0.5;

    /** Added to the pass preference of a team two scores behind in the fourth quarter; less for milder needs. */
    static final double CHASE_PASS_LEAN = 0.35;

    static double bookWeight(int pref) {
        return 1 + BOOK_LEAN_SCALE * (pref - 1);
    }
    /** Seconds a play takes when the ball changes hands at the end of it, which stops the clock. */
    static final int CHANGE_SECONDS = 6;
    /** Seconds a field-goal try takes (it was 20, so a go-ahead kick at 0:19 ended the game). */
    static final int FIELD_GOAL_SECONDS = 5;
    /** Divides the fumble score into a per-play chance (was 50: ~0.85 lost a team-game). */
    static final double FUMBLE_DIVISOR = 95;
    private final int escapeValue = 150;
    private static final double RB_CARRY_SCALE = 9.2;
    /**
     * Share of run snaps the lead back sits out for the next man on the depth
     * chart. With only two backs ever carrying, ~100 of 134 programs had a
     * 1,000-yard rusher every season and the third back never played.
     */
    private static final double LEAD_BACK_REST_SHARE = 0.25;
    /** Divides passing depth (arm + receiver speed - defender speed) into air yards. */
    static final double PASS_DEPTH_DIVISOR = 4.3;
    /**
     * Flat completion edge for timing routes. With it and the 4.3 depth divisor
     * (was 4.6), passing lands near FBS norms (~62% completions, ~7 yards per
     * attempt); it ran ~60% / 6.6, part of why scoring sat at ~24 a team.
     */
    static final double PASS_TIMING_BONUS = 10;
    /** Chance a receiver who shakes free after the catch reaches the open field. */
    static final double PASS_BREAKAWAY_CHANCE = 0.32;
    /** Deepest throw as a share of the even roll it replaces; see {@link #throwDepth}. */
    static final double DEPTH_TOP = 1.5;
    /** Chance a heave into the end zone is intercepted. */
    static final double HEAVE_PICKED = 0.25;
    /** Chance a sack knocks the ball loose and the defense gets it. */
    static final double STRIP_SACK = 0.07;
    /** Share of a receiver's bad hands (100 - catching) that shows as drops among his incompletions. */
    static final double DROP_SHARE = 0.75;
    /** Scramble chance for a quarterback of {@link #SCRAMBLE_SPEED} at league-average pressure. */
    static final double SCRAMBLE_RATE = 0.04;
    static final int SCRAMBLE_SPEED = 70;
    /** Divides the carrier's speed plus blocking into yards before contact. */
    static final double RUN_BASE_DIVISOR = 10;
    private final int fatigueDropSuper = 13;
    private final int fatigueDropHigh = 9;
    private final int fatigueDropMed = 6;
    private final int fatigueDropLow = 3;
    private final int fatigueGain = 3;
    private int snapCount = 0;
    private final int touchback = 25;
    /** Punts that reach the end zone come out to the 20 (kickoffs to the 25). */
    static final int PUNT_TOUCHBACK = 20;
    /** Share of punts landing past the 10 that are run back (the rest are fair caught or downed). */
    static final double PUNT_RETURN_CHANCE = 0.5;
    /** Share of punts that would reach the end zone from plus territory that are downed inside the 15 instead. */
    static final double PUNT_PIN_CHANCE = 0.6;
    /** Share of kickoffs fielded short of the 10 that are fair caught (spotted at the 25). */
    static final double KICKOFF_FAIR_CATCH = 0.3;
    /** Head start for the kickoff coverage over the returner. */
    static final int KICK_COVERAGE_EDGE = 2;
    /** Kickoff returns start at 13-22 yards, plus a yard per 4 points the returner beats the coverage by. */
    static final int KICK_RETURN_BASE = 13;
    /** About 1 punt in 140 is blocked (FBS ~0.7%; it was 1 in 100). */
    static final double BLOCKED_PUNT_CHANCE = 0.007;
    /** Whether the last kick handled by returnPlay was run back (false: fair catch, downed or touchback). */
    private boolean kickReturned;

    double hkReturnAvg = 0, akReturnAvg = 0, hpReturnAvg = 0, apReturnAvg = 0;

    private int returnYards;
    /** Where the last kick came down, from the receiving side's goal line; negative in or past its end zone. */
    private int kickLanding;

    private int homeOffense, homeDefense, awayOffense, awayDefense;
    private boolean playbooksStashed;
    private int tacticalCoach = 83;

    //budget sales
    private int tickets = 10;
    private int merch = 2;
    private int winSales = 150;

    //GAME SETUP

    public Game(Team home, Team away, String name) {
        homeTeam = home;
        awayTeam = away;

        gameName = name;

        homeScore = 0;
        homeQScore = new int[10];
        awayScore = 0;
        awayQScore = new int[10];
        numOT = 0;

        homeTurnovers = 0;
        awayTurnovers = 0;

        hasPlayed = false;

        if (gameName == null) {
            gameName = "Game";
        }

        newsService = new GameNewsService(this);
        statRecorder = new GameStatRecorder(this);
    }

    public Game(Team home, Team away) {
        homeTeam = home;
        awayTeam = away;
        numOT = 0;
        homeTurnovers = 0;
        awayTurnovers = 0;

        gameName = "";

        homeScore = 0;
        homeQScore = new int[10];
        awayScore = 0;
        awayQScore = new int[10];

        hasPlayed = false;

        newsService = new GameNewsService(this);
        statRecorder = new GameStatRecorder(this);
    }

    public Game(Team home, Team away, boolean hp,  int hscore, int ascore) {
        homeTeam = home;
        awayTeam = away;
        gameName = "";
        homeScore = hscore;
        awayScore = ascore;
        hasPlayed = hp;
        homeQScore = new int[10];
        awayQScore = new int[10];
        newsService = new GameNewsService(this);
        statRecorder = new GameStatRecorder(this);
    }


    /**
     * Home field, in rating points: a lift for the home offense and a smaller drag
     * on the visitors'. Tuned for home teams to win ~57% of games between FBS
     * programs; a lift alone left them at 53%.
     */
    static final int HOME_OFFENSE_EDGE = 4;
    static final int ROAD_OFFENSE_PENALTY = 3;

    private int getHFadv() {
        //home field advantage
        int footIQadv = (int) ((homeTeam.getCompositeFootIQ() - awayTeam.getCompositeFootIQ()) / 5);
        if (footIQadv > 3) footIQadv = 3;
        if (footIQadv < -3) footIQadv = -3;
        // Same neutral-site rule as the crowd: playoff games are named "Quarterfinal"
        // and "Semifinal", which the old "Bowl"/"NC"/"SF" check missed.
        if (isNeutralSite())
            return 0;
        if (gamePoss) {
            return HOME_OFFENSE_EDGE + footIQadv;
        } else {
            return -ROAD_OFFENSE_PENALTY - footIQadv;
        }
    }

    /** The offense's coaching edge for this snap. Pure: the AI's counter-scheme rolls happen once per half. */
    private int getCoachAdv() {
        HeadCoach homeHC = homeTeam.getHeadCoach();
        HeadCoach awayHC = awayTeam.getHeadCoach();
        OC homeOC = homeTeam.getOC();
        DC homeDC = homeTeam.getDC();
        OC awayOC = awayTeam.getOC();
        DC awayDC = awayTeam.getDC();
        int adv = 0;

        if (gamePoss) {
            adv = (int) Math.round(((homeHC != null ? homeHC.ratOff : 0) + 2 * (homeOC != null ? homeOC.ratOff : 0)
                    - 2 * (awayDC != null ? awayDC.ratDef : 0) - (awayHC != null ? awayHC.ratDef : 0)) / 5.0);
        } else {
            adv = (int) Math.round(((awayHC != null ? awayHC.ratOff : 0) + 2 * (awayOC != null ? awayOC.ratOff : 0)
                    - 2 * (homeDC != null ? homeDC.ratDef : 0) - (homeHC != null ? homeHC.ratDef : 0)) / 5.0);
        }
        adv += getTeamChemistryAdv();
        if (gamePoss) {
            if (homeTeam.getHeadCoach() != null) {
                adv += homeTeam.getHeadCoach().gamePrepBonus();
            }
        } else {
            if (awayTeam.getHeadCoach() != null) {
                adv += awayTeam.getHeadCoach().gamePrepBonus();
            }
        }
        if (adv > 4) adv = 4;
        if (adv < -4) adv = -4;
        // After the cap: the best staffs used to run any book for free.
        Team offense = gamePoss ? homeTeam : awayTeam;
        Team defense = gamePoss ? awayTeam : homeTeam;
        return adv - unknownBook(offense, true) + unknownBook(defense, false);
    }

    /** Coaching edge lost by running a book the staff does not know ({@link SchemeMatchup} has it in points). */
    private static int unknownBook(Team team, boolean offense) {
        return switch (team.schemeFit(offense, offense ? team.getPlaybookOffNum() : team.getPlaybookDefNum())) {
            case HEAD_COACH_ONLY -> HEAD_COACH_BOOK_COST;
            case NEITHER -> STRANGE_BOOK_COST;
            default -> 0;
        };
    }

    static final int HEAD_COACH_BOOK_COST = 2;
    static final int STRANGE_BOOK_COST = 6;

    /**
     * Chemistry (character + football IQ) and staff discipline can't change
     * during a game, but this was recomputed over both rosters on every snap.
     * Cached per game; reset when a game starts.
     */
    private double homeChemCache = Double.NaN, awayChemCache;
    private int homeDiscCache, awayDiscCache;

    private void ensureChemistryCache() {
        if (Double.isNaN(homeChemCache)) {
            homeChemCache = homeTeam.getTeamChemistry();
            awayChemCache = awayTeam.getTeamChemistry();
            homeDiscCache = homeTeam.getStaffDiscipline();
            awayDiscCache = awayTeam.getStaffDiscipline();
        }
    }

    private int getTeamChemistryAdv() {
        int adv = 0;
        ensureChemistryCache();
        // Same expression and evaluation order as before, on the cached values.
        if (gamePoss) {
            adv = (int) (Math.round((homeChemCache + homeDiscCache - awayDiscCache - awayChemCache) / 5));
        } else {
            adv = (int) (Math.round((awayChemCache + awayDiscCache - homeDiscCache - homeChemCache) / 5));
        }
        if (adv > 3) adv = 3;
        if (adv < -3) adv = -3;
        return adv;
    }

    // ---------------------------------------------------------------
    // Game environment: weather + momentum + crowd play adjustments
    // ---------------------------------------------------------------

    /** True for conference title games, bowls and playoff rounds. */
    boolean isPostseason() {
        return isNeutralSite() || gameName.contains("CCG") || isCampusPlayoffGame();
    }

    /** Crowd multiplier over a regular-season gate: bigger games draw bigger crowds. */
    double postseasonGateMultiplier() {
        if (gameName.contains("CCG")) return 1.5;
        if (gameName.equals("NCG") || gameName.contains("Championship")) return 4;
        if (gameName.contains("Semis") || gameName.contains("Semifinal")) return 2.5;
        if (isPostseason()) return 1.25;
        return 1;
    }

    /**
     * True for championship/neutral-site games: no home-field edge and no home
     * crowd. The single source for both {@link #getHFadv()} and {@link #crowdAdv()}.
     */
    /**
     * Bowls and the playoff from the quarterfinals on are played at neutral sites. Decided
     * by what the game is not — a regular-season slot, a conference title game, or
     * a playoff game on campus — rather than by matching words in its name, so
     * custom bowl names (e.g. "Citrus Classic", no "Bowl") are neutral too.
     */
    public boolean isNeutralSite() {
        if (gameName == null) return false;
        return !isRegularSeasonSlot()
                && !gameName.contains("CCG")
                && !isCampusPlayoffGame();
    }

    /** The better seed hosts the rounds before the quarterfinals. */
    private boolean isCampusPlayoffGame() {
        return gameName.equals("First Round") || gameName.equals("Second Round");
    }

    /** Home-crowd lift from prestige, a hot streak and a big stadium; zero at neutral sites. */
    int crowdAdv() {
        if (isNeutralSite()) {
            return 0;
        }
        int crowd = 0;
        if (homeTeam.getTeamPrestige() >= 80) crowd++;
        if (homeTeam.getWinStreak() != null && homeTeam.getWinStreak().getStreakLength() >= 3) crowd++;
        if (homeTeam.getTeamStadium() >= AthleticDepartment.LOUD_STADIUM_TIER) crowd++;
        return crowd;
    }

    /**
     * Combined weather + momentum + crowd adjustment for the given offense.
     * {@code passing} selects the weather pass/rush flavor. Bounded to ±4.
     */
    int environmentAdj(Team offense, boolean passing) {
        int adj = passing ? weather.completionAdj() : weather.rushAdj();
        boolean offenseIsHome = offense == homeTeam;
        adj += momentum.adjFor(offenseIsHome);
        int crowd = crowdAdv();
        if (crowd > 0) {
            adj += offenseIsHome ? crowd : -(crowd / 2);
        }
        // Marquee crowds: senior day and homecoming lift the home side a touch more.
        if (offenseIsHome && !isNeutralSite() && (seniorDay || homecomingGame || rivalryGame)) {
            adj += 1;
        }
        if (offenseIsHome && homeHalfAdjustment) adj += 1;
        if (!offenseIsHome && awayHalfAdjustment) adj += 1;
        return Math.max(-4, Math.min(4, adj));
    }

    /** Whether a flag for interfering with a receiver makes sense: not on a kick, nor on a run the user has called. */
    private boolean mayThrow(Team offense) {
        OffenseCall call = sheet != null && sheet.controls(offense) ? sheet.offenseCall() : null;
        if (call != null) return !call.isRun() && call != OffenseCall.PUNT && call != OffenseCall.FIELD_GOAL && call != OffenseCall.KNEEL;
        return gameDown < 4 && !canKneelOut(offense);
    }

    /**
     * Pre-snap penalty check. Flag rate rises as staff discipline falls; roughly
     * half the flags are offensive (replay the down), the rest are defensive
     * (free yardage, often a fresh set of downs). Returns null when the play runs clean.
     */
    private PenaltyCall rollPreSnapPenalty(Team offense, Team defense) {
        int offDiscipline = offense.getStaffDiscipline();
        int defDiscipline = defense.getStaffDiscipline();
        // Base rate tuned so a team draws ~6 flags for ~50 yards a game (FBS);
        // it ran ~4.6 for ~32.
        double offChance = 0.022 + (100 - Math.min(100, offDiscipline)) / 100.0 * 0.045;
        double defChance = 0.022 + (100 - Math.min(100, defDiscipline)) / 100.0 * 0.045;
        double roll = SimRandom.nextDouble();
        if (roll < offChance) {
            double kind = SimRandom.nextDouble();
            if (kind < 0.40) return new PenaltyCall(true, "False Start", 5, false);
            if (kind < 0.80) return new PenaltyCall(true, "Holding", 10, false);
            return new PenaltyCall(true, "Delay of Game", 5, false);
        }
        if (roll < offChance + defChance) {
            double kind = SimRandom.nextDouble();
            if (kind < 0.35) {
                // Offsides: 5 yards, a first down only if that reaches the marker.
                return new PenaltyCall(false, "Defensive Offsides", 5, false);
            }
            if (kind < 0.65 && mayThrow(offense)) {
                // Pass interference: a spot foul, here 5-15 yards downfield (the college cap)
                // and always a first down.
                return new PenaltyCall(false, "Pass Interference", 5 + (int) (SimRandom.nextDouble() * 11), true);
            }
            if (kind < 0.88) return new PenaltyCall(false, "Defensive Holding", 10, true);
            return new PenaltyCall(false, "Personal Foul", 15, true);
        }
        return null;
    }

    /**
     * Enforces a pre-snap flag, at most half the distance to the goal line. Flags
     * near a goal line used to put the ball behind it (snaps from the -5 or the
     * 102), and a defensive flag without a first down moved the ball without
     * shortening the distance to gain.
     */
    private void applyPreSnapPenalty(PenaltyCall call, Team offense, Team defense) {
        // Header shows the down and distance the flag was thrown on, not the
        // spot after enforcement (it read "1 and 10" for a 2nd-and-7 flag).
        tape.snap(PlayRecord.Kind.PENALTY);
        String header = getEventLog();
        if (call.onOffense()) {
            int yards = Math.min(call.yards(), gameYardLine / 2);
            if (gamePoss) {
                homePenalties++;
                homePenaltyYards += yards;
            } else {
                awayPenalties++;
                awayPenaltyYards += yards;
            }
            gameYardLine -= yards;
            gameYardsNeed += yards;
            gameEventLog.append(header).append("PENALTY! ").append(offense.getAbbr()).append(" ")
                    .append(call.name()).append(", ").append(yards).append(" yard penalty. Replay the down.");
        } else {
            int yards = Math.min(call.yards(), (100 - gameYardLine) / 2);
            if (gamePoss) {
                awayPenalties++;
                awayPenaltyYards += yards;
            } else {
                homePenalties++;
                homePenaltyYards += yards;
            }
            gameYardLine += yards;
            gameYardsNeed -= yards;
            if (call.autoFirstDown() || gameYardsNeed <= 0) {
                gameDown = 1;
                gameYardsNeed = Math.min(10, 100 - gameYardLine);
                gameEventLog.append(header).append("PENALTY! ").append(defense.getAbbr()).append(" ")
                        .append(call.name()).append(", ").append(yards).append(" yards. Automatic first down!");
            } else {
                gameEventLog.append(header).append("PENALTY! ").append(defense.getAbbr()).append(" ")
                        .append(call.name()).append(", ").append(yards).append(" yards. Replay the down.");
            }
        }
        tape.end(PlayRecord.Result.FLAG, gameYardLine);
        // A flag before the snap takes no time; the others are called once the play is under way.
        if (!call.beforeSnap()) {
            int left = !QT2 ? gameTime - 1800 : gameTime;
            // A half cannot end on a foul by the defense.
            gameTime -= call.onOffense() ? CHANGE_SECONDS : Math.min(CHANGE_SECONDS, Math.max(0, left - 1));
        }
    }

    /** Small value object for one pre-snap penalty. */
    private record PenaltyCall(boolean onOffense, String name, int yards, boolean autoFirstDown) {
        boolean beforeSnap() {
            return name.equals("False Start") || name.equals("Delay of Game") || name.equals("Defensive Offsides");
        }
    }

    /**
     * Halftime adjustment: a trailing staff with game-prep skill or a strong
     * tactical coach rolls for a small second-half edge.
     */
    private boolean rollHalftimeAdjustment(Team team, int scoreFor, int scoreAgainst) {
        if (scoreFor >= scoreAgainst) {
            return false;
        }
        HeadCoach hc = team.getHeadCoach();
        if (hc == null) {
            return false;
        }
        double chance = 0.15
                + 0.15 * CoachSkills.getRank(hc.coachSkillRanksBits, CoachSkills.GAME_PREP)
                + (Math.max(hc.ratOff, hc.ratDef) > 80 ? 0.15 : 0);
        if (SimRandom.nextDouble() < chance) {
            gameEventLog.append("\n").append(team.getAbbr()).append(" makes adjustments at the half.");
            return true;
        }
        return false;
    }

    /** The defense ices the kicker on a short-margin late kick. Consumes a timeout. */
    private boolean maybeIcingKick(Team kickDefense) {
        boolean defIsHome = kickDefense == homeTeam;
        int defTimeouts = defIsHome ? homeTimeouts : awayTimeouts;
        int margin = Math.abs(homeScore - awayScore);
        if (defTimeouts > 0 && margin <= 3 && gameTime <= 300 && SimRandom.nextDouble() < 0.35) {
            if (defIsHome) homeTimeouts--; else awayTimeouts--;
            gameEventLog.append("\n").append(kickDefense.getAbbr()).append(" takes a timeout to ice the kicker.");
            return true;
        }
        return false;
    }

    /** Captures the season-long playbooks once; counter-strategies and coach plans restore from this. */
    private void stashSeasonPlaybooks() {
        if (playbooksStashed) {
            return;
        }
        homeOffense = homeTeam.getPlaybookOffNum();
        homeDefense = homeTeam.getPlaybookDefNum();
        awayOffense = awayTeam.getPlaybookOffNum();
        awayDefense = awayTeam.getPlaybookDefNum();
        playbooksStashed = true;
    }

    /** Applies one coach decision, clamped to sane ranges. */
    private void applyCoachPlan(GameCoachPlan plan) {
        if (plan == null) {
            return;
        }
        StringBuilder notes = new StringBuilder();
        if (plan.offScheme >= 0 && plan.offScheme <= 5) {
            coachedTeam.setPlaybookOffNum(plan.offScheme);
            notes.append(coachedTeam.getAbbr()).append(" opens in a new offensive scheme. ");
        }
        if (plan.defScheme >= 0 && plan.defScheme <= 4) {
            coachedTeam.setPlaybookDefNum(plan.defScheme);
            notes.append(coachedTeam.getAbbr()).append(" installs a new defensive look. ");
        }
        fourthDownBias = Math.max(-2, Math.min(2, plan.fourthDownBias));
        if (fourthDownBias > 0) {
            notes.append("Fourth-down aggression dialed up.");
        } else if (fourthDownBias < 0) {
            notes.append("Fourth-down caution dialed up.");
        }
        if (notes.length() > 0) {
            gameEventLog.append("\nCOACHING: ").append(notes.toString().trim()).append("\n");
        }
    }

    private void coachingStrategyAdjustments() {
        //Stash the season-long playbooks once; counter-adjustments below must not leak past this game
        stashSeasonPlaybooks();
        // Defenses answer the season's books first, then offenses answer the defenses.
        counter(homeTeam, awayTeam, false);
        counter(awayTeam, homeTeam, false);
        counter(awayTeam, homeTeam, true);
        counter(homeTeam, awayTeam, true);
        // CPU staffs only run a read-option book with a quarterback who can run
        // it (Team.getCPUOffense), but the book was picked in the preseason: when
        // the running QB is hurt or suspended, his backup ran the option all game.
        keepOptionBookForRunningQb(homeTeam, homeOffense);
        keepOptionBookForRunningQb(awayTeam, awayOffense);
    }

    /** A tactical CPU head coach sometimes switches to the best answer to the opponent's book. */
    private void counter(Team team, Team opponent, boolean offense) {
        HeadCoach hc = team.getHeadCoach();
        if (team.isUserControlled() || hc == null || (offense ? hc.ratOff : hc.ratDef) <= tacticalCoach) return;
        if (SimRandom.nextDouble() >= (opponent.isUserControlled() ? 0.35 : 0.45)) return;
        if (offense) team.setPlaybookOffNum(SchemeMatchup.best(team, true, opponent.getPlaybookDefNum()));
        else team.setPlaybookDefNum(SchemeMatchup.best(team, false, opponent.getPlaybookOffNum()));
    }

    private static void keepOptionBookForRunningQb(Team t, int seasonBook) {
        if (t.isUserControlled()) return;
        if (PlaybookOffense.forIndex(t.getPlaybookOffNum()).featuresQbRuns()
                && t.starterQbSpeed() < Team.READ_OPTION_QB_SPEED) {
            t.setPlaybookOffNum(PlaybookOffense.forIndex(seasonBook).featuresQbRuns() ? t.getCPUOffense() : seasonBook);
        }
    }

    private void getReturner(Team t) {
        ArrayList<PlayerReturner> teamReturner = new ArrayList<>();

        double starterPenalty = 0.85;
        //Choose Kickoff Returners — bound by actual roster size so depleted teams don't NPE
        int wrN = t.getTeamWRs().size();
        int rbN = t.getTeamRBs().size();
        int cbN = t.getTeamCBs().size();
        for (int i = 0; i < Math.min(t.startersWR, wrN); i++) {
            if (!canPlay(t.getTeamWRs().get(i))) continue;
            teamReturner.add(new PlayerReturner(t.getAbbr(), t.getTeamWRs().get(i).name, "WR", t.getTeamWRs().get(i).getRatSpeed(), (float) (starterPenalty * t.getTeamWRs().get(i).getRatSpeed() * SimRandom.nextDouble())));
        }
        for (int i = 0; i < Math.min(t.startersRB, rbN); i++) {
            if (!canPlay(t.getTeamRBs().get(i))) continue;
            teamReturner.add(new PlayerReturner(t.getAbbr(), t.getTeamRBs().get(i).name, "RB", t.getTeamRBs().get(i).getRatSpeed(), (float) (starterPenalty * t.getTeamRBs().get(i).getRatSpeed() * SimRandom.nextDouble())));
        }
        for (int i = 0; i < Math.min(t.startersCB, cbN); i++) {
            if (!canPlay(t.getTeamCBs().get(i))) continue;
            teamReturner.add(new PlayerReturner(t.getAbbr(), t.getTeamCBs().get(i).name, "CB", t.getTeamCBs().get(i).getRatSpeed(), (float) (starterPenalty * t.getTeamCBs().get(i).getRatSpeed() * SimRandom.nextDouble())));
        }

        for (int i = t.startersWR; i < Math.min(t.startersWR + t.subWR, wrN); i++) {
            if (!canPlay(t.getTeamWRs().get(i))) continue;
            teamReturner.add(new PlayerReturner(t.getAbbr(), t.getTeamWRs().get(i).name, "WR", t.getTeamWRs().get(i).getRatSpeed(), (float) (t.getTeamWRs().get(i).getRatSpeed() * SimRandom.nextDouble())));
        }
        for (int i = t.startersRB; i < Math.min(t.startersRB + t.subRB, rbN); i++) {
            if (!canPlay(t.getTeamRBs().get(i))) continue;
            teamReturner.add(new PlayerReturner(t.getAbbr(), t.getTeamRBs().get(i).name, "RB", t.getTeamRBs().get(i).getRatSpeed(), (float) (t.getTeamRBs().get(i).getRatSpeed() * SimRandom.nextDouble())));
        }
        for (int i = t.startersCB; i < Math.min(t.startersCB + t.subCB, cbN); i++) {
            if (!canPlay(t.getTeamCBs().get(i))) continue;
            teamReturner.add(new PlayerReturner(t.getAbbr(), t.getTeamCBs().get(i).name, "CB", t.getTeamCBs().get(i).getRatSpeed(), (float) (t.getTeamCBs().get(i).getRatSpeed() * SimRandom.nextDouble())));
        }

        if (teamReturner.isEmpty()) {
            // Extremely depleted roster — synthesize a returner so kickoffs never NPE.
            List<? extends Player> roster = t.getAllPlayers();
            if (!roster.isEmpty()) {
                Player p = roster.get(0);
                int speed = Math.max(40, p.ratOvr);
                teamReturner.add(new PlayerReturner(t.getAbbr(), p.name, p.position, speed, (float) speed));
            } else {
                teamReturner.add(new PlayerReturner(t.getAbbr(), "Emergency Returner", "WR", 50, 50f));
            }
        }

        Collections.sort(teamReturner, new CompPlayerReturners());

        PlayerReturner chosen = teamReturner.get(0);
        if (teamReturner.size() >= 2) {
            teamReturner.get(0).gameSpeed = (float) (teamReturner.get(0).ratSpeed * SimRandom.nextDouble());
            teamReturner.get(1).gameSpeed = (float) (teamReturner.get(1).ratSpeed * SimRandom.nextDouble());
            if (teamReturner.get(1).gameSpeed > teamReturner.get(0).gameSpeed) {
                chosen = teamReturner.get(1);
            }
        }

        chosen.kYards = 0;
        chosen.kReturns = 0;
        chosen.pYards = 0;
        chosen.pReturns = 0;
        chosen.kTD = 0;
        chosen.pTD = 0;
        chosen.startPos = 0;

        if (awayTeam == t) {
            awayKickReturner = chosen;
        } else {
            homeKickReturner = chosen;
        }
    }
    
    private int getSpecialTeamsD(Team specialTeams) {
        int ST = 0;
        teamST = new ArrayList<>();

        int lbN = specialTeams.getTeamLBs().size();
        int cbN = specialTeams.getTeamCBs().size();
        int sN = specialTeams.getTeamSs().size();

        for (int i = specialTeams.startersLB; i < Math.min(specialTeams.startersLB + specialTeams.subLB, lbN); i++) {
            PlayerLB lb = specialTeams.getLB(i);
            if (!canPlay(lb)) continue;
            ST += lb.getRatSpeed();
            teamST.add(new PlayerST(specialTeams.getAbbr(), lb.name, "LB", lb.getRatSpeed(), lb.getRatTackle()));
        }
        for (int i = specialTeams.startersCB; i < Math.min(specialTeams.startersCB + specialTeams.subCB, cbN); i++) {
            PlayerCB cb = specialTeams.getCB(i);
            if (!canPlay(cb)) continue;
            ST += cb.getRatSpeed();
            teamST.add(new PlayerST(specialTeams.getAbbr(), cb.name, "CB", cb.getRatSpeed(), cb.getRatTackle()));
        }
        for (int i = specialTeams.startersS; i < Math.min(specialTeams.startersS + specialTeams.subS, sN); i++) {
            PlayerS s = specialTeams.getS(i);
            if (!canPlay(s)) continue;
            ST += s.getRatSpeed();
            teamST.add(new PlayerST(specialTeams.getAbbr(), s.name, "S", s.getRatSpeed(), s.getRatTackle()));
        }

        if (teamST.isEmpty()) {
            // Fall back to any available defender so ST coverage never crashes.
            List<? extends Player> roster = specialTeams.getAllPlayers();
            for (Player p : roster) {
                if (p instanceof PlayerLB || p instanceof PlayerCB || p instanceof PlayerS) {
                    int speed = Math.max(40, p.ratOvr);
                    teamST.add(new PlayerST(specialTeams.getAbbr(), p.name, p.position, speed, speed));
                    ST += speed;
                    break;
                }
            }
            if (teamST.isEmpty()) {
                teamST.add(new PlayerST(specialTeams.getAbbr(), "Emergency Cover", "LB", 50, 50));
                ST = 50;
            }
        }

        Collections.sort(teamST, new CompPlayerSTSpeed());
        playerST = teamST.get(0);

        int stDenom = Math.max(1, teamST.size());
        ST = ST / stDenom;

        return ST;
    }

    //GAME SIMULATION

    private enum Stage { PREGAME, REGULATION, OVERTIME, OVER }

    private Stage stage = Stage.PREGAME;
    private Injuries.GameToll toll;

    /** Plays the game, or what is left of one started with {@link #kickOffGame}. */
    public void playGame() {
        League league = homeTeam.league;
        if (stage == Stage.PREGAME && !hasPlayed && !isByeWeek() && league != null && league.getGameCoachListener() != null
                && (homeTeam.isUserControlled() || awayTeam.isUserControlled())) {
            league.getGameCoachListener().play(this);
        }
        if (stage == Stage.PREGAME) kickOffGame();
        while (playNext()) {
            // One snap at a time.
        }
    }

    /** Keeps a {@link PlayRecord} of each play from here on, for {@link #takePlays}. Changes nothing in the game. */
    public void recordPlays() {
        tape.turnOn();
    }

    /** The plays recorded since the last call, in order. One snap can bring several: a touchdown, its try and the kickoff. */
    public List<PlayRecord> takePlays() {
        return tape.take();
    }

    /**
     * The user's play calls. Asking for it makes this a called game, which also keeps its full
     * play-by-play; until a call is made it plays out like any other. Null when neither side is his.
     */
    public CallSheet callSheet() {
        if (sheet == null) {
            Team user = homeTeam.isUserControlled() ? homeTeam : awayTeam.isUserControlled() ? awayTeam : null;
            if (user != null) sheet = new CallSheet(this, user);
        }
        return sheet;
    }

    boolean keepsFullLog() {
        return sheet != null || homeTeam.league != null && homeTeam.league.fullGameLog;
    }

    /** Whether the next {@link #playNext} is a snap a coach calls, rather than a change of ends or an overtime try. */
    boolean awaitsCall() {
        boolean secondHalfKickoff = !playingOT && QT1 && !QT2 && gameTime <= 1800;
        return isUnderway() && gameDown <= 4 && !secondHalfKickoff && !(playingOT && numOT >= 3);
    }

    /** Seconds a timeout would put back on the clock. */
    int timeoutSaves() {
        return playingOT ? 0 : Math.max(0, timeoutClock - gameTime);
    }

    void stopClock(Team caller) {
        gameTime = timeoutClock;
        timeoutClock = 0;
        spendTimeout(caller);
    }

    private void spendTimeout(Team caller) {
        if (caller == homeTeam) homeTimeouts--; else awayTimeouts--;
        calls(caller).timeouts++;
        if (keepsFullLog()) {
            gameEventLog.append("\n").append(caller.getAbbr()).append(" calls timeout to stop the clock.");
        }
    }

    /** Whether kneeling is a sensible call: ahead in the fourth quarter, or a half about to end. */
    boolean kneelMakesSense(Team offense) {
        if (playingOT || gameDown >= 4) return false;
        int margin = offense == homeTeam ? homeScore - awayScore : awayScore - homeScore;
        return gameTime <= 900 && margin > 0 || gameTime > 1800 && gameTime <= 1845 || gameTime <= 45 && margin == 0;
    }

    /** Whether the game has kicked off and is not over: {@link #playNext} has a snap to play. */
    public boolean isUnderway() {
        return stage == Stage.REGULATION || stage == Stage.OVERTIME;
    }

    /**
     * Everything up to and including the opening kickoff. Play on with {@link #playNext} until it
     * returns false. Nothing else in the league may be simulated in between: every game draws from
     * the same random numbers.
     */
    public void kickOffGame() {
        homeChemCache = Double.NaN; // rosters may have changed since a previous call
        lastLoggedClock = Integer.MAX_VALUE;
        if (gameName.equals(BYE_WEEK_NAME) && !hasPlayed) {
            hasPlayed = true;
            homeTeam.addToGameWLSchedule("BYE");
            awayTeam.addToGameWLSchedule("BYE");
            homeTeam.healInjury(1);
            awayTeam.healInjury(1);
        }

        if (hasPlayed) {
            stage = Stage.OVER;
        } else {
            weather = Weather.forGame(homeTeam.getLocation(), week,
                    homeTeam.league != null ? homeTeam.league.regSeasonWeeks : 13);
            momentum.reset();
            if (homeTeam.league != null) {
                coachListener = homeTeam.league.getGameCoachListener();
            }
            coachedTeam = homeTeam.isUserControlled() ? homeTeam
                    : (awayTeam.isUserControlled() ? awayTeam : null);
            if (coachedTeam != null) SchemeRoom.staffPicks(coachedTeam, coachedTeam == homeTeam ? awayTeam : homeTeam);
            if (coachListener != null && coachedTeam != null) {
                // Stash the season-long books BEFORE the coach's plan mutates them,
                // so the end-of-game restore puts the real playbooks back (D8).
                stashSeasonPlaybooks();
                applyCoachPlan(coachListener.decide(this, GameCoachListener.Checkpoint.PREGAME));
            }
            gameEventLog.append("LOG: #").append(awayTeam.getRankTeamPollScore()).append(" ").append(awayTeam.getAbbr()).append(" (").append(awayTeam.getWins()).append("-").append(awayTeam.getLosses()).append(") @ #")
                .append(homeTeam.getRankTeamPollScore()).append(" ").append(homeTeam.getAbbr()).append(" (").append(homeTeam.getWins()).append("-").append(homeTeam.getLosses()).append(")").append("\n")
                .append("---------------------------------------------------------\n\n")
                .append("Weather: ").append(weather.label()).append("\n")
                .append(rivalryGame ? "RIVALRY GAME" + (!homeTeam.getRivalryTrophyName().isEmpty() ? ": " + homeTeam.getRivalryTrophyName() : "") + "\n" : "")
                .append(seniorDay ? "Senior Day\n" : "")
                .append(homecomingGame ? "Homecoming\n" : "")
                .append(awayTeam.getAbbr()).append(" Off Strategy: ").append(awayTeam.getPlaybookOffense().getStratName()).append("\n")
                .append(awayTeam.getAbbr()).append(" Def Strategy: ").append(awayTeam.getPlaybookDefense().getStratName()).append("\n")
                .append(homeTeam.getAbbr()).append(" Off Strategy: ").append(homeTeam.getPlaybookOffense().getStratName()).append("\n")
                .append(homeTeam.getAbbr()).append(" Def Strategy: ").append(homeTeam.getPlaybookDefense().getStratName()).append("\n")
                .append("\n\n-- 1st QUARTER --");
            //probably establish some home field advantage before playing
            gameTime = 3600;
            gameDown = 1;
            gamePoss = true;

            //Reset Game Stats & Fatigue
            List<Player> allHomePlayers = homeTeam.getAllPlayers();
            List<Player> allAwayPlayers = awayTeam.getAllPlayers();
            for (int i = 0; i < allHomePlayers.size(); ++i) {
                allHomePlayers.get(i).resetGameSimData();
            }
            for (int i = 0; i < allAwayPlayers.size(); ++i) {
                allAwayPlayers.get(i).resetGameSimData();
            }

            // Every play needs somebody at each position; a loaded or edited roster may have a gap.
            for (Team t : new Team[]{homeTeam, awayTeam}) {
                for (String position : Team.RECRUIT_POSITIONS) {
                    if (t.getPositionList(position).isEmpty()) {
                        t.recruitWalkOns();
                        break;
                    }
                }
            }

            toll = Injuries.beforeGame(homeTeam, awayTeam, isPostseason());

            getReturner(awayTeam);
            getReturner(homeTeam);

            awayTeam.addGamesStartedPlayers();
            homeTeam.addGamesStartedPlayers();

            // AI staffs pick their counter-schemes once per half (they used to re-roll
            // on every getCoachAdv call, two or three times a pass play).
            coachingStrategyAdjustments();

            // Coin toss for the opening kickoff (the home side always received it).
            homeReceivesOpening = SimRandom.nextDouble() < 0.5;
            gameEventLog.append("\n").append(homeReceivesOpening ? homeTeam.getAbbr() : awayTeam.getAbbr())
                    .append(" wins the coin toss and will receive.");
            if (homeReceivesOpening) {
                gamePoss = false;
                kickOff(awayTeam, homeTeam);
            } else {
                gamePoss = true;
                kickOff(homeTeam, awayTeam);
            }

            stage = Stage.REGULATION;
        }
    }

    /** Plays one snap, with any try and kickoff that follow it, and returns whether the game goes on. */
    public boolean playNext() {
        if (!isUnderway()) return false;
        try {
            return step();
        } finally {
            calls = CallMatchup.NONE;
            if (sheet != null) sheet.snapped();
        }
    }

    private boolean step() {
        if (stage == Stage.REGULATION) {
            if (gameTime > 0) {
                Team offense = gamePoss ? homeTeam : awayTeam;
                int clockBefore = gameTime;
                boolean possBefore = gamePoss;
                if (gamePoss) runPlay(homeTeam, awayTeam);
                else runPlay(awayTeam, homeTeam);
                approachTempo(offense, possBefore, clockBefore);
                boolean running = gamePoss == possBefore && (offense == homeTeam) == gamePoss && clockBefore - gameTime > timePerPlay;
                int timeoutsBefore = homeTimeouts + awayTimeouts;
                clockTimeout(offense, possBefore, clockBefore);
                boolean stopped = homeTimeouts + awayTimeouts != timeoutsBefore;
                if (!stopped) hurry(offense, possBefore, clockBefore);
                timeoutClock = running && !stopped ? Math.min(clockBefore - 10, lastLoggedClock) : 0;
                if (gameTime > 0) return true;
            }
            return endRegulation();
        }
        if (numOT >= 3) overtimeConversionRound();
        else if (gamePoss) runPlay(homeTeam, awayTeam);
        else runPlay(awayTeam, homeTeam);
        if (playingOT) return true;
        finishGame();
        return false;
    }

    /** Overtime when the score is level, otherwise the end. Returns whether the game goes on. */
    private boolean endRegulation() {
        if (homeScore != awayScore) {
            gameEventLog.append(getEventLogScore()).append("\nTime has expired! The game is over.");
            finishGame();
            return false;
        }
        gameEventLog.append(getEventLogScore()).append("\nOVERTIME!\nTie game at 0:00, overtime begins!");
        playingOT = true;
        gamePoss = false;
        gameYardLine = 75;
        numOT++;
        gameTime = -1;
        gameDown = 1;
        gameYardsNeed = 10;
        stage = Stage.OVERTIME;
        return true;
    }

    /** Books the result: records, statistics, news, injuries and gate money. */
    private void finishGame() {
        stage = Stage.OVER;
        toll.settle();

        //game over, add wins
        if (homeScore > awayScore) {
            homeTeam.incrementWins();
            homeTeam.addToGameWLSchedule("W");
            awayTeam.incrementLosses();
            awayTeam.addToGameWLSchedule("L");
            homeTeam.addGameWinAgainst(awayTeam);
            awayTeam.addGameLossAgainst(homeTeam);
            homeTeam.getWinStreak().addWin(homeTeam.league.getYear());
            homeTeam.league.checkLongestWinStreak(homeTeam.getWinStreak());
            awayTeam.getWinStreak().resetStreak(awayTeam.league.getYear());
            if (homeTeam.getHeadCoach() != null) homeTeam.getHeadCoach().recordWins(1);
            if (awayTeam.getHeadCoach() != null) awayTeam.getHeadCoach().recordLosses(1);
        } else {
            homeTeam.incrementLosses();
            homeTeam.addToGameWLSchedule("L");
            awayTeam.incrementWins();
            awayTeam.addToGameWLSchedule("W");
            awayTeam.addGameWinAgainst(homeTeam);
            homeTeam.addGameLossAgainst(awayTeam);
            awayTeam.getWinStreak().addWin(awayTeam.league.getYear());
            awayTeam.league.checkLongestWinStreak(awayTeam.getWinStreak());
            homeTeam.getWinStreak().resetStreak(homeTeam.league.getYear());
            if (awayTeam.getHeadCoach() != null) awayTeam.getHeadCoach().recordWins(1);
            if (homeTeam.getHeadCoach() != null) homeTeam.getHeadCoach().recordLosses(1);
        }

        // Add points/opp points
        homeTeam.addGamePlayedPlayers();
        awayTeam.addGamePlayedPlayers();

        homeTeam.setTeamPoints(homeTeam.getTeamPoints() + homeScore);
        awayTeam.setTeamPoints(awayTeam.getTeamPoints() + awayScore);

        homeTeam.setTeamOppPoints(homeTeam.getTeamOppPoints() + awayScore);
        awayTeam.setTeamOppPoints(awayTeam.getTeamOppPoints() + homeScore);

        homeYards = getPassYards(false) + getRushYards(false);
        awayYards = getPassYards(true) + getRushYards(true);

        homeTeam.setTeamYards(homeTeam.getTeamYards() + homeYards);
        awayTeam.setTeamYards(awayTeam.getTeamYards() + awayYards);

        homeTeam.setTeamOppYards(homeTeam.getTeamOppYards() + awayYards);
        awayTeam.setTeamOppYards(awayTeam.getTeamOppYards() + homeYards);

        homeTeam.setTeamOppPassYards(homeTeam.getTeamOppPassYards() + getPassYards(true));
        awayTeam.setTeamOppPassYards(awayTeam.getTeamOppPassYards() + getPassYards(false));
        homeTeam.setTeamOppRushYards(homeTeam.getTeamOppRushYards() + getRushYards(true));
        awayTeam.setTeamOppRushYards(awayTeam.getTeamOppRushYards() + getRushYards(false));
        homePassYards = getPassYards(false);
        awayPassYards = getPassYards(true);
        homeRushYards = getRushYards(false);
        awayRushYards = getRushYards(true);

        homeTeam.setTeamTODiff(homeTeam.getTeamTODiff() + awayTurnovers - homeTurnovers);
        awayTeam.setTeamTODiff(awayTeam.getTeamTODiff() + homeTurnovers - awayTurnovers);

        gameStatistics();

        //Reset Strategies — restore the season-long playbooks; counter-books apply to this game only

        homeTeam.setPlaybookOffNum(homeOffense);
        homeTeam.setPlaybookDefNum(homeDefense);
        awayTeam.setPlaybookOffNum(awayOffense);
        awayTeam.setPlaybookDefNum(awayDefense);

        hasPlayed = true;

        addNewsStory();
        processRivalryResult();

        //homeTeam.checkForInjury();
        //awayTeam.checkForInjury();
        homeTeam.healInjury(1);
        awayTeam.healInjury(1);

        {
            // Gate revenue. The branch test used to send everything but "Conference"
            // and "OOC" games (bowls, playoffs, the CCG, division games) to a small
            // flat formula, so the postseason multipliers below were unreachable.
            int attendance = ((homeTeam.getTeamPrestige() * 2 + awayTeam.getTeamPrestige()) / 3);
            if (homecomingGame) attendance = (int) (attendance * 1.15);
            attendance = (int) (attendance * 2 * postseasonGateMultiplier());
            int homeAdd = (int) (1.25 * tickets * .50 * attendance) + (int) (2 * merch * SimRandom.nextDouble() * homeTeam.getTeamPrestige());
            homeAdd = (int) (homeAdd * homeTeam.getHomeGameRevenueMultiplier());
            int demand = AthleticDepartment.ticketDemand(homeTeam)
                    + (homecomingGame ? 2500 : 0) + (rivalryGame ? 3000 : 0);
            homeAdd = (int) (homeAdd * AthleticDepartment.gateMultiplier(homeTeam, demand));
            homeTeam.setTeamBudget(homeTeam.getTeamBudget() + homeAdd);
            awayTeam.setTeamBudget(awayTeam.getTeamBudget() + (int) (1.25 * tickets * .50 * attendance) + (int) (2 * merch * SimRandom.nextDouble() * awayTeam.getTeamPrestige()));
        }

        if (homeScore > awayScore) homeTeam.setTeamBudget(homeTeam.getTeamBudget() + winSales);
        if (awayScore > homeScore) awayTeam.setTeamBudget(awayTeam.getTeamBudget() + winSales);
    }

    // PRE-SNAP DECISIONS

    private void runPlay(Team offense, Team defense) {
        boolean firstHalf = !QT2;
        quarterCheck();
        if (firstHalf && QT2) {
            // That was the second-half kickoff. The caller picked this offense before it, and
            // whoever has the ball now needs a call for the first snap.
            return;
        }
        momentum.decay();
        recoup(false, 0);
        snapCount++;
        gameYardLinePlay = gameYardLine;

        if (gameDown > 4) {
            if (!playingOT) {
                //Log the turnover on downs, reset down and distance, give possession to the defense, exit this runPlay()
                gameEventLog.append(getEventLog()).append("TURNOVER ON DOWNS!\n").append(offense.getAbbr()).append(" failed to convert on ").append(gameDown - 1).append("th down. ").append(defense.getAbbr()).append(" takes over possession on downs.");

                //Turn over on downs, change possession, set to first down and 10 yards to go
                gamePoss = !gamePoss;
                momentum.turnover(gamePoss); // credit the team taking over
                gameDown = 1;
                gameYardsNeed = 10;
                //and flip which direction the ball is moving in
                gameYardLine = 100 - gameYardLine;

            } else {
                //OT is over for the offense, log the turnover on downs, run resetForOT().
                gameEventLog.append(getEventLog()).append("TURNOVER ON DOWNS!\n").append(offense.getAbbr()).append(" failed to convert on ").append(gameDown - 1).append("th down in OT and their possession is over.");
                momentum.turnover(!gamePoss);
                resetForOT();

            }
        } else {
            double preferPass = (offense.getPassProf() - defense.getPassDef()) / 100 + SimRandom.nextDouble() * bookWeight(offense.getPlaybookOffense().getPassPref());       //STRATEGIES
            double preferRush = (offense.getRushProf() - defense.getRushDef()) / 90 + SimRandom.nextDouble() * bookWeight(offense.getPlaybookOffense().getRunPref());

            // Weather: wet fields lean on the ground game.
            preferRush += weather.runLean();
            preferPass -= weather.runLean() * 1.5;

            // Pre-snap penalty check — flags replace the play and replay the down.
            PenaltyCall penalty = rollPreSnapPenalty(offense, defense);
            if (penalty != null) {
                applyPreSnapPenalty(penalty, offense, defense);
                return;
            }

            // Scheme matchup: heavier defensive fronts vs run-first books tighten rushing looks;
            // pass-favored shells vs pass-heavy offenses chip away at obvious pass advantages.
            int offRunBook = offense.getPlaybookOffense().getRunPref();
            int offPassBook = offense.getPlaybookOffense().getPassPref();
            int defRunBook = defense.getPlaybookDefense().getRunPref();
            int defPassBook = defense.getPlaybookDefense().getPassPref();
            preferRush -= (defRunBook - offRunBook) * 0.04;
            preferPass -= (defPassBook - offPassBook) * 0.03;

            boolean offenseIsHome = offense == homeTeam;
            boolean offenseLeading = offenseIsHome ? homeScore > awayScore : awayScore > homeScore;
            boolean offenseTrailing = offenseIsHome ? homeScore < awayScore : awayScore < homeScore;
            boolean hurryUpPass = !playingOT && gameTime <= 120 && gameTime > 20 && offenseTrailing && gameDown < 4;
            // Fourth quarter: lean run when protecting a lead (outside the final-snap FG / hail mary window below).
            if (!playingOT && gameTime <= 480 && gameTime > 20 && offenseLeading && gameDown < 4) {
                preferRush += 0.35 + 0.15 * SimRandom.nextDouble();
                preferPass -= 0.12;
            }
            // Second half with a three-score lead: start leaning on the run. Elite
            // offenses kept throwing through blowouts, which is where 6,000+ yard
            // passing seasons (real record ~5,800) came from almost every year.
            int offenseLead = offenseIsHome ? homeScore - awayScore : awayScore - homeScore;
            if (!playingOT && gameTime <= 1800 && gameTime > 480 && offenseLead >= 17 && gameDown < 4) {
                preferRush += 0.25;
                preferPass -= 0.10;
            }
            // Four scores up in the second half: it's a running clock and the
            // backups are in; winners kept dropping 21-28 on fourth quarters.
            if (!playingOT && gameTime <= 1800 && offenseLead >= 28 && gameDown < 4) {
                // On top of the 17+ lean above; +0.40/-0.20 pushed 1st-and-10
                // run share past ~65% (FBS ~56%).
                preferRush += 0.25;
                preferPass -= 0.10;
            }
            if (attacking(offense) && gameDown < 4) {
                preferPass += ATTACK_PASS_LEAN;
            } else if (controlling(offense) && gameDown < 4) {
                preferRush += CONTROL_RUN_LEAN;
            }
            // Behind, with less and less time: throw. Teams two scores down in the fourth
            // quarter used to run as often as anybody.
            if (!playingOT && gameDown < 4 && !hurryUpPass) {
                if (gameTime <= 900 && offenseLead <= -9) preferPass += CHASE_PASS_LEAN;
                else if (gameTime <= 1800 && offenseLead <= -17 || gameTime <= 300 && offenseLead < 0) preferPass += CHASE_PASS_LEAN / 2;
                else if (gameTime > 1800 && gameTime <= 1920 && gameYardLine >= 25) preferPass += CHASE_PASS_LEAN;
            }
            if (hurryUpPass) {
                preferPass += 0.45 + 0.15 * SimRandom.nextDouble();
                preferRush -= 0.15;
            }

            // If it's 1st and Goal to go, adjust yards needed to reflect distance for a TD so that play selection reflects actual yards to go
            // If we don't do this, gameYardsNeed may be higher than the actually distance for a TD and suboptimal plays may be chosen
            if (gameDown == 1 && gameYardLine >= 91) gameYardsNeed = 100 - gameYardLine;

            // Early downs: college offenses run about 56% of the time on first down,
            // more on short yardage and near the goal line, less on second and long.
            // The playbook coin flip alone ran 45% of all plays (FBS ~53%).
            if (gameDown <= 2) {
                preferRush += EARLY_DOWN_RUN_LEAN;
                if (gameYardsNeed <= 2) preferRush += 0.35;
                else if (gameYardsNeed <= 4) preferRush += 0.10;
                else if (gameDown == 2 && gameYardsNeed >= 8) preferRush -= 0.15;
                if (gameYardLine >= 90) preferRush += 0.15;
            }

            if (sheet != null) {
                OffenseCall call = sheet.controls(offense) ? sheet.offenseCall() : null;
                if (call != null) {
                    calledPlay(call, offense, defense);
                    return;
                }
                preferPass += sheet.passLean();
            }

            //Under 20 seconds to play: winning team kneels, trailing team goes for it.
            // A kneel runs a full play's clock; on fourth down the leader only kneels
            // when that is sure to end the game (a fourth-down kneel used to hand the
            // ball over on downs with time left), otherwise it plays fourth down as usual.
            if (gameTime > 20 && canKneelOut(offense)) {
                takeAKnee(offense, defense);
                return;
            }
            if (gameTime <= 20 && !playingOT && offenseLeading && (gameDown < 4 || gameTime <= timePerPlay)) {
                tape.snap(PlayRecord.Kind.KNEEL);
                gameTime -= timePerPlay + timePerPlay * SimRandom.nextDouble();
                gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" kneels to run out the clock.");
                kneelLoss();
                return;
            }
            if (gameTime <= 20 && !playingOT && !offenseLeading) {
                //Down by 3 or less, or tied, and you have the ball
                if (((gamePoss && (awayScore - homeScore) <= 3) || (!gamePoss && (homeScore - awayScore) <= 3)) && gameYardLine > 60
                        && fgInRange(offense)) {
                    //last second FGA
                    fieldGoalAtt(offense, defense);
                } else if (offenseTied() && gameYardLine < 50) {
                    // Tied, out of range, on our own side of the field: a heave
                    // from here risks a pick-six, so run out the clock to overtime
                    // (it used to throw a Hail Mary from anywhere).
                    if (gameDown < 4) {
                        tape.snap(PlayRecord.Kind.KNEEL);
                        gameTime -= timePerPlay + timePerPlay * SimRandom.nextDouble();
                        gameEventLog.append(getEventLog()).append(offense.getAbbr())
                                .append(" kneels and takes its chances in overtime.");
                        kneelLoss();
                    } else {
                        // Fourth down: kneeling would hand over the ball in range.
                        puntPlay(offense, defense);
                    }
                } else {
                    lastThrow(offense, defense);
                }
            } else if (gameDown < 4 && !playingOT && gameTime > 1800 && gameTime - 1800 <= timePerPlay
                    && gameYardLine > 60 && fgInRange(offense)) {
                // Last snap of the first half in range: take the points. Offenses
                // used to run a play here and let the half expire.
                fieldGoalAtt(offense, defense);
            } else if (gameDown < 4 && !playingOT && gameTime > 1800 && gameTime <= 1825 && gameYardLine < 35) {
                // Nothing to gain before halftime from here but a turnover.
                tape.snap(PlayRecord.Kind.KNEEL);
                gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" kneels and goes in for halftime.");
                gameTime -= KNEEL_RUNOFF;
                kneelLoss();
            } else if (gameDown < 4 && !playingOT && gameTime > 1800 && gameTime - 1800 <= timePerPlay) {
                lastThrow(offense, defense);
            } else if (gameDown >= 4) {
                countFourthDown(offense, () -> fourthDownPlay(offense, defense));
            } else if (gameDown == 3) {
                
                // Third down by distance. It used to be all runs at 1-4 yards and all
                // passes from 5 on (FBS: ~70% runs on 3rd and 1-2, ~35% at 3-6, ~10% beyond).
                double runChance = hurryUpPass && gameYardsNeed > 1 ? 0.03
                        : shortYardageRunChance(gameYardsNeed, offense.getPlaybookOffense());
                if (sheet != null) runChance -= 0.5 * sheet.passLean();
                if (SimRandom.nextDouble() < runChance) {
                    rushingPlay(offense, defense);
                } else {
                    passingPlay(offense, defense);
                }
            } else if (preferPass >= preferRush) {
                // pass play
                passingPlay(offense, defense);
            } else {
                //run play
                rushingPlay(offense, defense);
            }
        }


    }

    /** The next pass is thrown up for grabs in the end zone. */
    private boolean heave;

    /**
     * The last snap or two of a half with the end zone out of reach of an ordinary play: a heave into it. The
     * last throw used to be any pass, so most games ended on a catch in the middle of the field.
     */
    private void lastThrow(Team offense, Team defense) {
        int deficit = offense == homeTeam ? awayScore - homeScore : homeScore - awayScore;
        int far = 100 - gameYardLine;
        int left = gameTime > 1800 ? gameTime - 1800 : gameTime;
        heave = far >= 20 && far <= 65 && (left <= 10 || gameTime > 1800 || deficit > 3);
        passingPlay(offense, defense);
        heave = false;
    }

    /** Chance the offense comes down with a heave: about 16% from the 20, 10% from midfield. */
    static double heaveChance(int yardsToGoal) {
        return 0.20 - yardsToGoal * 0.002;
    }

    /** Plays a fourth down and keeps the book on what came of it. */
    private void countFourthDown(Team offense, Runnable play) {
        boolean offenseIsHome = offense == homeTeam;
        CallStats cs = calls(offense);
        cs.fourthDowns++;
        int puntsBefore = cs.punts, fgBefore = cs.fgAttempts;
        int pointsBefore = offenseIsHome ? homeScore : awayScore;
        boolean possBefore = gamePoss;
        play.run();
        if (cs.punts == puntsBefore && cs.fgAttempts == fgBefore) {
            cs.goAttempts++;
            int pointsAfter = offenseIsHome ? homeScore : awayScore;
            if (pointsAfter > pointsBefore || (gamePoss == possBefore && gameDown == 1)) cs.goConversions++;
        }
    }

    /** The user's own call, whatever the situation. */
    private void calledPlay(OffenseCall call, Team offense, Team defense) {
        Runnable play = switch (call) {
            case PUNT -> () -> puntPlay(offense, defense);
            case FIELD_GOAL -> () -> fieldGoalAtt(offense, defense);
            case KNEEL -> () -> takeAKnee(offense, defense);
            case DEEP_SHOT -> () -> {
                int left = gameTime > 1800 ? gameTime - 1800 : gameTime;
                if (!playingOT && left <= timePerPlay) lastThrow(offense, defense);
                else passingPlay(offense, defense);
            };
            default -> call.isRun() ? () -> rushingPlay(offense, defense) : () -> passingPlay(offense, defense);
        };
        if (gameDown >= 4) countFourthDown(offense, play);
        else play.run();
    }

    /** What the offense does on fourth down. */
    enum FourthDownCall { GO, FIELD_GOAL, PUNT }

    /**
     * Fewest odds of a make worth a field-goal try on an ordinary fourth down
     * (~50 yds for an average kicker, ~45 for a weak one). Any kick within the
     * leg's reach used to be tried, so weak kickers took 55-yard shots at 15%.
     */
    static final double FG_MIN_CHANCE = 0.40;

    /** Chance a field goal from the current spot is good (0 when out of range). */
    double fgChanceFromSpot(Team offense) {
        PlayerK k = kicker(offense);
        if (k == null || !fgInRange(offense)) return 0;
        int yardLineAtKick = gameYardLine - 7;
        return fgMakeChance(110 - yardLineAtKick,
                k.getRatKickAcc() + getHFadv() + weather.fgAdj() + getArchetypeFgAccBonus(k, yardLineAtKick));
    }

    /**
     * The fourth-down call outside the final-seconds branch, from the score,
     * clock, spot, distance and the kicker. Deterministic: the run/pass choice
     * on a go is rolled afterwards.
     *
     * <ul>
     * <li>Trailing late (under 5:00, and all of overtime): a field goal when 1-3
     * down and it is makeable; a field goal down 9-11 with 2:00+ left (it keeps
     * the game one score); otherwise go. Only a team down 1-8 with 3:00+ left,
     * backed up on 4th and long plays it straight.</li>
     * <li>Last snap before halftime: kick if in range, else go.</li>
     * <li>Otherwise by distance (FBS-like, about 1.6 tries a team a game at
     * ~55%): 4th and goal from the 1-2 goes; 4th and 1 goes from the own 35 on,
     * 4th and 2 from the own 40, 3-4 yards from the own 45, 5-6 from the
     * opponent 42 and any distance from the opponent 32. A makeable kick is
     * taken instead past the opponent 40 (past the 25 at 4th and 2). It used
     * to punt on 4th and 1 short of the opponent 45 and on 4th and 7+ from
     * the opponent 34 (~0.45 tries a game). Trailing offenses shift these by
     * up to two yards ({@link #trailingAggression}), as does the coach's
     * fourth-down dial either way (caution used to do nothing).</li>
     * </ul>
     */
    FourthDownCall fourthDownCall(Team offense, int bias) {
        boolean offenseIsHome = offense == homeTeam;
        int margin = offenseIsHome ? homeScore - awayScore : awayScore - homeScore;
        double fgChance = fgChanceFromSpot(offense);
        boolean inRange = fgChance > 0;
        boolean makeable = fgChance >= FG_MIN_CHANCE;
        int yl = gameYardLine;
        int need = gameYardsNeed;
        boolean late = playingOT || gameTime < 300;

        if (late && margin < 0) {
            int deficit = -margin;
            if (deficit <= 8) {
                if (deficit <= 3 && (playingOT ? inRange : makeable)) return FourthDownCall.FIELD_GOAL;
                boolean timeToPlayDefense = !playingOT && gameTime >= 180 && yl < 40 && need > 4;
                if (!timeToPlayDefense) return FourthDownCall.GO;
            } else if (deficit <= 11 && deficit >= 9) {
                if (!playingOT && gameTime >= 120 && makeable) return FourthDownCall.FIELD_GOAL;
                return FourthDownCall.GO;
            } else {
                return FourthDownCall.GO;
            }
        }
        if (!playingOT && gameTime > 1800 && gameTime - 1800 <= timePerPlay) {
            // Last snap of the half: points or nothing, but only from the
            // opponent's side. A failed try from our own end used to hand over
            // the ball with seconds left for a free field goal.
            if (inRange) return FourthDownCall.FIELD_GOAL;
            return yl >= 50 ? FourthDownCall.GO : FourthDownCall.PUNT;
        }

        int aggression = bias + trailingAggression(margin);
        int eff = need - aggression;

        if (yl >= 95 && need <= 2) {
            // Goal to go from the 1 or 2.
            if (eff <= 1 || !makeable) return FourthDownCall.GO;
            return FourthDownCall.FIELD_GOAL;
        }
        if (eff <= 1) {
            if (yl >= 35) return FourthDownCall.GO;
        } else if (eff <= 2) {
            if (makeable && yl > 75) return FourthDownCall.FIELD_GOAL;
            if (yl >= 40) return FourthDownCall.GO;
        } else {
            if (makeable && yl > 60) return FourthDownCall.FIELD_GOAL;
            if (eff <= 4 && yl >= 45) return FourthDownCall.GO;
            if (eff <= 6 && yl >= 58) return FourthDownCall.GO;
            if (yl >= 68) return FourthDownCall.GO;
        }
        if (playingOT) return inRange ? FourthDownCall.FIELD_GOAL : FourthDownCall.GO;
        return FourthDownCall.PUNT;
    }

    /**
     * Yards of extra fourth-down aggression for a trailing offense: two when down
     * 14+ in the second half or 9+ in the fourth quarter, one when down 4+ in the
     * fourth quarter.
     */
    private int trailingAggression(int margin) {
        if (playingOT || margin >= 0) return 0;
        if ((gameTime <= 1800 && margin <= -14) || (gameTime <= 900 && margin <= -9)) return 2;
        if (gameTime <= 900 && margin <= -4) return 1;
        return 0;
    }

    /** Fourth down outside the final-seconds branch: go for it, kick or punt. */
    private void fourthDownPlay(Team offense, Team defense) {
        // Interactive coaching: crunch fourth-down intent.
        boolean coached = crunchActive && offense == coachedTeam;
        GameCoachPlan.FourthDownCall crunch = coached ? crunchFourthDownCall : GameCoachPlan.FourthDownCall.AUTO;
        int bias = offense == coachedTeam ? fourthDownBias : 0;
        FourthDownCall call = fourthDownCall(offense, bias);
        boolean mustGo = call == FourthDownCall.GO && (playingOT || gameTime < 300)
                && (offense == homeTeam ? homeScore < awayScore : awayScore < homeScore);
        if (!mustGo) {
            if (crunch == GameCoachPlan.FourthDownCall.GO_FOR_IT) call = FourthDownCall.GO;
            else if (crunch == GameCoachPlan.FourthDownCall.FIELD_GOAL && gameYardLine > 55) call = FourthDownCall.FIELD_GOAL;
            else if (crunch == GameCoachPlan.FourthDownCall.PUNT && gameYardLine <= 60) call = FourthDownCall.PUNT;
        }
        switch (call) {
            case FIELD_GOAL -> fieldGoalAtt(offense, defense);
            case PUNT -> puntPlay(offense, defense);
            default -> {
                // Go for it: usually a run on short yardage, a throw on long.
                if (SimRandom.nextDouble() < shortYardageRunChance(gameYardsNeed, offense.getPlaybookOffense())) {
                    rushingPlay(offense, defense);
                } else {
                    passingPlay(offense, defense);
                }
            }
        }
    }

    /**
     * Whether a player may take the field today: healthy or playing hurt, and not serving a
     * suspension. Suspended players sort to the bottom of the depth chart, but a
     * hand-set depth chart (or one not re-sorted since the suspension) could
     * still put one on the field.
     */
    static boolean canPlay(Player p) {
        return p != null && (p.injury == null || !p.isInjured) && !p.isSuspended;
    }

    /**
     * The players on the field at one position: the depth chart from {@code start}
     * (1 when the starters are benched). A starter who is hurt or out of gas gives
     * way to the next fresh, healthy backup, a different one for each, so two tired
     * linemen no longer share one sub (or skip the first one). Falls back to a tired
     * but healthy starter, then anyone healthy, and only then to the starter as-is,
     * so the lineup always has {@code starters} players when the depth chart has any.
     */
    static <T extends Player> List<T> lineup(List<T> depth, int starters, int start) {
        List<T> out = new ArrayList<>(Math.max(0, starters));
        int size = depth.size();
        if (size == 0) return out;
        int next = start + starters;
        for (int i = start; i < start + starters; i++) {
            T p = i < size ? depth.get(i) : null;
            if (canPlay(p) && p.gameFatigue > 0 && !out.contains(p)) {
                out.add(p);
                continue;
            }
            T sub = null;
            while (sub == null && next < size) {
                T c = depth.get(next++);
                if (canPlay(c) && c.gameFatigue > 0 && !out.contains(c)) sub = c;
            }
            if (sub == null && canPlay(p) && !out.contains(p)) sub = p;
            if (sub == null) {
                for (T c : depth) {
                    if (canPlay(c) && !out.contains(c)) {
                        sub = c;
                        break;
                    }
                }
            }
            if (sub == null) sub = p != null ? p : depth.get(0);
            out.add(sub);
        }
        return out;
    }

    /**
     * The first healthy player at or after {@code start} on the depth chart (then
     * before it). Players hurt earlier in this game used to keep taking snaps.
     */
    static <T extends Player> T firstHealthy(List<T> depth, int start) {
        int size = depth.size();
        if (size == 0) return null;
        for (int i = Math.max(0, start); i < size; i++) {
            if (canPlay(depth.get(i))) return depth.get(i);
        }
        for (int i = 0; i < Math.min(start, size); i++) {
            if (canPlay(depth.get(i))) return depth.get(i);
        }
        return depth.get(start < size ? Math.max(0, start) : 0);
    }

    private static PlayerK kicker(Team t) {
        return firstHealthy(t.getTeamKs(), 0);
    }

    private static PlayerS topSafety(Team t) {
        return firstHealthy(t.getTeamSs(), 0);
    }

    private void passingPlay(Team offense, Team defense) {
        if (sheet != null) calls = sheet.matchup(false);
        int x = benchStarters() ? 1 : 0;

        PlayerQB selQB;
        PlayerRB selRB;
        PlayerWR selWR;
        PlayerWR selWR2;
        PlayerTE selTE;
        PlayerDL selDL;
        PlayerLB selLB;
        PlayerLB selLB2;
        PlayerCB selCB;
        PlayerS selS;
        PlayerS selS2;


        ArrayList<Player> receiver = new ArrayList<>();
        ArrayList<PlayerRB> RunningBack = new ArrayList<>();
        ArrayList<PlayerWR> WideReceiver = new ArrayList<>();
        ArrayList<PlayerTE> TightEnd = new ArrayList<>();
        ArrayList<PlayerDL> DLineman = new ArrayList<>();
        ArrayList<PlayerLB> Linebacker = new ArrayList<>();
        ArrayList<PlayerS> Safety = new ArrayList<>();

        //Receiver Options
        List<PlayerWR> wrs = lineup(offense.getTeamWRs(), offense.startersWR, x * offense.startersWR);
        // Slot each receiver lined up in (WR1 across from CB1 ...). Kept local:
        // this used to be written into Player.posDepth, the depth-chart field
        // the UI sorts by, on every pass play.
        java.util.Map<PlayerWR, Integer> wrSlot = new java.util.IdentityHashMap<>();
        for (int slot = 0; slot < wrs.size(); ++slot) {
            PlayerWR wr = wrs.get(slot);
            wr.gameSim = Math.pow(wr.ratOvr, 1) * SimRandom.nextDouble();
            wrSlot.put(wr, slot);
            wr.gameSnaps++;
            receiver.add(wr);
            WideReceiver.add(wr);
        }

        double TEBonus;
        TEBonus = offense.getPlaybookOffense().getPassUsage() * 0.15;
        for (PlayerTE te : lineup(offense.getTeamTEs(), offense.startersTE, x * offense.startersTE)) {
            if (gameYardLine > 80) {
                te.gameSim = Math.pow(((te.getRatCatch() + te.getRatSpeed()) / 2), 1) * SimRandom.nextDouble() * 1.25;
            } else {
                te.gameSim = Math.pow(((te.getRatCatch() + te.getRatSpeed()) / 2), 1) * SimRandom.nextDouble() * (.70 + TEBonus);
            }
            te.gameSnaps++;
            receiver.add(te);
            TightEnd.add(te);
        }
        double RBBonus;
        RBBonus = offense.getPlaybookOffense().getPassUsage() * 0.10;
        for (PlayerRB rb : lineup(offense.getTeamRBs(), offense.startersRB, x * offense.startersRB)) {
            rb.gameSim = Math.pow(((rb.getRatCatch() + rb.getRatSpeed()) / 2), 1) * SimRandom.nextDouble() * (.70 + RBBonus);
            rb.gameSnaps++;
            receiver.add(rb);
            RunningBack.add(rb);
        }

        teamOLs = new ArrayList<>(lineup(offense.getTeamOLs(), offense.startersOL, x * offense.startersOL));
        for (PlayerOL ol : teamOLs) {
            ol.gameSnaps++;
        }

        for (PlayerLB lb : lineup(defense.getTeamLBs(), defense.startersLB, x * defense.startersLB)) {
            lb.gameSim = Math.pow(lb.getRatCoverage(), 1) * SimRandom.nextDouble();
            lb.gameSnaps++;
            Linebacker.add(lb);
        }

        teamDLs = new ArrayList<>();
        for (PlayerDL dl : lineup(defense.getTeamDLs(), defense.startersDL, x * defense.startersDL)) {
            dl.gameSim = Math.pow(dl.getRatPassRush(), 1) * SimRandom.nextDouble();
            dl.gameSnaps++;
            DLineman.add(dl);
            teamDLs.add(dl);
        }

        for (PlayerS s : lineup(defense.getTeamSs(), defense.startersS, x * defense.startersS)) {
            s.gameSim = Math.pow(s.getRatCoverage(), 1) * SimRandom.nextDouble();
            s.gameSnaps++;
            Safety.add(s);
        }
        List<PlayerCB> cbs = lineup(defense.getTeamCBs(), defense.startersCB, x * defense.startersCB);

        //Rank Players
        Collections.sort(WideReceiver, new CompGamePlayerPicker());
        Collections.sort(TightEnd, new CompGamePlayerPicker());
        Collections.sort(RunningBack, new CompGamePlayerPicker());
        Collections.sort(receiver, new CompGamePlayerPicker());
        Collections.sort(Linebacker, new CompGamePlayerPicker());
        Collections.sort(DLineman, new CompGamePlayerPicker());
        Collections.sort(Safety, new CompGamePlayerPicker());


        //Choose Action Players
        selQB = firstHealthy(offense.getTeamQBs(), x);
        selRB = RunningBack.get(0);
        selTE = TightEnd.get(0);
        selWR = WideReceiver.get(0);
        selWR2 = WideReceiver.size() > 1 ? WideReceiver.get(1) : WideReceiver.get(0);
        selDL = DLineman.get(0);
        selLB = Linebacker.get(0);
        selLB2 = Linebacker.size() > 1 ? Linebacker.get(1) : Linebacker.get(0);
        // The corner lined up across from the target.
        selCB = cbs.get(Math.max(0, Math.min(cbs.size() - 1, wrSlot.getOrDefault(WideReceiver.get(0), 0))));
        selS = Safety.get(0);
        selS2 = Safety.size() > 1 ? Safety.get(1) : Safety.get(0);

        selQB.gameSnaps++;


        //Fatigue selected Action Players
        selRB.gameFatigue -= Math.round((100 - selRB.ratDurability) / 10);
        selWR.gameFatigue -= fatigueDropHigh + Math.round((100 - selWR.ratDurability) / 10);
        selWR2.gameFatigue -= fatigueDropMed + Math.round((100 - selWR2.ratDurability) / 10);
        selTE.gameFatigue -= fatigueDropHigh + Math.round((100 - selTE.ratDurability) / 10);
        selDL.gameFatigue -= fatigueDropHigh + Math.round((100 - selDL.ratDurability) / 10);
        selLB.gameFatigue -= fatigueDropSuper + Math.round((100 - selLB.ratDurability) / 10);
        selLB2.gameFatigue -= fatigueDropSuper + Math.round((100 - selLB2.ratDurability) / 10);
        selCB.gameFatigue -= fatigueDropMed + Math.round((100 - selCB.ratDurability) / 10);
        selS.gameFatigue -= fatigueDropMed + Math.round((100 - selS.ratDurability) / 10);
        selS2.gameFatigue -= Math.round((100 - selS2.ratDurability) / 10);

        String pos = calledTarget(receiver.get(0).position, receiver);

        tape.snap(PlayRecord.Kind.PASS);
        tape.calls(calls);
        tape.passer(selQB);
        tape.offense(List.of(selQB), RunningBack, wrs, TightEnd, teamOLs);
        tape.defense(teamDLs, Linebacker, cbs, Safety);

        passingPlay(offense, defense, selQB, selRB, selWR, selTE, selDL, selLB, selLB2, selCB, selS, selS2, pos);

        checkInjuries(offense, defense);

    }

    /** Who a called pass goes to: its own target, else whoever got open. */
    private String calledTarget(String open, List<Player> receivers) {
        if (heave) return open.equals("RB") ? "WR" : open;
        if (calls.offense == null) return open;
        return switch (calls.offense) {
            case SCREEN -> "RB";
            case TE_SEAM -> "TE";
            case DEEP_SHOT -> "WR";
            case PLAY_ACTION -> {
                for (Player p : receivers) if (!p.position.equals("RB")) yield p.position;
                yield open;
            }
            default -> open;
        };
    }

    private void rushingPlay(Team offense, Team defense) {
        if (sheet != null) calls = sheet.matchup(true);
        int x = benchStarters() ? 1 : 0;

        PlayerQB selQB;
        PlayerRB selRB;
        PlayerTE selTE;
        PlayerDL selDL;
        PlayerLB selLB;
        PlayerCB selCB;
        PlayerS selS;
        PlayerS selS2;

        ArrayList<Player> rusher = new ArrayList<>();
        ArrayList<PlayerRB> RunningBack = new ArrayList<>();
        ArrayList<PlayerTE> TightEnd = new ArrayList<>();
        ArrayList<PlayerDL> DLineman = new ArrayList<>();
        ArrayList<PlayerLB> Linebacker = new ArrayList<>();
        ArrayList<PlayerCB> Cornerback = new ArrayList<>();
        ArrayList<PlayerS> Safety = new ArrayList<>();

        //Action Players

        // Linear in OVR (was ^1.5) so RB1 takes ~55-60% of the backs' carries
        // instead of 65-75%. Scaled by ~sqrt(85) to keep the same magnitude as
        // the QB's speed^1.485 draw in the shared rusher pool below.
        List<PlayerRB> backs = lineup(offense.getTeamRBs(), offense.startersRB + 1, x * offense.startersRB);
        PlayerRB reliefBack = backs.isEmpty() ? null : backs.remove(backs.size() - 1);
        // lineup() pads with hurt or repeated players when the depth chart runs out.
        if (!backs.isEmpty() && canPlay(reliefBack) && !backs.contains(reliefBack)
                && SimRandom.nextDouble() < LEAD_BACK_REST_SHARE) {
            backs.set(0, reliefBack);
        }
        for (PlayerRB rb : backs) {
            rb.gameSim = RB_CARRY_SCALE * rb.ratOvr * SimRandom.nextDouble();
            rb.gameSnaps++;
            rusher.add(rb);
            RunningBack.add(rb);
        }

        selQB = firstHealthy(offense.getTeamQBs(), x);
        if (offense.getPlaybookOffense().featuresQbRuns())
            selQB.gameSim = 0.9 * Math.pow(selQB.getRatSpeed(), 1.485) * SimRandom.nextDouble();
        else
            selQB.gameSim = 0.25 * Math.pow(selQB.getRatSpeed(), 1.485) * SimRandom.nextDouble();
        if (calls.offense != null) {
            // Only the option leaves it open who runs.
            if (calls.offense == OffenseCall.QB_SNEAK) selQB.gameSim = Double.MAX_VALUE;
            else if (calls.offense != OffenseCall.READ_OPTION) selQB.gameSim = 0;
            else if (!offense.getPlaybookOffense().featuresQbRuns()) selQB.gameSim *= 4;
        }
        rusher.add(selQB);

        teamOLs = new ArrayList<>(lineup(offense.getTeamOLs(), offense.startersOL, x * offense.startersOL));
        for (PlayerOL ol : teamOLs) {
            ol.gameSnaps++;
        }

        teamDLs = new ArrayList<>();
        for (PlayerDL dl : lineup(defense.getTeamDLs(), defense.startersDL, x * defense.startersDL)) {
            dl.gameSim = Math.pow(dl.getRatRunStop(), 1) * SimRandom.nextDouble();
            dl.gameSnaps++;
            DLineman.add(dl);
            teamDLs.add(dl);
        }

        for (PlayerLB lb : lineup(defense.getTeamLBs(), defense.startersLB, x * defense.startersLB)) {
            lb.gameSim = Math.pow(lb.getRatRunStop(), 1) * SimRandom.nextDouble();
            lb.gameSnaps++;
            Linebacker.add(lb);
        }

        for (PlayerCB cb : lineup(defense.getTeamCBs(), defense.startersCB, x * defense.startersCB)) {
            cb.gameSim = Math.pow(cb.getRatTackle(), 1) * SimRandom.nextDouble();
            cb.gameSnaps++;
            Cornerback.add(cb);
        }

        for (PlayerS s : lineup(defense.getTeamSs(), defense.startersS, x * defense.startersS)) {
            s.gameSim = Math.pow(s.getRatRunStop(), 1) * SimRandom.nextDouble();
            s.gameSnaps++;
            Safety.add(s);
        }

        //Rank Players
        Collections.sort(RunningBack, new CompGamePlayerPicker());
        Collections.sort(rusher, new CompGamePlayerPicker());
        Collections.sort(Linebacker, new CompGamePlayerPicker());
        Collections.sort(DLineman, new CompGamePlayerPicker());
        Collections.sort(Safety, new CompGamePlayerPicker());


        //Choose Action Players
        selRB = RunningBack.get(0);
        selTE = lineup(offense.getTeamTEs(), offense.startersTE, x * offense.startersTE).get(0);
        selDL = DLineman.get(0);
        selLB = Linebacker.get(0);
        selCB = Cornerback.get(0);
        selS = Safety.get(0);
        selS2 = Safety.size() > 1 ? Safety.get(1) : Safety.get(0);

        selQB.gameSnaps++;
        selTE.gameSnaps++;

        //Fatigue
        selRB.gameFatigue -= fatigueDropMed + Math.round((100 - selRB.ratDurability) / 10);
        selTE.gameFatigue -= fatigueDropMed + Math.round((100 - selTE.ratDurability) / 10);
        selDL.gameFatigue -= fatigueDropHigh + Math.round((100 - selDL.ratDurability) / 10);
        selLB.gameFatigue -= fatigueDropSuper + Math.round((100 - selLB.ratDurability) / 10);
        selCB.gameFatigue -= Math.round((100 - selCB.ratDurability) / 10);
        selS.gameFatigue -= fatigueDropMed + Math.round((100 - selS.ratDurability) / 10);
        selS2.gameFatigue -= Math.round((100 - selS2.ratDurability) / 10);

        tape.snap(PlayRecord.Kind.RUN);
        tape.calls(calls);
        if (tape.isOn()) {
            // The receivers only block on a run, so the sim does not pick them.
            tape.offense(List.of(selQB), RunningBack,
                    lineup(offense.getTeamWRs(), offense.startersWR, x * offense.startersWR), List.of(selTE), teamOLs);
            tape.defense(teamDLs, Linebacker, Cornerback, Safety);
        }

        rushPlay(offense, defense, selQB, selRB, selTE, selDL, selLB, selCB, selS, selS2);

        checkInjuries(offense, defense);

    }

    //PASSING PLAY - POST-SNAP

    private void passingPlay(Team offense, Team defense, PlayerQB selQB, PlayerRB selRB, PlayerWR selWR, PlayerTE selTE, PlayerDL selDL, PlayerLB selLB, PlayerLB selLB2, PlayerCB selCB, PlayerS selS, PlayerS selS2, String pos) {
        int yardsGain = 0;
        boolean gotTD = false;
        boolean gotFumble = false;

        int offProtection = getOffPassProtection(offense, selTE);
        int defPressure = getDefPassPressure(defense, selLB2);

        //get how much pressure there is on qb, check if sack
        // Home field and coaching edges are the offense's, so they ease the pressure
        // (they used to add to it, sacking the home and better-coached side more).
        int offenseEdge = getHFadv() + getCoachAdv();
        int pressureOnQB = 2 * defPressure - offProtection - offenseEdge + calls.pressure();
        // SACK OUTCOME
        if (SimRandom.nextDouble() < sackChance(pressureOnQB)) {

            if (SimRandom.nextDouble() * escapeValue < pressureOnQB / 8 && selQB.getRatSpeed() > selDL.getRatPassRush()) {
                //ESCAPE SACK
                selQB.gameSim = 1;
                selRB.gameSim = 0;
                tape.becomes(PlayRecord.Kind.SCRAMBLE);
                rushPlay(offense, defense, selQB, selRB, selTE, selDL, selLB, selCB, selS2, selS);
                return; // the run has had its time off the clock
            } else {
                //sacked!
                selDL.gameSim = selDL.getRatTackle() * SimRandom.nextDouble() * 100;
                selLB2.gameSim = selLB2.getRatTackle() * SimRandom.nextDouble() * 60;
                selS2.gameSim = selS2.getRatTackle() * SimRandom.nextDouble() * 25;
                // The corner's roll was never set here, so a stale one from an earlier
                // play won about 8% of sacks for corners (FBS ~3%).
                selCB.gameSim = selCB.getRatTackle() * SimRandom.nextDouble() * 28;

                recordSack(offense, defense, selQB, selDL, selLB2, selCB, selS2);

                return;
            }

        } else if (!heave && SimRandom.nextDouble() < scrambleChance(selQB.getRatSpeed(), pressureOnQB) * calls.scramble()) {
            // Nobody open and a way out: he takes off himself.
            selQB.gameSim = 1;
            selRB.gameSim = 0;
            tape.becomes(PlayRecord.Kind.SCRAMBLE);
            rushPlay(offense, defense, selQB, selRB, selTE, selDL, selLB, selCB, selS2, selS);
            return; // the run has had its time off the clock
        } else {

            //Throw  Ball
            recordPassAttempt(selQB, selRB, selWR, selTE, selLB, selCB, pos);
            tape.carrier(pos.equals("WR") ? selWR : pos.equals("TE") ? selTE : selRB);
            tape.defender(pos.equals("WR") ? selCB : pos.equals("TE") ? selLB : selLB2);

            //check for int
            if (!pos.equals("RB")) {
                int qbSkill = (2 * selQB.getRatPassAcc() + selQB.ratIntelligence) / 3;
                int schemeEdge = defense.getPlaybookDefense().getPassRush() - offense.getPlaybookOffense().getPassProtection();
                int coverage = pos.equals("WR") ? selCB.getRatCoverage() : selLB.getRatCoverage();
                double pickChance = interceptionChance(qbSkill, pressureOnQB, topSafety(defense).ratOvr, coverage, schemeEdge);
                pickChance += getArchetypeIntBonus(topSafety(defense), pickChance);
                pickChance *= calls.picks();
                if (attacking(offense)) pickChance *= ATTACK_PICKS;
                else if (controlling(offense)) pickChance *= CONTROL_TURNOVERS;
                if (heave) pickChance = HEAVE_PICKED;
                if (SimRandom.nextDouble() < pickChance) {
                    //Interception
                    // Who comes down with it. Safeties took ~17% of picks (FBS ~35%), and on
                    // throws to the tight end the safety's roll went to the other safety, so
                    // the one in the running kept a stale number.
                    if (pos.equals("WR")) {
                        selDL.gameSim = selDL.getRatPassRush() * SimRandom.nextDouble() * 15;
                        selCB.gameSim = selCB.getRatCoverage() * SimRandom.nextDouble() * 100;
                        selS.gameSim = selS.getRatCoverage() * SimRandom.nextDouble() * 80;
                        selLB.gameSim = selLB.getRatCoverage() * SimRandom.nextDouble() * 25;
                    } else if (pos.equals("TE")) {
                        selDL.gameSim = selDL.getRatPassRush() * SimRandom.nextDouble() * 15;
                        selCB.gameSim = selCB.getRatCoverage() * SimRandom.nextDouble() * 35;
                        selS.gameSim = selS.getRatCoverage() * SimRandom.nextDouble() * 60;
                        selLB.gameSim = selLB.getRatCoverage() * SimRandom.nextDouble() * 65;
                    } else {
                        selDL.gameSim = selDL.getRatPassRush() * SimRandom.nextDouble() * 15;
                        selCB.gameSim = selCB.getRatCoverage() * SimRandom.nextDouble() * 80;
                        selS.gameSim = selS.getRatCoverage() * SimRandom.nextDouble() * 50;
                        selLB.gameSim = selLB.getRatCoverage() * SimRandom.nextDouble() * 65;
                    }

                    recordInterception(offense, selQB, selDL, selLB, selCB, selS, pos);

                    return;
                }
            }

            //Check for completion
            double completion, coverage;

            if (pos.equals("WR")) {
                completion = offenseEdge + environmentAdj(offense, true) + 2 * offense.getPlaybookOffense().getPassProtection() + 4 * offense.getPlaybookOffense().getPassPref() +
                        PASS_TIMING_BONUS + 1.5 * (selQB.getRatPassAcc()) + (selWR.getRatCatch()) + getArchetypeCompletionBonus(selQB, pressureOnQB);

                coverage = 2 * defense.getPlaybookDefense().getPassRush() + 4 * defense.getPlaybookDefense().getPassCoverage() + (selCB.getRatCoverage()) + pressureOnQB
                        + getArchetypeDeflectionBonus(selCB) + getArchetypePressBonus(selCB) + getArchetypeDeepRecoveryBonus(selCB);

            } else if (pos.equals("TE")) {
                completion = offenseEdge + environmentAdj(offense, true) + 2 * offense.getPlaybookOffense().getPassProtection() + 4 * offense.getPlaybookOffense().getPassPref() +
                        PASS_TIMING_BONUS + 1.5 * (selQB.getRatPassAcc()) + (selTE.getRatCatch()) + getArchetypeCompletionBonus(selQB, pressureOnQB);

                coverage = 2 * defense.getPlaybookDefense().getPassRush() + 4 * defense.getPlaybookDefense().getPassCoverage() + (selLB.getRatCoverage()) + pressureOnQB
                        + getArchetypeCoverageBonus(selLB);

            } else {
                completion = offenseEdge + environmentAdj(offense, true) + 2 * offense.getPlaybookOffense().getPassProtection() + 4 * offense.getPlaybookOffense().getPassPref() +
                        PASS_TIMING_BONUS + 1.5 * (selQB.getRatPassAcc()) + (selRB.getRatCatch()) + getArchetypeCompletionBonus(selQB, pressureOnQB);

                coverage = 2 * defense.getPlaybookDefense().getPassRush() + 4 * defense.getPlaybookDefense().getPassCoverage() + (selLB2.getRatCoverage()) + pressureOnQB
                        + getArchetypeCoverageBonus(selLB2);
            }

            completion *= calls.completion();

            boolean incomplete = heave ? SimRandom.nextDouble() > heaveChance(100 - gameYardLine) / (1 - HEAVE_PICKED)
                    : coverage * SimRandom.nextDouble() > completion * SimRandom.nextDouble();
            if (heave) tape.airSpot(103);
            if (incomplete) {
                if (pos.equals("WR")) {
                    if (100 * SimRandom.nextDouble() < (100 - selWR.getRatCatch() - getArchetypeDropReduction(selWR)) * DROP_SHARE) {
                        //drop
                        if (keepsFullLog())
                            gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" WR ").append(selWR.name).append(" dropped the catch.");

                        gameDown++;
                        recordDrop(selRB, selTE, selWR, selCB, selLB, pos);
                        tape.end(PlayRecord.Result.DROPPED, gameYardLine);
                        //Drop ball = inc pass, so run time for the play, stop clock until next play, move on (aka return;)

                        gameTime -= timePerPlay * SimRandom.nextDouble();
                        return;
                    }
                }
                if (pos.equals("TE")) {
                    if (100 * SimRandom.nextDouble() < (100 - selTE.getRatCatch() - getArchetypeDropReduction(selTE)) * DROP_SHARE) {
                        //drop
                        if (keepsFullLog())
                            gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" TE ").append(selTE.name).append(" dropped the catch.");

                        gameDown++;
                        recordDrop(selRB, selTE, selWR, selCB, selLB, pos);
                        tape.end(PlayRecord.Result.DROPPED, gameYardLine);
                        //Drop ball = inc pass, so run time for the play, stop clock until next play, move on (aka return;)

                        gameTime -= timePerPlay * SimRandom.nextDouble();
                        return;
                    }
                }
                if (pos.equals("RB")) {
                    if (100 * SimRandom.nextDouble() < (100 - selRB.getRatCatch() - getArchetypeDropReduction(selRB)) * DROP_SHARE) {
                        //drop
                        if (keepsFullLog())
                            gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" RB ").append(selRB.name).append(" dropped the catch.");

                        gameDown++;
                        recordDrop(selRB, selTE, selWR, selCB, selLB, pos);
                        tape.end(PlayRecord.Result.DROPPED, gameYardLine);
                        //Drop ball = inc pass, so run time for the play, stop clock until next play, move on (aka return;)

                        gameTime -= timePerPlay * SimRandom.nextDouble();
                        return;
                    }
                }


                //no completion, advance downs
                if (keepsFullLog())
                    gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" QB ").append(selQB.name).append(" threw an incomplete pass to the ").append(pos).append(".");
                gameDown++;
                //Incomplete pass stops the clock, so just run time for how long the play took, then move on


                gameTime -= timePerPlay * SimRandom.nextDouble();
                if (pos.equals("WR")) {
                    recordDefendedCB(selWR, selCB, selS);
                } else if (pos.equals("TE")) {
                    recordDefendedLB(selTE, selLB, selS);
                } else if (pos.equals("RB")) {
                    recordDefendedLB2(selRB, selLB2);
                }
                tape.end(PlayRecord.Result.INCOMPLETE, gameYardLine);
                return;


            } else {

                //COMPLETED PASS
                double escapeChance;

                if (pos.equals("WR")) {

                    yardsGain = (int) (((selQB.getRatPassPow()) + (selWR.getRatSpeed()) - (selCB.getRatSpeed())) * throwDepth(SimRandom.nextDouble()) / PASS_DEPTH_DIVISOR * calls.depth() //STRATEGIES
                            + offense.getPlaybookOffense().getPassPotential() - defense.getPlaybookDefense().getPassCoverage());
                    //see if receiver can get yards after catch
                    int wrYacBonus = getArchetypeYacBonus(selWR) + (selWR.hasArchetype(Archetypes.WR_DEEP_THREAT) ? 10 : 0);
                    escapeChance = ((selWR.getRatEvasion()) * 3 - selCB.getRatTackle() - selS.getRatTackle()) * SimRandom.nextDouble()   //STRATEGIES
                            + offense.getPlaybookOffense().getPassPotential() - defense.getPlaybookDefense().getPassCoverage()
                            + wrYacBonus - getArchetypeDeepRecoveryBonus(selCB);
                } else if (pos.equals("TE")) {

                    yardsGain = (int) (((selQB.getRatPassPow()) + (selTE.getRatSpeed()) - (selLB.getRatSpeed())) * throwDepth(SimRandom.nextDouble()) / PASS_DEPTH_DIVISOR * calls.depth() //STRATEGIES
                            + offense.getPlaybookOffense().getPassPotential() - defense.getPlaybookDefense().getPassCoverage());
                    //see if receiver can get yards after catch
                    escapeChance = ((selTE.getRatEvasion()) * 3 - selLB.getRatTackle() - topSafety(defense).ratOvr) * SimRandom.nextDouble()  //STRATEGIES
                            + offense.getPlaybookOffense().getPassPotential() - defense.getPlaybookDefense().getPassCoverage()
                            + getArchetypeYacBonus(selTE);
                } else {

                    yardsGain = (int) (((selQB.getRatPassPow()) + (selRB.getRatSpeed()) - (selLB.getRatSpeed())) * throwDepth(SimRandom.nextDouble()) / PASS_DEPTH_DIVISOR * calls.depth() //STRATEGIES
                            + offense.getPlaybookOffense().getPassPotential() - defense.getPlaybookDefense().getPassCoverage()) - 2;  //subtract 2 for screen pass behind line of scrimmage
                    //see if receiver can get yards after catch
                    escapeChance = ((selRB.getRatEvasion()) * 3 - selLB2.getRatTackle() - topSafety(defense).ratOvr) * SimRandom.nextDouble()  //STRATEGIES
                            + offense.getPlaybookOffense().getPassPotential() - defense.getPlaybookDefense().getPassCoverage()
                            + getArchetypeYacBonus(selRB);
                }

                //BIG GAIN
                if (escapeChance > 92 || SimRandom.nextDouble() > 0.95) {
                    if (pos.equals("WR")) {
                        yardsGain += 3 + (selWR.getRatSpeed() * SimRandom.nextDouble() / 4);
                    } else if (pos.equals("TE")) {
                        yardsGain += 3 + (selTE.getRatSpeed() * SimRandom.nextDouble() / 4);
                    } else {
                        yardsGain += 4 + (selRB.getRatSpeed() * SimRandom.nextDouble() / 4);
                    }
                }

                // Breaks into the open field. This used to add 100 yards, so every
                // breakaway was a touchdown from anywhere and catches of 40-59 yards
                // almost never happened.
                if (escapeChance > 80 && SimRandom.nextDouble() < (PASS_BREAKAWAY_CHANCE + (attacking(offense) ? ATTACK_BREAKAWAY : 0) + (offense.getPlaybookOffense().getPassPotential() - defense.getPlaybookDefense().getPassCoverage()) / 200) * calls.passBreakaway()) {
                    yardsGain += openFieldYards(receiverSpeed(pos, selRB, selWR, selTE));
                }

                if (heave) yardsGain = 103 - gameYardLine;
                int overshoot = Math.max(0, gameYardLine + yardsGain - 100);
                int caught = CatchPoint.depth(yardsGain - overshoot, pos, calls.offense, 31L * snapCount + yardsGain);
                // A throw that would have carried past the goal line is often caught in the end zone.
                if (overshoot > 0 && caught + 4 >= yardsGain - overshoot) caught = yardsGain;
                tape.airSpot(Math.min(gameYardLine + caught, 109));

                //add yardage
                gameYardLine += yardsGain;
                boolean safety = false;
                if (gameYardLine >= 100) { //TD!
                    yardsGain -= gameYardLine - 100;
                    gameYardLine = 100 - yardsGain;
                    addPointsQuarter(6);
                    recordPassingTD(offense, selQB, selRB, selWR, selTE, yardsGain, pos);
                    gotTD = true;
                } else if (gameYardLine <= 0) {
                    // Caught behind the line and downed in the offense's own end zone.
                    safety = true;
                } else {
                    //check for fumble (wet weather increases the odds)
                    double fumChance = (selS.getRatTackle() + selCB.getRatTackle() + selLB.getRatTackle()) / 3;
                    if (100 * SimRandom.nextDouble() < fumChance * weather.fumbleMultiplier() / FUMBLE_DIVISOR) {
                        //Fumble!
                        gotFumble = true;
                    }
                }

                if (safety) {
                    String tackler = recordPassCompletion(offense, selQB, selRB, selWR, selTE, selLB, selCB, selS, yardsGain, pos, false);
                    tape.defender(tackler, selLB, selCB, selS);
                    gameTime -= timePerPlay * SimRandom.nextDouble();
                    awardSafety(offense.getAbbr() + " " + pos + " " + receiverName(pos, selRB, selWR, selTE), tackler);
                    return;
                }

                if (!gotTD && !gotFumble) {
                    //check downs if there wasnt fumble or TD
                    if (keepsFullLog()) {
                        if (pos.equals("WR")) {
                            gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" WR ").append(selWR.name).append(" caught the pass ").append(catchYards(yardsGain)).append(".");
                        } else if (pos.equals("RB")) {
                            gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" RB ").append(selRB.name).append(" caught the pass ").append(catchYards(yardsGain)).append(".");
                        } else if (pos.equals("TE")) {
                            gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" TE ").append(selTE.name).append(" caught the pass ").append(catchYards(yardsGain)).append(".");
                        }
                    }

                    gameYardsNeed -= yardsGain;


                    if (pos.equals("WR")) {
                        selCB.gameSim = selCB.getRatCoverage() * SimRandom.nextDouble() * 100;
                        selS.gameSim = selS.getRatCoverage() * SimRandom.nextDouble() * 60;
                        selLB.gameSim = selLB.getRatCoverage() * SimRandom.nextDouble() * 40;
                    } else if (pos.equals("TE")) {
                        selCB.gameSim = selCB.getRatCoverage() * SimRandom.nextDouble() * 40;
                        selS.gameSim = selS.getRatCoverage() * SimRandom.nextDouble() * 60;
                        selLB.gameSim = selLB.getRatCoverage() * SimRandom.nextDouble() * 80;
                    } else {
                        selCB.gameSim = selCB.getRatCoverage() * SimRandom.nextDouble() * 30;
                        selS.gameSim = selS.getRatCoverage() * SimRandom.nextDouble() * 40;
                        selLB.gameSim = selLB.getRatCoverage() * SimRandom.nextDouble() * 60;
                    }

                    if (gameYardsNeed <= 0) {
                        // Only set new down and distance if there wasn't a TD
                        gameDown = 1;
                        gameYardsNeed = 10;
                        if (keepsFullLog()) gameEventLog.append("\nFIRST DOWN!");

                    } else gameDown++;
                }

                //stats management
                String tackler = recordPassCompletion(offense, selQB, selRB, selWR, selTE, selLB, selCB, selS, yardsGain, pos, gotTD);
                tape.defender(tackler, selLB, selCB, selS);
                if (gotTD) tape.touchdown(PlayRecord.Result.ADVANCED, 100);
                else if (!gotFumble) tape.end(PlayRecord.Result.ADVANCED, gameYardLine);
            }

        }


        if (gotFumble) {
            String defender;
            if (pos.equals("WR")) {
                selDL.gameSim = selDL.getRatTackle() * SimRandom.nextDouble() * 15;
                selCB.gameSim = selCB.getRatTackle() * SimRandom.nextDouble() * 100;
                selS.gameSim = selS.getRatTackle() * SimRandom.nextDouble() * 60;
                selLB.gameSim = selLB.getRatTackle() * SimRandom.nextDouble() * 40;
            } else if (pos.equals("TE")) {
                selDL.gameSim = selDL.getRatTackle() * SimRandom.nextDouble() * 15;
                selCB.gameSim = selCB.getRatTackle() * SimRandom.nextDouble() * 50;
                selS.gameSim = selS.getRatTackle() * SimRandom.nextDouble() * 55;
                selLB.gameSim = selLB.getRatTackle() * SimRandom.nextDouble() * 80;
            } else {
                selDL.gameSim = selDL.getRatTackle() * SimRandom.nextDouble() * 40;
                selCB.gameSim = selCB.getRatTackle() * SimRandom.nextDouble() * 30;
                selS.gameSim = selS.getRatTackle() * SimRandom.nextDouble() * 35;
                selLB.gameSim = selLB.getRatTackle() * SimRandom.nextDouble() * 65;
            }
            String recovered = recordRecFumble(offense, selRB, selWR, selTE, selDL, selLB, selCB, selS, pos);
            if (gamePoss) { // home possession
                homeTurnovers++;
            } else {
                awayTurnovers++;
            }
            gameTime -= CHANGE_SECONDS;
            lostFumble(offense, defense, credited(recovered, selDL, selLB, selCB, selS));
            return;
        }

        if (gotTD) {
            gameTime -= timePerPlay * SimRandom.nextDouble();
            kickXP(offense, defense);
            if (!playingOT) kickOff(offense, defense);
            else resetForOT();
            return;
        }

        gameTime -= timePerPlay + timePerPlay * SimRandom.nextDouble();

    }

    //RUSHING PLAYS POST-SNAP **

    private void rushPlay(Team offense, Team defense, PlayerQB selQB, PlayerRB selRB, PlayerTE selTE, PlayerDL selDL, PlayerLB selLB, PlayerCB selCB, PlayerS selS, Player selS2) {
        boolean gotTD;
        gotTD = false;
        int yardsGain;
        int blockAdv = getOffRunProtection(offense, selTE) - getDefRunStop(defense, selLB, selS) + (offense.getPlaybookOffense().getRunProtection() - defense.getPlaybookDefense().getRunStop());

        boolean rbCarries = selRB.gameSim >= selQB.gameSim;
        int carrierSpeed = rbCarries ? selRB.getRatSpeed() : selQB.getRatSpeed();
        boolean brokeTackle = false;

        if (SimRandom.nextDouble() < calls.stuffChance(runStuffChance(blockAdv))) {
            // The front wins the snap: no gain or a loss of up to 3. Runs used to
            // be stuffed only by a lopsided blocking edge (~1% lost yards).
            yardsGain = -(int) (SimRandom.nextDouble() * 4);
        } else if (calls.offense == OffenseCall.QB_SNEAK) {
            yardsGain = 1 + (int) (SimRandom.nextDouble() * 2.5);
        } else {
            //Start Rush Play
            if (rbCarries) {
                yardsGain = (int) ((selRB.getRatSpeed() + blockAdv + getHFadv() + environmentAdj(offense, false) + (int) (SimRandom.nextDouble() * getCoachAdv())) * SimRandom.nextDouble() / RUN_BASE_DIVISOR + (double) offense.getPlaybookOffense().getRunPotential() / 2 - (double) defense.getPlaybookDefense().getRunCoverage() / 2 + calls.runYards())
                        + getArchetypeRushBonus(selRB);
            } else {
                yardsGain = (int) ((selQB.getRatSpeed() + blockAdv + getHFadv() + environmentAdj(offense, false) + (int) (SimRandom.nextDouble() * getCoachAdv())) * SimRandom.nextDouble() / RUN_BASE_DIVISOR + (double) offense.getPlaybookOffense().getRunPotential() / 2 - (double) defense.getPlaybookDefense().getRunCoverage() / 2 + calls.runYards())
                        + getArchetypeScrambleBonus(selQB);
            }

            //Break past neutral zone
            if (rbCarries) {
                if (yardsGain < 2) {
                    yardsGain += selRB.getRatRushPower() / 20 - 3 - (double) defense.getPlaybookDefense().getRunCoverage() / 2;
                } else {
                    //break free from tackles (0.22, was 0.28: league YPC ran ~5.7 and
                    // the long-run tail produced 2,700-2,900 yd rushing leaders)
                    if (SimRandom.nextDouble() < (0.22 + (offense.getPlaybookOffense().getRunPotential() - (double) defense.getPlaybookDefense().getRunCoverage() / 2) / 50 + calls.breakTackle())) {
                        yardsGain += (selRB.getRatEvasion() - blockAdv) / 5 * SimRandom.nextDouble()
                                + getArchetypeBrokenTackleBonus(selRB);
                        brokeTackle = true;
                    }
                }
            } else {
                if (yardsGain < 2) {
                    yardsGain += selQB.getRatEvasion()/ 20 - 3 - (double) defense.getPlaybookDefense().getRunCoverage() / 2;
                } else {
                    //break free from tackles
                    if (SimRandom.nextDouble() < (0.16 + (offense.getPlaybookOffense().getRunPotential() - (double) defense.getPlaybookDefense().getRunCoverage() / 2) / 50 + calls.breakTackle())) {
                        yardsGain += (selQB.getRatEvasion()- blockAdv) / 5 * SimRandom.nextDouble();
                        brokeTackle = true;
                    }
                }
            }

            // Past the last defender. Runs topped out around 30 yards; the long
            // runs (40+, about 1 in 100 carries) never happened.
            if (brokeTackle && SimRandom.nextDouble() < breakawayChance(carrierSpeed) * calls.runBreakaway()) {
                yardsGain += openFieldYards(carrierSpeed);
            }
        }

        //add yardage
        gameYardLine += yardsGain;

        if (gameYardLine >= 100) { //TD!
            addPointsQuarter(6);
            yardsGain -= gameYardLine - 100;
            gameYardLine = 100 - yardsGain;
            gotTD = true;
        }

        //stats management
        String tackler = recordRushAttempt(offense, selQB, selRB, selDL, selLB, selCB, selS, yardsGain, gotTD);
        int stoppedAt = gotTD ? 100 : gameYardLine;
        tape.carrier(rbCarries ? selRB : selQB);
        tape.defender(tackler, selDL, selLB, selCB, selS);

        if (!gotTD && gameYardLine <= 0) {
            // Tackled in the offense's own end zone. Runs from the 1 or 2 used to
            // leave the ball behind the goal line, and the next snap came from there.
            gameTime -= timePerPlay * SimRandom.nextDouble();
            awardSafety(offense.getAbbr() + (rbCarries ? " RB " + selRB.name : " QB " + selQB.name), tackler);
            return;
        }

        //check downs if there wasn't TD
        if (!gotTD) {
            //check downs
            gameYardsNeed -= yardsGain;
            if (gameYardsNeed <= 0) {
                // Only set new down and distance if there wasn't a TD
                gameDown = 1;
                gameYardsNeed = 10;
                if (keepsFullLog()) gameEventLog.append("\nFIRST DOWN!");
            } else gameDown++;
        }


        if (gotTD) {
            tape.touchdown(PlayRecord.Result.ADVANCED, stoppedAt);
            gameTime -= 5 + timePerPlay * SimRandom.nextDouble(); // Clock stops for the TD, just burn time for the play
            kickXP(offense, defense);
            if (!playingOT) kickOff(offense, defense);
            else resetForOT();
        } else {
            int clockBefore = gameTime;
            gameTime -= timePerPlay + timePerPlay * SimRandom.nextDouble();
            if (milkingClock(offense)) {
                // Protecting a lead: huddle up and let the play clock run down.
                gameTime -= 10 + 8 * SimRandom.nextDouble();
            }
            //check for fumble (wet weather increases the odds)
            double fumChance = ((topSafety(defense).getRatTackle() + selLB.getRatTackle()) / 2 + defense.getCompositeDLRush() - getHFadv()) / 2 + offense.getPlaybookOffense().getRunProtection();  //STRATEGIES
            if (controlling(offense)) fumChance *= CONTROL_TURNOVERS;
            if (100 * SimRandom.nextDouble() < fumChance * weather.fumbleMultiplier() / FUMBLE_DIVISOR) {
                //Fumble!

                if (yardsGain < 5) {
                    selDL.gameSim = selDL.getRatTackle() * SimRandom.nextDouble() * 80;
                    selCB.gameSim = selCB.getRatTackle() * SimRandom.nextDouble() * 20;
                    selS.gameSim = selS.getRatTackle() * SimRandom.nextDouble() * 20;
                    selLB.gameSim = selLB.getRatTackle() * SimRandom.nextDouble() * 60;
                } else {
                    selDL.gameSim = selDL.getRatTackle() * SimRandom.nextDouble() * 20;
                    selCB.gameSim = selCB.getRatTackle() * SimRandom.nextDouble() * 25;
                    selS.gameSim = selS.getRatTackle() * SimRandom.nextDouble() * 50;
                    selLB.gameSim = selLB.getRatTackle() * SimRandom.nextDouble() * 75;
                }

                String recovered = recordRushFumble(offense, selQB, selRB, selDL, selLB, selCB, selS);
                gameTime = Math.max(gameTime, Math.min(clockBefore - CHANGE_SECONDS, lastLoggedClock));
                lostFumble(offense, defense, credited(recovered, selDL, selLB, selCB, selS));
                return;
            }
            tape.end(PlayRecord.Result.ADVANCED, stoppedAt);
        }
    }


    //ARCHETYPE GAMEPLAY BONUSES

    private int getArchetypeCompletionBonus(PlayerQB qb, int pressureOnQB) {
        if (qb == null) return 0;
        // Pressure runs ~60-100 (league ~80); the old "< 20" never happened.
        if (qb.hasArchetype(Archetypes.QB_POCKET) && pressureOnQB < CLEAN_POCKET_PRESSURE) return 10;
        return 0;
    }

    private int getArchetypeScrambleBonus(PlayerQB qb) {
        if (qb == null) return 0;
        if (qb.hasArchetype(Archetypes.QB_SCRAMBLER)) return 1;
        return 0;
    }

    private int getArchetypeRushBonus(PlayerRB rb) {
        if (rb == null) return 0;
        if (rb.hasArchetype(Archetypes.RB_SPEED)) return 1;
        return 0;
    }

    private int getArchetypeDropReduction(Player p) {
        if (p == null || p.archetypeTag == null) return 0;
        if (p.hasArchetype(Archetypes.RB_RECEIVING)) return 10;
        if (p.hasArchetype(Archetypes.TE_RECEIVING)) return 10;
        if (p.hasArchetype(Archetypes.WR_ROUTE_RUNNER)) return 10;
        return 0;
    }

    private int getArchetypeYacBonus(Player p) {
        if (p == null || p.archetypeTag == null) return 0;
        if (p.hasArchetype(Archetypes.WR_SLOT)) return 5;
        return 0;
    }

    private int getArchetypeDeflectionBonus(PlayerCB cb) {
        if (cb == null) return 0;
        if (cb.hasArchetype(Archetypes.CB_SHUTDOWN)) return 10;
        return 0;
    }

    private double getArchetypeIntBonus(PlayerS s, double pickChance) {
        if (s == null) return 0;
        if (s.hasArchetype(Archetypes.S_BALL_HAWK)) return pickChance * 0.20;
        return 0;
    }

    private int getArchetypePassRushBonus(PlayerDL dl) {
        if (dl == null) return 0;
        if (dl.hasArchetype(Archetypes.DL_PASS_RUSHER)) return 3;
        return 0;
    }

    private int getArchetypeRunStopBonus(PlayerDL dl) {
        if (dl == null) return 0;
        if (dl.hasArchetype(Archetypes.DL_RUN_STOPPER)) return 3;
        return 0;
    }

    private int getArchetypeRunStopBonus(PlayerS s) {
        if (s == null) return 0;
        if (s.hasArchetype(Archetypes.S_RUN_SUPPORT)) return 3;
        return 0;
    }

    private int getArchetypePassProtectBonus(PlayerOL ol) {
        if (ol == null) return 0;
        if (ol.hasArchetype(Archetypes.OL_PASS_PROTECTOR)) return 3;
        return 0;
    }

    private int getArchetypeRunBlockBonus(PlayerOL ol) {
        if (ol == null) return 0;
        if (ol.hasArchetype(Archetypes.OL_RUN_BLOCKER)) return 3;
        if (ol.hasArchetype(Archetypes.OL_MAULER)) return 2;
        return 0;
    }

    private int getArchetypeCoverageBonus(PlayerLB lb) {
        if (lb == null) return 0;
        if (lb.hasArchetype(Archetypes.LB_COVERAGE)) return 3;
        return 0;
    }

    private int getArchetypeBlitzBonus(PlayerLB lb) {
        if (lb == null) return 0;
        if (lb.hasArchetype(Archetypes.LB_BLITZER)) return 3;
        return 0;
    }

    private int getArchetypeDeepRecoveryBonus(PlayerCB cb) {
        if (cb == null) return 0;
        if (cb.hasArchetype(Archetypes.CB_SPEED)) return 5;
        return 0;
    }

    private int getArchetypeBrokenTackleBonus(PlayerRB rb) {
        if (rb == null) return 0;
        if (rb.hasArchetype(Archetypes.RB_POWER)) return 3;
        return 0;
    }

    private int getArchetypePressBonus(PlayerCB cb) {
        if (cb == null) return 0;
        if (cb.hasArchetype(Archetypes.CB_PHYSICAL)) return 3;
        return 0;
    }

    /**
     * Garbage time: the leading offense plays its backups. Fourth quarter at a
     * lead of 14 + minutes left (29 at the start of the quarter, 22 with 8:00
     * to go); third quarter only in a 38-point rout. The old rule (20 + minutes
     * left, fourth quarter only) kept stars padding stats through blowouts,
     * producing 6,500-7,000 yard passing seasons.
     */
    /**
     * The offense is protecting a lead and running the clock between snaps:
     * any lead in the last eight minutes, or three scores up in the second half.
     */
    private boolean milkingClock(Team offense) {
        if (playingOT) return false;
        int lead = offense == homeTeam ? homeScore - awayScore : awayScore - homeScore;
        if (lead <= 0) return false;
        return gameTime <= 480 || (gameTime <= 1800 && lead >= 17);
    }

    /**
     * A kneel: next down, a yard lost (never into the end zone). It used to keep
     * the spot, so a victory formation never cost field position.
     */
    /** A knee burns the play clock unless the defense has a timeout to stop it. */
    private void takeAKnee(Team offense, Team defense) {
        tape.snap(PlayRecord.Kind.KNEEL);
        if (timeoutsLeft(defense) > 0 && !(gameTime > 1800)) {
            if (defense == homeTeam) homeTimeouts--; else awayTimeouts--;
            calls(defense).timeouts++;
            gameTime -= 3;
        } else {
            gameTime -= Math.min(gameTime, KNEEL_RUNOFF);
        }
        gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" takes a knee.");
        kneelLoss();
    }

    private void kneelLoss() {
        gameDown++;
        if (gameYardLine > 1) {
            gameYardLine--;
            gameYardsNeed++;
        }
        tape.end(PlayRecord.Result.ADVANCED, gameYardLine);
    }

    /** "1 yard", "7 yards" (play-by-play used to print "1 yards"). */
    static String yards(int n) {
        return n + (Math.abs(n) == 1 ? " yard" : " yards");
    }

    /** Run result: "for 4 yards", "for no gain", "for a loss of 2 yards". */
    static String runYards(int n) {
        if (n == 0) return "for no gain";
        if (n < 0) return "for a loss of " + yards(-n);
        return "for " + yards(n);
    }

    /** Catch result: "for a gain of 12 yards", "for no gain", "for a loss of 1 yard". */
    static String catchYards(int n) {
        if (n == 0) return "for no gain";
        if (n < 0) return "for a loss of " + yards(-n);
        return "for a gain of " + yards(n);
    }

    /** Scores level for the team with the ball. */
    private boolean offenseTied() {
        return homeScore == awayScore;
    }

    private boolean benchStarters() {
        int lead = gamePoss ? homeScore - awayScore : awayScore - homeScore;
        if (playingOT) return false;
        if (gameTime < 900) return lead >= 14 + gameTime / 60;
        if (gameTime < 1800) return lead >= 38;
        return false;
    }

    /**
     * Longest field goal (yards) this kicker can reach today: leg power plus the
     * power archetype, home field and weather. ~48 yds for a 75-power leg, ~56 for 95.
     */
    private int fgMaxRange(PlayerK k) {
        if (k == null) return 0;
        double leg = k.getRatKickPow() + getArchetypeFgRangeBonus(k) + getHFadv() + weather.fgAdj() - 20;
        if (leg <= 0) return 0;
        return (int) (50 * Math.sqrt(leg / 60.0));
    }

    /**
     * Chance an in-range field goal is good. Calibrated to FBS splits for an
     * average (80 accuracy) kicker: ~96% at 25 yds, ~83% at 35, ~63% at 44,
     * ~45% at 50 (league ~77% given where teams attempt); each accuracy
     * point is worth 0.6%.
     */
    static double fgMakeChance(int distance, int accuracy) {
        int past = Math.max(0, distance - 17);
        double p = 0.99 - 0.00050 * past * past + (accuracy - 80) * 0.006;
        return Math.max(0.05, Math.min(0.99, p));
    }

    /**
     * Chance a pass attempt is intercepted. The QB's skill ((2 x accuracy + football
     * IQ) / 3) moves it most: about 1.3% for a 95, 2.1% at 84, 3.5% at 62. Pressure,
     * the safety, the defender in coverage and the playbooks' pass rush against
     * protection add to it. The old risk score let QB skill move it by ~0.2%, so
     * every QB threw picks at 2.0-2.2%, and a corner's coverage never made a pick
     * more likely (~1.5 a season at any rating).
     */
    static double interceptionChance(int qbSkill, int pressure, int safety, int coverage, int schemeEdge) {
        double p = INT_BASE_CHANCE
                + INT_QB_SLOPE * (INT_QB_PIVOT - qbSkill)
                + INT_PRESSURE_SLOPE * (pressure - LEAGUE_PRESSURE)
                + INT_SAFETY_SLOPE * (safety - INT_SAFETY_PIVOT)
                + INT_COVERAGE_SLOPE * (coverage - INT_COVERAGE_PIVOT)
                + INT_SCHEME_SLOPE * schemeEdge;
        return Math.max(INT_MIN_CHANCE, Math.min(INT_MAX_CHANCE, p));
    }

    /**
     * Chance a dropback ends in a sack: 5% at league-average pressure (about 6%
     * of dropbacks league-wide), about half that against a clearly better line and
     * double against a clearly worse one. The old roll ran 3-6% whatever the matchup.
     */
    static double sackChance(int pressure) {
        return Math.max(0.01, Math.min(0.16, SACK_RATE * Math.exp((pressure - LEAGUE_PRESSURE) / SACK_PRESSURE_SCALE)));
    }

    /**
     * Chance a dropback that is not a sack ends with the quarterback running: about 4% across the
     * league, 1% for a statue and 8% or more for a runner. Pressure flushes him out. It used to take
     * a sack he slipped out of, about one scramble every 14 team-games.
     */
    static double scrambleChance(int speed, int pressure) {
        return Math.max(0.005, Math.min(0.14, SCRAMBLE_RATE + (speed - SCRAMBLE_SPEED) * 0.0017 + (pressure - LEAGUE_PRESSURE) * 0.0003));
    }

    /**
     * How deep a throw goes for an even roll from 0 to 1: the same 0.5 on average as the roll itself,
     * but three in twenty go well downfield. Even depths gave 8% of throws 20 yards or more
     * (college teams manage about 12%).
     */
    static double throwDepth(double roll) {
        if (roll < 0.85) return 0.91 * roll;
        return 0.7735 + (roll - 0.85) / 0.15 * (DEPTH_TOP - 0.7735);
    }

    /**
     * Chance of a run on third (or fourth) down by yards to go: ~75% at 1, 50% at 3,
     * 30% at 5, 12% at 7-10, 6% beyond; run-first books a little more, pass-first less.
     */
    static double shortYardageRunChance(int yardsToGo, PlaybookOffense book) {
        double base = yardsToGo <= 1 ? 0.75 : yardsToGo == 2 ? 0.62 : yardsToGo == 3 ? 0.50 : yardsToGo == 4 ? 0.40
                : yardsToGo == 5 ? 0.30 : yardsToGo == 6 ? 0.24 : yardsToGo <= 10 ? 0.12 : 0.06;
        return Math.max(0.02, Math.min(0.90, base + 0.04 * (book.getRunPref() - book.getPassPref())));
    }

    /** Chance a run is stuffed for no gain or a loss; better blocking makes it rarer. */
    static double runStuffChance(int blockAdv) {
        return Math.max(0.04, Math.min(0.30, RUN_STUFF_CHANCE - RUN_STUFF_PER_BLOCK * blockAdv));
    }

    /** Chance a ball carrier who breaks a tackle also beats the last man: faster backs more often. */
    static double breakawayChance(int speed) {
        return Math.max(0, (speed - 55) / 300.0);
    }

    /** Extra yards once a ball carrier is in the open field: 18, plus up to ~70 for the fastest. */
    static int openFieldYards(int speed) {
        return 18 + (int) (SimRandom.nextDouble() * Math.max(10, speed - 28));
    }

    /** Interception return: a few yards, and now and then a breakaway (about 1 pick in 10 is a pick-six). */
    static int interceptionReturnYards(int speed) {
        int yards = (int) (SimRandom.nextDouble() * speed / 6.0);
        if (SimRandom.nextDouble() < PICK_RETURN_BREAKAWAY) yards += openFieldYards(speed);
        return yards;
    }

    private static int returnSpeed(Player p) {
        if (p instanceof PlayerCB) return ((PlayerCB) p).getRatSpeed();
        if (p instanceof PlayerS) return ((PlayerS) p).getRatSpeed();
        if (p instanceof PlayerLB) return ((PlayerLB) p).getRatSpeed();
        return 50;
    }

    private static int receiverSpeed(String pos, PlayerRB rb, PlayerWR wr, PlayerTE te) {
        return pos.equals("WR") ? wr.getRatSpeed() : pos.equals("TE") ? te.getRatSpeed() : rb.getRatSpeed();
    }

    /** True when a field goal from the current spot is within the kicker's range. */
    private boolean fgInRange(Team offense) {
        PlayerK k = kicker(offense);
        return k != null && (117 - gameYardLine) <= fgMaxRange(k);
    }

    private int getArchetypeFgRangeBonus(PlayerK k) {
        if (k == null) return 0;
        if (k.hasArchetype(Archetypes.K_POWER)) return 5;
        return 0;
    }

    private int getArchetypeFgAccBonus(PlayerK k, int yardLine) {
        if (k == null) return 0;
        int fgDist = 110 - yardLine;
        if (k.hasArchetype(Archetypes.K_ACCURATE) && fgDist >= 40) return 10;
        return 0;
    }

    //PLAY CHARACTERISTICS

    //PASS PROTECTION
    private int getOffPassProtection(Team off, PlayerTE TE) {
        int OP = 0;
        if (off.getPlaybookOffense().getPassUsage() > 0) OP = getCompositeOLPassTE(TE);
        else OP = getCompositeOLPass();

        return OP;
    }

    private int getCompositeOLPass() {
        int compositeOL = 0;
        for (int i = 0; i < Math.min(5, teamOLs.size()); ++i) {
            compositeOL += (teamOLs.get(i).getRatStrength() * 2 + teamOLs.get(i).getRatPassBlock() * 2 + teamOLs.get(i).getRatVision()) / 5;
            compositeOL += getArchetypePassProtectBonus(teamOLs.get(i));
        }
        compositeOL = compositeOL / 5;

        return (compositeOL);
    }

    private int getCompositeOLPassTE(PlayerTE selTE) {
        int compositeOL = 0;
        for (int i = 0; i < Math.min(5, teamOLs.size()); ++i) {
            compositeOL += (teamOLs.get(i).getRatStrength() * 2 + teamOLs.get(i).getRatPassBlock() * 2 + teamOLs.get(i).getRatVision()) / 5;
            compositeOL += getArchetypePassProtectBonus(teamOLs.get(i));
        }
        compositeOL += selTE.getRatRunBlock();
        compositeOL = (int) (compositeOL / 5.5);

        return (compositeOL);
    }

    //RUN BLOCKING
    private int getOffRunProtection(Team off, PlayerTE TE) {
        int OP = 0;
        if (off.getPlaybookOffense().getRunUsage() == 0) OP = getCompositeOLRush();
        else OP = getCompositeOLRushTE(TE);

        return OP;
    }

    private int getCompositeOLRush() {
        int compositeOL = 0;
        for (int i = 0; i < Math.min(5, teamOLs.size()); ++i) {
            compositeOL += (teamOLs.get(i).getRatStrength() * 2 + teamOLs.get(i).getRatRunBlock() * 2 + teamOLs.get(i).getRatVision()) / 5;
            compositeOL += getArchetypeRunBlockBonus(teamOLs.get(i));
        }
        compositeOL = compositeOL / 5;

        return compositeOL;
    }

    private int getCompositeOLRushTE(PlayerTE selTE) {
        int compositeOL = 0;
        for (int i = 0; i < Math.min(5, teamOLs.size()); ++i) {
            compositeOL += (teamOLs.get(i).getRatStrength() * 2 + teamOLs.get(i).getRatRunBlock() * 2 + teamOLs.get(i).getRatVision()) / 5;
            compositeOL += getArchetypeRunBlockBonus(teamOLs.get(i));
        }
        compositeOL += selTE.getRatRunBlock();
        compositeOL = (int) (compositeOL / 5.5); //TE bonus

        return compositeOL;
    }

    //PASS PRESSURE
    private int getDefPassPressure(Team def, PlayerLB LB) {
        int DP = 0;
        if (def.getPlaybookDefense().getPassSpy() == 0) DP = getCompositeDLPass();
        else DP = getCompositeDLPassLB(LB);

        return DP;
    }

    private int getCompositeDLPass() {
        int compositeDL = 0;
        for (int i = 0; i < 4; ++i) {
            compositeDL += (teamDLs.get(i).getRatStrength() + teamDLs.get(i).getRatPassRush()) / 2;
            compositeDL += getArchetypePassRushBonus(teamDLs.get(i));
        }
        compositeDL = compositeDL / 4;

        return compositeDL;
    }

    private int getCompositeDLPassLB(PlayerLB selLB) {
        int compositeDL = 0;
        for (int i = 0; i < 4; ++i) {
            compositeDL += (teamDLs.get(i).getRatStrength() + teamDLs.get(i).getRatPassRush()) / 2;
            compositeDL += getArchetypePassRushBonus(teamDLs.get(i));
        }
        compositeDL += (selLB.getRatSpeed() + selLB.getRatTackle()) / 2;
        compositeDL += getArchetypeBlitzBonus(selLB);
        compositeDL = (int) (compositeDL / 4.58);  // 4.58 is equal to 5.5 for OL + TE

        return compositeDL;
    }

    //DEFENDING THE RUN
    private int getDefRunStop(Team def, PlayerLB LB, PlayerS S) {
        int DP = 0;
        if (def.getPlaybookDefense().getRunSpy() == 0) DP = getCompositeDLRush(LB);
        else DP = getCompositeDLRush(LB, S);

        return DP;
    }

    private int getCompositeDLRush(PlayerLB selLB) {
        int compositeDL = 0;
        for (int i = 0; i < 4; ++i) {
            compositeDL += (teamDLs.get(i).getRatStrength() + teamDLs.get(i).getRatRunStop()) / 2;
            compositeDL += getArchetypeRunStopBonus(teamDLs.get(i));
        }
        compositeDL += selLB.getRatRunStop();
        compositeDL = compositeDL / 5;

        return compositeDL;
    }

    private int getCompositeDLRush(PlayerLB selLB, PlayerS selS) {
        int compositeDL = 0;
        for (int i = 0; i < 4; ++i) {
            compositeDL += (teamDLs.get(i).getRatStrength() + teamDLs.get(i).getRatRunStop()) / 2;
            compositeDL += getArchetypeRunStopBonus(teamDLs.get(i));
        }
        compositeDL += selLB.getRatRunStop() + selS.getRatRunStop();
        compositeDL += getArchetypeRunStopBonus(selS);
        compositeDL = (int) (compositeDL / 5.5);

        return compositeDL;
    }


    //KICKING PLAYS

    private void fieldGoalAtt(Team offense, Team defense) {
        PlayerK selK = kicker(offense);
        if (selK == null) {
            // No kicker available — turn the ball over at the attempt spot.
            gameEventLog.append(getEventLog()).append(offense.getAbbr())
                    .append(" has no kicker available — field goal attempt aborted.");
            if (!playingOT) {
                gameYardLine = Math.max(100 - gameYardLine, 20);
                gameDown = 1;
                gameYardsNeed = 10;
                gamePoss = !gamePoss;
            } else {
                resetForOT();
            }
            return;
        }
        selK.gameSnaps++;
        tape.snap(PlayRecord.Kind.FIELD_GOAL);
        tape.carrier(selK);
        gameYardLine -= 7;
        {
            CallStats cs = calls(offense);
            int dist = 110 - gameYardLine;
            cs.fgAttempts++;
            cs.fgYards += dist;
            if (dist >= 50) cs.fgAttempts50++;
        }

        // Rare blocked kick: the defense breaks through and takes over.
        if (!playingOT && SimRandom.nextDouble() < 0.012) {
            gameEventLog.append(getEventLog()).append("BLOCKED! ").append(defense.getAbbr())
                    .append(" breaks through and blocks the field goal attempt!");
            tape.end(PlayRecord.Result.BLOCKED, gameYardLine + 7);
            // A blocked kick is still an attempt (it used to count nowhere).
            selK.recordFGAtt(1);
            selK.gameFGAttempts++;
            if (!playingOT) {
                gameYardLine = Math.max(100 - (gameYardLine + 5), 20);
                gameDown = 1;
                gameYardsNeed = 10;
                gamePoss = !gamePoss;
                momentum.turnover(gamePoss);
            } else {
                resetForOT();
            }
            gameTime -= FIELD_GOAL_SECONDS;
            return;
        }

        int fgDist = 110 - gameYardLine;
        boolean inRange = fgDist <= fgMaxRange(selK);
        double makeChance = fgMakeChance(fgDist,
                selK.getRatKickAcc() + getHFadv() + weather.fgAdj() + getArchetypeFgAccBonus(selK, gameYardLine));

        if (gameTime > 120 && !playingOT) {
            if (inRange && SimRandom.nextDouble() < makeChance) {
                // made the fg
                if (gamePoss) { // home possession
                    homeScore += 3;
                } else {
                    awayScore += 3;
                }
                gameEventLog.append(getEventLogScoring()).append(offense.getAbbr()).append(" K ").append(selK.name).append(" made the ").append(110 - gameYardLine).append(" yard FG.");
                addPointsQuarter(3);
                tape.end(PlayRecord.Result.GOOD, 110);
                calls(offense).fgMade++;

                selK.recordFGAtt(1);
                selK.recordFGMade(1);
                selK.gameFGMade++;
                selK.gameFGAttempts++;

                gameTime -= FIELD_GOAL_SECONDS;
                if (!playingOT) { kickOff(offense, defense); return; }
                else { resetForOT(); return; }

            } else {
                //miss
                gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" K ").append(selK.name).append(" missed the ").append(110 - gameYardLine).append(" yard FG.");
                tape.end(PlayRecord.Result.NO_GOOD, 110);
                selK.recordFGAtt(1);
                selK.gameFGAttempts++;
                if (!playingOT) {
                    gameYardLine = missedKickSpot();
                    gameDown = 1;
                    gameYardsNeed = 10;
                    gamePoss = !gamePoss;
                } else resetForOT();
            }
        } else {
            // Late kick: the defense can ice the kicker, raising the pressure bar.
            boolean iced = maybeIcingKick(defense);
            // Pressure trims the make chance instead of being a second full roll
            // (which made late kicks ~20% worse than the same kick earlier).
            double pressureMiss = (1 - Math.min(100, selK.getRatKickPressure()) / 100.0) * (iced ? 0.45 : 0.30);
            if (inRange && SimRandom.nextDouble() < makeChance * (1 - pressureMiss)) {
                // made the fg
                if (gamePoss) { // home possession
                    homeScore += 3;
                } else {
                    awayScore += 3;
                }
                gameEventLog.append(getEventLogScoring()).append(offense.getAbbr()).append(" K ").append(selK.name).append(" made the ").append(110 - gameYardLine).append(" yard FG.");
                addPointsQuarter(3);
                tape.end(PlayRecord.Result.GOOD, 110);
                calls(offense).fgMade++;
                selK.recordFGMade(1);
                selK.recordFGAtt(1);
                selK.gameFGMade++;
                selK.gameFGAttempts++;

                gameTime -= FIELD_GOAL_SECONDS;
                if (!playingOT) { kickOff(offense, defense); return; }
                else { resetForOT(); return; }

            } else {
                //miss
                gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" K ").append(selK.name).append(" missed the ").append(110 - gameYardLine).append(" yard FG.");
                tape.end(PlayRecord.Result.NO_GOOD, 110);
                selK.recordFGAtt(1);
                selK.gameFGAttempts++; // overtime misses used to skip the game line
                if (!playingOT) {
                    gameYardLine = missedKickSpot();
                    gameDown = 1;
                    gameYardsNeed = 10;
                    gamePoss = !gamePoss;
                } else resetForOT();
            }
        }

        gameTime -= FIELD_GOAL_SECONDS;

    }

    /**
     * Where the defense takes over after a miss: the spot of the snap, or its 20 if that is better. The kick
     * itself is 7 yards behind the snap, where the professionals put the ball and this used to.
     */
    private int missedKickSpot() {
        return Math.max(100 - (gameYardLine + 7), 20);
    }

    /**
     * One half of a third-or-later overtime: the side with the ball runs a single
     * two-point play (no drive from the 25), then possession passes as at the end
     * of any overtime series.
     */
    private void overtimeConversionRound() {
        Team offense = gamePoss ? homeTeam : awayTeam;
        Team defense = gamePoss ? awayTeam : homeTeam;
        gameYardLine = 97;
        gameDown = 1;
        gameYardsNeed = 3;
        touchdownPeriod = playPeriod(); // the try is scored in this overtime
        attemptTwoPoint(offense, defense, "OVERTIME TWO-POINT TRY: " + offense.getAbbr() + " from the 3.");
        resetForOT();
    }

    /**
     * One two-point try: a run or a throw from the 3. {@code lead} opens the log
     * line (the touchdown call, or the overtime shootout call). Returns whether it
     * was good; the points are already on the board when it was.
     */
    private boolean attemptTwoPoint(Team offense, Team defense, String lead) {
        boolean successConversion = false;
        PlayerRB rushBack = firstHealthy(offense.getTeamRBs(), 0);
        PlayerQB qb = firstHealthy(offense.getTeamQBs(), 0);
        PlayerWR wr = firstHealthy(offense.getTeamWRs(), 0);
        PlayerCB cb = firstHealthy(defense.getTeamCBs(), 0);
        if (SimRandom.nextDouble() <= 0.50) {
            //rushing
            if (rushBack == null) {
                gameEventLog.append(getEventLogScoring()).append(lead)
                        .append(" 2pt conversion failed — no available rusher.");
            } else {
                tape.snap(PlayRecord.Kind.TWO_POINT_RUN, 97);
                tape.carrier(rushBack);
                int blockAdv = (int) offense.getCompositeOLRush() - (int) defense.getCompositeDLRush();
                int yardsGain = (int) ((rushBack.getRatSpeed() + blockAdv) * SimRandom.nextDouble() / 6);
                // Needs a clean 3 yards against a goal-line defense: FBS converts
                // ~45% of two-point tries; this ran ~60%.
                if (yardsGain > 6) {
                    successConversion = true;
                    if (gamePoss) { // home possession
                        homeScore += 2;
                    } else {
                        awayScore += 2;
                    }
                    addTryPoints(2);
                    gameEventLog.append(getEventLogScoring()).append(lead).append(" ").append(rushBack.name).append(" rushed for the 2pt conversion.");
                } else {
                    gameEventLog.append(getEventLogScoring()).append(lead).append(" ").append(rushBack.name).append(" was stopped short on the 2pt conversion.");
                }
                tape.end(successConversion ? PlayRecord.Result.GOOD : PlayRecord.Result.NO_GOOD, successConversion ? 100 : 98);
            }
        } else if (qb == null || wr == null || cb == null) {
            gameEventLog.append(getEventLogScoring()).append(lead)
                    .append(" 2pt conversion failed — depleted skill-position depth.");
        } else {
            tape.snap(PlayRecord.Kind.TWO_POINT_PASS, 97);
            tape.passer(qb);
            tape.carrier(wr);
            tape.defender(cb);
            int pressureOnQB = (int) defense.getCompositeDLPass() * 2 - (int) offense.getCompositeOLPass();
            // Compressed field: no room to work, so far below a normal completion rate.
            double completion = ((qb.getRatPassAcc()) + wr.getRatCatch() - cb.getRatCoverage()) / 2 + 12 - pressureOnQB / 20;
            if (100 * SimRandom.nextDouble() < completion) {
                successConversion = true;
                if (gamePoss) { // home possession
                    homeScore += 2;
                } else {
                    awayScore += 2;
                }
                addTryPoints(2);
                gameEventLog.append(getEventLogScoring()).append(lead).append(" ").append(qb.name).append(" completed the pass to ").append(wr.name).append(" for the 2pt conversion.");
            } else {
                gameEventLog.append(getEventLogScoring()).append(lead).append(" ").append(qb.name).append("'s pass incomplete to ").append(wr.name).append(" for the failed 2pt conversion.");
            }
            tape.end(successConversion ? PlayRecord.Result.GOOD : PlayRecord.Result.NO_GOOD, successConversion ? 100 : 97);
        }
        return successConversion;
    }

    private void kickXP(Team offense, Team defense) {
        PlayerK selK = kicker(offense);
        if (selK != null) {
            selK.gameSnaps++;
        }

        // No XP/2pt try if the TD puts the bottom OT offense ahead (aka wins the game)
        if (playingOT && bottomOT && (((numOT % 2 == 0) && awayScore > homeScore) || ((numOT % 2 != 0) && homeScore > awayScore))) {
            gameEventLog.append(getEventLogScoring()).append("TOUCHDOWN!\n").append(tdInfo).append("\n").append(offense.getAbbr()).append(" wins on a walk-off touchdown!");
        }
        // If a TD is scored as time expires, there is no XP/2pt if the score difference is greater than 2
        else if (!playingOT && gameTime <= 0 && ((homeScore - awayScore > 2) || (awayScore - homeScore > 2))) {
            //Walkoff TD!
            if ((Math.abs(homeScore - awayScore) < 7) && ((gamePoss && homeScore > awayScore) || (!gamePoss && awayScore > homeScore)))
                gameEventLog.append(getEventLogScoring()).append("TOUCHDOWN!\n").append(tdInfo).append("\n").append(offense.getAbbr()).append(" wins on a walk-off touchdown!");
                //Just rubbing in the win or saving some pride
            else gameEventLog.append(getEventLogScoring()).append("TOUCHDOWN!\n").append(tdInfo);
        } else {
            // NCAA overtime (2021 rules): from the second overtime a touchdown must be
            // followed by a two-point try; from the third on there are no drives at all
            // (see overtimeConversionRound).
            if ((playingOT && numOT >= 2) || (!playingOT && wantsTwoPoint())) {
                attemptTwoPoint(offense, defense, "TOUCHDOWN!\n" + tdInfo);
            } else {
                //kick XP
                if (selK != null) {
                    tape.snap(PlayRecord.Kind.EXTRA_POINT, 97);
                    tape.carrier(selK);
                }
                if (selK == null) {
                    gameEventLog.append(getEventLogScoring()).append("TOUCHDOWN!\n").append(tdInfo)
                            .append(" Extra point skipped — no kicker available.");
                } else if (SimRandom.nextDouble() * 100 < 23 + selK.getRatKickAcc() && SimRandom.nextDouble() > 0.01) {
                    //made XP
                    if (gamePoss) { // home possession
                        homeScore += 1;
                    } else {
                        awayScore += 1;
                    }
                    gameEventLog.append(getEventLogScoring()).append("TOUCHDOWN!\n").append(tdInfo).append(" ").append(selK.name).append(" made the XP.");
                    addTryPoints(1);
                    tape.end(PlayRecord.Result.GOOD, 110);
                    selK.recordXPMade(1);
                    selK.gameXPMade++;
                    selK.recordXPAtt(1);
                    selK.gameXPAttempts++;
                } else {
                    gameEventLog.append(getEventLogScoring()).append("TOUCHDOWN!\n").append(tdInfo).append(" ").append(selK.name).append(" missed the XP.");
                    tape.end(PlayRecord.Result.NO_GOOD, 110);
                    selK.recordXPAtt(1);
                    selK.gameXPAttempts++;
                }
            }
        }
    }

    private void kickOff(Team offense, Team defense) {
        PlayerReturner returner = selectReturner();
        int specialTeams = getSpecialTeamsD(offense);
        PlayerK kicker = kicker(offense);
        if (timeIsUp()) {
            gameYardLine = 35; // no kick, but the ball cannot stay in the end zone
            return;
        }
        // A score on the last play of the first or third quarter: the kick opens the next one.
        quarterCheck();
        gameYardLine = 65;
        {
            // Onside when trailing late (see wantsOnsideKick).
            if (kicker != null && wantsOnsideKick()) {
                // Yes, do onside
                boolean kickers = gamePoss;
                tape.snap(PlayRecord.Kind.ONSIDE_KICK, 35);
                tape.carrier(kicker);
                if (SimRandom.nextDouble() < onsideRecoveryChance(kicker.getRatKickFum())) {
                    //Success!
                    gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" K ").append(kicker.name).append(" successfully executes onside kick! ").append(offense.getAbbr()).append(" has possession!");
                } else {
                    // Fail
                    gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" K ").append(kicker.name).append(" failed the onside kick and lost possession.");
                    gamePoss = !gamePoss;
                }
                gameYardLine = (gameYardLine - 10) - (int) (10 * SimRandom.nextDouble());
                boolean kept = gamePoss == kickers;
                tape.end(kept ? PlayRecord.Result.RECOVERED : PlayRecord.Result.LOST, kept ? gameYardLine : 100 - gameYardLine);
                gameDown = 1;
                gameYardsNeed = 10;

                gameTime -= 4 + 5 * SimRandom.nextDouble(); //Onside kicks are very fast, unless there's a weird fight for the ball. Chance to burn a lot of time, odds are you'll burn a little time.
            } else {
                // Just regular kick off

                tape.snap(PlayRecord.Kind.KICKOFF, 35);
                tape.carrier(kicker);
                gameYardLine = returnPlay(gameYardLine, kicker, returner, specialTeams, true);

                gameDown = 1;
                gameYardsNeed = 10;
                gamePoss = !gamePoss;

                //Touchdown...
                if (gameYardLine >= 100) {
                    addPointsQuarter(6);
                    if (gamePoss) { // home possession
                        homeScore += 6;
                    } else {
                        awayScore += 6;
                    }
                    tdInfo = returner.team + " " + returner.position + " " + returner.name + " returns the kick " + yards(returnYards) + " for a TOUCHDOWN!";
                    returner.kTD++;
                    endKick(returner);
                    kickXP(defense, offense);
                    if (!playingOT) kickOff(defense, offense);
                    else resetForOT();
                } else {
                    if (gameYardLine <= 0) {
                        gameYardLine = touchback;
                        if (keepsFullLog())
                            gameEventLog.append("\n\nKick-off!\n").append(returner.team).append(" ").append(returner.name).append(" lets it go for a touchback.");
                    } else if (!kickReturned) {
                        if (keepsFullLog())
                            gameEventLog.append("\n\nKick-off!\n").append(returner.team).append(" ").append(returner.name).append(" calls for a fair catch; ball at the ").append(gameYardLine).append(" yard line.");
                    } else {
                        if (keepsFullLog())
                            gameEventLog.append("\n\nKick-off!\n").append(returner.team).append(" ").append(returner.name).append(" returns the kickoff to the ").append(gameYardLine).append(" yard line.");
                    }
                    endKick(returner);
                }
            }
        }
    }

    /** Whether the half or the game has run out. There used to be a kickoff after a touchdown at 0:00 of the half. */
    private boolean timeIsUp() {
        return gameTime <= 0 || !QT2 && gameTime <= 1800;
    }

    void freeKick(Team offense, Team defense) {
        if (timeIsUp()) {
            gameYardLine = 20;
            return;
        }
        quarterCheck();
        {
            PlayerReturner returner = selectReturner();
            int specialTeams = getSpecialTeamsD(offense);
            PlayerK kicker = kicker(offense);

            // Onside when trailing late (see wantsOnsideKick).
            if (kicker != null && wantsOnsideKick()) {
                // Yes, do onside
                boolean kickers = gamePoss;
                tape.snap(PlayRecord.Kind.ONSIDE_KICK, 20);
                tape.carrier(kicker);
                if (SimRandom.nextDouble() < onsideRecoveryChance(kicker.getRatKickFum())) {
                    //Success!
                    gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" K ").append(kicker.name).append(" successfully executes onside kick! ").append(offense.getAbbr()).append(" has possession!");
                    gameYardLine = 35;
                    gameDown = 1;
                    gameYardsNeed = 10;
                } else {
                    // Fail
                    gameEventLog.append(getEventLog()).append(offense.getAbbr()).append(" K ").append(kicker.name).append(" failed the onside kick and lost possession.");
                    gamePoss = !gamePoss;
                    gameYardLine = 65;
                    gameDown = 1;
                    gameYardsNeed = 10;
                }

                boolean kept = gamePoss == kickers;
                tape.end(kept ? PlayRecord.Result.RECOVERED : PlayRecord.Result.LOST, 35);
                gameTime -= 4 + 4 * SimRandom.nextDouble(); //Onside kicks are very fast, unless there's a weird fight for the ball. Chance to burn a lot of time, odds are you'll burn a little time.
            } else {
                gameYardLine = 80;
                tape.snap(PlayRecord.Kind.FREE_KICK, 20);
                tape.carrier(kicker);
                gameYardLine = returnPlay(gameYardLine, kicker, returner, specialTeams, true);

                gameDown = 1;
                gameYardsNeed = 10;
                gamePoss = !gamePoss;

                //Touchdown...
                if (gameYardLine >= 100) {
                    addPointsQuarter(6);
                    if (gamePoss) { // home possession
                        homeScore += 6;
                    } else {
                        awayScore += 6;
                    }
                    tdInfo = returner.team + " " + returner.position + " " + returner.name + " returns the kick " + yards(returnYards) + " for a TOUCHDOWN!";
                    returner.kTD++;
                    endKick(returner);
                    kickXP(defense, offense);
                    if (!playingOT) kickOff(defense, offense);
                    else resetForOT();
                } else {
                    if (gameYardLine <= 0) {
                        gameYardLine = touchback;
                        if (keepsFullLog())
                            gameEventLog.append("\n\nFree-Kick!\n").append(returner.team).append(" ").append(returner.name).append(" lets it go for a touchback.");
                    } else if (!kickReturned) {
                        if (keepsFullLog())
                            gameEventLog.append("\n\nFree-Kick!\n").append(returner.team).append(" ").append(returner.name).append(" calls for a fair catch; ball at the ").append(gameYardLine).append(" yard line.");
                    } else {
                        if (keepsFullLog())
                            gameEventLog.append("\n\nFree-Kick!\n").append(returner.team).append(" ").append(returner.name).append(" returns the free-kick to the ").append(gameYardLine).append(" yard line.");
                    }
                    endKick(returner);
                }
            }
        }
    }

    /**
     * Fourth down in overtime, where every 4th-down call that would punt lands
     * (the coach's PUNT crunch call included). A punt used to flip possession
     * without ending the series, so the other side got two possessions in the
     * period. College overtime has no punts: kick if in range, otherwise go for it.
     */
    private void overtimeFourthDown(Team offense, Team defense) {
        if (fgInRange(offense)) {
            fieldGoalAtt(offense, defense);
        } else if (SimRandom.nextDouble() < shortYardageRunChance(gameYardsNeed, offense.getPlaybookOffense())) {
            rushingPlay(offense, defense);
        } else {
            passingPlay(offense, defense);
        }
    }

    private void puntPlay(Team offense, Team defense) {
        if (playingOT) {
            overtimeFourthDown(offense, defense);
            return;
        }
        calls(offense).punts++;
        // Desperate fake punt: trailing by a score-and-a-half late, deep in own territory.
        boolean offenseTrailing = (offense == homeTeam) ? homeScore < awayScore : awayScore < homeScore;
        int deficit = offenseTrailing
                ? (offense == homeTeam ? awayScore - homeScore : homeScore - awayScore)
                : 0;
        if (!playingOT && offenseTrailing && deficit >= 9 && gameTime < 540
                && gameYardLine < 55 && SimRandom.nextDouble() < 0.08) {
            int gain = 2 + (int) (SimRandom.nextDouble() * 12);
            tape.snap(PlayRecord.Kind.FAKE_PUNT);
            tape.carrier(kicker(offense));
            gameYardLine += gain;
            int fakeSpot = gameYardLine;
            gameTime -= timePerPlay + timePerPlay * SimRandom.nextDouble();
            if (gain >= gameYardsNeed) {
                gameDown = 1;
                gameYardsNeed = 10;
                gameEventLog.append(getEventLog()).append("FAKE PUNT! ").append(offense.getAbbr())
                        .append(" catches the defense napping and picks up the first down!");
            } else {
                gameEventLog.append(getEventLog()).append("FAKE PUNT! ").append(offense.getAbbr())
                        .append(" is stuffed short of the marker! ").append(defense.getAbbr()).append(" takes over on downs.");
                gamePoss = !gamePoss;
                momentum.turnover(gamePoss);
                gameYardLine = 100 - gameYardLine;
                gameDown = 1;
                gameYardsNeed = 10;
            }
            tape.end(PlayRecord.Result.ADVANCED, fakeSpot);
            return;
        }

        tape.snap(PlayRecord.Kind.PUNT);
        tape.carrier(kicker(offense));

        // Rare blocked punt: the return team breaks through for great field position.
        if (SimRandom.nextDouble() < BLOCKED_PUNT_CHANCE) {
            gameEventLog.append(getEventLog()).append("BLOCKED PUNT! ").append(defense.getAbbr())
                    .append(" gets a hand on it!");
            gamePoss = !gamePoss;
            gameYardLine = Math.min(99, 100 - gameYardLine + (int) (SimRandom.nextDouble() * 12));
            tape.end(PlayRecord.Result.BLOCKED, 100 - gameYardLine);
            gameDown = 1;
            gameYardsNeed = 10;
            momentum.turnover(gamePoss);
            gameTime -= timePerPlay + timePerPlay * SimRandom.nextDouble();
            return;
        }

        PlayerReturner returner = selectReturner();
        int specialTeams = getSpecialTeamsD(offense);

        // returnPlay works from the receiving team's side of the field (as it does for
        // kickoffs, from their 65). Punts passed the punting team's own yard line, so
        // the receiver started near its 25 whether the punt came from the punting
        // team's 10 or from the opponent's 40.
        String puntFrom = offense.getAbbr() + " punts from the " + gameYardLine + " yard line. ";
        gameYardLine = returnPlay(100 - gameYardLine, kicker(offense), returner, specialTeams, false);
        gamePoss = !gamePoss;

        //Touchdown...
        if (gameYardLine >= 100) {
            addPointsQuarter(6);
            if (gamePoss) { // home possession
                homeScore += 6;
            } else {
                awayScore += 6;
            }
            tdInfo = returner.team + " " + returner.position + " " + returner.name + " returns the punt " + yards(returnYards) + " for a TOUCHDOWN!";
            returner.pTD++;
            endKick(returner);
            kickXP(defense, offense);
            if (!playingOT) kickOff(defense, offense);
            else resetForOT();
        } else {
            if (gameYardLine <= 0) {
                gameYardLine = PUNT_TOUCHBACK;
                if (keepsFullLog())
                    gameEventLog.append("\n\nPunt!\n").append(puntFrom).append(returner.team).append(" ").append(returner.name).append(" lets it go for a touchback.");
            } else if (!kickReturned) {
                if (keepsFullLog())
                    gameEventLog.append("\n\nPunt!\n").append(puntFrom).append("No return; ").append(returner.team).append(" ball at the ").append(gameYardLine).append(" yard line.");
            } else {
                if (keepsFullLog())
                    gameEventLog.append("\n\nPunt!\n").append(puntFrom).append(returner.team).append(" ").append(returner.name).append(" returns the punt to the ").append(gameYardLine).append(" yard line.");
            }
            endKick(returner);
        }

        gameDown = 1;
        gameYardsNeed = 10;
        // The clock stops when the ball changes hands (a punt used to run it 17-34 seconds).
        gameTime -= CHANGE_SECONDS + (int) (SimRandom.nextDouble() * 5);
    }

    /**
     * Records how a kick ended, once the receiving side has the ball at gameYardLine. The kick's
     * landing spot is where the return began: on a touchback or a fair catch, where the ball is dead.
     */
    private void endKick(PlayerReturner by) {
        int endSpot = 100 - gameYardLine;
        PlayRecord.Result result = kickReturned ? PlayRecord.Result.RETURNED
                : kickLanding < 0 ? PlayRecord.Result.TOUCHBACK : PlayRecord.Result.NOT_RETURNED;
        tape.airSpot(100 - kickLanding);
        if (kickReturned && by != null) tape.returner(returnerPlayer(by));
        if (gameYardLine >= 100) tape.touchdown(result, 0);
        else tape.end(result, endSpot);
    }

    /** The player behind a returner's stat line, or null for the stand-in a depleted roster sends out. */
    private Player returnerPlayer(PlayerReturner by) {
        Team t = by == homeKickReturner ? homeTeam : awayTeam;
        for (Player p : t.getAllPlayers()) {
            if (p.name.equals(by.name) && p.position.equals(by.position)) return p;
        }
        return null;
    }

    private PlayerReturner selectReturner() {
        if (gamePoss) return awayKickReturner;
        else return homeKickReturner;
    }

    /**
     * A kick and its return, from the receiving team's side of the field: startYards
     * is where the kick is made from in their terms (65 on a kickoff from the 35, 100
     * minus the line of scrimmage on a punt). Returns the receiving team's new yard
     * line: 0 or less is a touchback, 100 or more a touchback the other way (a TD).
     */
    private int returnPlay(int startYards, PlayerK kicker, PlayerReturner returner, int ST, boolean kickoff) {
        returnYards = 0;
        kickReturned = false;
        kickLanding = -4;

        // Missing kicker — treat as a touchback rather than crashing.
        if (kicker == null) {
            return -4;
        }

        int landing;
        if (kickoff) {
            // An average leg reaches 58-78 yards from the 35, so about half go deep
            // enough for a touchback (FBS: about half of kickoffs). The old 42-66
            // yards almost never reached the end zone (~5% touchbacks).
            landing = startYards - kickoffDistance(kicker.getRatKickPow());
            kickLanding = landing;
            if (landing < -3) return landing;
            if (returner == null) return -4;
            if (landing <= 10 && SimRandom.nextDouble() < KICKOFF_FAIR_CATCH) {
                // Fair catch inside the 25 is spotted at the 25.
                return touchback;
            }
        } else {
            landing = startYards - puntDistance(kicker.getRatKickPow());
            kickLanding = landing;
            if (landing < 0) {
                // Out-kicks the field. From plus territory the punter aims short and the
                // coverage downs it inside the 15 more often than not.
                if (startYards <= 60 && SimRandom.nextDouble() < PUNT_PIN_CHANCE) {
                    kickLanding = 4 + (int) (SimRandom.nextDouble() * 12);
                    return kickLanding;
                }
                return -4;
            }
            if (returner == null) return landing;
            if (landing < 10 || SimRandom.nextDouble() > PUNT_RETURN_CHANCE) {
                // Fair catch, downed or out of bounds: no return (about 6 punts in 10).
                return landing;
            }
        }

        kickReturned = true;
        int ret = (int) (returner.ratSpeed * SimRandom.nextDouble());
        int def = (int) (ST * SimRandom.nextDouble()) + (kickoff ? KICK_COVERAGE_EDGE : 0);
        if (ret > def + 80) {
            returnYards = 100 - landing;
        } else if (kickoff) {
            // Most kickoff returns run 15-30 yards. The old curve gave 1-10 yards whenever
            // the coverage won the roll (about 4 returns in 10).
            if (ret > def + 50) returnYards = (int) (SimRandom.nextDouble() * 40) + 30;
            else returnYards = Math.max(2, KICK_RETURN_BASE + (int) (SimRandom.nextDouble() * 10) + (ret - def) / 4);
        } else {
            // Punt returns are short: the coverage arrives with the ball.
            if (def >= ret) returnYards = (int) (SimRandom.nextDouble() * 4);
            else if (ret > def + 50) returnYards = (int) (SimRandom.nextDouble() * 30) + 15;
            else returnYards = (ret - def) / 3;
        }
        returnYards = Math.min(returnYards, 100 - landing);

        if (kickoff) {
            // The clock runs only while the ball is brought back: a touchback takes no time. Every
            // kickoff used to cost up to 17 seconds.
            gameTime -= 3 + returnYards / 7;
            returner.kYards += returnYards;
            returner.kReturns++;
        } else {
            returner.pYards += returnYards;
            returner.pReturns++;
        }
        return landing + returnYards;
    }

    /**
     * Punt distance: 34-53 yards for an 85-power leg (FBS gross ~43), a yard more per 2
     * points of power. It was power minus 25-44, so the average punter kicked ~50 yards
     * and a 95 kicked ~60.
     */
    static int puntDistance(int power) {
        // Even the worst leg kicks it forward.
        return Math.max(12, 34 + (power - 85) / 2 + (int) (SimRandom.nextDouble() * 20));
    }

    /** Kickoff distance: 58-78 yards for an 80-power leg, a yard more per 4 points of power. */
    static int kickoffDistance(int power) {
        return 58 + (power - 80) / 4 + (int) (SimRandom.nextDouble() * 20);
    }

    /**
     * Second-half two-point chart, from the scoring team's side after the
     * touchdown and before the try. Going for two when it changes how many
     * scores the game is: up 1 (a field goal can't tie), up 5 (a TD and XP
     * can't beat you), up 12 (two TDs and XPs only tie), down 2 (tie), down 5
     * (field goal ties), down 10 (one score), and in the fourth quarter down 8 or,
     * inside eight minutes, down 4. It used to fire only when down
     * exactly 2 inside five minutes, so regulation two-point tries never
     * happened (FBS sees ~0.4 a game).
     */
    boolean wantsTwoPoint() {
        if (gameTime > 1800) return false; // second half: chart coaches start in the third quarter
        int margin = gamePoss ? homeScore - awayScore : awayScore - homeScore;
        switch (margin) {
            case 1: case 5: case 12:
            case -2: case -5: case -10:
                return true;
            // Down 14 before the touchdown: a make means the next one wins it, a miss can be made
            // good on the next try.
            case -8:
                return gameTime <= 900;
            // A field goal then wins it instead of tying it.
            case -4:
                return gameTime <= 480;
            default:
                return false;
        }
    }

    /**
     * Whether the kicking team tries an onside kick: down one score (1-8) in
     * the last three minutes, or down two scores (9-16) in the last five,
     * when it needs the ball back twice. Was one-score-only, so teams down
     * two touchdowns late kicked deep and lost.
     */
    boolean wantsOnsideKick() {
        if (playingOT) return false;
        int deficit = gamePoss ? awayScore - homeScore : homeScore - awayScore;
        if (deficit >= 1 && deficit <= 8) return gameTime < 180;
        if (deficit >= 9 && deficit <= 16) return gameTime < 300;
        return false;
    }

    /**
     * Onside recovery: ~12% for a kicker with 80 form (FBS ~11% when the return team
     * expects it), 8-14% for most kickers. It was 25-33%.
     */
    static double onsideRecoveryChance(int form) {
        return Math.max(0.03, Math.min(0.20, 0.06 + 0.12 * (form - 60) / 40.0));
    }

    //STATISTICS MANAGEMENT

    private String recordRushAttempt(Team offense, PlayerQB selQB, PlayerRB selRB, PlayerDL selDL, PlayerLB selLB, PlayerCB selCB, PlayerS selS, int yardsGain, boolean gotTD) {
        return statRecorder.recordRushAttempt(offense, selQB, selRB, selDL, selLB, selCB, selS, yardsGain, gotTD);
    }

    private String recordRushFumble(Team offense, PlayerQB selQB, PlayerRB selRB, PlayerDL selDL, PlayerLB selLB, PlayerCB selCB, PlayerS selS) {
        return statRecorder.recordRushFumble(offense, selQB, selRB, selDL, selLB, selCB, selS);
    }

    private void recordPassingTD(Team offense, PlayerQB selQB, PlayerRB selRB, PlayerWR selWR, PlayerTE selTE, int yardsGain, String pos) {
        statRecorder.recordPassingTD(offense, selQB, selRB, selWR, selTE, yardsGain, pos);
    }

    private String recordPassCompletion(Team offense, PlayerQB selQB, PlayerRB selRB, PlayerWR selWR, PlayerTE selTE, PlayerLB selLB, PlayerCB selCB, PlayerS selS, int yardsGain, String pos, boolean gotTD) {
        return statRecorder.recordPassCompletion(offense, selQB, selRB, selWR, selTE, selLB, selCB, selS, yardsGain, pos, gotTD);
    }

    private void recordPassAttempt(PlayerQB selQB, PlayerRB selRB, PlayerWR selWR, PlayerTE selTE, PlayerLB selLB, PlayerCB selCB, String pos) {
        statRecorder.recordPassAttempt(selQB, selRB, selWR, selTE, selLB, selCB, pos);
    }

    private void recordDrop(PlayerRB selRB, PlayerTE selTE, PlayerWR selWR, PlayerCB selCB, PlayerLB selLB, String pos) {
        statRecorder.recordDrop(selRB, selTE, selWR, selCB, selLB, pos);
    }

    private void recordDefendedCB(PlayerWR selWR, PlayerCB selCB, PlayerS selS) {
        statRecorder.recordDefendedCB(selWR, selCB, selS);
    }

    private void recordDefendedLB(PlayerTE selTE, PlayerLB selLB, PlayerS selS) {
        statRecorder.recordDefendedLB(selTE, selLB, selS);
    }

    private void recordDefendedLB2(PlayerRB selRB, PlayerLB selLB) {
        statRecorder.recordDefendedLB2(selRB, selLB);
    }

    private void recordInterception(Team offense, PlayerQB selQB, PlayerDL selDL, PlayerLB selLB, PlayerCB selCB, PlayerS selS, String position) {
        Player interceptor = statRecorder.recordInterception(offense, selQB, selDL, selLB, selCB, selS, position);
        // Rule-engine state change (kept out of the stat recorder). The defense made
        // the pick: it used to be credited to the offense, before possession flipped.
        momentum.turnover(!gamePoss);
        tape.defender(interceptor);
        gameTime -= timePerPlay * SimRandom.nextDouble();
        if (playingOT) {
            tape.end(PlayRecord.Result.INTERCEPTED, gameYardLine);
            resetForOT();
            return;
        }
        // The pick is made downfield and run back. Picks used to be spotted at the
        // line of scrimmage with no return, so the defense never scored.
        int depth = heave ? 98 - gameYardLine + (int) (SimRandom.nextDouble() * 8) : 5 + (int) (SimRandom.nextDouble() * 15);
        boolean inEndZone = gameYardLine + depth >= 100;
        int pickedAt = Math.min(99, gameYardLine + depth);
        tape.airSpot(gameYardLine + depth);
        int returnYards = interceptionReturnYards(returnSpeed(interceptor));
        gameDown = 1;
        gameYardsNeed = 10;
        gamePoss = !gamePoss;
        gameYardLine = 100 - pickedAt + returnYards;
        if (inEndZone && gameYardLine < 20) {
            // Picked in the end zone and not brought out past the 20: a touchback.
            gameYardLine = 20;
            returnYards = 0;
        }
        if (gameYardLine >= 100) {
            returnYards -= gameYardLine - 100;
            Team defense = offense == homeTeam ? awayTeam : homeTeam;
            addPointsQuarter(6);
            if (gamePoss) {
                homeScore += 6;
            } else {
                awayScore += 6;
            }
            tdInfo = defense.getAbbr() + " " + interceptor.position + " " + interceptor.name + " returned the interception "
                    + returnYards + " yards for a TOUCHDOWN!";
            tape.touchdown(PlayRecord.Result.INTERCEPTED, 0);
            kickXP(defense, offense);
            kickOff(defense, offense);
            return;
        }
        if (returnYards > 0) {
            gameEventLog.append(" Returned ").append(yards(returnYards)).append(".");
        }
        tape.end(PlayRecord.Result.INTERCEPTED, 100 - gameYardLine);
    }

    private void recordSack(Team offense, Team defense, PlayerQB selQB, PlayerDL selDL, PlayerLB selLB, PlayerCB selCB, PlayerS selS) {
        GameStatRecorder.SackResult sack = statRecorder.recordSack(offense, defense, selQB, selDL, selLB, selCB, selS);
        Player by = credited(sack.defender(), selDL, selLB, selCB, selS);
        boolean loose = gameYardLine > sack.loss() && SimRandom.nextDouble() < STRIP_SACK * weather.fumbleMultiplier();
        if (loose) statRecorder.recordStripSack(offense, selQB, by);
        // Rule-engine state change (kept out of the stat recorder)
        gameDown++;
        gameYardsNeed += sack.loss();
        gameYardLine -= sack.loss();
        tape.defender(by);
        if (gameYardLine <= 0) {
            gameTime -= 10 * SimRandom.nextDouble();
            awardSafety(offense.getAbbr() + " QB " + selQB.name, sack.defender());
            return;
        }
        if (loose) {
            tape.carrier(selQB);
            gameTime -= CHANGE_SECONDS;
            lostFumble(offense, defense, by);
            return;
        }
        tape.end(PlayRecord.Result.SACKED, gameYardLine);
        gameTime -= timePerPlay + timePerPlay * SimRandom.nextDouble();
    }

    /** The one of these the stat book credited, as "LB Name". */
    private static Player credited(String name, Player... players) {
        for (Player p : players) if (p != null && name.equals(p.position + " " + p.name)) return p;
        return null;
    }

    /**
     * The defense has the ball after a fumble at the spot. It usually falls on it, sometimes runs it back and
     * now and then scores (fumbles used to be dead where they were dropped).
     */
    private void lostFumble(Team offense, Team defense, Player by) {
        tape.defender(by);
        int spot = gameYardLine;
        tape.lostSpot(spot);
        momentum.turnover(!gamePoss);
        if (playingOT) {
            tape.end(PlayRecord.Result.FUMBLED, spot);
            resetForOT();
            return;
        }
        int back = by == null ? 0 : fumbleReturnYards(returnSpeed(by));
        gamePoss = !gamePoss;
        gameDown = 1;
        gameYardsNeed = 10;
        gameYardLine = 100 - spot + back;
        if (gameYardLine < 100) {
            if (back > 0) gameEventLog.append(" Returned ").append(yards(back)).append(".");
            tape.end(PlayRecord.Result.FUMBLED, 100 - gameYardLine);
            gameTime -= back / 8;
            return;
        }
        addPointsQuarter(6);
        if (gamePoss) homeScore += 6;
        else awayScore += 6;
        tdInfo = defense.getAbbr() + " " + by.position + " " + by.name + " returned the fumble " + yards(spot) + " for a TOUCHDOWN!";
        tape.touchdown(PlayRecord.Result.FUMBLED, 0);
        gameTime -= spot / 8;
        kickXP(defense, offense);
        kickOff(defense, offense);
    }

    /** Six fumbles in ten are fallen on, three are run back a little and one breaks loose. */
    static int fumbleReturnYards(int speed) {
        double roll = SimRandom.nextDouble();
        if (roll < 0.6) return 0;
        return roll < 0.9 ? 1 + (int) (SimRandom.nextDouble() * 12) : openFieldYards(speed);
    }

    private String recordRecFumble(Team offense, PlayerRB selRB, PlayerWR selWR, PlayerTE selTE, PlayerDL selDL, PlayerLB selLB, PlayerCB selCB, PlayerS selS, String pos) {
        return statRecorder.recordRecFumble(offense, selRB, selWR, selTE, selDL, selLB, selCB, selS, pos);
    }

    /**
     * Rivalry trophy bookkeeping: winner takes/retains the trophy, all-time
     * rivalry wins tick up, and the result becomes league news.
     */
    private void processRivalryResult() {
        if (!rivalryGame) {
            return;
        }
        League league = homeTeam.league;
        if (league == null) {
            return;
        }
        String trophy = !homeTeam.getRivalryTrophyName().isEmpty()
                ? homeTeam.getRivalryTrophyName() : "the rivalry trophy";
        int week = league.currentWeek + 1;

        if (homeScore == awayScore) {
            league.addNewsStory(week, "RIVALRY WEEK>" + homeTeam.getName() + " and " + awayTeam.getName()
                    + " played to a " + homeScore + "-" + awayScore + " draw. " + trophy + " is shared for another year.");
            league.addNewsHeadline(trophy + " shared after a " + homeTeam.getAbbr() + "-" + awayTeam.getAbbr() + " tie.");
            return;
        }

        Team winner = homeScore > awayScore ? homeTeam : awayTeam;
        Team loser = winner == homeTeam ? awayTeam : homeTeam;
        boolean retained = winner.holdsRivalryTrophy();
        winner.setRivalryWins(winner.getRivalryWins() + 1);
        winner.setHoldsRivalryTrophy(true);
        loser.setHoldsRivalryTrophy(false);

        league.addNewsStory(week, "RIVALRY WEEK>" + winner.getName() + (retained ? " retained " : " claimed ")
                + trophy + " with a " + Math.max(homeScore, awayScore) + "-" + Math.min(homeScore, awayScore)
                + " win over " + loser.getName() + ". " + winner.getName() + " now leads their trophy case with "
                + winner.getRivalryWins() + " rivalry win" + (winner.getRivalryWins() == 1 ? "" : "s") + ".");
        league.addNewsHeadline(winner.getName() + (retained ? " retains " : " claims ") + trophy + "!");
    }

    /**
     * Two points for the defense; the offense free-kicks. The points now reach the
     * defense's quarter-by-quarter line (they used to be missing from it), and the
     * log names the player actually tackled rather than the starting QB.
     */
    private void awardSafety(String ballCarrier, String defender) {
        gamePoss = !gamePoss;
        addPointsQuarter(2);
        gamePoss = !gamePoss;
        Team scoring = gamePoss ? awayTeam : homeTeam;
        if (gamePoss) {
            awayScore += 2;
        } else {
            homeScore += 2;
        }
        gameEventLog.append(getEventLogScoring()).append("SAFETY!\n").append(ballCarrier)
                .append(" was tackled in the end zone").append(defender.isEmpty() ? "" : " by " + defender)
                .append(" for a safety. ").append(scoring.getAbbr()).append(" gets the ball.");
        tape.end(PlayRecord.Result.SAFETY, gameYardLine);
        if (playingOT) {
            // No free kick in overtime (the clock reads -1, so freeKick did nothing and
            // the offense snapped again from its own end zone): the possession is over.
            resetForOT();
            return;
        }
        if (gamePoss) {
            freeKick(homeTeam, awayTeam);
        } else {
            freeKick(awayTeam, homeTeam);
        }
    }

    private static String receiverName(String pos, PlayerRB rb, PlayerWR wr, PlayerTE te) {
        return pos.equals("WR") ? wr.name : pos.equals("TE") ? te.name : rb.name;
    }

    void recordReturnStats() {
        statRecorder.recordReturnStats();
    }

    //CLOCK AND HEALTH MANAGEMENT

    private void addPointsQuarter(int points) {
        if (points == 6) touchdownPeriod = playPeriod();
        addPointsIn(playPeriod(), points);
    }

    /** Points for the try after a touchdown, counted in the touchdown's quarter (it used to slip into the next one). */
    private void addTryPoints(int points) {
        addPointsIn(touchdownPeriod, points);
    }

    /** By quarter, not by the clock: a score on a play that ran past 0:00 belongs to the quarter it began in. */
    private void addPointsIn(int period, int points) {
        momentum.score(gamePoss, points);
        (gamePoss ? homeQScore : awayQScore)[Math.min(9, period - 1)] += points;
    }

    void resetForOT() {
        if (bottomOT && homeScore == awayScore) {
            //Add some gameFatigue points
            List<Player> allHomePlayers = homeTeam.getAllPlayers();
            List<Player> allAwayPlayers = awayTeam.getAllPlayers();
            for (int i = 0; i < allHomePlayers.size(); ++i) {
                allHomePlayers.get(i).gameFatigue += 50;
                if (allHomePlayers.get(i).gameFatigue > 100)
                    allHomePlayers.get(i).gameFatigue = 100;
            }
            for (int i = 0; i < allAwayPlayers.size(); ++i) {
                allAwayPlayers.get(i).gameFatigue += 50;
                if (allAwayPlayers.get(i).gameFatigue > 100)
                    allAwayPlayers.get(i).gameFatigue = 100;
            }

            gameYardLine = 75;
            gameYardsNeed = 10;
            gameDown = 1;
            numOT++;
            gamePoss = (numOT % 2) == 0;
            gameTime = -1;
            bottomOT = false;
            //runPlay( awayTeam, homeTeam );
        } else if (!bottomOT) {
            gamePoss = !gamePoss;
            gameYardLine = 75;
            gameYardsNeed = 10;
            gameDown = 1;
            gameTime = -1;
            bottomOT = true;
            //runPlay( homeTeam, awayTeam );
        } else {
            // game is not tied after both teams had their chance
            playingOT = false;
        }
    }

    /** Clock of the latest play-by-play stamp; refunds never rewind past it. */
    private int lastLoggedClock = Integer.MAX_VALUE;

    /** The clock as the play-by-play would print it, without marking it as printed. */
    String peekClock() {
        int logged = lastLoggedClock;
        String clock = convGameTime();
        lastLoggedClock = logged;
        return clock;
    }

    /** The quarter a snap now would belong to; 5 is the first overtime. */
    int playPeriod() {
        if (playingOT) return 4 + numOT;
        return !QT1 ? 1 : !QT2 ? 2 : !QT3 ? 3 : 4;
    }

    private String convGameTime() {
        lastLoggedClock = gameTime;
        if (!playingOT) {
            // A play that runs past the end of a quarter still belongs to it:
            // stamp it 0:00 of that quarter until quarterCheck starts the next
            // one (lines used to read "14:55 Q2" for the last play of Q1, then
            // the clock jumped back up to 15:00).
            int endedQuarter = 0;
            if (!QT1 && gameTime <= 2700) endedQuarter = 1;
            else if (QT1 && !QT2 && gameTime <= 1800) endedQuarter = 2;
            else if (QT2 && !QT3 && gameTime <= 900) endedQuarter = 3;
            if (endedQuarter > 0) return "0:00 Q" + endedQuarter;
            int qNum = (3600 - gameTime) / 900 + 1;
            int minTime;
            int secTime;
            String secStr;
            if (gameTime <= 0 && numOT <= 0) { // Prevent Q5 1X:XX from displaying in the game log
                return "0:00 Q4";
            } else {
                minTime = (gameTime - 900 * (4 - qNum)) / 60;
                secTime = (gameTime - 900 * (4 - qNum)) - 60 * minTime;
                if (secTime < 10) secStr = "0" + secTime;
                else secStr = "" + secTime;
                return minTime + ":" + secStr + " Q" + qNum;
            }
        } else {
            if (!bottomOT) {
                return "TOP OT" + numOT;
            } else {
                return "BOT OT" + numOT;
            }
        }
    }

    /**
     * Timeouts the staffs call to stop a running clock after a snap where the
     * offense kept the ball (a run or a catch in bounds): in the last 3:00 the
     * defense calls them when it trails by 1-16 and needs the ball back, in the
     * last 2:00 the trailing offense calls them in its drive, and in the last
     * minute of the first half an offense past its own 45 calls them to get a
     * try at points. The runoff past 10 seconds (the snap itself) comes back.
     * Timeouts used to go unused except to ice kickers.
     */
    void clockTimeout(Team offense, boolean possBefore, int clockBefore) {
        if (playingOT || gamePoss != possBefore || (offense == homeTeam) != gamePoss) return;
        int runoff = clockBefore - gameTime;
        if (runoff <= 20) return;
        // Also when the clock would have run out: teams used to end a half with timeouts in hand.
        boolean endOfHalf = clockBefore <= 1860 && clockBefore > 1810;
        boolean endOfGame = clockBefore <= 180 && clockBefore > 10;
        if (!endOfHalf && !endOfGame) return;
        Team defense = offense == homeTeam ? awayTeam : homeTeam;
        int margin = offense == homeTeam ? homeScore - awayScore : awayScore - homeScore;
        Team caller = null;
        if (endOfGame) {
            if (margin < 0 && clockBefore <= 120 && timeoutsLeft(offense) > 0) caller = offense;
            else if (margin > 0 && margin <= 16 && timeoutsLeft(defense) > 0) caller = defense;
        } else if (gameYardLine >= 45 && timeoutsLeft(offense) > 0) {
            caller = offense;
        }
        if (caller == null) return;
        // Never rewind past a time already printed in the log (an injury line
        // stamped after the snap made the play-by-play clock run backwards).
        gameTime = Math.max(gameTime, Math.min(clockBefore - 10, lastLoggedClock));
        spendTimeout(caller);
    }

    /**
     * The no-huddle offense. A team that is a score or two behind in the last four minutes, or level with the ball
     * across its 40 in the last two, snaps again 14-18 seconds after a play that leaves the clock
     * running, sooner after a first down (the clock stops for those in the last two minutes). So does anyone
     * past his own 25 in the last two minutes before halftime. A team two scores behind in the rest of the
     * fourth quarter saves less. A failed fourth down stops the clock. Every offense used to burn 17-34 seconds a snap right to the end.
     */
    void hurry(Team offense, boolean possBefore, int clockBefore) {
        if (playingOT || gamePoss != possBefore || (offense == homeTeam) != gamePoss) return;
        if (sheet != null && sheet.controls(offense) && sheet.tempo() == CallSheet.Tempo.SLOW) return;
        int runoff = clockBefore - gameTime;
        if (runoff <= timePerPlay) return;
        int margin = offense == homeTeam ? homeScore - awayScore : awayScore - homeScore;
        boolean drill = clockBefore > 1800 && clockBefore <= 1920 && gameYardLine >= 25
                || clockBefore <= 240 && margin < 0 && margin >= -16
                || clockBefore <= 120 && margin == 0 && gameYardLine >= 40;
        int takes;
        if (gameDown > 4) takes = 8;
        else if (drill) takes = gameDown == 1 ? 10 : 14;
        else if (clockBefore <= 900 && margin <= -9) takes = 19;
        else return;
        takes += (int) (SimRandom.nextDouble() * 5);
        if (takes < runoff) gameTime = Math.max(gameTime, Math.min(clockBefore - takes, lastLoggedClock));
    }

    // What the coached team's second-half approach changes. Attack: more passes and deep shots,
    // no huddle, more picks. Ball control: more runs, the play clock run down, fewer turnovers.
    // Attack helps a team that is behind and costs one that leads; ball control the reverse.
    static final double ATTACK_PASS_LEAN = 0.35;
    static final double ATTACK_BREAKAWAY = 0.03;
    static final double ATTACK_PICKS = 1.2;
    static final double CONTROL_RUN_LEAN = 0.35;
    static final double CONTROL_TURNOVERS = 0.8;
    /** Seconds either approach moves a snap that leaves the clock running. */
    static final int APPROACH_SECONDS = 7;

    private boolean attacking(Team offense) {
        return approach == GameCoachPlan.HalftimeFocus.AGGRESSIVE && offense == coachedTeam && !playingOT;
    }

    private boolean controlling(Team offense) {
        return approach == GameCoachPlan.HalftimeFocus.CONSERVATIVE && offense == coachedTeam && !playingOT;
    }

    /** The clock between snaps of a drive: an attacking team hurries, a controlling one waits. */
    private void approachTempo(Team offense, boolean possBefore, int clockBefore) {
        CallSheet.Tempo tempo = sheet != null && sheet.controls(offense) && !playingOT ? sheet.tempo() : CallSheet.Tempo.NORMAL;
        boolean attack = attacking(offense) || tempo == CallSheet.Tempo.HURRY;
        if (!attack && !controlling(offense) && tempo != CallSheet.Tempo.SLOW) return;
        if (gamePoss != possBefore || (offense == homeTeam) != gamePoss || clockBefore - gameTime <= timePerPlay) return;
        if (!attack) gameTime -= APPROACH_SECONDS;
        else gameTime = Math.max(gameTime, Math.min(gameTime + APPROACH_SECONDS, lastLoggedClock));
    }

    int timeoutsLeft(Team t) {
        return t == homeTeam ? homeTimeouts : awayTimeouts;
    }

    /**
     * Victory formation: the leading offense in the last 2:00 kneels when the
     * kneels it has left (one per down before fourth) run out the clock, each
     * burning about 40 seconds once the defense has no timeouts to stop it.
     * Leaders used to keep running plays (and fumbling) until 0:20.
     */
    boolean canKneelOut(Team offense) {
        if (playingOT || gameDown >= 4 || gameTime > 120 || gameYardLine <= 5) return false;
        int margin = offense == homeTeam ? homeScore - awayScore : awayScore - homeScore;
        if (margin <= 0) return false;
        Team defense = offense == homeTeam ? awayTeam : homeTeam;
        int kneels = 4 - gameDown;
        return (kneels - timeoutsLeft(defense)) * KNEEL_RUNOFF >= gameTime;
    }

    /** Seconds a kneel takes off the clock when the defense cannot stop it (snap + play clock). */
    static final int KNEEL_RUNOFF = 40;

    private void quarterCheck() {
        if (gameTime <= 2700 && !QT1) {
            QT1 = true;
            //Set Player Fatigue +50
            recoup(true, 1);
            gameTime = 2700;
            gameEventLog.append("\n\n-- 2nd QUARTER --");

        } else if (gameTime <= 1800 && !QT2) {
            QT2 = true;
            //Set Player Fatigue to 100
            recoup(true, 2);
            gameTime = 1800;
            gameEventLog.append("\n\n-- 3rd QUARTER --");

            // Fresh set of timeouts for both sides.
            homeTimeouts = 3;
            awayTimeouts = 3;

            // Halftime adjustments: trailing tactical staffs roll for a second-half edge.
            homeHalfAdjustment = rollHalftimeAdjustment(homeTeam, homeScore, awayScore);
            awayHalfAdjustment = rollHalftimeAdjustment(awayTeam, awayScore, homeScore);

            // Interactive coaching: halftime locker-room decision.
            if (coachListener != null && coachedTeam != null) {
                GameCoachPlan plan = coachListener.decide(this, GameCoachListener.Checkpoint.HALFTIME);
                if (plan != null) {
                    if (plan.offScheme >= 0 && plan.offScheme <= 5) {
                        coachedTeam.setPlaybookOffNum(plan.offScheme);
                        gameEventLog.append("\n").append(coachedTeam.getAbbr()).append(" switches offensive schemes at the half.");
                    }
                    if (plan.defScheme >= 0 && plan.defScheme <= 4) {
                        coachedTeam.setPlaybookDefNum(plan.defScheme);
                        gameEventLog.append("\n").append(coachedTeam.getAbbr()).append(" switches defensive schemes at the half.");
                    }
                    approach = plan.halftimeFocus;
                    if (approach == GameCoachPlan.HalftimeFocus.AGGRESSIVE) {
                        gameEventLog.append("\n").append(coachedTeam.getAbbr()).append(" coaches challenge their squad to attack in the second half.");
                    } else if (approach == GameCoachPlan.HalftimeFocus.CONSERVATIVE) {
                        gameEventLog.append("\n").append(coachedTeam.getAbbr()).append(" coaches preach ball control for the second half.");
                    }
                }
            }

            coachingStrategyAdjustments();

            // The team that did not receive the opening kickoff receives this one.
            if (homeReceivesOpening) {
                gamePoss = true;
                kickOff(homeTeam, awayTeam);
            } else {
                gamePoss = false;
                kickOff(awayTeam, homeTeam);
            }

        } else if (gameTime <= 900 && !QT3) {
            QT3 = true;
            //Set Player Fatigue +50
            recoup(true, 3);
            gameTime = 900;
            gameEventLog.append("\n\n-- 4th QUARTER --");

            // The trailing team used to take a timeout at the quarter turn, when the
            // clock is already stopped: it saved nothing and left one fewer for
            // the last two minutes. Timeouts are now spent by clockTimeout.
            twoMinuteWarned = true;

            // Interactive coaching: crunch-time decision (fourth downs).
            if (coachListener != null && coachedTeam != null) {
                GameCoachPlan plan = coachListener.decide(this, GameCoachListener.Checkpoint.CRUNCH_TIME);
                if (plan != null) {
                    crunchFourthDownCall = plan.crunchFourthDownCall;
                    crunchActive = true;
                    if (crunchFourthDownCall != GameCoachPlan.FourthDownCall.AUTO) {
                        gameEventLog.append("\n").append(coachedTeam.getAbbr()).append(" coaches signal their fourth-down intent: ")
                                .append(crunchFourthDownCall.name().replace('_', ' ').toLowerCase(java.util.Locale.ROOT)).append('.');
                    }
                }
            }
        }

    }

    private void recoup(boolean endQT, int qt) {
        int gain = fatigueGain;
        if (endQT && qt != 2) gain = (int)(SimRandom.nextDouble() * 35) + 15;
        if (endQT && qt == 2) gain = 50;
        recoupPlayers(homeTeam, gain);
        recoupPlayers(awayTeam, gain);
    }

    /**
     * Fatigue recovery for the whole depth chart, not just the starters: a backup
     * who came in for a tired starter and then went back to the bench used to stay
     * winded all game, and so did any starter who had been subbed out. Players on
     * the field drain on every snap (see the play methods) while recovering at the
     * same rate as everyone else, so the bench now catches its breath.
     */
    private static void recoupPlayers(Team team, int gain) {
        if (team == null) {
            return;
        }
        // Runs every snap for both full depth charts: read the lists directly
        // (no wrapper per call) and skip players already fully rested, which
        // recoupOne would leave at 100 anyway.
        recoupAll(team.teamRBs, gain);
        recoupAll(team.teamWRs, gain);
        recoupAll(team.teamTEs, gain);
        recoupAll(team.teamOLs, gain);
        recoupAll(team.teamDLs, gain);
        recoupAll(team.teamLBs, gain);
        recoupAll(team.teamCBs, gain);
        recoupAll(team.teamSs, gain);
    }

    private static void recoupAll(List<? extends Player> depth, int gain) {
        if (depth == null) {
            return;
        }
        for (int i = 0, n = depth.size(); i < n; i++) {
            Player p = depth.get(i);
            if (p != null && p.gameFatigue < 100) {
                recoupOne(p, gain);
            }
        }
    }

    private static void recoupOne(Player p, int gain) {
        if (p == null) {
            return;
        }
        p.gameFatigue += gain;
        if (p.gameFatigue > 100) {
            p.gameFatigue = 100;
        }
    }

    /** Who gets hurt on this snap: see {@link Injuries}. */
    private void checkInjuries(Team offense, Team defense) {
        boolean bench = benchStarters();
        checkInjury(offense, true, bench);
        checkInjury(defense, false, bench);
    }

    private void checkInjury(Team t, boolean offense, boolean bench) {
        Player knocked = Injuries.rollKnock(t, offense, bench);
        if (knocked != null && knocked.gameFatigue < 50) {
            knocked.gameFatigue = -(int) (SimRandom.nextDouble() * 100);
            if (keepsFullLog()) {
                logInjury("Minor Injury!", t, knocked, " will miss a few snaps with a minor injury.");
            }
        }

        Player p = Injuries.rollInjury(t, offense, bench);
        if (p == null) return;
        if (Injuries.isPlayingHurt(p)) {
            Injuries.makeWorse(p);
        } else {
            p.injury = new Injury(p);
            t.addPlayerInjured(p);
        }
        logInjury("MAJOR INJURY!", t, p, " is out of the game with an injury.");

        if (awayKickReturner != null && awayKickReturner.name.equals(p.name)) {
            getReturner(awayTeam);
        } else if (homeKickReturner != null && homeKickReturner.name.equals(p.name)) {
            getReturner(homeTeam);
        }
    }

    private void logInjury(String heading, Team t, Player p, String what) {
        gameEventLog.append(getEventLog()).append(heading).append("\n").append(t.getAbbr()).append(" ")
                .append(p.position).append(" ").append(p.name).append(what);
    }


    //PREVIEW & BOXSCORE

    private void gameStatistics() {
        getBoxScore().buildStatistics();
    }


    /**
     * Returns the full play-by-play event log for this game.
     * The log is built incrementally during simulation and contains
     * scoring plays, turnovers, injuries, and other key events.
     *
     * @return formatted play-by-play text, or a placeholder if the game
     *         has not been played yet
     */
    public String getPlayByPlayLog() {
        return getBoxScore().getPlayByPlayLog();
    }

    private void addNewsStory() {
        newsService.addNewsStory();
    }

    String getEventLogScoring() {
        return "\n\n[ " + homeTeam.getAbbr() + " " + homeScore + " - " + awayScore + " " + awayTeam.getAbbr() + " ]\n\t" + convGameTime() + " ";
    }

    String getEventLog() {
        String possStr;
        if (gamePoss) possStr = homeTeam.getAbbr();
        else possStr = awayTeam.getAbbr();
        String yardsNeedAdj = "" + gameYardsNeed;
        if (gameYardLine + gameYardsNeed >= 100) yardsNeedAdj = "Goal";
        int gameDownAdj;
        if (gameDown > 4) {
            gameDownAdj = 4;
        } else {
            gameDownAdj = gameDown;
        }
        return "\n\n" + convGameTime() + " " + possStr + " " + gameDownAdj + " and " + yardsNeedAdj + " at " + gameYardLinePlay + " yard line." + "\n";
    }

    private String getEventLogScore() {
        String possStr;
        return "\n\n" + homeTeam.getAbbr() + " " + homeScore + " - " + awayScore + " " + awayTeam.getAbbr();
    }

    private int getPassYards(boolean ha) {
        //ha = home/away, false for home, true for away
        int yards = 0;
        if (!ha) {
            for (int i = 0; i < homeTeam.getTeamQBs().size(); ++i) {
                yards += homeTeam.getQB(i).gamePassYards;
            }
            return yards;
        } else {
            for (int i = 0; i < awayTeam.getTeamQBs().size(); ++i) {
                yards += awayTeam.getQB(i).gamePassYards;
            }
            return yards;
        }
    }

    private int getRushYards(boolean ha) {
        //ha = home/away, false for home, true for away
        int yards = 0;
        if (!ha) {
            for (int i = 0; i < homeTeam.getTeamRBs().size(); ++i) {
                yards += homeTeam.getRB(i).gameRushYards;
            }
            for (int i = 0; i < homeTeam.getTeamQBs().size(); ++i) {
                yards += homeTeam.getQB(i).gameRushYards;
            }
            return yards;
        } else {
            for (int i = 0; i < awayTeam.getTeamRBs().size(); ++i) {
                yards += awayTeam.getRB(i).gameRushYards;
            }
            for (int i = 0; i < awayTeam.getTeamQBs().size(); ++i) {
                yards += awayTeam.getQB(i).gameRushYards;
            }
            return yards;
        }
    }

    public void addUpcomingGames(Team name) {
        newsService.addUpcomingGames(name);
    }

    public void addNewSeasonGames(Team name) {
        newsService.addNewSeasonGames(name);
    }


    public Game(Team t, String saveData) {
        String[] save = saveData.split(java.util.regex.Pattern.quote("$$"));
        hasPlayed = Boolean.parseBoolean(save[0]);
        homeTeam = GameSerializer.resolveTeamFromSave(t.league, save.length > 1 ? save[1] : null);
        awayTeam = GameSerializer.resolveTeamFromSave(t.league, save.length > 2 ? save[2] : null);
        gameName = save[3];
        gameEventLog.setLength(0);
        gameEventLog.append(save[4]);

        String[] x = save[5].split(",");
        homeScore = Integer.parseInt(x[0]);
        awayScore = Integer.parseInt(x[1]);
        homeYards = Integer.parseInt(x[2]);
        awayYards = Integer.parseInt(x[3]);
        homePassYards = Integer.parseInt(x[4]);
        awayPassYards = Integer.parseInt(x[5]);
        homeRushYards = Integer.parseInt(x[6]);
        awayRushYards = Integer.parseInt(x[7]);
        homeTurnovers = Integer.parseInt(x[8]);
        awayTurnovers = Integer.parseInt(x[9]);
        numOT = Integer.parseInt(x[10]);

        homeQScore = new int[10];
        x = save[6].split(",");
        for (int i = 0; i < homeQScore.length; i++) {
            homeQScore[i] = Integer.parseInt(x[i]);
        }
        awayQScore = new int[10];
        x = save[7].split(",");
        for (int i = 0; i < awayQScore.length; i++) {
            awayQScore[i] = Integer.parseInt(x[i]);
        }

        homePassingStats = new ArrayList<>();
        x = save[8].split("%");
        for (int i = 0; i < x.length; i++) {
            homePassingStats.add(x[i]);
        }

        awayPassingStats = new ArrayList<>();
        x = save[9].split("%");
        for (int i = 0; i < x.length; i++) {
            awayPassingStats.add(x[i]);
        }

        homeRushingStats = new ArrayList<>();
        x = save[10].split("%");
        for (int i = 0; i < x.length; i++) {
            homeRushingStats.add(x[i]);
        }

        awayRushingStats = new ArrayList<>();
        x = save[11].split("%");
        for (int i = 0; i < x.length; i++) {
            awayRushingStats.add(x[i]);
        }

        homeReceivingStats = new ArrayList<>();
        x = save[12].split("%");
        for (int i = 0; i < x.length; i++) {
            homeReceivingStats.add(x[i]);
        }

        awayReceivingStats = new ArrayList<>();
        x = save[13].split("%");
        for (int i = 0; i < x.length; i++) {
            awayReceivingStats.add(x[i]);
        }

        homeDefenseStats = new ArrayList<>();
        x = save[14].split("%");
        for (int i = 0; i < x.length; i++) {
            homeDefenseStats.add(x[i]);
        }

        awayDefenseStats = new ArrayList<>();
        x = save[15].split("%");
        for (int i = 0; i < x.length; i++) {
            awayDefenseStats.add(x[i]);
        }

        homeKickingStats = new ArrayList<>();
        x = save[16].split("%");
        for (int i = 0; i < x.length; i++) {
            homeKickingStats.add(x[i]);
        }


        awayKickingStats = new ArrayList<>();
        x = save[17].split("%");
        for (int i = 0; i < x.length; i++) {
            awayKickingStats.add(x[i]);
        }

        if (gameName == null) {
            gameName = "Game";
        }
        newsService = new GameNewsService(this);
        statRecorder = new GameStatRecorder(this);
    }
    

    public ArrayList<String> saveGameData() {
        return GameSerializer.saveGameData(this);
    }

    
}
