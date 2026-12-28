package simulation;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import comparator.CompPlayer;
import comparator.CompPlayerOVR;
import comparator.CompRecruit;
import comparator.CompTeamConfWins;
import comparator.CompTeamPrestige;
import staff.DC;
import staff.HeadCoach;
import positions.Player;
import positions.PlayerCB;
import positions.PlayerDL;
import positions.PlayerK;
import positions.PlayerLB;
import positions.PlayerOL;
import positions.PlayerQB;
import positions.PlayerRB;
import positions.PlayerS;
import positions.PlayerTE;
import positions.PlayerWR;
import staff.OC;
import staff.Staff;


/**
 * Mutable team state owned by a {@link League}.
 *
 * <p><b>Threading:</b> not safe for concurrent mutation. See {@code docs/THREADING.md}.
 */
@NotThreadSafe
public class Team {
    public final DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
    public final DecimalFormat df2 = new DecimalFormat("#.##", symbols);
    public final DecimalFormat df3 = new DecimalFormat("#.###", symbols);
    public final League league;
    public String name;
    public String nickname;
    public String abbr;
    public String conference;
    public String division;
    public int location;
    // Package-private — use getTeamHistory()/addTeamHistory(), getHallOfFame()/addToHallOfFame().
    ArrayList<TeamHistoryRecord> teamHistory;
    ArrayList<PlayerRecord> hallOfFame;

    public TeamRecords teamRecords;
    public boolean userControlled;
    public boolean showPopups;
    public boolean penalized;
    public boolean bowlBan;
    public boolean recentPenalty;
    public boolean facilityUpgrade;
    public boolean disciplineAction;


    public PlaybookOffense playbookOff;
    public PlaybookDefense playbookDef;
    public int playbookOffNum;
    public int playbookDefNum;
    /** Number of offensive / defensive books (PlaybookOffense / PlaybookDefense). */
    public static final int OFFENSE_PLAYBOOKS = 6;
    public static final int DEFENSE_PLAYBOOKS = 5;

    /** User-team practice emphasis; CPU teams use {@link PracticeFocus#BALANCED}. */
    public PracticeFocus practiceFocus;

    /** Position-group sub-focus; narrows weekly & seasonal bonuses to one group. */
    public PracticeFocus.PositionGroup practicePositionGroup;

    /** Practice intensity (Normal vs Intense). */
    public PracticeFocus.FocusIntensity focusIntensity;

    //Future Implementation?
    public int teamBudget;
    public int teamRecruitBudget;
    public int teamDiscplineBudget;
    public int teamDisciplineScore;
    public int teamFacilities;
    /** NIL collective / booster ops tier (0–12); pairs with coach NIL skill & budget economy. */
    public int nilCollectiveLevel;

    /** Parity-tuned: home revenue boost per NIL collective tier. */
    static final double NIL_HOME_REV_PER_TIER = 0.024;
    /** Weekly athletic-dept stipend dollars per NIL tier before coach NIL skill. */
    static final int NIL_WEEKLY_STIPEND_PER_TIER = 95;
    public boolean nilCollectiveUpgrade;
    public int teamStadium;
    /** What the athletic department saves for; the user picks theirs, CPU programs in the offseason. */
    private BudgetPlan budgetPlan = BudgetPlan.BALANCED;

    // Game log — package-private for StatsTracker/schedule builders.
    // Outside simulation/, use getGameSchedule()/addGameToSchedule()/clearGameSchedule()
    // and the matching OOC / W-L accessors below.
    ArrayList<Game> gameSchedule;
    ArrayList<Team> oocTeams;
    ArrayList<Integer> oocWeeks;
    ArrayList<String> gameWLSchedule;
    ArrayList<Team> gameWinsAgainst;
    ArrayList<Team> gameLossesAgainst;
    public String confChampion;
    public String sweet16;
    public String qtFinalWL;
    public String semiFinalWL;
    public String natChampWL;

    //Team stats
    public int wins;
    public int losses;
    public int totalWins;
    public int totalLosses;
    public int totalCCs;
    public int totalNCs;
    public int totalCCLosses;
    public int totalNCLosses;
    public int totalBowls;
    public int totalBowlLosses;

    public TeamStreak winStreak;

    //Season Stats
    public int teamPoints;
    public int teamOppPoints;
    public int teamYards;
    public int teamOppYards;
    public int teamPassYards;
    public int teamRushYards;
    public int teamOppPassYards;
    public int teamOppRushYards;
    public int teamTODiff;
    public int teamPrestige;
    public int teamPrestigeStart;
    public int teamDiscipline;
    public double teamChemistry;

    //Calculated Stats
    public float teamOffTalent;
    public float teamDefTalent;
    public int[] prestigePts;
    public float teamPollScore;
    public int teamStrengthOfWins;
    public int teamStrengthOfLosses;
    public double teamSOS;
    public float teamRPI;

    //Calculated Ranks
    public int rankTeamPoints;
    public int rankTeamOppPoints;
    public int rankTeamYards;
    public int rankTeamOppYards;
    public int rankTeamPassYards;
    public int rankTeamRushYards;
    public int rankTeamOppPassYards;
    public int rankTeamOppRushYards;
    public int rankTeamTODiff;
    public int rankTeamOffTalent;
    public int rankTeamDefTalent;
    public int rankTeamPrestige;
    public int rankTeamPrestigeStart;
    public int rankTeamRecruitClass;
    public int rankTeamPollScore;
    /** Rank from the previous weekly poll release (0 = unranked/new); drives movement arrows. */
    public int prevRankTeamPollScore;

    //Rivalry (pageantry): rival team name, trophy name, all-time rivalry wins, current trophy holder.
    public String rivalName = "";
    public String rivalryTrophyName = "";
    public int rivalryWins;
    public boolean holdsRivalryTrophy;
    public int rankTeamStrengthOfWins;
    public int rankTeamSOS;
    public int rankTeamDisciplineScore;
    public int rankTeamBudget;
    public int rankTeamFacilities;
    public int rankTeamChemistry;
    public int rankTeamRPI;

    //prestige/talent improvements
    public int confPrestige;
    public int disciplinePts;
    public int projectedWins;
    public int projectedPollRank;
    public float projectedPollScore;
    public float teamStartOffTal;
    public float teamStartDefTal;

    //Head HeadCoach
    public HeadCoach HC;
    public staff.OC OC;
    public staff.DC DC;
    public boolean fired;
    public boolean newContract;
    public boolean retired;
    public String contractString;

    // Players on team — package-private for RosterManager/DepthChartManager.
    // Outside simulation/, use getTeam*()/addPlayer*()/clearAllRosters() (unmodifiable getters).
    //offense
    ArrayList<PlayerQB> teamQBs;
    ArrayList<PlayerRB> teamRBs;
    ArrayList<PlayerWR> teamWRs;
    ArrayList<PlayerTE> teamTEs;
    ArrayList<PlayerK> teamKs;
    ArrayList<PlayerOL> teamOLs;
    //defense
    ArrayList<PlayerDL> teamDLs;
    ArrayList<PlayerLB> teamLBs;
    ArrayList<PlayerCB> teamCBs;
    ArrayList<PlayerS> teamSs;

    /** Graduating / departing players — mutate via {@link #addPlayerLeaving}/{@link #clearPlayersLeaving}. */
    private ArrayList<Player> playersLeaving;
    /** Portal transfer candidates — mutate via {@link #addPlayerTransferring}/{@link #clearPlayersTransferring}. */
    private ArrayList<Player> playersTransferring;
    /** Redshirt display rows — mutate via {@link #addRedshirt}. */
    private ArrayList<String> redshirtList;
    // Package-private training-camp focus names (Team-only).
    ArrayList<String> trainingCampFocusNames;

    /** Injured players — mutate only via {@link #addPlayerInjured}/{@link #removePlayerInjured}/{@link #clearPlayersInjured}. */
    private ArrayList<Player> playersInjured;
    // Package-private discipline scratch list (Team-only).
    ArrayList<Player> playersDis;

    public String suspensionNews;
    public boolean suspension;

    public RosterManager rosterManager;

    public DepthChartManager depthChartManager;

    public StatsTracker statsTracker;

    public TeamFinance teamFinance;

    public int HoFCount = 0;
    //Defined Variables

    public final int startersQB = RosterRules.STARTERS_QB;
    public final int startersRB = RosterRules.STARTERS_RB;
    public final int startersWR = RosterRules.STARTERS_WR;
    public final int startersTE = RosterRules.STARTERS_TE;
    public final int startersOL = RosterRules.STARTERS_OL;
    public final int startersK = RosterRules.STARTERS_K;
    public final int startersDL = RosterRules.STARTERS_DL;
    public final int startersLB = RosterRules.STARTERS_LB;
    public final int startersCB = RosterRules.STARTERS_CB;
    public final int startersS = RosterRules.STARTERS_S;

    public final int subQB = RosterRules.SUB_QB;
    public final int subRB = RosterRules.SUB_RB;
    public final int subWR = RosterRules.SUB_WR;
    public final int subTE = RosterRules.SUB_TE;
    public final int subOL = RosterRules.SUB_OL;
    public final int subK = RosterRules.SUB_K;
    public final int subDL = RosterRules.SUB_DL;
    public final int subLB = RosterRules.SUB_LB;
    public final int subCB = RosterRules.SUB_CB;
    public final int subS = RosterRules.SUB_S;

    public final int minQBs = RosterRules.MIN_QBS;
    public final int minRBs = RosterRules.MIN_RBS;
    public final int minWRs = RosterRules.MIN_WRS;
    public final int minTEs = RosterRules.MIN_TES;
    public final int minOLs = RosterRules.MIN_OLS;
    public final int minKs = RosterRules.MIN_KS;
    public final int minDLs = RosterRules.MIN_DLS;
    public final int minLBs = RosterRules.MIN_LBS;
    public final int minCBs = RosterRules.MIN_CBS;
    public final int minSs = RosterRules.MIN_SS;

    public final int recruitExtras = 15;
    public final int minPlayers = RosterRules.MIN_PLAYERS;
    public final int minRecruitStar = 4;
    public final int maxStarRating = 10;
    public final int numRecruits = 40;
    public final int ratTransfer = 70;
    public final int promotionNum = 0;
    public int qbtransferNum = 0;

    public final int five = 80;
    public final int four = 74;
    public final int three = 65;
    public final int two = 55;

    public final int disciplineStart = 66;

    public int dismissalChance = 3;
    public final int gradTransferMinGames = 6;
    public final int dismissalRat = 63;
    public final int gradTransferRat = 77;


    public static final int NFL_OVR = 93;
    public static final int sophNFL = 2;
    public static final double NFL_CHANCE = 0.66;
    public static final double NFL_CHANCE_SOPH = 0.330;

    /**
     * Ceiling of the 0-100 prestige scale the data (top programs start near 92),
     * recruiting tiers and UI bars are built for; see {@link #applyPrestigeGain}.
     * Was 200, so dynasties drifted to 110-120.
     */
    public static final int PRESTIGE_SOFT_MAX = 100;
    /** Above this, prestige gains are compressed, fading to nothing at the max. */
    public static final int PRESTIGE_SOFT_KNEE = 85;

    /**
     * Prestige after a gain or loss. Losses apply in full; each point gained
     * above {@link #PRESTIGE_SOFT_KNEE} is worth only (MAX - current) / (MAX - KNEE)
     * of a point, so elite programs approach 100 ever more slowly instead of piling
     * up at a hard clamp. Fractions are dropped. Deterministic and side-effect free:
     * {@link #calcSeasonPrestige()} (and the coach score built on it) is also read
     * by UI screens, which must neither draw random numbers nor get a different
     * answer on every call (sorting by it threw "Comparison method violates its
     * general contract"). Result is within 0..MAX.
     */
    public static int applyPrestigeGain(int current, int change) {
        if (change <= 0) {
            return Math.max(0, Math.min(PRESTIGE_SOFT_MAX, current + change));
        }
        double p = current;
        for (int i = 0; i < change; i++) {
            if (p < PRESTIGE_SOFT_KNEE) {
                p = Math.min(PRESTIGE_SOFT_KNEE, p + 1);
            } else if (p < PRESTIGE_SOFT_MAX) {
                p += (PRESTIGE_SOFT_MAX - p) / (double) (PRESTIGE_SOFT_MAX - PRESTIGE_SOFT_KNEE);
            }
        }
        // Never lose ground to rounding: an increase is at least what we started with.
        int out = Math.max(current, (int) Math.floor(p + 1e-9));
        return Math.max(0, Math.min(PRESTIGE_SOFT_MAX, out));
    }

    public static double knockdownRet = 0.925;
    public static double knockdownFired = 0.975;

    String[] issue = {"Skipping Practice", "Skipping Class", "Excessive Partying", "Academics", "Fighting", "Drugs", "DUI", "PED"};

    /**
     * Creates new team, recruiting needed players and setting team stats to 0.
     *
     * @param name       name of the team
     * @param abbr       abbreviation of the team, 3 letters
     * @param conference conference the team is in
     * @param league     reference to the league object all must obey
     * @param prestige   prestige of that team, between 0-100
     */
    public Team(String name, String abbr, String conference, int prestige, String div, int loc, League league) {
        this(name, abbr, conference, prestige, div, loc, league, "");
    }

    public Team(String name, String abbr, String conference, int prestige, String div, int loc, League league, String nickname) {
        this.name = name;
        this.nickname = nickname;
        this.abbr = abbr;
        this.conference = conference;
        this.league = league;
        location = loc;
        teamPrestige = prestige;
        division = div;
        commonInitializer();

        newRoster(minQBs, minRBs, minWRs, minTEs, minOLs, minKs, minDLs, minLBs, minCBs, minSs, true);

        //set stats
        totalWins = 0;
        totalLosses = 0;
        totalCCs = 0;
        totalNCs = 0;
        totalCCLosses = 0;
        totalNCLosses = 0;
        totalBowls = 0;
        totalBowlLosses = 0;

        teamPoints = 0;
        teamOppPoints = 0;
        teamYards = 0;
        teamOppYards = 0;
        teamPassYards = 0;
        teamRushYards = 0;
        teamOppPassYards = 0;
        teamOppRushYards = 0;
        teamTODiff = 0;
        teamOffTalent = getOffTalent();
        teamDefTalent = getDefTalent();
        disciplinePts = 0;

        teamPollScore = teamPrestige + getOffTalent() + getDefTalent();

        useCpuPlaybooks();


        teamBudget = 0;
        teamRecruitBudget = 0;
        teamFacilities = 0;
        teamStadium = 1;
        teamDiscplineBudget = 0;
        teamDisciplineScore = disciplineStart;
    }

    //Creates an FCS team
    public Team(String name, String abbr, String conference, int prestige, String div, int loc, League league, boolean FCS) {
        this.name = name;
        this.nickname = "";
        this.abbr = abbr;
        this.conference = conference;
        this.league = league;
        location = loc;
        teamPrestige = prestige;
        division = div;
        commonInitializer();

        newRoster(minQBs, minRBs, minWRs, minTEs, minOLs, minKs, minDLs, minLBs, minCBs, minSs, true);

        if(FCS) {
            List<Team> teams = league.teamList;
            Collections.sort(teams, new CompTeamPrestige());
            int avg = 0;
            for(int x = teams.size()-3; x < teams.size(); x++) {
                avg += teams.get(x).teamPrestige;
            }
            avg = avg/3;


            teamPrestige = avg;
            HC.contractYear = 0;
            HC.contractLength = 6;
            HC.baselinePrestige = teamPrestige;
        }

        //set stats
        totalWins = 0;
        totalLosses = 0;
        totalCCs = 0;
        totalNCs = 0;
        totalCCLosses = 0;
        totalNCLosses = 0;
        totalBowls = 0;
        totalBowlLosses = 0;

        teamPoints = 0;
        teamOppPoints = 0;
        teamYards = 0;
        teamOppYards = 0;
        teamPassYards = 0;
        teamRushYards = 0;
        teamOppPassYards = 0;
        teamOppRushYards = 0;
        teamTODiff = 0;
        teamOffTalent = getOffTalent();
        teamDefTalent = getDefTalent();
        disciplinePts = 0;

        teamPollScore = teamPrestige + getOffTalent() + getDefTalent();

        useCpuPlaybooks();


        teamBudget = 0;
        teamRecruitBudget = 0;
        teamFacilities = 0;
        teamStadium = 1;
        teamDiscplineBudget = 0;
        teamDisciplineScore = disciplineStart;

        if(!FCS) rankTeamPollScore = league.getTeamList().size();
    }

    /**
     * Constructor for team that is being loaded from file.
     *
     * @param loadStr String containing the team info that can be loaded
     */
    public Team(String loadStr, League league) {
        this.league = league;
        commonInitializer();

        //set stats
        teamPoints = 0;
        teamOppPoints = 0;
        teamYards = 0;
        teamOppYards = 0;
        teamPassYards = 0;
        teamRushYards = 0;
        teamOppPassYards = 0;
        teamOppRushYards = 0;
        teamTODiff = 0;
        teamOffTalent = 0;
        teamDefTalent = 0;
        teamPollScore = 0;
        playbookOffNum = 0;
        playbookDefNum = 0;
        disciplinePts = 0;

        // Actually load the team from the string
        String[] lines = loadStr.split("%");

        // Lines 0 is team info
        String[] teamInfo = lines[0].split(",");
        if (teamInfo.length >= 9) {
            conference = teamInfo[0];
            name = teamInfo[1];
            abbr = teamInfo[2];
            teamPrestige = Integer.parseInt(teamInfo[3]);
            totalWins = Integer.parseInt(teamInfo[4]);
            totalLosses = Integer.parseInt(teamInfo[5]);
            totalCCs = Integer.parseInt(teamInfo[6]);
            totalNCs = Integer.parseInt(teamInfo[7]);
            division = teamInfo[8];
            location = Integer.parseInt(teamInfo[9]);
            totalNCLosses = Integer.parseInt(teamInfo[10]);
            totalCCLosses = Integer.parseInt(teamInfo[11]);
            totalBowls = Integer.parseInt(teamInfo[12]);
            totalBowlLosses = Integer.parseInt(teamInfo[13]);
            playbookOffNum = Integer.parseInt(teamInfo[14]);
            playbookDefNum = Integer.parseInt(teamInfo[15]);
            showPopups = (Integer.parseInt(teamInfo[16]) == 1);
            winStreak = new TeamStreak(Integer.parseInt(teamInfo[19]),
                        Integer.parseInt(teamInfo[20]),
                        Integer.parseInt(teamInfo[17]),
                        teamInfo[18]);
            teamBudget = Integer.parseInt(teamInfo[21]);
            teamDisciplineScore = Integer.parseInt((teamInfo[22]));
            recentPenalty = Boolean.parseBoolean(teamInfo[23]);
            teamFacilities = Integer.parseInt((teamInfo[24]));
            teamStadium = Integer.parseInt((teamInfo[25]));
            nickname = teamInfo.length > 26 ? teamInfo[26] : "";
        }

        // Lines 1 is Team Home/Away Rotation
        int startOfPlayers = 1;

        // Rest of lines are player info
        for (int i = startOfPlayers; i < lines.length; ++i) {
            loadPlayerSaveData(lines[i], false);
        }
    }

    public Team(LeagueRecord.TeamRecord record, League league) {
        this.league = league;
        this.name = record.name();
        this.nickname = record.nickname() != null ? record.nickname() : "";
        this.abbr = record.abbr();
        this.teamPrestige = record.prestige();
        commonInitializer();

        // A post can be vacant in a save made between firing and the coaching carousel.
        this.HC = record.headCoach() != null ? new staff.HeadCoach(record.headCoach(), this) : null;
        this.OC = record.offenseCoach() != null ? new staff.OC(this, record.offenseCoach()) : null;
        this.DC = record.defenseCoach() != null ? new staff.DC(this, record.defenseCoach()) : null;


        for (PlayerRecord pr : record.roster()) {
            positions.Player p = positions.Player.fromRecord(pr, this);
            if (p instanceof positions.PlayerQB) teamQBs.add((positions.PlayerQB)p);
            else if (p instanceof positions.PlayerRB) teamRBs.add((positions.PlayerRB)p);
            else if (p instanceof positions.PlayerWR) teamWRs.add((positions.PlayerWR)p);
            else if (p instanceof positions.PlayerTE) teamTEs.add((positions.PlayerTE)p);
            else if (p instanceof positions.PlayerOL) teamOLs.add((positions.PlayerOL)p);
            else if (p instanceof positions.PlayerK) teamKs.add((positions.PlayerK)p);
            else if (p instanceof positions.PlayerDL) teamDLs.add((positions.PlayerDL)p);
            else if (p instanceof positions.PlayerLB) teamLBs.add((positions.PlayerLB)p);
            else if (p instanceof positions.PlayerCB) teamCBs.add((positions.PlayerCB)p);
            else if (p instanceof positions.PlayerS) teamSs.add((positions.PlayerS)p);

        }


        this.teamHistory = new ArrayList<>(record.history());
        // records are handled by teamRecords object which is already inited in commonInitializer
        for (DataRecord dr : record.records()) {
            this.teamRecords.addRecord(dr);
        }

        this.wins = record.wins();
        this.losses = record.losses();

        this.teamPollScore = record.teamPollScore();
        this.rankTeamPollScore = record.rankTeamPollScore();
        this.prevRankTeamPollScore = Math.max(0, record.prevRankTeamPollScore());
        this.rivalName = record.rivalName() != null ? record.rivalName() : "";
        this.rivalryTrophyName = record.rivalryTrophyName() != null ? record.rivalryTrophyName() : "";
        this.rivalryWins = Math.max(0, record.rivalryWins());
        this.holdsRivalryTrophy = record.holdsRivalryTrophy();
        this.teamStadium = Math.max(0, record.teamStadium());
        LeagueRecord.SeasonBaseline baseline = record.seasonBaseline();
        if (baseline != null) {
            this.teamPrestigeStart = baseline.prestigeStart();
            this.rankTeamPrestigeStart = baseline.rankPrestigeStart();
            this.projectedWins = baseline.projectedWins();
            this.projectedPollRank = baseline.projectedPollRank();
            this.teamStartOffTal = baseline.startOffTal();
            this.teamStartDefTal = baseline.startDefTal();
        }
        this.practiceFocus = PracticeFocus.fromSave(record.practiceFocus());
        this.practicePositionGroup = PracticeFocus.PositionGroup.fromSave(
                record.practicePositionGroup() != null ? record.practicePositionGroup() : "");
        this.focusIntensity = PracticeFocus.FocusIntensity.fromSave(
                record.focusIntensity() != null ? record.focusIntensity() : "");
        this.nilCollectiveLevel = Math.max(0, record.nilCollectiveLevel());

        if (record.oocWeeks() != null) {
            for (int w : record.oocWeeks()) {
                this.oocWeeks.add(w);
            }
        }
        applyStateRecord(record.state());
        // oocOpponentNames are resolved in League.linkOocOpponentsFromRecord after every team exists.
    }

    /**
     * Program and season state saved beside the {@link LeagueRecord.TeamRecord} columns
     * (see {@link #stateRecord()} for the keys). Saves that predate it keep the
     * constructor defaults, except discipline, which starts at the new-team value
     * rather than 0.
     */
    private void applyStateRecord(LeagueRecord.StateBag s) {
        if (s == null || s.isEmpty()) {
            teamDisciplineScore = disciplineStart;
            return;
        }
        conference = s.has("conf") ? s.str("conf", conference) : conference;
        if (s.has("nick")) {
            nickname = s.str("nick", nickname);
        }
        division = s.has("div") ? s.str("div", division) : division;
        location = s.integer("loc", location);
        teamBudget = s.integer("budget", teamBudget);
        teamRecruitBudget = s.integer("recruitBudget", teamRecruitBudget);
        teamDiscplineBudget = s.integer("disciplineBudget", teamDiscplineBudget);
        teamDisciplineScore = s.integer("disciplineScore", disciplineStart);
        teamDiscipline = s.integer("discipline", teamDiscipline);
        teamFacilities = s.integer("facilities", teamFacilities);
        budgetPlan = BudgetPlan.fromSave(s.str("budgetPlan", null));
        bowlBan = s.bool("bowlBan", bowlBan);
        penalized = s.bool("penalized", penalized);
        recentPenalty = s.bool("recentPenalty", recentPenalty);
        facilityUpgrade = s.bool("facilityUpgrade", facilityUpgrade);
        nilCollectiveUpgrade = s.bool("nilUpgrade", nilCollectiveUpgrade);
        disciplineAction = s.bool("disciplineAction", disciplineAction);
        showPopups = s.bool("popups", showPopups);
        totalWins = s.integer("totW", totalWins);
        totalLosses = s.integer("totL", totalLosses);
        totalCCs = s.integer("totCC", totalCCs);
        totalNCs = s.integer("totNC", totalNCs);
        totalCCLosses = s.integer("totCCL", totalCCLosses);
        totalNCLosses = s.integer("totNCL", totalNCLosses);
        totalBowls = s.integer("totBowl", totalBowls);
        totalBowlLosses = s.integer("totBowlL", totalBowlLosses);
        TeamStreak streak = parseStreak(s.str("streak", null));
        if (streak != null) {
            winStreak = streak;
        }
        confChampion = s.str("cc", confChampion);
        sweet16 = s.str("fr", sweet16);
        qtFinalWL = s.str("qf", qtFinalWL);
        semiFinalWL = s.str("sf", semiFinalWL);
        natChampWL = s.str("nc", natChampWL);
        teamPoints = s.integer("pts", teamPoints);
        teamOppPoints = s.integer("oppPts", teamOppPoints);
        teamYards = s.integer("yds", teamYards);
        teamOppYards = s.integer("oppYds", teamOppYards);
        teamPassYards = s.integer("passYds", teamPassYards);
        teamRushYards = s.integer("rushYds", teamRushYards);
        teamOppPassYards = s.integer("oppPassYds", teamOppPassYards);
        teamOppRushYards = s.integer("oppRushYds", teamOppRushYards);
        teamTODiff = s.integer("toDiff", teamTODiff);
        disciplinePts = s.integer("disciplinePts", disciplinePts);
        confPrestige = s.integer("confPrestige", confPrestige);
        fired = s.bool("fired", fired);
        newContract = s.bool("newContract", newContract);
        retired = s.bool("retired", retired);
        if (s.has("contract")) {
            contractString = s.str("contract", contractString);
        }
        int[] pts = parseInts(s.str("prestigePts", ""));
        if (pts.length > 0) {
            prestigePts = pts;
        }
        teamOffTalent = parseFloatOr(s.str("offTal", null), teamOffTalent);
        teamDefTalent = parseFloatOr(s.str("defTal", null), teamDefTalent);
        teamChemistry = s.dbl("chem", teamChemistry);
        teamStrengthOfWins = s.integer("sow", teamStrengthOfWins);
        teamStrengthOfLosses = s.integer("sol", teamStrengthOfLosses);
        teamSOS = s.dbl("sos", teamSOS);
        teamRPI = parseFloatOr(s.str("rpi", null), teamRPI);
        projectedPollScore = parseFloatOr(s.str("projPoll", null), projectedPollScore);
        dismissalChance = s.integer("dismissal", dismissalChance);
        qbtransferNum = s.integer("qbTransfers", qbtransferNum);
        suspension = s.bool("suspension", suspension);
        HoFCount = s.integer("hof", HoFCount);
        applyRankCsv(parseInts(s.str("ranks", "")));
    }

    /** True when the record carried v1.5b team state (talent, ranks and lists). */
    static boolean hasFullState(LeagueRecord.StateBag s) {
        return s != null && s.has("ranks");
    }

    /** The {@link #applyStateRecord} counterpart: what {@link #toRecord()} saves as team state. */
    LeagueRecord.StateBag stateRecord() {
        LeagueRecord.StateBag.Builder b = new LeagueRecord.StateBag.Builder()
                .put("conf", conference != null ? conference : "")
                .put("nick", nickname != null ? nickname : "")
                .put("loc", location)
                .put("budget", teamBudget)
                .put("recruitBudget", teamRecruitBudget)
                .put("disciplineBudget", teamDiscplineBudget)
                .put("disciplineScore", teamDisciplineScore)
                .put("discipline", teamDiscipline)
                .put("facilities", teamFacilities)
                .put("budgetPlan", budgetPlan.name())
                .flag("bowlBan", bowlBan)
                .flag("penalized", penalized)
                .flag("recentPenalty", recentPenalty)
                .flag("facilityUpgrade", facilityUpgrade)
                .flag("nilUpgrade", nilCollectiveUpgrade)
                .flag("disciplineAction", disciplineAction)
                .flag("popups", showPopups)
                .put("totW", totalWins)
                .put("totL", totalLosses)
                .put("totCC", totalCCs)
                .put("totNC", totalNCs)
                .put("totCCL", totalCCLosses)
                .put("totNCL", totalNCLosses)
                .put("totBowl", totalBowls)
                .put("totBowlL", totalBowlLosses)
                .put("cc", confChampion)
                .put("fr", sweet16)
                .put("qf", qtFinalWL)
                .put("sf", semiFinalWL)
                .put("nc", natChampWL)
                .put("pts", teamPoints)
                .put("oppPts", teamOppPoints)
                .put("yds", teamYards)
                .put("oppYds", teamOppYards)
                .put("passYds", teamPassYards)
                .put("rushYds", teamRushYards)
                .put("oppPassYds", teamOppPassYards)
                .put("oppRushYds", teamOppRushYards)
                .put("toDiff", teamTODiff)
                .put("disciplinePts", disciplinePts)
                .put("confPrestige", confPrestige)
                .flag("fired", fired)
                .flag("newContract", newContract)
                .flag("retired", retired);
        if (division != null) {
            b.put("div", division);
        }
        if (winStreak != null) {
            b.put("streak", winStreak.getStreakLength() + "," + winStreak.getStartYear() + ","
                    + winStreak.getEndYear() + "," + (winStreak.getTeam() != null ? winStreak.getTeam() : ""));
        }
        if (contractString != null) {
            b.put("contract", contractString);
        }
        if (prestigePts != null) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < prestigePts.length; i++) {
                if (i > 0) sb.append(',');
                sb.append(prestigePts[i]);
            }
            b.put("prestigePts", sb);
        }
        // v1.5b: the computed ratings and ranks. Every reload used to recompute
        // talent and reset the poll score to prestige + talent, and left the
        // ranks at 0 until the next weekly update.
        b.put("offTal", Float.toString(teamOffTalent))
                .put("defTal", Float.toString(teamDefTalent))
                .put("chem", Double.toString(teamChemistry))
                .put("sow", teamStrengthOfWins)
                .put("sol", teamStrengthOfLosses)
                .put("sos", Double.toString(teamSOS))
                .put("rpi", Float.toString(teamRPI))
                .put("projPoll", Float.toString(projectedPollScore))
                .put("dismissal", dismissalChance)
                .put("qbTransfers", qbtransferNum)
                .flag("suspension", suspension)
                .put("hof", HoFCount)
                .put("ranks", rankCsv());
        return b.build();
    }

    /** The rank fields, in a fixed order (see {@link #applyRankCsv}). */
    private String rankCsv() {
        int[] r = {rankTeamPoints, rankTeamOppPoints, rankTeamYards, rankTeamOppYards, rankTeamPassYards,
                rankTeamRushYards, rankTeamOppPassYards, rankTeamOppRushYards, rankTeamTODiff, rankTeamOffTalent,
                rankTeamDefTalent, rankTeamPrestige, rankTeamPrestigeStart, rankTeamRecruitClass,
                rankTeamStrengthOfWins, rankTeamSOS, rankTeamDisciplineScore, rankTeamBudget, rankTeamFacilities,
                rankTeamChemistry, rankTeamRPI};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < r.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(r[i]);
        }
        return sb.toString();
    }

    private void applyRankCsv(int[] r) {
        if (r.length < 21) {
            return;
        }
        rankTeamPoints = r[0];
        rankTeamOppPoints = r[1];
        rankTeamYards = r[2];
        rankTeamOppYards = r[3];
        rankTeamPassYards = r[4];
        rankTeamRushYards = r[5];
        rankTeamOppPassYards = r[6];
        rankTeamOppRushYards = r[7];
        rankTeamTODiff = r[8];
        rankTeamOffTalent = r[9];
        rankTeamDefTalent = r[10];
        rankTeamPrestige = r[11];
        rankTeamPrestigeStart = r[12];
        rankTeamRecruitClass = r[13];
        rankTeamStrengthOfWins = r[14];
        rankTeamSOS = r[15];
        rankTeamDisciplineScore = r[16];
        rankTeamBudget = r[17];
        rankTeamFacilities = r[18];
        rankTeamChemistry = r[19];
        rankTeamRPI = r[20];
    }

    private static float parseFloatOr(String v, float fallback) {
        try {
            return v == null ? fallback : Float.parseFloat(v.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /**
     * v1.5b team lists ({@code TL:} lines): the offseason lists (players leaving,
     * transferring, redshirt rows), the injured and discipline pools, training-camp
     * focus, text that holds line breaks (contract, suspension news) and the full
     * season-history stats. Players are written as save ids ({@link SaveStateCodec}).
     */
    java.util.Map<String, java.util.List<String>> saveLists(SaveStateCodec.Refs refs) {
        java.util.LinkedHashMap<String, java.util.List<String>> out = new java.util.LinkedHashMap<>();
        out.put("leaving", refs.players(playersLeaving));
        out.put("transferring", refs.players(playersTransferring));
        out.put("injured", refs.players(playersInjured));
        if (playersDis != null) {
            out.put("discipline", refs.players(playersDis));
        }
        out.put("redshirts", new ArrayList<>(redshirtList));
        out.put("campFocus", new ArrayList<>(trainingCampFocusNames));
        out.put("contract", SaveStateCodec.optional(contractString));
        out.put("suspensionNews", SaveStateCodec.optional(suspensionNews));
        java.util.List<String> hist = new ArrayList<>();
        for (TeamHistoryRecord h : teamHistory) {
            hist.add(h.wins + "," + h.losses + "," + h.confWins + "," + h.confLosses + "," + h.rank + ","
                    + h.pointsFor + "," + h.pointsAgainst + "," + h.yardsFor + "," + h.yardsAgainst + ","
                    + h.turnovers + "," + h.prestige + "," + h.preseasonPrestige);
        }
        out.put("historyStats", hist);
        // This season's results; league teams also rebuild them from the schedule,
        // FCS opponents hold no schedule.
        out.put("results", new ArrayList<>(gameWLSchedule));
        out.put("beat", teamNames(gameWinsAgainst));
        out.put("lostTo", teamNames(gameLossesAgainst));
        return out;
    }

    private static java.util.List<String> teamNames(java.util.List<Team> teams) {
        java.util.List<String> out = new ArrayList<>(teams.size());
        for (Team t : teams) {
            out.add(t == null ? "" : t.getName());
        }
        return out;
    }

    /** A saved opponent: a league team, else the opponent of that name on this schedule. */
    private Team opponentNamed(String n) {
        Team t = league.findTeam(n);
        if (t != null) return t;
        for (Game g : gameSchedule) {
            if (g == null) continue;
            if (g.homeTeam != this && n.equals(g.homeTeam.getName())) return g.homeTeam;
            if (g.awayTeam != this && n.equals(g.awayTeam.getName())) return g.awayTeam;
        }
        return null;
    }

    private void restoreOpponents(java.util.List<Team> target, java.util.List<String> names) {
        if (names == null) return;
        java.util.List<Team> resolved = new ArrayList<>();
        for (String n : names) {
            Team t = opponentNamed(n);
            if (t == null) return; // keep what the schedule rebuilt
            resolved.add(t);
        }
        target.clear();
        target.addAll(resolved);
    }

    /** Restores {@link #saveLists}; a list the save lacks keeps its loaded value. */
    void applySaveLists(java.util.Map<String, java.util.List<String>> lists, SaveStateCodec.Refs refs) {
        java.util.List<String> v;
        if ((v = lists.get("leaving")) != null) {
            playersLeaving.clear();
            playersLeaving.addAll(refs.resolvePlayers(v));
        }
        if ((v = lists.get("transferring")) != null) {
            playersTransferring.clear();
            playersTransferring.addAll(refs.resolvePlayers(v));
        }
        if ((v = lists.get("injured")) != null) {
            playersInjured.clear();
            playersInjured.addAll(refs.resolvePlayers(v));
        }
        v = lists.get("discipline");
        playersDis = v == null ? null : new ArrayList<>(refs.resolvePlayers(v));
        if ((v = lists.get("redshirts")) != null) {
            redshirtList.clear();
            redshirtList.addAll(v);
        }
        if ((v = lists.get("campFocus")) != null) {
            trainingCampFocusNames.clear();
            trainingCampFocusNames.addAll(v);
        }
        if ((v = lists.get("contract")) != null) {
            contractString = SaveStateCodec.optional(v);
        }
        if ((v = lists.get("suspensionNews")) != null) {
            suspensionNews = SaveStateCodec.optional(v);
        }
        if ((v = lists.get("results")) != null) {
            gameWLSchedule.clear();
            gameWLSchedule.addAll(v);
        }
        restoreOpponents(gameWinsAgainst, lists.get("beat"));
        restoreOpponents(gameLossesAgainst, lists.get("lostTo"));
        if ((v = lists.get("historyStats")) != null && v.size() == teamHistory.size()) {
            for (int i = 0; i < v.size(); i++) {
                int[] f = parseInts(v.get(i));
                if (f.length < 12) continue;
                TeamHistoryRecord h = teamHistory.get(i);
                teamHistory.set(i, new TeamHistoryRecord(h.year, f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7],
                        f[8], f[9], f[10], f[11], h.summary));
            }
        }
    }

    /** "length,startYear,endYear,team" from {@link #stateRecord()}; null when unreadable. */
    private static TeamStreak parseStreak(String csv) {
        if (csv == null || csv.isEmpty()) {
            return null;
        }
        String[] p = csv.split(",", 4);
        try {
            return new TeamStreak(Integer.parseInt(p[1].trim()), Integer.parseInt(p[2].trim()),
                    Integer.parseInt(p[0].trim()), p.length > 3 ? p[3] : "");
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static int[] parseInts(String csv) {
        if (csv == null || csv.trim().isEmpty()) {
            return new int[0];
        }
        String[] p = csv.split(",");
        int[] out = new int[p.length];
        try {
            for (int i = 0; i < p.length; i++) {
                out[i] = Integer.parseInt(p[i].trim());
            }
        } catch (NumberFormatException e) {
            return new int[0];
        }
        return out;
    }

    /**
     * Called after the full league roster is loaded so OOC names can resolve to {@link Team} refs
     * (including teams added later during conference construction).
     */
    void linkOocOpponentsFromNames(java.util.List<String> names) {
        oocTeams.clear();
        if (names == null) {
            return;
        }
        for (String nm : names) {
            if (nm == null || nm.isEmpty()) {
                continue;
            }
            Team op = league.findTeam(nm);
            if (op == null) {
                op = league.loadedFcsOpponent(this, nm);
            }
            if (op == null) {
                op = new Team(nm, "FCS", "FCS Division", (int) (SimRandom.nextDouble() * 40), "FCS1", 0, league, false);
            }
            oocTeams.add(op);
        }
    }


    public void commonInitializer() {
        userControlled = false;
        showPopups = true;
        teamHistory = new ArrayList<>();
        hallOfFame = new ArrayList<>();

        teamRecords = new TeamRecords();
        playersInjured = new ArrayList<>();

        teamQBs = new ArrayList<>();
        teamRBs = new ArrayList<>();
        teamWRs = new ArrayList<>();
        teamTEs = new ArrayList<>();
        teamKs = new ArrayList<>();
        teamOLs = new ArrayList<>();
        teamDLs = new ArrayList<>();
        teamLBs = new ArrayList<>();
        teamCBs = new ArrayList<>();
        teamSs = new ArrayList<>();

        playbookOff = PlaybookOffense.forIndex(0);
        playbookDef = PlaybookDefense.forIndex(0);
        practiceFocus = PracticeFocus.BALANCED;
        practicePositionGroup = PracticeFocus.PositionGroup.ALL;
        focusIntensity = PracticeFocus.FocusIntensity.NORMAL;
        nilCollectiveLevel = 0;
        nilCollectiveUpgrade = false;

        gameSchedule = new ArrayList<>();
        oocTeams = new ArrayList<>();
        oocWeeks = new ArrayList<>();
        gameWinsAgainst = new ArrayList<>();
        gameLossesAgainst = new ArrayList<>();
        gameWLSchedule = new ArrayList<>();
        confChampion = "";
        sweet16 = "";
        qtFinalWL = "";
        semiFinalWL = "";
        natChampWL = "";

        winStreak = new TeamStreak(league.getYear(), league.getYear(), 0, name);

        playersLeaving = new ArrayList<>();
        playersTransferring = new ArrayList<>();
        redshirtList = new ArrayList<>();
        trainingCampFocusNames = new java.util.ArrayList<>();
        rosterManager = new RosterManager(this);
        depthChartManager = new DepthChartManager(this);
        statsTracker = new StatsTracker(this);
        teamFinance = new TeamFinance(this);
        if (teamStadium <= 0) {
            teamStadium = 1; // every program starts with a base stadium
        }
    }

    /** Stadium capacity by tier: level 0 = 35k, each expansion adds 12k seats. */
    public int getStadiumCapacity() {
        return 35000 + Math.max(0, teamStadium) * 12000;
    }

    /** Package-private: players departing this offseason (graduates + NFL entries). */
    ArrayList<positions.Player> getPlayersLeavingRaw() {
        return playersLeaving;
    }

    public LeagueRecord.TeamRecord toRecord() {
        ArrayList<PlayerRecord> roster = new ArrayList<>();
        for (positions.Player p : getAllPlayers()) {
            roster.add(p.toRecord());
        }

        java.util.ArrayList<String> oocNames = new java.util.ArrayList<>();
        for (Team ot : oocTeams) {
            if (ot != null) {
                oocNames.add(normalizeRecordText(ot.getName()));
            }
        }

        return new LeagueRecord.TeamRecord(
                normalizeRecordText(name), normalizeRecordText(abbr), teamPrestige,
                wins, losses,
                java.util.List.copyOf(oocWeeks),
                java.util.List.copyOf(oocNames),
                teamPollScore,
                rankTeamPollScore,
                HC != null ? HC.toRecord() : null,
                OC != null ? OC.toRecord() : null,
                DC != null ? DC.toRecord() : null,
                roster,
                new ArrayList<>(teamHistory),
                teamRecords.toRecordList(),
                practiceFocus != null ? practiceFocus.toSave() : PracticeFocus.BALANCED.toSave(),
                practicePositionGroup != null ? practicePositionGroup.toSave() : PracticeFocus.PositionGroup.ALL.toSave(),
                focusIntensity != null ? focusIntensity.toSave() : PracticeFocus.FocusIntensity.NORMAL.toSave(),
                nilCollectiveLevel,
                nickname != null ? nickname : "",
                prevRankTeamPollScore,
                rivalName != null ? rivalName : "",
                rivalryTrophyName != null ? rivalryTrophyName : "",
                rivalryWins,
                holdsRivalryTrophy,
                teamStadium,
                seasonBaseline(),
                playbookOffNum,
                playbookDefNum,
                stateRecord()
        );
    }

    /** This season's baselines for the save, or null before they were ever computed. */
    LeagueRecord.SeasonBaseline seasonBaseline() {
        if (projectedPollRank <= 0) {
            return null;
        }
        return new LeagueRecord.SeasonBaseline(teamPrestigeStart, rankTeamPrestigeStart,
                projectedWins, projectedPollRank, teamStartOffTal, teamStartDefTal);
    }

    boolean hasSeasonBaseline() {
        return projectedPollRank > 0;
    }

    /**
     * Load-time fallback for saves without a {@link LeagueRecord.SeasonBaseline}:
     * measures the baselines from the current state. Unlike {@link #setupTeamBenchmark()}
     * it leaves rosters alone (no re-sort, so a hand-edited depth chart survives the load).
     */
    void captureSeasonBaselineWithoutRosterChanges() {
        teamPrestigeStart = teamPrestige;
        rankTeamPrestigeStart = rankTeamPrestige;
        teamStartOffTal = getOffTalent();
        teamStartDefTal = getDefTalent();
        projectedPollScore = getPreseasonBiasScore();
    }

    /**
     * Dashboard morale readout built entirely from existing sim state:
     * chemistry is the season-long value the engine feeds into game advantage,
     * leadership comes from the characters of the most prominent players, and
     * buy-in blends staff discipline, the active win streak, and the head
     * coach's discipline-culture skill.
     */
    public TeamMoraleSnapshot getTeamMoraleSnapshot() {
        int chemistry = (int) Math.round(getTeamChemistry());

        ArrayList<positions.Player> players = new ArrayList<>(getAllPlayers());
        players.sort((a, b) -> Integer.compare(b.ratOvr, a.ratOvr));
        int leadership = 0;
        if (!players.isEmpty()) {
            int topN = Math.min(11, players.size());
            int sum = 0;
            for (int i = 0; i < topN; i++) {
                sum += players.get(i).character;
            }
            leadership = sum / topN;
        }

        int discipline = statsTracker.getStaffDiscipline();
        int streak = winStreak != null ? Math.min(winStreak.getStreakLength(), 10) : 0;
        int cultureSkill = 0;
        if (HC != null) {
            cultureSkill = CoachSkills.getRank(HC.coachSkillRanksBits, CoachSkills.DISCIPLINE_CULTURE);
        }
        int buyIn = discipline + 3 * streak + 4 * cultureSkill - 10;

        return new TeamMoraleSnapshot(chemistry, leadership, buyIn);
    }

    public double getHomeGameRevenueMultiplier() {
        return teamFinance.getHomeGameRevenueMultiplier();    }

    public int getWeeklyCollectiveStipend() {
        return teamFinance.getWeeklyCollectiveStipend();
    }

    public void stabilizeDisciplineFromCoachSkills() {
        teamFinance.stabilizeDisciplineFromCoachSkills();
    }

    public static String normalizeRecordText(String value) {
        return value == null ? "" : value.replaceAll("\\s+", " ").trim();
    }


    public void setupTeamBenchmark() {
        sortPlayers();
        teamPrestigeStart = teamPrestige;
        rankTeamPrestigeStart = rankTeamPrestige;
        confPrestige = league.getConferences().get(league.getConfNumber(conference)).confPrestige;
        if(league.getConferences().get(league.getConfNumber(conference)).confTeams.size() < league.getConferences().get(league.getConfNumber(conference)).minConfTeams) confPrestige = (int)(teamPrestige *.85);
        teamStartOffTal = getOffTalent();
        teamStartDefTal = getDefTalent();

        projectedPollScore = getPreseasonBiasScore();

        setRosterDepth3();
    }

    //Future Implementation?
/*    public void setTeamBudgets() {

    }*/

    public void projectTeamWins() {
        //Projected Win-Loss Record
        projectedWins = 0;
        for (int i = 0; i < gameSchedule.size(); i++) {
            if (!gameSchedule.get(i).gameName.equals("BYE WEEK")) {
                if (gameSchedule.get(i).homeTeam == this) {
                    if ((projectedPollScore) > gameSchedule.get(i).awayTeam.projectedPollScore) {
                        projectedWins++;
                    }
                } else {
                    if ((projectedPollScore) > gameSchedule.get(i).homeTeam.projectedPollScore) {
                        projectedWins++;
                    }
                }
            }
        }
    }

    public void projectPollRank() {
        projectedPollScore = projectedPollScore + projectedWins * 10;
    }

    public double teamPowerRating() {
        return statsTracker.teamPowerRating();
    }

    public void setupUserCoach(String name) {
        HC = new HeadCoach(name,this);
        HC.name = name;
        HC.year = 0;
        HC.age = 30 + (int)(SimRandom.nextDouble()*8);
        HC.contractYear = 0;
        HC.contractLength = 6;
        HC.ratOff = league.getAvgCoachOff();
        HC.ratDef = league.getAvgCoachDef();
        HC.ratTalent = league.getAvgCoachTal();
        HC.ratDiscipline = league.getAvgCoachDis();
        HC.offStrat = 0;
        HC.defStrat = 0;
        HC.history.clear();
        HC.retired = false;
        HC.user = true;
        userControlled = true;
    }

    /**
     * Recruits the needed amount of players at each position.
     * Rating of each player based on team prestige.
     * This is used when first creating a team.
     *
     * @param qbNeeds
     * @param rbNeeds
     * @param wrNeeds
     * @param kNeeds
     * @param olNeeds
     * @param sNeeds
     * @param cbNeeds
     * @param dlNeeds
     * @param teNeeds
     * @param lbNeeds
     */
    public void newRoster(int qbNeeds, int rbNeeds, int wrNeeds, int teNeeds, int olNeeds, int kNeeds, int dlNeeds, int lbNeeds, int cbNeeds, int sNeeds, boolean coach) {
        //make team
        int stars = Math.round(teamPrestige / 10);
        int chance = 15;
        int num;

        for (int i = 0; i < qbNeeds; ++i) {
            //make QBs
            if (i == 0) {
                // Every program starts with an established upperclass starter.
                // A league is created mid-history: real starting QBs are mostly
                // developed juniors/seniors or portal arrivals, and generating the
                // QB room purely at random left QB1s ~5 OVR below where careers
                // settle (scoring then climbed for five seasons as they caught up).
                teamQBs.add(new PlayerQB(league.getRandName(), 3 + (int) (2 * SimRandom.nextDouble()), stars + 1, this));
                continue;
            }
            num = (int) (SimRandom.nextDouble() * 100);
            if (num < chance) {
                teamQBs.add(new PlayerQB(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars - 2, this));
            } else if (num > (100 - chance)) {
                teamQBs.add(new PlayerQB(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars + 2, this));
            } else {
                teamQBs.add(new PlayerQB(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars, this));
            }
        }

        for (int i = 0; i < kNeeds; ++i) {
            num = (int) (SimRandom.nextDouble() * 100);
            if (num < chance) {
                teamKs.add(new PlayerK(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars - 2, this));
            } else if (num > (100 - chance)) {
                teamKs.add(new PlayerK(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars + 2, this));
            } else {
                teamKs.add(new PlayerK(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars, this));
            }
        }

        for (int i = 0; i < rbNeeds; ++i) {
            //make RBs
            num = (int) (SimRandom.nextDouble() * 100);
            if (num < chance) {
                teamRBs.add(new PlayerRB(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars - 2, this));
            } else if (num > (100 - chance)) {
                teamRBs.add(new PlayerRB(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars + 2, this));
            } else {
                teamRBs.add(new PlayerRB(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars, this));
            }
        }

        for (int i = 0; i < wrNeeds; ++i) {
            //make WRs
            num = (int) (SimRandom.nextDouble() * 100);
            if (num < chance) {
                teamWRs.add(new PlayerWR(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars - 2, this));
            } else if (num > (100 - chance)) {
                teamWRs.add(new PlayerWR(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars + 2, this));
            } else {
                teamWRs.add(new PlayerWR(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars, this));
            }
        }

        for (int i = 0; i < teNeeds; ++i) {
            //make TEs
            num = (int) (SimRandom.nextDouble() * 100);
            if (num < chance) {
                teamTEs.add(new PlayerTE(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars - 2, this));
            } else if (num > (100 - chance)) {
                teamTEs.add(new PlayerTE(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars + 2, this));
            } else {
                teamTEs.add(new PlayerTE(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars, this));
            }
        }

        for (int i = 0; i < olNeeds; ++i) {
            //make OLs
            num = (int) (SimRandom.nextDouble() * 100);
            if (num < chance) {
                teamOLs.add(new PlayerOL(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars - 2, this));
            } else if (num > (100 - chance)) {
                teamOLs.add(new PlayerOL(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars + 2, this));
            } else {
                teamOLs.add(new PlayerOL(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars, this));
            }
        }

        for (int i = 0; i < cbNeeds; ++i) {
            //make CBs
            num = (int) (SimRandom.nextDouble() * 100);
            if (num < chance) {
                teamCBs.add(new PlayerCB(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars - 2, this));
            } else if (num > (100 - chance)) {
                teamCBs.add(new PlayerCB(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars + 2, this));
            } else {
                teamCBs.add(new PlayerCB(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars, this));
            }
        }

        for (int i = 0; i < dlNeeds; ++i) {
            //make DLs
            num = (int) (SimRandom.nextDouble() * 100);
            if (num < chance) {
                teamDLs.add(new PlayerDL(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars - 2, this));
            } else if (num > (100 - chance)) {
                teamDLs.add(new PlayerDL(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars + 2, this));
            } else {
                teamDLs.add(new PlayerDL(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars, this));
            }
        }

        for (int i = 0; i < lbNeeds; ++i) {
            //make LBs
            num = (int) (SimRandom.nextDouble() * 100);
            if (num < chance) {
                teamLBs.add(new PlayerLB(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars - 2, this));
            } else if (num > (100 - chance)) {
                teamLBs.add(new PlayerLB(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars + 2, this));
            } else {
                teamLBs.add(new PlayerLB(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars, this));
            }
        }

        for (int i = 0; i < sNeeds; ++i) {
            //make Ss
            num = (int) (SimRandom.nextDouble() * 100);
            if (100 * SimRandom.nextDouble() < 5 * chance) {
                teamSs.add(new PlayerS(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars - 2, this));
            } else if (num > (100 - chance)) {
                teamSs.add(new PlayerS(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars + 2, this));
            } else {
                teamSs.add(new PlayerS(league.getRandName(), (int) (4 * SimRandom.nextDouble() + 1), stars, this));
            }
        }

        //MAKE HEAD COACH
        if (coach) {
            int coachNum = (int)(SimRandom.nextDouble() * 100);
            if (coachNum < 20) {
                HC = new HeadCoach(league.getRandName(), stars - 2, 0, this);
            } else if (coachNum > 80) {
                HC = new HeadCoach(league.getRandName(), stars + 2, 0, this);
            } else {
                HC = new HeadCoach(league.getRandName(), stars, 0, this);
            }

            coachNum = (int)(SimRandom.nextDouble() * 100);
            if (coachNum < 20) {
                OC = new OC(league.getRandName(), stars - 2, 0, this);
            } else if (coachNum > 80) {
                OC = new OC(league.getRandName(), stars + 2, 0, this);
            } else {
                OC = new OC(league.getRandName(), stars, 0, this);
            }

            coachNum = (int)(SimRandom.nextDouble() * 100);
            if (coachNum < 20) {
                DC = new DC(league.getRandName(), stars - 2, 0, this);
            } else if (coachNum > 80) {
                DC = new DC(league.getRandName(), stars + 2, 0, this);
            } else {
                DC = new DC(league.getRandName(), stars, 0, this);
            }
        }

        //done making players, sort them
        sortPlayers();
        recruitWalkOns();
    }


    public void redshirtCPUPlayers() {
        int redshirts = 0;
        int redshirtMax = HC.ratTalent / 9;
        sortPlayers();

        ArrayList<Player> teamFRs = getAllPlayers();
        for(int i = 0; i < teamFRs.size() ; i++) {
            if(teamFRs.get(i).year != 1 || teamFRs.get(i).wasRedshirt) {
                teamFRs.remove(i);
                i--;
            }
        }
        Collections.sort(teamFRs, new CompPlayer());

        for (Player p : teamFRs) {
            if (p instanceof PlayerQB) {
                for (int i = 0; i < teamQBs.size(); ++i) {
                    if (teamQBs.get(i) == p) {
                        if (i > startersQB && redshirts < redshirtMax && !p.wasRedshirt) {
                            p.isRedshirt = true;
                            redshirts++;
                        }
                    }
                }
            }
            if (p instanceof PlayerRB) {
                for (int i = 0; i < teamRBs.size(); ++i) {
                    if (teamRBs.get(i) == p) {
                        if (i > 1.5 * startersRB && redshirts < redshirtMax && !p.wasRedshirt) {
                            p.isRedshirt = true;
                            redshirts++;
                        }
                    }
                }
            }
            if (p instanceof PlayerWR) {
                for (int i = 0; i < teamWRs.size(); ++i) {
                    if (teamWRs.get(i) == p) {
                        if (i > 1.5 * startersWR && redshirts < redshirtMax && !p.wasRedshirt) {
                            p.isRedshirt = true;
                            redshirts++;
                        }
                    }
                }
            }
            if (p instanceof PlayerTE) {
                for (int i = 0; i < teamTEs.size(); ++i) {
                    if (teamTEs.get(i) == p) {
                        if (i > 1.5 * startersTE && redshirts < redshirtMax && !p.wasRedshirt) {
                            p.isRedshirt = true;
                            redshirts++;
                        }
                    }
                }
            }
            if (p instanceof PlayerOL) {
                for (int i = 0; i < teamOLs.size(); ++i) {
                    if (teamOLs.get(i) == p) {
                        if (i > 1.5 * startersOL && redshirts < redshirtMax && !p.wasRedshirt) {
                            p.isRedshirt = true;
                            redshirts++;
                        }
                    }
                }
            }
            if (p instanceof PlayerK) {
                for (int i = 0; i < teamKs.size(); ++i) {
                    if (teamKs.get(i) == p) {
                        if (i > 1.5 * startersK && redshirts < redshirtMax && !p.wasRedshirt) {
                            p.isRedshirt = true;
                            redshirts++;
                        }
                    }
                }
            }
            if (p instanceof PlayerDL) {
                for (int i = 0; i < teamDLs.size(); ++i) {
                    if (teamDLs.get(i) == p) {
                        if (i > 1.5 * startersDL && redshirts < redshirtMax && !p.wasRedshirt) {
                            p.isRedshirt = true;
                            redshirts++;
                        }
                    }
                }
            }
            if (p instanceof PlayerLB) {
                for (int i = 0; i < teamLBs.size(); ++i) {
                    if (teamLBs.get(i) == p) {
                        if (i > 1.5 * startersLB && redshirts < redshirtMax && !p.wasRedshirt) {
                            p.isRedshirt = true;
                            redshirts++;
                        }
                    }
                }
            }
            if (p instanceof PlayerCB) {
                for (int i = 0; i < teamCBs.size(); ++i) {
                    if (teamCBs.get(i) == p) {
                        if (i > 1.5 * startersCB && redshirts < redshirtMax && !p.wasRedshirt) {
                            p.isRedshirt = true;
                            redshirts++;
                        }
                    }
                }
            }
            if (p instanceof PlayerS) {
                for (int i = 0; i < teamSs.size(); ++i) {
                    if (teamSs.get(i) == p) {
                        if (i > 1.5 * startersS && redshirts < redshirtMax && !p.wasRedshirt) {
                            p.isRedshirt = true;
                            redshirts++;
                        }
                    }
                }
            }
        }

        recruitWalkOns();
    }

    public void newCustomHeadCoach(String coachName, int stars, int age) {
        HC = new HeadCoach(coachName, stars, age, this);
    }

    public void newCustomOC(String coachName, int stars, int age) {
        OC = new OC(coachName, stars, age, this);
    }

    public void newCustomDC(String coachName, int stars, int age) {
        DC = new DC(coachName, stars, age, this);
    }

    public void addPlayer(Player p) {
        rosterManager.addPlayer(p);
    }

    /**
     * Sorts players so that best players are higher in depth chart.
     */
    public void sortPlayers() {
        rosterManager.sortPlayers();
    }

    /**
     * Updates poll score based on team stats.
     */
    public void updatePollScore() {
        statsTracker.updatePollScore();
    }

    public float getPreseasonBiasScore() {
        return statsTracker.getPreseasonBiasScore();
    }

    public void updateSOS() {
        statsTracker.updateSOS();
    }

    public double getSOS() {
        return statsTracker.getSOS();
    }

    /**
     * Updates strength of wins based on how opponents have fared.
     */
    public void updateStrengthOfWins() {
        statsTracker.updateStrengthOfWins();
    }


    public void updateLossStrength() {
        statsTracker.updateLossStrength();
    }

    public float getSOSPollScore() {
        return statsTracker.getSOSPollScore();
    }

    public int offenseRating() {
        return statsTracker.offenseRating();
    }

    public int defenseRating() {
        return statsTracker.defenseRating();
    }

    public void calcRPI() {
        statsTracker.calcRPI();
    }

    public float getRPI() {
        return statsTracker.getRPI();
    }

    /**
     * Gets the OffTalent, DefTalent, poll score
     */
    public void updateTalentRatings() {
        statsTracker.updateTalentRatings();
    }

    /**
     * Calculates offensive talent level of team.
     *
     * @return Offensive Talent Level
     */
    public float getOffTalent() {
        return statsTracker.getOffTalent();
    }

    public float getOffSubTalent() {
        return statsTracker.getOffSubTalent();
    }

    /**
     * Calculates defensive talent level of team.
     *
     * @return Defensive Talent Level
     */
    public float getDefTalent() {
        return statsTracker.getDefTalent();
    }

    /**
     * Get the composite Football IQ of the team. Is used in game simulation.
     *
     * @return football iq of the team
     */
    public float getCompositeFootIQ() {
        return statsTracker.getCompositeFootIQ();
    }

    /**
     * team disicipline rating
     */
    public int getTeamDiscipline() {
        return statsTracker.getTeamDiscipline();
    }

    /**
     * team disicipline rating
     */
    public double getTeamChemistry() {
        return statsTracker.getTeamChemistry();
    }

    public int getStaffDiscipline() {
        return statsTracker.getStaffDiscipline();
    }


    /**
     * Get pass proficiency. The higher the more likely the team is to pass.
     *
     * @return integer of how good the team is at passing
     */
    public float getPassProf() {
        return statsTracker.getPassProf();
    }

    /**
     * Get run proficiency. The higher the more likely the team is to run.
     *
     * @return integer of how good the team is at rushing
     */
    public float getRushProf() {
        return statsTracker.getRushProf();
    }

    /**
     * Get how good the team is at defending the pass
     *
     * @return integer of how good
     */
    public float getPassDef() {
        return statsTracker.getPassDef();
    }

    /**
     * Get how good the team is at defending the rush
     *
     * @return integer of how good
     */
    public float getRushDef() {
        return statsTracker.getRushDef();
    }

    /**
     * Get how good the OL is at defending the pass
     * Is the average of power and pass blocking.
     *
     * @return how good they are at blocking the pass.
     */
    public float getCompositeOLPass() {
        return statsTracker.getCompositeOLPass();
    }

    /**
     * Get how good the OL is at defending the rush
     * Is the average of power and rush blocking.
     *
     * @return how good they are at blocking the rush.
     */
    public float getCompositeOLRush() {
        return statsTracker.getCompositeOLRush();
    }

    /**
     * Get how good the DL is at defending the pass.
     * Is the average of power and pass pressure.
     *
     * @return how good they are at putting pressure on passer.
     */
    public float getCompositeDLPass() {
        return statsTracker.getCompositeDLPass();
    }

    /**
     * Get how good the DL is at defending the run.
     * Is the average of power and run stopping.
     *
     * @return how good they are at stopping the RB.
     */
    public float getCompositeDLRush() {
        return statsTracker.getCompositeDLRush();
    }

    //get team info
    public String getTeamHomeInfo() {
        return statsTracker.getTeamHomeInfo();
    }

    /**
     * True from {@link #enterOffSeason()} until the next season's reset. Only read
     * on the season-summary week, the one week where the season's prestige change
     * may or may not be applied yet; later weeks are always booked, so this does
     * not need saving.
     */
    private boolean seasonPrestigeBooked;

    public boolean isSeasonPrestigeBooked() {
        return seasonPrestigeBooked;
    }

    public void enterOffSeason() {
        seasonPrestigeBooked = true;
        prestigePts = calcSeasonPrestige();
        teamPrestige = prestigePts[0];
        totalWins += wins;
        totalLosses += losses;
        curePlayers();
        sortPlayers();
    }

    /**
     * Resets all current-season statistics and schedule state so the team is
     * ready for a brand-new season.  Call this before {@code League.setupSeason()}
     * when starting the next season without a full save/load cycle.
     */
    public void resetSeasonStats() {
        seasonPrestigeBooked = false;
        wins = 0;
        losses = 0;
        teamPoints = 0;
        teamOppPoints = 0;
        teamYards = 0;
        teamOppYards = 0;
        teamPassYards = 0;
        teamRushYards = 0;
        teamOppPassYards = 0;
        teamOppRushYards = 0;
        teamTODiff = 0;
        disciplinePts = 0;

        gameSchedule.clear();
        oocTeams.clear();
        oocWeeks.clear();
        gameWinsAgainst.clear();
        gameLossesAgainst.clear();
        gameWLSchedule.clear();

        confChampion = "";
        sweet16 = "";
        qtFinalWL = "";
        semiFinalWL = "";
        natChampWL = "";

        playersLeaving.clear();
        if (playersTransferring != null) clearPlayersTransferring();
        if (league != null) {
            int seasonYear = league.getYear();
            for (Player p : getAllPlayers()) p.beginSeasonStats(seasonYear);
        }
    }

    //Calculates Prestige Change at end of season
    public int[] calcSeasonPrestige() {

        int goal = projectedPollRank;
        if (goal > league.getTeamList().size()*.875) goal = (int)(league.getTeamList().size()*.875);
        if (goal <= league.getTeamList().size()*.125) goal = (int)(league.getTeamList().size()*.125);
        int diffExpected = goal - rankTeamPollScore;

        int newPrestige = teamPrestige;
        int prestigeChange = 0;

        int ccPts = 0;
        int ncwPts = 0;
        int nflPts = 0;

        int disPts = disciplinePts;

        // Don't add/subtract prestige if they are a penalized team from last season
        if (!bowlBan && !penalized) {
            prestigeChange = Math.round((float) (diffExpected / 7.5));
            int postSeasonGames = 0;
            for(Game g: gameSchedule) {
                if(!g.isRegularSeasonSlot()) {
                    postSeasonGames++;
                }
            }

            // These nudges are one-sided (+1 only); the league-wide inflation they
            // cause is removed by League.normalizeLeaguePrestige() each offseason.
            if((postSeasonGames) > 0 && prestigeChange < 0) prestigeChange++;
            if (prestigeChange < (wins - projectedWins)) prestigeChange++;
            if(prestigeChange <= 0 && rankTeamPollScore < rankTeamPrestige) prestigeChange++;
        }

        //National Title Winner
        if (natChampWL.equals("NCW")) {
            if(rankTeamPrestige == 1) ncwPts += 1;
            if(rankTeamPrestige <= 5) ncwPts += 2;
            else ncwPts += 3;
        }

        if (natChampWL.equals("NCL") || semiFinalWL.equals("SFL")) {
            ncwPts += 1;
        }

        //bonus for winning conference
        if (confChampion.equals("CC")) {
            ccPts += 1;
        }

        if (rankTeamPrestige > (league.getTeamList().size()*.75)) {
            ArrayList<Player> teamAll = getAllPlayers();
            for (int i = 0; i < teamAll.size(); i++) {
                if (teamAll.get(i).year == 4 && teamAll.get(i).ratOvr >= 90) {
                    nflPts++;
                }
            }
            if (nflPts > 1) nflPts = 1;
        }

        // Soft ceiling: without it a dominant team (repeated titles and
        // conference championships) accumulates prestige indefinitely.
        newPrestige = applyPrestigeGain(newPrestige, prestigeChange + ccPts + ncwPts + nflPts + disPts);

        int[] PrestigeScore = {newPrestige, prestigeChange, ccPts, ncwPts, nflPts, disPts};
        return PrestigeScore;
    }

    /**
     * Get a summary of your team's season.
     * Tells how they finished, if they beat/fell short of expecations, and if they won rivalry game.
     *
     * @return String of season summary
     */
    public String seasonSummaryStr() {

        String summary = "Season Analysis:\n\nYour team, " + name + ", finished the season ranked #" + rankTeamPollScore + " with " + wins + " wins and " + losses + " losses.";

        summary += "\n\nYour team was projected to finish ranked #" + projectedPollRank + " with a record of " + projectedWins + " wins and " + (12 - projectedWins) + " losses.";
        if (confChampion.equals("CC"))
            summary += "\n\nCongratulations on winning the " + conference + " Championship!";

        int num = (int)(league.getTeamList().size()*.875);

        if (projectedPollRank > num) {
            summary += "\nDespite being projected at #" + projectedPollRank + ", your goal was to finish in the Top " + num + ".\n\n";
        }
        if (bowlBan || penalized) {
            summary += "\n\nYour team had penalties placed on it by the collegiate administration this season. Recruiting budgets were reduced due to this.";
        } else if ((prestigePts[1]) > 0) {
            summary += "\n\nYou met or exceeded expectations and gained " + prestigePts[1] + " prestige points!";
        } else if ((prestigePts[1]) < 0) {
            summary += "\n\nYou fell short of expectations and lost " + Math.abs(prestigePts[1]) + " prestige points.";
        } else {
            summary += "\n\nYour team performed exactly as expected.";
        }

        if (natChampWL.equals("NCW")) {
            summary += "\n\nYou won the National Championship! Recruits want to play for winners and you have proved that you are one. You gain " + prestigePts[3] + " prestige points!";
        }

        if (natChampWL.equals("NCL") || semiFinalWL.equals("SFL")) {
            summary += "\n\nYou made it to College Football Playoffs! You gain " + prestigePts[3] + " prestige points!";
        }

        if (prestigePts[2] > 0) {
            summary += "\n\nSince you won your conference championship, your team gained " + prestigePts[2] + " prestige points!";
        }
        if (prestigePts[4] > 0) {
            summary += "\n\nYou have Pro caliber talent going to the draft. Since your school isn't expected to have such talents, you will see a gain of " + prestigePts[4] + " prestige points in the off-season!";
        }

        if (disciplinePts < 0) {
            summary += "\n\nYour team had some trouble with disciplinary violations this season and dropped " + Math.abs(disciplinePts) + " prestige points.";
        } else if (disciplinePts > 0) {
            summary += "\n\nYour team stayed out of trouble this season and bonded together. Your team gained " + disciplinePts + " prestige points.";
        }

        summary += "\n\nYour team's current discipline score is " + teamDisciplineScore + "% Rating.";

        summary += "\n\nYour coach grade for this year was: " + HC.getSeasonGrade() + " (" + HC.getCoachScore() + " pts)\n";

        summary += "\n\nPRESTIGE SUMMARY:\n\n";
        summary += "Current Prestige:  " + teamPrestigeStart + " pts [" + getRankStr(rankTeamPrestigeStart) + "]\n";
        summary += "Performance Points:  " + prestigePts[1] + " pts\n";
        if (prestigePts[2] > 0) summary += "Conf Champ Bonus:  " + prestigePts[2] + " pts\n";
        if (natChampWL.equals("NCW")) summary += "Nat Title Bonus:  " + prestigePts[3] + " pts\n";
        if (natChampWL.equals("NCL") || semiFinalWL.equals("SFL") ) summary += "CFP Bonus:  " + prestigePts[3] + " pts\n";
        if (prestigePts[4] > 0) summary += "Pro Draft Bonus:  " + prestigePts[4] + " pts\n";
        summary += "Disciplinary Points:  " + prestigePts[5] + " pts\n";

        summary += "\n\nNEW PRESTIGE:  " + teamPrestige + " pts [" + getRankStr(rankTeamPrestige) + "]\n";

        if (newContract && league.isCareerMode()) {
            summary += CareerContractCopy.seasonSummaryExtension(HC.contractLength);
        } else if (fired) {
            summary += CareerContractCopy.seasonSummaryFired();
        }
        return summary;
    }

    /**
     * Advance season, hiring new coach if needed and calculating new prestige level.
     */
    public void advanceTeamPlayers() {
        advanceSeasonPlayers();
        String camp = trainingCampFocusReport(trainingCamp());
        if (userControlled && !camp.isEmpty()) {
            league.addNewsStory(league.currentWeek + 1, "Training Camp Standouts>" + name
                    + "'s staff singled out its top young prospects for extra work in camp. " + camp);
        }
        checkHallofFame();
        checkCareerRecords(league.leagueRecords);
        checkCareerTeamRecords(teamRecords);
        if(!userControlled) cpuCutPlayers();
    }

    // OFF-SEASON HEAD COACH PROGRESSION
    // CAN BE FIRED OR EXTENDED CONTRACT HERE
    public void advanceHC(LeagueRecords records, TeamRecords teamRecords) {
        if (HC == null) {
            return;
        }
        newContract = false;
        fired = false;
        retired = false;
        int avgOff = league.getAverageYards();


        int totalPDiff = teamPrestige - HC.baselinePrestige;

        double offYards = teamYards - avgOff;
        double defYards = avgOff - teamOppYards;
        double offTal =  league.leagueOffTal - teamStartOffTal;
        double defTal = league.leagueDefTal - teamStartDefTal;

        double offpts = ((offYards / avgOff) + talentShare(offTal, league.leagueOffTal)) * 4;
        double defpts = ((defYards / avgOff) + talentShare(defTal, league.leagueDefTal)) * 4;

        HC.advanceSeason(offpts, defpts);

        teamRecords.checkRecord("Head Coach Year Score", HC.getCoachScore(), HC.name + "%" + abbr, league.getYear());
        teamRecords.checkRecord("Wins", HC.getWins(), HC.name + "%" + abbr, league.getYear());
        teamRecords.checkRecord("National Championships", HC.getNCWins(), HC.name + "%" + abbr, league.getYear());
        teamRecords.checkRecord("Conf Championships", HC.getConfWins(), HC.name + "%" + abbr, league.getYear());
        teamRecords.checkRecord("Bowl Wins", HC.getBowlWins(), HC.name + "%" + abbr, league.getYear());
        teamRecords.checkRecord("Head Coach Awards", HC.getCOTY(), HC.name + "%" + abbr, league.getYear());
        teamRecords.checkRecord("All-Americans", HC.getAllAmericans(), HC.name + "%" + abbr, league.getYear());
        teamRecords.checkRecord("All-Conferences", HC.getAllConference(), HC.name + "%" + abbr, league.getYear());
        teamRecords.checkRecord("Bowl Appearances", (HC.getBowlWins()+HC.getBowlLosses()), HC.name + "%" + abbr, league.getYear());

        records.checkRecord("Wins", HC.getWins(), HC.name + "%" + abbr, league.getYear());
        records.checkRecord("National Championships", HC.getNCWins(), HC.name + "%" + abbr, league.getYear());
        records.checkRecord("Conf Championships", HC.getConfWins(), HC.name + "%" + abbr, league.getYear());
        records.checkRecord("Bowl Wins", HC.getBowlWins(), HC.name + "%" + abbr, league.getYear());
        records.checkRecord("Coach Awards", HC.getCOTY(), HC.name + "%" + abbr, league.getYear());
        records.checkRecord("Coach Year Score", HC.getCoachScore(), HC.name + "%" + abbr, league.getYear());
        records.checkRecord("All-Americans", HC.getAllAmericans(), HC.name + "%" + abbr, league.getYear());
        records.checkRecord("All-Conferences", HC.getAllConference(), HC.name + "%" + abbr, league.getYear());
        records.checkRecord("Bowl Appearances", (HC.getBowlWins()+HC.getBowlLosses()), HC.name + "%" + abbr, league.getYear());

        coachContracts(totalPDiff);

        if (HC != null) {
            if (userControlled && league.isCareerMode() && totalPDiff > promotionNum && teamPrestige >= HC.baselinePrestige) {
                HC.promotionCandidate = true;
            }
        }
    }

    /**
     * Talent gap as a share of the league average, 0 when the average is unknown.
     * A zero average used to divide to NaN; {@code int += NaN} is 0, which then
     * clamped every staff OFF/DEF rating to its floor.
     */
    static double talentShare(double talentGap, int leagueAverage) {
        return leagueAverage > 0 ? talentGap / leagueAverage : 0;
    }

    public void advanceCoordinator() {
        int avgOff = league.getAverageYards();
        double offYards = teamYards - avgOff;
        double defYards = avgOff - teamOppYards;
        double offTal =  league.leagueOffTal - teamStartOffTal;
        double defTal = league.leagueDefTal - teamStartDefTal;

        double offpts = ((offYards / avgOff) + talentShare(offTal, league.leagueOffTal)) * 4;
        double defpts = ((defYards / avgOff) + talentShare(defTal, league.leagueDefTal)) * 4;

        if(OC != null) OC.advanceSeason(offpts, defpts);
        if(DC != null) DC.advanceSeason(offpts, defpts);

        if(OC != null) coordinatorContracts(OC);
        if(DC != null) coordinatorContracts(DC);

    }

    public void coachContracts(int totalPDiff) {
        teamFinance.coachContracts(totalPDiff);
    }

    public void coordinatorContracts(Staff coord) {
        teamFinance.coordinatorContracts(coord);
    }
    

    public void midSeasonFiring() {
        final String hcName = HC.name;
        league.addCoach(new HeadCoach(HC, this));
        HC = null;

       promoteCoach();
       HC.contractLength = 1;
       HC.contractYear = 1;

        if(teamDisciplineScore < 60) {
            teamDisciplineScore = 60;
        }

        league.addNewsStory(0, "FIRED! Acting Head Coach named at " + name + ">" + name + " has fired their head coach, " + hcName +
                " and has promoted his assistant coach, " + HC.name + ", as Acting Head Coach for the remainder of the season. After the season ends, the team will determine what to do for the Head Coach vacancy.");
        league.addNewsHeadline(name + " has fired " + hcName + ".");
    }

    public void newCoachTeamChanges() {

        if(HC.contractLength != 1) teamPrestige = (int)(teamPrestige * knockdownFired);

        resetDisciplineForNewCoach();

    }

    /** A new head coach starts with the locker room at least steady. */
    void resetDisciplineForNewCoach() {
        if(teamDisciplineScore < 60) {
            teamDisciplineScore = 60;
        }
    }

    public void promoteCoach() {
        //make team
        boolean promote = true;
        int stars = (int)((league.getTeamList().size() - rankTeamPrestige) / (league.getTeamList().size()/10.5));
        stars = (int)(SimRandom.nextDouble()*stars) + (stars/4);
        if(stars > 8) stars = 8;
        if(stars < 4) stars = 4;
        int[] ovr = {1,1,1,1};

        //MAKE HEAD COACH
        //HC = new HeadCoach(league.getRandName(), stars, this);
        if(OC != null && DC != null) {
            if(OC.getStaffOverall(ovr) > DC.getStaffOverall(ovr)) {
                HC = new HeadCoach (OC, this);
                if(league.coachStarList.contains(OC)) league.coachStarList.remove(OC);
                OC = null;
                if(league.currentWeek < league.regSeasonWeeks) league.OCCarousel();
            } else {
                HC = new HeadCoach (DC, this);
                if(league.coachStarList.contains(DC)) league.coachStarList.remove(DC);
                DC = null;
                if(league.currentWeek < league.regSeasonWeeks) league.DCCarousel();
            }
        } else if(SimRandom.nextDouble() > 0.50 && OC != null) {
            HC = new HeadCoach (OC, this);
            if(league.coachStarList.contains(OC)) league.coachStarList.remove(OC);
            OC = null;
            if(league.currentWeek < league.regSeasonWeeks) league.OCCarousel();
        } else if (DC != null) {
            HC = new HeadCoach (DC, this);
            if(league.coachStarList.contains(DC)) league.coachStarList.remove(DC);
            DC = null;
            if(league.currentWeek < league.regSeasonWeeks) league.DCCarousel();
        } else {
            HC = new HeadCoach(league.getRandName(), stars, 0, this);
        }

        //done making players, sort them
        sortPlayers();
    }
    
    //If a new HC is hired, decide whether to keep staff or not
    public void newCoachDecisions() {
        if(OC != null && HC.offStrat != OC.offStrat && SimRandom.nextDouble() > 0.30) {
            league.removeCoachStar(OC);
            league.addCoachFreeAgent(new HeadCoach(OC, this));
            league.addNewsStory(league.currentWeek+1, name + " New HC Lets OC Go>The " + name + " have let go of their OC " + OC.name + " after the hiring of new Head Coach " + HC.name);
            league.addNewsHeadline(name + "'s new HC has let go of OC " + OC.name);
            OC = null;
            if(league.currentWeek < league.regSeasonWeeks) league.OCCarousel();
        }
        if(DC != null && HC.defStrat != DC.defStrat && SimRandom.nextDouble() > 0.30) {
            league.removeCoachStar(DC);
            league.addCoachFreeAgent(new HeadCoach(DC, this));
            league.addNewsStory(league.currentWeek+1, name + " New HC Lets DC Go>The " + name + " have let go of their DC " + DC.name + " after the hiring of new Head Coach " + HC.name);
            league.addNewsHeadline(name + "'s new HC has let go of DC " + DC.name);
            DC = null;
            if(league.currentWeek < league.regSeasonWeeks) league.DCCarousel();
        }
    }

    /**
     * Star level of an assistant this program hires or promotes into a
     * coordinator job: the level the league generated the program's staff at
     * (prestige / 10; see Staff.createStaff for how stars map to ratings). Every
     * school used to hire at 6 stars, so within a few seasons top and bottom
     * programs had the same coordinators.
     */
    public int assistantCoachStars() {
        return Math.max(1, Math.min(9, teamPrestige / 10));
    }

    //Provide the minimum overall rating for a new coach hire
    public int getMinCoachHireReq() {
        return teamFinance.getMinCoachHireReq();
    }

    public void midSeasonProgression() {
        PracticeFocus pf = practiceFocus != null ? practiceFocus : PracticeFocus.BALANCED;
        for(Player p : getAllPlayers()) {
            p.midSeasonProgression(pf);
        }
        sortPlayers();
    }

    public String midseasonUserProgression() {

        StringBuilder string = new StringBuilder();
        ArrayList<Player> p = new ArrayList<>();
        p = getAllPlayers();

        for (int i = 0; i < getAllPlayers().size(); i++) {
            if (getAllPlayers().get(i).ratImprovement > 0) {
                string.append(p.get(i).position + " " + p.get(i).name + " [" + p.get(i).getYrStr() + "]   " + p.get(i).ratOvr + " (+" + p.get(i).ratImprovement + ")\n");
            }
        }

        return string.toString();
    }

    /**
     * Advance season for players. Removes seniors and develops underclassmen.
     */
    public void advanceSeasonPlayers() {

        ArrayList<Player> players = getAllPlayers();
        PracticeFocus pf = practiceFocus != null ? practiceFocus : PracticeFocus.BALANCED;
        // Progression reads every team's chemistry per player; only this
        // roster changes in the loop, so the league caches the others.
        league.runWithChemistryScope(this, () -> advanceOrGraduatePlayers(players, pf));

        stabilizeDisciplineFromCoachSkills();
        sortPlayers();
        identifyTransferCandidates();
    }

    private void advanceOrGraduatePlayers(ArrayList<Player> players, PracticeFocus pf) {
        int i = 0;
        while (i < players.size()) {
            // A medical redshirt keeps the senior for another season (the news
            // promised one); seniors with one used to graduate anyway.
            if ((players.get(i).year >= 4 && !players.get(i).isTransfer && !players.get(i).isRedshirt
                    && !players.get(i).isMedicalRS)
                    || (players.get(i).year == 3 && players.get(i).ratOvr > league.nflDeclareThreshold(players.get(i).position) && SimRandom.nextDouble() < NFL_CHANCE)
                    || (players.get(i).year == 2 && players.get(i).wasRedshirt && players.get(i).ratOvr > league.nflDeclareThreshold(players.get(i).position) + sophNFL && SimRandom.nextDouble() < NFL_CHANCE_SOPH)) {
                // Departing players never advance, so count their final-season
                // awards here (Hall of Fame credentials read them next).
                players.get(i).recordSeasonAwards();
                playersLeaving.add(players.get(i));
                removePlayer(players.get(i));
                players.remove(i);
                //need to remove from teamPos array
            } else {
                players.get(i).advanceSeason(pf);
                i++;
            }
        }
    }

    /**
     * Each position's veteran leaders (up to two) each take up to two of its
     * youngest players, highest potential first. Mentees used to be taken in
     * roster order from every class, so the bonus mostly went to upperclassmen
     * about to leave, and it was set before the incoming class arrived.
     */
    public void assignMentors() {
        for (Player p : getAllPlayers()) {
            p.mentorName = "";
        }
        String[] posGroups = {"QB", "RB", "WR", "TE", "OL", "DL", "LB", "CB", "S", "K"};
        for (String pos : posGroups) {
            ArrayList<Player> candidates = new ArrayList<>();
            ArrayList<Player> mentees = new ArrayList<>();
            for (Player p : getAllPlayers()) {
                if (!p.position.equals(pos)) continue;
                if (p.isEligibleMentor()) {
                    candidates.add(p);
                } else if (p.year <= MENTEE_MAX_YEAR) {
                    mentees.add(p);
                }
            }
            mentees.sort(Comparator.comparingInt((Player p) -> p.year).thenComparing((Player p) -> -p.ratPot));
            int mentorsUsed = 0;
            for (Player mentor : candidates) {
                if (mentorsUsed >= 2) break;
                int assigned = 0;
                for (Player mentee : mentees) {
                    if (assigned >= 2) break;
                    if (mentee.mentorName.isEmpty()) {
                        mentee.mentorName = mentor.name;
                        assigned++;
                    }
                }
                if (assigned > 0) mentorsUsed++;
            }
        }
    }

    /**
     * Apply weekly practice outcomes. CPU staffs pick their own focus each
     * preseason ({@link #chooseCpuPracticeFocus()}); they used to be stuck on
     * BALANCED, which adds nothing, so any focus gave the user's players free
     * growth no other program could match.
     * Called each regular-season week from League.playWeek().
     */
    public void applyWeeklyPractice() {
        if (league.currentWeek > league.regSeasonWeeks) return;
        PracticeFocus focus = practiceFocus != null ? practiceFocus : PracticeFocus.BALANCED;
        if (focus == PracticeFocus.BALANCED) return;
        PracticeFocus.PositionGroup posGroup = practicePositionGroup != null
                ? practicePositionGroup : PracticeFocus.PositionGroup.ALL;
        PracticeFocus.FocusIntensity intensity = focusIntensity != null
                ? focusIntensity : PracticeFocus.FocusIntensity.NORMAL;

        for (Player p : getAllPlayers()) {
            p.applyWeeklyPractice(focus, posGroup, intensity);
            if (p.injury == null && SimRandom.nextDouble() < intensity.injuryModifier()) {
                int dur = 1 + (int)(SimRandom.nextDouble() * 3);
                p.injury = new Injury(dur, "Practice (intense)", p);
                // Register it like a game injury, so the injury report, box
                // score and healing pass all see it.
                addPlayerInjured(p);
            }
        }
    }

    /**
     * CPU practice plan: drill the roster's weakest trait group (football IQ,
     * position fundamentals, athleticism, or durability), all position groups,
     * normal intensity. Deterministic (no random draws); the user's team keeps
     * whatever the user chose.
     */
    public void chooseCpuPracticeFocus() {
        if (userControlled) return;
        double iq = 0, fund = 0, ath = 0, dur = 0;
        int n = 0;
        for (Player p : getAllPlayers()) {
            iq += p.ratIntelligence;
            fund += (p.ratAttr1 + p.ratAttr2) / 2.0;
            ath += (p.ratAttr3 + p.ratAttr4) / 2.0;
            dur += p.ratDurability;
            n++;
        }
        practicePositionGroup = PracticeFocus.PositionGroup.ALL;
        focusIntensity = PracticeFocus.FocusIntensity.NORMAL;
        if (n == 0) {
            practiceFocus = PracticeFocus.BALANCED;
            return;
        }
        PracticeFocus best = PracticeFocus.FOOTBALL_IQ;
        double low = iq;
        if (fund < low) { low = fund; best = PracticeFocus.FUNDAMENTALS; }
        if (ath < low) { low = ath; best = PracticeFocus.ATHLETICISM; }
        if (dur < low) { best = PracticeFocus.PHYSICAL; }
        practiceFocus = best;
    }

    /** Mentees come from the freshman and sophomore classes (redshirts included). */
    static final int MENTEE_MAX_YEAR = 2;

    public void selectTrainingCampFocusPlayers() {
        trainingCampFocusNames.clear();
        ArrayList<Player> candidates = new ArrayList<>();
        for (Player p : getAllPlayers()) {
            if (p.year <= 3 && p.year > 0) candidates.add(p);
        }
        if (candidates.isEmpty()) return;
        SimRandom.shuffle(candidates);
        candidates.sort((a, b) -> Integer.compare(b.ratPot, a.ratPot));
        int count = Math.min(3, candidates.size());
        for (int i = 0; i < count; i++) {
            trainingCampFocusNames.add(candidates.get(i).name);
        }
    }

    /**
     * Camp work for every player, with extra for three focus prospects. The user's
     * staff picks them the same way CPU staffs do; nothing ever picked them, so
     * the user's program missed the bonus every year.
     */
    public String trainingCamp() {
        if (trainingCampFocusNames.isEmpty()) {
            selectTrainingCampFocusPlayers();
        }
        StringBuilder report = new StringBuilder();
        for (Player p : getAllPlayers()) {
            int oldOvr = p.ratOvr;
            boolean isFocus = trainingCampFocusNames.contains(p.name);
            p.applyTrainingCampBonus(isFocus);
            p.ratOvr = p.getOverall();
            int delta = p.ratOvr - oldOvr;
            if (delta > 0) {
                report.append(p.position).append(" ").append(p.name);
                if (isFocus) report.append(" (FOCUS)");
                report.append(": +").append(delta).append(" OVR\n");
            }
        }
        trainingCampFocusNames.clear();
        sortPlayers();
        return report.toString();
    }

    /** The focus prospects' lines from a {@link #trainingCamp()} report, joined for a news story. */
    static String trainingCampFocusReport(String report) {
        StringBuilder sb = new StringBuilder();
        for (String line : report.split("\n")) {
            if (line.contains("(FOCUS)")) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(line.replace(" (FOCUS)", "").replace(": +", " +"));
            }
        }
        return sb.length() == 0 ? "" : sb.append(".").toString();
    }

    public void cpuCutPlayers() {
        ArrayList<Player> players = getAllPlayers();
        int excessPlayers = players.size() - minPlayers;
        if (excessPlayers <= 0) {
            return;
        }

        int cuts = SimRandom.nextInt(excessPlayers + 1);
        if (cuts == 0) {
            return;
        }

        Collections.sort(players, new CompPlayerOVR());

        for(int i = 0; i < cuts; i++) {
            removePlayer(players.get(players.size()-i-1));
        }
    }

    /**
     * Trims a CPU roster to {@link RosterRules#MAX_PLAYERS}: the cap was only
     * enforced on the user's recruiting board, and CPU classes plus transfers
     * pushed rosters into the 80s. Cuts the lowest-value players beyond each
     * position's minimum (the best {@code MIN_*} at each position are kept, so
     * starters and the depth chart are never touched).
     *
     * @return how many players were cut
     */
    public int enforceRosterCap() {
        ArrayList<Player> players = getAllPlayers();
        int excess = players.size() - RosterRules.MAX_PLAYERS;
        if (excess <= 0 || userControlled) return 0;

        java.util.Map<String, ArrayList<Player>> byPos = new java.util.LinkedHashMap<>();
        for (Player p : players) byPos.computeIfAbsent(p.position, k -> new ArrayList<>()).add(p);
        ArrayList<Player> cuttable = new ArrayList<>();
        for (java.util.Map.Entry<String, ArrayList<Player>> e : byPos.entrySet()) {
            ArrayList<Player> group = e.getValue();
            group.sort((a, b) -> Double.compare(rosterValue(b), rosterValue(a)));
            int keep = Math.max(RosterRules.minForPosition(e.getKey()), 1);
            for (int i = keep; i < group.size(); i++) cuttable.add(group.get(i));
        }
        cuttable.sort((a, b) -> Double.compare(rosterValue(a), rosterValue(b)));
        int cut = 0;
        for (int i = 0; i < cuttable.size() && cut < excess; i++) {
            removePlayer(cuttable.get(i));
            playersInjured.remove(cuttable.get(i));
            cut++;
        }
        if (cut > 0) sortPlayers();
        return cut;
    }

    /** Keep-or-cut value: current rating plus room to grow, weighted toward young players. */
    private static double rosterValue(Player p) {
        double growth = Math.max(0, p.ratPot - p.ratOvr);
        return p.ratOvr + growth * (p.year <= 2 ? 0.5 : 0.2);
    }

    public void cutPlayer(Player p) {

        if(p.troubledTimes > 1) {
            HC.ratDiscipline += 5;
            disciplinePts ++;
            adjustDisciplineScore(3);
        }

        if(p.position.equals("QB")) {
            for(PlayerQB i : teamQBs) {
                if(i == p) { league.addToTransferPool(i); break; }
            }
            teamQBs.remove(p);
        }
        if(p.position.equals("RB")) {
            for(PlayerRB i : teamRBs) {
                if(i == p) { league.addToTransferPool(i); break; }
            }
            teamRBs.remove(p);
        }
        if(p.position.equals("WR")) {
            for(PlayerWR i : teamWRs) {
                if(i == p) { league.addToTransferPool(i); break; }
            }
            teamWRs.remove(p);
        }
        if(p.position.equals("TE")) {
            for(PlayerTE i : teamTEs) {
                if(i == p) { league.addToTransferPool(i); break; }
            }
            teamTEs.remove(p);
        }
        if(p.position.equals("OL")) {
            for(PlayerOL i : teamOLs) {
                if(i == p) { league.addToTransferPool(i); break; }
            }
            teamOLs.remove(p);
        }
        if(p.position.equals("K")) {
            for(PlayerK i : teamKs) {
                if(i == p) { league.addToTransferPool(i); break; }
            }
            teamKs.remove(p);
        }
        if(p.position.equals("DL")) {
            for(PlayerDL i : teamDLs) {
                if(i == p) { league.addToTransferPool(i); break; }
            }
            teamDLs.remove(p);
        }
        if(p.position.equals("LB")) {
            for(PlayerLB i : teamLBs) {
                if(i == p) { league.addToTransferPool(i); break; }
            }
            teamLBs.remove(p);
        }
        if(p.position.equals("CB")) {
            for(PlayerCB i : teamCBs) {
                if(i == p) { league.addToTransferPool(i); break; }
            }
            teamCBs.remove(p);
        }
        if(p.position.equals("S")) {
            for(PlayerS i : teamSs) {
                if(i == p) { league.addToTransferPool(i); break; }
            }
            teamSs.remove(p);
        }

        if(league.currentWeek < league.regSeasonWeeks+3) {
            recruitWalkOns();
        }

        league.addNewsHeadline(name + " cuts " + p.position + " " + p.name + " [" + p.ratOvr + "]");
    }

    public void removePlayer(Player p){
        if(p.position.equals("QB")) teamQBs.remove(p);
        if(p.position.equals("RB")) teamRBs.remove(p);
        if(p.position.equals("WR")) teamWRs.remove(p);
        if(p.position.equals("TE")) teamTEs.remove(p);
        if(p.position.equals("OL")) teamOLs.remove(p);
        if(p.position.equals("K")) teamKs.remove(p);
        if(p.position.equals("DL")) teamDLs.remove(p);
        if(p.position.equals("LB")) teamLBs.remove(p);
        if(p.position.equals("CB")) teamCBs.remove(p);
        if(p.position.equals("S")) teamSs.remove(p);
    }

    /**
     * Scan the roster and mark transfer candidates into the transferring list.
     * Named to avoid confusion with {@link #getTransferringPlayers()}.
     */
    public void identifyTransferCandidates() {

        // PLAYER TRANSFERS
        // Juniors/Seniors - rated 75+ who have not played more than 4 games total and are not starters on teams > 60
        int i;
        dismissalChance = Math.round((100 - HC.ratDiscipline) / 10);
        int transferChance = 12;
        int transferYear = 2;  //2: Junior 1: Sophomore 0: Freshman

        sortPlayers();
        i = 0;
        while (i < teamQBs.size() && teamQBs.size() > 1) {
            int chance = 1;
            if (Math.abs(teamQBs.get(i).homeState - location) > transferYear) ++chance;
            if (teamQBs.get(i).character < dismissalRat) ++chance;
            if (teamQBs.get(i).getGamesStarted() < gradTransferMinGames) ++chance;
            if (teamQBs.get(i).year == 4) ++chance;
            if (teamQBs.get(i).character > gradTransferRat && teamQBs.get(i).year == 4) ++chance;
            if (teamQBs.get(i).year < 2) --chance;
            chance += teamQBs.get(i).troubledTimes;

            if (teamQBs.get(i).year > (transferYear) && !teamQBs.get(i).isMedicalRS && teamQBs.get(i).ratOvr > ratTransfer && teamQBs.get(i) != teamQBs.get(0) && (int) (SimRandom.nextDouble() * (transferChance - 2)) < chance && !teamQBs.get(i).isTransfer || teamQBs.get(i).troubledTimes > SimRandom.nextDouble() * dismissalChance) {
                teamQBs.get(i).isTransfer = true;
                if (teamQBs.get(i).troubledTimes > 0) {
                    league.addNewsStory(league.currentWeek + 1,name + " Player Dismissed>Following several incidents, " + name + " has dismissed QB " + teamQBs.get(i).name + ". The player will have to sit out a year if he chooses to transfer to a new program.");
                    league.addNewsHeadline(name + " has dismissed QB " + teamQBs.get(i).name + ".");
                    teamQBs.get(i).character += (int) (SimRandom.nextDouble() * 20);
                    adjustDisciplineScore(3);
                }
                if (teamQBs.get(i).character > gradTransferRat && teamQBs.get(i).year == 4) {
                    teamQBs.get(i).isTransfer = false;
                    teamQBs.get(i).isGradTransfer = true;
                    league.addNewsStory(league.currentWeek + 1,name + " Grad Transfer>" + name + " QB " + teamQBs.get(i).name + " has announced that he will be leaving the school to attend Grad school elsewhere. He will start his search for a new school immediately.");
                }
                playersTransferring.add(teamQBs.get(i));
                league.addToTransferPool(teamQBs.get(i));
                teamQBs.remove(i);
            }
            ++i;
        }

        i = 0;
        while (i < teamRBs.size() && teamRBs.size() > 2) {
            int chance = 0;
            if (Math.abs(teamRBs.get(i).homeState - location) > transferYear) ++chance;
            if (teamRBs.get(i).character < dismissalRat) ++chance;
            if (teamRBs.get(i).getGamesStarted() < gradTransferMinGames) ++chance;
            if (teamRBs.get(i).year == 4) ++chance;
            chance += teamRBs.get(i).troubledTimes;
            if (teamRBs.get(i).character > gradTransferRat && teamRBs.get(i).year == 4) ++chance;

            if (teamRBs.get(i).year > transferYear && !teamRBs.get(i).isMedicalRS && teamRBs.get(i).ratOvr > ratTransfer && (int) (SimRandom.nextDouble() * transferChance) < chance && !teamRBs.get(i).isTransfer || teamRBs.get(i).troubledTimes > SimRandom.nextDouble() * dismissalChance) {
                if (teamRBs.get(i) != teamRBs.get(0) && teamRBs.get(i) != teamRBs.get(1)) {
                    teamRBs.get(i).isTransfer = true;
                    if (teamRBs.get(i).troubledTimes > 0) {
                        league.addNewsStory(league.currentWeek + 1,name + " Player Dismissed>Following several incidents, " + name + " has dismissed RB " + teamRBs.get(i).name + ". The player will have to sit out a year if he chooses to transfer to a new program.");
                        league.addNewsHeadline(name + " has dismissed RB " + teamRBs.get(i).name + ".");
                        teamRBs.get(i).character += (int) (SimRandom.nextDouble() * 15);
                        adjustDisciplineScore(3);
                    }
                    if (teamRBs.get(i).character > gradTransferRat && teamRBs.get(i).year == 4) {
                        teamRBs.get(i).isTransfer = false;
                        teamRBs.get(i).isGradTransfer = true;
                        league.addNewsStory(league.currentWeek + 1,name + " Grad Transfer>" + name + " RB " + teamRBs.get(i).name + " has announced that he will be leaving the school to attend Grad school elsewhere. He will start his search for a new school immediately.");
                    }
                    playersTransferring.add(teamRBs.get(i));
                    league.addToTransferPool(teamRBs.get(i));
                    teamRBs.remove(i);
                }
            }
            ++i;
        }

        i = 0;
        while (i < teamWRs.size() && teamWRs.size() > 3) {
            int chance = 0;
            if (Math.abs(teamWRs.get(i).homeState - location) > transferYear) ++chance;
            if (teamWRs.get(i).character < dismissalRat) ++chance;
            if (teamWRs.get(i).getGamesStarted() < gradTransferMinGames) ++chance;
            if (teamWRs.get(i).year == 4) ++chance;
            chance += teamWRs.get(i).troubledTimes;
            if (teamWRs.get(i).character > gradTransferRat && teamWRs.get(i).year == 4) ++chance;

            if (teamWRs.get(i).year > transferYear && !teamWRs.get(i).isMedicalRS && teamWRs.get(i).ratOvr > ratTransfer && (int) (SimRandom.nextDouble() * transferChance) < chance && !teamWRs.get(i).isTransfer || teamWRs.get(i).troubledTimes > SimRandom.nextDouble() * dismissalChance) {
                if (teamWRs.get(i) != teamWRs.get(0) && teamWRs.get(i) != teamWRs.get(1) && teamWRs.get(i) != teamWRs.get(2)) {
                    teamWRs.get(i).isTransfer = true;
                    if (teamWRs.get(i).troubledTimes > 0) {
                        league.addNewsStory(league.currentWeek + 1,name + " Player Dismissed>Following several incidents, " + name + " has dismissed WR " + teamWRs.get(i).name + ". The player will have to sit out a year if he chooses to transfer to a new program.");
                        league.addNewsHeadline(name + " has dismissed WR " + teamWRs.get(i).name + ".");
                        teamWRs.get(i).character += (int) (SimRandom.nextDouble() * 15);
                        adjustDisciplineScore(3);
                    }
                    if (teamWRs.get(i).character > gradTransferRat && teamWRs.get(i).year == 4) {
                        teamWRs.get(i).isTransfer = false;
                        teamWRs.get(i).isGradTransfer = true;
                        league.addNewsStory(league.currentWeek + 1,name + " Grad Transfer>" + name + " WR " + teamWRs.get(i).name + " has announced that he will be leaving the school to attend Grad school elsewhere. He will start his search for a new school immediately.");
                    }
                    playersTransferring.add(teamWRs.get(i));
                    league.addToTransferPool(teamWRs.get(i));
                    teamWRs.remove(i);
                }
            }
            ++i;
        }

        i = 0;
        while (i < teamTEs.size() && teamTEs.size() > 1) {
            int chance = 0;
            if (Math.abs(teamTEs.get(i).homeState - location) > transferYear) ++chance;
            if (teamTEs.get(i).character < dismissalRat) ++chance;
            if (teamTEs.get(i).getGamesStarted() < gradTransferMinGames) ++chance;
            if (teamTEs.get(i).year == 4) ++chance;
            chance += teamTEs.get(i).troubledTimes;
            if (teamTEs.get(i).character > gradTransferRat && teamTEs.get(i).year == 4) ++chance;

            if (teamTEs.get(i).year > transferYear && !teamTEs.get(i).isMedicalRS && teamTEs.get(i).ratOvr > ratTransfer && teamTEs.get(i) != teamTEs.get(0) && (int) (SimRandom.nextDouble() * transferChance) < chance && !teamTEs.get(i).isTransfer || teamTEs.get(i).troubledTimes > SimRandom.nextDouble() * dismissalChance) {
                teamTEs.get(i).isTransfer = true;
                if (teamTEs.get(i).troubledTimes > 0) {
                    league.addNewsStory(league.currentWeek + 1,name + " Player Dismissed>Following several incidents, " + name + " has dismissed TE " + teamTEs.get(i).name + ". The player will have to sit out a year if he chooses to transfer to a new program.");
                    teamTEs.get(i).character += (int) (SimRandom.nextDouble() * 15);
                    adjustDisciplineScore(3);
                }
                if (teamTEs.get(i).character > gradTransferRat && teamTEs.get(i).year == 4) {
                    teamTEs.get(i).isTransfer = false;
                    teamTEs.get(i).isGradTransfer = true;
                    league.addNewsStory(league.currentWeek + 1,name + " Grad Transfer>" + name + " TE " + teamTEs.get(i).name + " has announced that he will be leaving the school to attend Grad school elsewhere. He will start his search for a new school immediately.");
                }
                playersTransferring.add(teamTEs.get(i));
                league.addToTransferPool(teamTEs.get(i));
                teamTEs.remove(i);
            }
            ++i;
        }

        i = 0;
        while (i < teamOLs.size() && teamOLs.size() > 5) {
            int chance = 0;
            if (Math.abs(teamOLs.get(i).homeState - location) > transferYear) ++chance;
            if (teamOLs.get(i).character < dismissalRat) ++chance;
            if (teamOLs.get(i).getGamesStarted() < gradTransferMinGames) ++chance;
            if (teamOLs.get(i).year == 4) ++chance;
            chance += teamOLs.get(i).troubledTimes;
            if (teamOLs.get(i).character > gradTransferRat && teamOLs.get(i).year == 4) ++chance;

            if (teamOLs.get(i).year > transferYear && !teamOLs.get(i).isMedicalRS && teamOLs.get(i).ratOvr > ratTransfer && (int) (SimRandom.nextDouble() * transferChance) < chance && !teamOLs.get(i).isTransfer || teamOLs.get(i).troubledTimes > SimRandom.nextDouble() * dismissalChance) {
                if (teamOLs.get(i) != teamOLs.get(0) && teamOLs.get(i) != teamOLs.get(1) && teamOLs.get(i) != teamOLs.get(2) && teamOLs.get(i) != teamOLs.get(3) && teamOLs.get(i) != teamOLs.get(4)) {
                    teamOLs.get(i).isTransfer = true;
                    if (teamOLs.get(i).troubledTimes > 0) {
                        league.addNewsStory(league.currentWeek + 1,name + " Player Dismissed>Following several incidents, " + name + " has dismissed OL " + teamOLs.get(i).name + ". The player will have to sit out a year if he chooses to transfer to a new program.");
                        teamOLs.get(i).character += (int) (SimRandom.nextDouble() * 15);
                        adjustDisciplineScore(3);
                    }
                    if (teamOLs.get(i).character > gradTransferRat && teamOLs.get(i).year == 4) {
                        teamOLs.get(i).isTransfer = false;
                        teamOLs.get(i).isGradTransfer = true;
                        league.addNewsStory(league.currentWeek + 1,name + " Grad Transfer>" + name + " OL " + teamOLs.get(i).name + " has announced that he will be leaving the school to attend Grad school elsewhere. He will start his search for a new school immediately.");
                    }
                    playersTransferring.add(teamOLs.get(i));
                    league.addToTransferPool(teamOLs.get(i));
                    teamOLs.remove(i);
                }
            }
            ++i;
        }

        i = 0;
        while (i < teamKs.size() && teamKs.size() > 1) {
            int chance = 0;
            if (Math.abs(teamKs.get(i).homeState - location) > transferYear) ++chance;
            if (teamKs.get(i).character < dismissalRat) ++chance;
            if (teamKs.get(i).getGamesStarted() < gradTransferMinGames) ++chance;
            if (teamKs.get(i).year == 4) ++chance;
            chance += teamKs.get(i).troubledTimes;
            if (teamKs.get(i).character > gradTransferRat && teamKs.get(i).year == 4) ++chance;

            if (teamKs.get(i).year > transferYear && !teamKs.get(i).isMedicalRS && teamKs.get(i).ratOvr > ratTransfer && teamKs.get(i) != teamKs.get(0) && (int) (SimRandom.nextDouble() * (transferChance + 2)) < chance && !teamKs.get(i).isTransfer || teamKs.get(i).troubledTimes > SimRandom.nextDouble() * dismissalChance) {
                teamKs.get(i).isTransfer = true;
                if (teamKs.get(i).troubledTimes > 0) {
                    league.addNewsStory(league.currentWeek + 1,name + " Player Dismissed>Following several incidents, " + name + " has dismissed K " + teamKs.get(i).name + ". The player will have to sit out a year if he chooses to transfer to a new program.");
                    teamKs.get(i).character += (int) (SimRandom.nextDouble() * 15);
                    adjustDisciplineScore(3);
                }
                if (teamKs.get(i).character > gradTransferRat && teamKs.get(i).year == 4) {
                    teamKs.get(i).isTransfer = false;
                    teamKs.get(i).isGradTransfer = true;
                    league.addNewsStory(league.currentWeek + 1,name + " Grad Transfer>" + name + " K " + teamKs.get(i).name + " has announced that he will be leaving the school to attend Grad school elsewhere. He will start his search for a new school immediately.");
                }
                playersTransferring.add(teamKs.get(i));
                league.addToTransferPool(teamKs.get(i));
                teamKs.remove(i);
            }
            ++i;
        }

        i = 0;
        while (i < teamDLs.size() && teamDLs.size() > 4) {
            int chance = 0;
            if (Math.abs(teamDLs.get(i).homeState - location) > transferYear) ++chance;
            if (teamDLs.get(i).character < dismissalRat) ++chance;
            if (teamDLs.get(i).getGamesStarted() < gradTransferMinGames) ++chance;
            if (teamDLs.get(i).year == 4) ++chance;
            chance += teamDLs.get(i).troubledTimes;
            if (teamDLs.get(i).character > gradTransferRat && teamDLs.get(i).year == 4) ++chance;

            if (teamDLs.get(i).year > transferYear && !teamDLs.get(i).isMedicalRS && teamDLs.get(i).ratOvr > ratTransfer && (int) (SimRandom.nextDouble() * transferChance) < chance && !teamDLs.get(i).isTransfer || teamDLs.get(i).troubledTimes > SimRandom.nextDouble() * dismissalChance) {
                if (teamDLs.get(i) != teamDLs.get(0) && teamDLs.get(i) != teamDLs.get(1) && teamDLs.get(i) != teamDLs.get(2) && teamDLs.get(i) != teamDLs.get(3)) {
                    teamDLs.get(i).isTransfer = true;
                    if (teamDLs.get(i).troubledTimes > 0) {
                        league.addNewsStory(league.currentWeek + 1,name + " Player Dismissed>Following several incidents, " + name + " has dismissed DL " + teamDLs.get(i).name + ". The player will have to sit out a year if he chooses to transfer to a new program.");
                        league.addNewsHeadline(name + " has dismissed DL " + teamDLs.get(i).name + ".");
                        teamDLs.get(i).character += (int) (SimRandom.nextDouble() * 15);
                        adjustDisciplineScore(3);
                    }
                    if (teamDLs.get(i).character > gradTransferRat && teamDLs.get(i).year == 4) {
                        teamDLs.get(i).isTransfer = false;
                        teamDLs.get(i).isGradTransfer = true;
                        league.addNewsStory(league.currentWeek + 1,name + " Grad Transfer>" + name + " DL " + teamDLs.get(i).name + " has announced that he will be leaving the school to attend Grad school elsewhere. He will start his search for a new school immediately.");
                    }
                    playersTransferring.add(teamDLs.get(i));
                    league.addToTransferPool(teamDLs.get(i));
                    teamDLs.remove(i);
                }
            }
            ++i;
        }

        i = 0;
        while (i < teamLBs.size() && teamLBs.size() > 3) {
            int chance = 0;
            if (Math.abs(teamLBs.get(i).homeState - location) > transferYear) ++chance;
            if (teamLBs.get(i).character < dismissalRat) ++chance;
            if (teamLBs.get(i).getGamesStarted() < gradTransferMinGames) ++chance;
            if (teamLBs.get(i).year == 4) ++chance;
            chance += teamLBs.get(i).troubledTimes;
            if (teamLBs.get(i).character > gradTransferRat && teamLBs.get(i).year == 4) ++chance;

            if (teamLBs.get(i).year > transferYear && !teamLBs.get(i).isMedicalRS && teamLBs.get(i).ratOvr > ratTransfer && (int) (SimRandom.nextDouble() * transferChance) < chance && !teamLBs.get(i).isTransfer || teamLBs.get(i).troubledTimes > SimRandom.nextDouble() * dismissalChance) {
                if (teamLBs.get(i) != teamLBs.get(0) && teamLBs.get(i) != teamLBs.get(1) && teamLBs.get(i) != teamLBs.get(2)) {
                    teamLBs.get(i).isTransfer = true;
                    if (teamLBs.get(i).troubledTimes > 0) {
                        league.addNewsStory(league.currentWeek + 1,name + " Player Dismissed>Following several incidents, " + name + " has dismissed LB " + teamLBs.get(i).name + ". The player will have to sit out a year if he chooses to transfer to a new program.");
                        teamLBs.get(i).character += (int) (SimRandom.nextDouble() * 15);
                        adjustDisciplineScore(3);
                    }
                    if (teamLBs.get(i).character > gradTransferRat && teamLBs.get(i).year == 4) {
                        teamLBs.get(i).isTransfer = false;
                        teamLBs.get(i).isGradTransfer = true;
                        league.addNewsStory(league.currentWeek + 1,name + " Grad Transfer>" + name + " LB " + teamLBs.get(i).name + " has announced that he will be leaving the school to attend Grad school elsewhere. He will start his search for a new school immediately.");
                    }
                    playersTransferring.add(teamLBs.get(i));
                    league.addToTransferPool(teamLBs.get(i));
                    teamLBs.remove(i);
                }
            }
            ++i;
        }

        i = 0;
        while (i < teamCBs.size() && teamCBs.size() > 3) {
            int chance = 0;
            if (Math.abs(teamCBs.get(i).homeState - location) > transferYear) ++chance;
            if (teamCBs.get(i).character < dismissalRat) ++chance;
            if (teamCBs.get(i).getGamesStarted() < gradTransferMinGames) ++chance;
            if (teamCBs.get(i).year == 4) ++chance;
            chance += teamCBs.get(i).troubledTimes;
            if (teamCBs.get(i).character > gradTransferRat && teamCBs.get(i).year == 4) ++chance;

            if (teamCBs.get(i).year > transferYear && !teamCBs.get(i).isMedicalRS && teamCBs.get(i).ratOvr > ratTransfer && (int) (SimRandom.nextDouble() * transferChance) < chance && !teamCBs.get(i).isTransfer || teamCBs.get(i).troubledTimes > SimRandom.nextDouble() * dismissalChance) {
                if (teamCBs.get(i) != teamCBs.get(0) && teamCBs.get(i) != teamCBs.get(1) && teamCBs.get(i) != teamCBs.get(2) && teamCBs.get(i) != teamCBs.get(3)) {
                    teamCBs.get(i).isTransfer = true;
                    if (teamCBs.get(i).troubledTimes > 0) {
                        league.addNewsStory(league.currentWeek + 1,name + " Player Dismissed>Following several incidents, " + name + " has dismissed CB " + teamCBs.get(i).name + ". The player will have to sit out a year if he chooses to transfer to a new program.");
                        league.addNewsHeadline(name + " has dismissed CB " + teamCBs.get(i).name + ".");
                        teamCBs.get(i).character += (int) (SimRandom.nextDouble() * 15);
                        adjustDisciplineScore(3);
                    }
                    if (teamCBs.get(i).character > gradTransferRat && teamCBs.get(i).year == 4) {
                        teamCBs.get(i).isTransfer = false;
                        teamCBs.get(i).isGradTransfer = true;
                        league.addNewsStory(league.currentWeek + 1,name + " Grad Transfer>" + name + " CB " + teamCBs.get(i).name + " has announced that he will be leaving the school to attend Grad school elsewhere. He will start his search for a new school immediately.");
                    }
                    playersTransferring.add(teamCBs.get(i));
                    league.addToTransferPool(teamCBs.get(i));
                    teamCBs.remove(i);
                }
            }
            ++i;
        }

        i = 0;
        while (i < teamSs.size() && teamSs.size() > 1) {
            int chance = 0;
            if (Math.abs(teamSs.get(i).homeState - location) > transferYear) ++chance;
            if (teamSs.get(i).character < dismissalRat) ++chance;
            if (teamSs.get(i).getGamesStarted() < gradTransferMinGames) ++chance;
            if (teamSs.get(i).year == 4) ++chance;
            chance += teamSs.get(i).troubledTimes;
            if (teamSs.get(i).character > gradTransferRat && teamSs.get(i).year == 4) ++chance;

            if (teamSs.get(i).year > transferYear && !teamSs.get(i).isMedicalRS && teamSs.get(i).ratOvr > ratTransfer && (int) (SimRandom.nextDouble() * transferChance) < chance && !teamSs.get(i).isTransfer || teamSs.get(i).troubledTimes > SimRandom.nextDouble() * dismissalChance) {
                if (teamSs.get(i) != teamSs.get(0) && teamSs.get(i) != teamSs.get(1)) {
                    teamSs.get(i).isTransfer = true;
                    if (teamSs.get(i).troubledTimes > 0) {
                        league.addNewsStory(league.currentWeek + 1,name + " Player Dismissed>Following several incidents, " + name + " has dismissed S " + teamSs.get(i).name + ". The player will have to sit out a year if he chooses to transfer to a new program.");
                        teamSs.get(i).character += (int) (SimRandom.nextDouble() * 15);
                        adjustDisciplineScore(3);
                    }
                    if (teamSs.get(i).character > gradTransferRat && teamSs.get(i).year == 4) {
                        teamSs.get(i).isTransfer = false;
                        teamSs.get(i).isGradTransfer = true;
                        league.addNewsStory(league.currentWeek + 1,name + " Grad Transfer>" + name + " S " + teamSs.get(i).name + " has announced that he will be leaving the school to attend Grad school elsewhere. He will start his search for a new school immediately.");
                    }
                    playersTransferring.add(teamSs.get(i));
                    league.addToTransferPool(teamSs.get(i));
                    teamSs.remove(i);
                }
            }
            ++i;
        }

        ArrayList<Player> players = getAllPlayers();

        for (int p = 0; p < players.size(); p++) {
            if (players.get(p).year >= 4) {
                players.get(p).year = 4;
            }
        }
    }


    /** Position order of the {@code int[10]} recruit-need arrays. */
    public static final String[] RECRUIT_POSITIONS = {"QB", "RB", "WR", "TE", "OL", "K", "DL", "LB", "CB", "S"};

    /** Index of {@code pos} in {@link #RECRUIT_POSITIONS}, or -1. */
    public static int recruitPositionIndex(String pos) {
        for (int i = 0; i < RECRUIT_POSITIONS.length; i++) {
            if (RECRUIT_POSITIONS[i].equals(pos)) return i;
        }
        return -1;
    }

    /** How many play {@code RECRUIT_POSITIONS[i]} (starters + rotation subs); weights the class top-up. */
    int playingAt(int i) {
        switch (i) {
            case 0: return startersQB + subQB;
            case 1: return startersRB + subRB;
            case 2: return startersWR + subWR;
            case 3: return startersTE + subTE;
            case 4: return startersOL + subOL;
            case 5: return startersK + subK;
            case 6: return startersDL + subDL;
            case 7: return startersLB + subLB;
            case 8: return startersCB + subCB;
            default: return startersS + subS;
        }
    }

    private java.util.List<? extends Player> recruitGroup(int i) {
        switch (i) {
            case 0: return teamQBs;
            case 1: return teamRBs;
            case 2: return teamWRs;
            case 3: return teamTEs;
            case 4: return teamOLs;
            case 5: return teamKs;
            case 6: return teamDLs;
            case 7: return teamLBs;
            case 8: return teamCBs;
            default: return teamSs;
        }
    }

    /**
     * OVR of the last player in the rotation at {@code RECRUIT_POSITIONS[i]} (the
     * {@link #playingAt}-th best), or 0 when the rotation has an open spot: what a
     * recruit must beat to play. Reads only.
     */
    int rotationOvr(int i) {
        java.util.List<? extends Player> group = recruitGroup(i);
        int k = Math.max(1, playingAt(i));
        if (group.size() < k) {
            return 0;
        }
        int[] ovrs = new int[group.size()];
        for (int j = 0; j < ovrs.length; j++) {
            ovrs[j] = group.get(j).ratOvr;
        }
        Arrays.sort(ovrs);
        return ovrs[ovrs.length - k];
    }

    private static int countNonTransfers(java.util.List<? extends Player> players) {
        int n = 0;
        for (Player p : players) {
            if (!p.isTransfer) n++;
        }
        return n;
    }

    /**
     * The class a program must sign before any top-up, in {@link #RECRUIT_POSITIONS}
     * order: each position's shortfall below its minimum (sitting transfers not
     * counted), raised to the {@link #pipelineNeed} of young players. Reads only.
     */
    public int[] recruitNeedsBeforeTopUp() {
        int[] mins = {minQBs, minRBs, minWRs, minTEs, minOLs, minKs, minDLs, minLBs, minCBs, minSs};
        int[] needs = new int[RECRUIT_POSITIONS.length];
        for (int i = 0; i < needs.length; i++) {
            // A surplus position needs nobody. Negative needs used to be summed
            // into the roster estimate (signing one extra random recruit per
            // surplus player, 65 + surplus in all) and could swallow the top-up,
            // which only adds a player when the need ends up positive.
            int need = Math.max(0, mins[i] - countNonTransfers(recruitGroup(i)));
            // Pipeline: needs counted only heads, so a room of three upperclass QBs
            // signed no QB until all three left at once (~7% of CPU programs went
            // three straight classes without one, then started a true freshman).
            // Two young QBs (a redshirt stays "young" an extra year, so a target
            // of one still allowed three-class QB droughts).
            int playing = i == 0 ? 4 : i == 5 ? 2 * startersK : playingAt(i);
            needs[i] = Math.max(need, pipelineNeed(recruitGroup(i), playing));
        }
        return needs;
    }

    /**
     * A CPU program's whole signing class, in {@link #RECRUIT_POSITIONS} order:
     * {@link #recruitNeedsBeforeTopUp()}, then topped up to {@link #minPlayers} in
     * proportion to how many play each position (never kickers). The top-up draws
     * from the league stream.
     */
    public int[] cpuRecruitNeeds() {
        int[] needs = recruitNeedsBeforeTopUp();
        int rosterSize = getTeamSize();
        for (int n : needs) rosterSize += n;
        // Top up to the roster target in proportion to how many each position
        // plays (starters + rotation subs). The draw was uniform over nine
        // positions, so a QB was as likely as an offensive lineman.
        int[] slots = {0, 1, 2, 3, 4, 6, 7, 8, 9};
        int totalWeight = 0;
        for (int i : slots) totalWeight += playingAt(i);
        for (int i = rosterSize; i < minPlayers; i++) {
            int x = (int) (SimRandom.nextDouble() * totalWeight);
            int pos = 0;
            while (x >= playingAt(slots[pos])) x -= playingAt(slots[pos++]);
            needs[slots[pos]]++;
        }
        return needs;
    }

    //GET FINAL RECRUITING NEEDS PRIOR TO RECRUITING
    /**
     * Generates and signs a whole class at once, as CPU programs recruited before
     * the shared national pool ({@link RecruitPool}); kept for tools and tests.
     */
    public void CPUrecruiting() {
        if (!userControlled) {
            int[] n = cpuRecruitNeeds();
            recruitPlayersFreshman(n[0], n[1], n[2], n[3], n[4], n[5], n[6], n[7], n[8], n[9]);
        }
    }

    /**
     * Adds a signed prospect from the national pool to this roster as the same
     * object (pool bookkeeping and the save refer to it), and makes this its team.
     */
    public void signRecruit(Player p) {
        p.team = this;
        switch (p.position) {
            case "QB": teamQBs.add((PlayerQB) p); break;
            case "RB": teamRBs.add((PlayerRB) p); break;
            case "WR": teamWRs.add((PlayerWR) p); break;
            case "TE": teamTEs.add((PlayerTE) p); break;
            case "OL": teamOLs.add((PlayerOL) p); break;
            case "K": teamKs.add((PlayerK) p); break;
            case "DL": teamDLs.add((PlayerDL) p); break;
            case "LB": teamLBs.add((PlayerLB) p); break;
            case "CB": teamCBs.add((PlayerCB) p); break;
            case "S": teamSs.add((PlayerS) p); break;
            default: throw new IllegalArgumentException("Unknown position " + p.position);
        }
    }

    /**
     * The star level this program's freshmen start from before the per-recruit
     * nudge ({@link #nudgedRecruitStars}); refreshes conference prestige once.
     */
    int recruitStarBase() {
        return Math.max(getRecruitLevel(), minRecruitStar);
    }

    /** One recruit's star rating, drawn as {@link #recruitPlayersFreshman} draws it. */
    int nudgedRecruitStars(int base) {
        int recruitChance = HC != null ? HC.ratTalent - 33 : teamPrestige - 50;
        return Math.min(nudgeCpuFreshmanStarRating(base, recruitChance), 10);
    }

    /** A new freshman at {@code pos}, priced for {@code t} (its prestige and location set his cost). */
    static Player newFreshman(String pos, String name, int stars, Team t) {
        switch (pos) {
            case "QB": return new PlayerQB(name, 1, stars, t);
            case "RB": return new PlayerRB(name, 1, stars, t);
            case "WR": return new PlayerWR(name, 1, stars, t);
            case "TE": return new PlayerTE(name, 1, stars, t);
            case "OL": return new PlayerOL(name, 1, stars, t);
            case "K": return new PlayerK(name, 1, stars, t);
            case "DL": return new PlayerDL(name, 1, stars, t);
            case "LB": return new PlayerLB(name, 1, stars, t);
            case "CB": return new PlayerCB(name, 1, stars, t);
            case "S": return new PlayerS(name, 1, stars, t);
            default: throw new IllegalArgumentException("Unknown position " + pos);
        }
    }

    public int getTeamSize() {
        return rosterManager.getTeamSize();
    }

    /**
     * Recruits a CPU class signs at a position to keep a pipeline: half of
     * {@code playing} (at least one) should be freshmen or sophomores, so the
     * position never empties when a class graduates. At most two a year.
     */
    static int pipelineNeed(java.util.List<? extends Player> players, int playing) {
        int target = Math.max(1, (playing + 1) / 2);
        int young = 0;
        for (Player p : players) {
            if (!p.isTransfer && p.year <= 2) young++;
        }
        return Math.max(0, Math.min(2, target - young));
    }

    public int getRecruitLevel() {
        return teamFinance.getRecruitLevel();
    }

    public int getUserRecruitBudget() {
        return teamFinance.getUserRecruitBudget();
    }

    public int getUserRecruitStars() {
        return teamFinance.getUserRecruitStars();
    }

    /**
     * Recruit freshmen at each position.
     * This is used after each season.
     *
     * @param qbNeeds
     * @param rbNeeds
     * @param wrNeeds
     * @param kNeeds
     * @param olNeeds
     * @param sNeeds
     * @param cbNeeds
     * @param dlNeeds
     * @param teNeeds
     * @param lbNeeds
     */
    public void recruitPlayersFreshman(int qbNeeds, int rbNeeds, int wrNeeds, int teNeeds, int olNeeds, int kNeeds, int dlNeeds, int lbNeeds, int cbNeeds, int sNeeds) {
        //make team
        int stars;
        int recruitChance;
        if (HC != null) {
            recruitChance = HC.ratTalent - 33;
        } else {
            recruitChance = teamPrestige - 50;
        }

        for (int i = 0; i < qbNeeds; ++i) {
            stars = getRecruitLevel();
            if (stars < minRecruitStar) stars = minRecruitStar;
            stars = nudgeCpuFreshmanStarRating(stars, recruitChance);
            if (stars > 10) stars = 10;
            //make QBs
            teamQBs.add(new PlayerQB(league.getRandName(), 1, stars, this));
        }

        for (int i = 0; i < rbNeeds; ++i) {
            stars = getRecruitLevel();
            if (stars < minRecruitStar) stars = minRecruitStar;
            stars = nudgeCpuFreshmanStarRating(stars, recruitChance);
            if (stars > 10) stars = 10;

            //make RBs
            teamRBs.add(new PlayerRB(league.getRandName(), 1, stars, this));
        }

        for (int i = 0; i < wrNeeds; ++i) {
            stars = getRecruitLevel();
            if (stars < minRecruitStar) stars = minRecruitStar;
            stars = nudgeCpuFreshmanStarRating(stars, recruitChance);
            if (stars > 10) stars = 10;

            //make WRs
            teamWRs.add(new PlayerWR(league.getRandName(), 1, stars, this));
        }

        for (int i = 0; i < teNeeds; ++i) {
            stars = getRecruitLevel();
            if (stars < minRecruitStar) stars = minRecruitStar;
            stars = nudgeCpuFreshmanStarRating(stars, recruitChance);
            if (stars > 10) stars = 10;

            //make TEs
            teamTEs.add(new PlayerTE(league.getRandName(), 1, stars, this));
        }

        for (int i = 0; i < olNeeds; ++i) {
            stars = getRecruitLevel();
            if (stars < minRecruitStar) stars = minRecruitStar;
            stars = nudgeCpuFreshmanStarRating(stars, recruitChance);
            if (stars > 10) stars = 10;

            //make OLs
            teamOLs.add(new PlayerOL(league.getRandName(), 1, stars, this));
        }

        for (int i = 0; i < kNeeds; ++i) {
            stars = getRecruitLevel();
            if (stars < minRecruitStar) stars = minRecruitStar;
            stars = nudgeCpuFreshmanStarRating(stars, recruitChance);
            if (stars > 10) stars = 10;

            //make Ks
            teamKs.add(new PlayerK(league.getRandName(), 1, stars, this));
        }

        for (int i = 0; i < dlNeeds; ++i) {
            stars = getRecruitLevel();
            if (stars < minRecruitStar) stars = minRecruitStar;
            stars = nudgeCpuFreshmanStarRating(stars, recruitChance);
            if (stars > 10) stars = 10;

            //make DLs
            teamDLs.add(new PlayerDL(league.getRandName(), 1, stars, this));
        }

        for (int i = 0; i < lbNeeds; ++i) {
            stars = getRecruitLevel();
            if (stars < minRecruitStar) stars = minRecruitStar;
            stars = nudgeCpuFreshmanStarRating(stars, recruitChance);
            if (stars > 10) stars = 10;
            //make LBs
            teamLBs.add(new PlayerLB(league.getRandName(), 1, stars, this));
        }

        for (int i = 0; i < cbNeeds; ++i) {
            stars = getRecruitLevel();
            if (stars < minRecruitStar) stars = minRecruitStar;
            stars = nudgeCpuFreshmanStarRating(stars, recruitChance);
            if (stars > 10) stars = 10;

            //make CBs
            teamCBs.add(new PlayerCB(league.getRandName(), 1, stars, this));
        }

        for (int i = 0; i < sNeeds; ++i) {
            stars = getRecruitLevel();
            if (stars < minRecruitStar) stars = minRecruitStar;
            stars = nudgeCpuFreshmanStarRating(stars, recruitChance);
            if (stars > 10) stars = 10;

            //make Ss
            teamSs.add(new PlayerS(league.getRandName(), 1, stars, this));
        }

        //done making players, sort
        sortPlayers();
        recruitWalkOns();
    }

    /**
     * CPU freshmen: random nudge to star rating after the prestige-based level is chosen.
     * {@code recruitChance} is {@code HC.ratTalent - 33} when a head coach exists, else
     * {@code teamPrestige - 50}. The roll is equivalent to comparing two uniform draws:
     * upshift when {@code recruitChance * U1 > U2 * 50} (same odds as before); then a
     * separate uniform scales movement toward {@code maxStarRating} or down toward zero.
     */
    private int nudgeCpuFreshmanStarRating(int stars, int recruitChance) {
        return teamFinance.nudgeCpuFreshmanStarRating(stars, recruitChance);
    }

    /**
     * Recruits walk ons at each needed position.
     * This is used by user teams if there is a dearth at any position.
     *
     * <p>A position short of its minimum always gets walk-ons. Redshirts and
     * sitting-out transfers are also replaced (they cannot play this season), but
     * only while the roster is under {@link RosterRules#MAX_PLAYERS}: those extra
     * walk-ons used to push a full user roster to 76-78 after signing day (CPU
     * rosters are trimmed to the cap, the user's never are).
     */
    public void recruitWalkOns() {
        int[] roster = {getAllPlayers().size()};
        addWalkOns(teamQBs, minQBs, roster, (n, s) -> new PlayerQB(n, 1, s, this, true));
        addWalkOns(teamRBs, minRBs, roster, (n, s) -> new PlayerRB(n, 1, s, this, true));
        addWalkOns(teamWRs, minWRs, roster, (n, s) -> new PlayerWR(n, 1, s, this, true));
        addWalkOns(teamTEs, minTEs, roster, (n, s) -> new PlayerTE(n, 1, s, this, true));
        addWalkOns(teamOLs, minOLs, roster, (n, s) -> new PlayerOL(n, 1, s, this, true));
        addWalkOns(teamKs, minKs, roster, (n, s) -> new PlayerK(n, 1, s, this, true));
        addWalkOns(teamDLs, minDLs, roster, (n, s) -> new PlayerDL(n, 1, s, this, true));
        addWalkOns(teamLBs, minLBs, roster, (n, s) -> new PlayerLB(n, 1, s, this, true));
        addWalkOns(teamCBs, minCBs, roster, (n, s) -> new PlayerCB(n, 1, s, this, true));
        addWalkOns(teamSs, minSs, roster, (n, s) -> new PlayerS(n, 1, s, this, true));

        //done making players, sort them
        sortPlayers();
    }

    private <P extends Player> void addWalkOns(ArrayList<P> group, int min, int[] roster,
                                               java.util.function.BiFunction<String, Integer, P> make) {
        int unavailable = 0;
        for (P p : group) {
            if (p.isRedshirt || p.isTransfer) unavailable++;
        }
        int needs = min - group.size() + unavailable;
        int hardNeeds = min - group.size();
        for (int i = 0; i < needs; ++i) {
            if (i >= hardNeeds && roster[0] >= RosterRules.MAX_PLAYERS) break;
            int star = (int) (SimRandom.nextDouble() * 2) + 1;
            group.add(make.apply(league.getRandName(), star));
            roster[0]++;
        }
    }

    public PlayerQB[] getQBRecruits(int rating) {
        int adjNumRecruits = numRecruits;
        PlayerQB[] recruits = new PlayerQB[adjNumRecruits + 2 * recruitExtras];
        int stars;

        for (int i = 0; i < adjNumRecruits; ++i) {
            stars = (int) (rating * (float) (adjNumRecruits - i / 2) / adjNumRecruits);
            recruits[i] = new PlayerQB(league.getRandName(), 1, stars, this);
        }

        int r = adjNumRecruits;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerQB(league.getRandName(), 1, 2, this);
        }

        r = adjNumRecruits + recruitExtras;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerQB(league.getRandName(), 1, 1, this);
        }

        Arrays.sort(recruits, new CompRecruit());
        return recruits;
    }

    public PlayerRB[] getRBRecruits(int rating) {
        int adjNumRecruits = numRecruits;
        PlayerRB[] recruits = new PlayerRB[adjNumRecruits + 2 * recruitExtras];
        int stars;

        for (int i = 0; i < adjNumRecruits; ++i) {
            stars = (int) (rating * (float) (adjNumRecruits - i / 2) / adjNumRecruits);
            recruits[i] = new PlayerRB(league.getRandName(), 1, stars, this);
        }


        int r = adjNumRecruits;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerRB(league.getRandName(), 1, 2, this);
        }

        r = adjNumRecruits + recruitExtras;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerRB(league.getRandName(), 1, 1, this);
        }

        Arrays.sort(recruits, new CompRecruit());
        return recruits;
    }

    public PlayerWR[] getWRRecruits(int rating) {
        int adjNumRecruits = 2 * numRecruits;
        PlayerWR[] recruits = new PlayerWR[adjNumRecruits + 2 * recruitExtras];
        int stars;

        for (int i = 0; i < adjNumRecruits; ++i) {
            stars = (int) (rating * (float) (adjNumRecruits - i / 2) / adjNumRecruits);
            recruits[i] = new PlayerWR(league.getRandName(), 1, stars, this);
        }


        int r = adjNumRecruits;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerWR(league.getRandName(), 1, 2, this);
        }

        r = adjNumRecruits + recruitExtras;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerWR(league.getRandName(), 1, 1, this);
        }

        Arrays.sort(recruits, new CompRecruit());
        return recruits;
    }

    public PlayerTE[] getTERecruits(int rating) {
        int adjNumRecruits = numRecruits;
        PlayerTE[] recruits = new PlayerTE[adjNumRecruits + 2 * recruitExtras];
        int stars;

        for (int i = 0; i < adjNumRecruits; ++i) {
            stars = (int) (rating * (float) (adjNumRecruits - i / 2) / adjNumRecruits);
            recruits[i] = new PlayerTE(league.getRandName(), 1, stars, this);
        }


        int r = adjNumRecruits;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerTE(league.getRandName(), 1, 2, this);
        }

        r = adjNumRecruits + recruitExtras;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerTE(league.getRandName(), 1, 1, this);
        }

        Arrays.sort(recruits, new CompRecruit());
        return recruits;
    }

    public PlayerOL[] getOLRecruits(int rating) {
        int adjNumRecruits = 2 * numRecruits;
        PlayerOL[] recruits = new PlayerOL[adjNumRecruits + 2 * recruitExtras];
        int stars;

        for (int i = 0; i < adjNumRecruits; ++i) {
            stars = (int) (rating * (float) (adjNumRecruits - i / 2) / adjNumRecruits);
            recruits[i] = new PlayerOL(league.getRandName(), 1, stars, this);
        }


        int r = adjNumRecruits;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerOL(league.getRandName(), 1, 2, this);
        }

        r = adjNumRecruits + recruitExtras;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerOL(league.getRandName(), 1, 1, this);
        }

        Arrays.sort(recruits, new CompRecruit());
        return recruits;
    }

    public PlayerK[] getKRecruits(int rating) {
        int adjNumRecruits = numRecruits;
        PlayerK[] recruits = new PlayerK[adjNumRecruits + 2 * recruitExtras];
        int stars;

        for (int i = 0; i < adjNumRecruits; ++i) {
            stars = (int) (rating * (float) (adjNumRecruits - i / 2) / adjNumRecruits);
            recruits[i] = new PlayerK(league.getRandName(), 1, stars, this);
        }


        int r = adjNumRecruits;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerK(league.getRandName(), 1, 2, this);
        }

        r = adjNumRecruits + recruitExtras;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerK(league.getRandName(), 1, 1, this);
        }

        Arrays.sort(recruits, new CompRecruit());
        return recruits;
    }

    public PlayerDL[] getDLRecruits(int rating) {
        int adjNumRecruits = 2 * numRecruits;
        PlayerDL[] recruits = new PlayerDL[adjNumRecruits + 2 * recruitExtras];
        int stars;

        for (int i = 0; i < adjNumRecruits; ++i) {
            stars = (int) (rating * (float) (adjNumRecruits - i / 2) / adjNumRecruits);
            recruits[i] = new PlayerDL(league.getRandName(), 1, stars, this);
        }


        int r = adjNumRecruits;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerDL(league.getRandName(), 1, 2, this);
        }

        r = adjNumRecruits + recruitExtras;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerDL(league.getRandName(), 1, 1, this);
        }

        Arrays.sort(recruits, new CompRecruit());
        return recruits;
    }

    public PlayerLB[] getLBRecruits(int rating) {
        int adjNumRecruits = 2 * numRecruits;
        PlayerLB[] recruits = new PlayerLB[adjNumRecruits + 2 * recruitExtras];
        int stars;

        for (int i = 0; i < adjNumRecruits; ++i) {
            stars = (int) (rating * (float) (adjNumRecruits - i / 2) / adjNumRecruits);
            recruits[i] = new PlayerLB(league.getRandName(), 1, stars, this);
        }


        int r = adjNumRecruits;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerLB(league.getRandName(), 1, 2, this);
        }

        r = adjNumRecruits + recruitExtras;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerLB(league.getRandName(), 1, 1, this);
        }

        Arrays.sort(recruits, new CompRecruit());
        return recruits;
    }

    public PlayerCB[] getCBRecruits(int rating) {
        int adjNumRecruits = 2 * numRecruits;
        PlayerCB[] recruits = new PlayerCB[adjNumRecruits + 2 * recruitExtras];
        int stars;

        for (int i = 0; i < adjNumRecruits; ++i) {
            stars = (int) (rating * (float) (adjNumRecruits - i / 2) / adjNumRecruits);
            recruits[i] = new PlayerCB(league.getRandName(), 1, stars, this);
        }


        int r = adjNumRecruits;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerCB(league.getRandName(), 1, 2, this);
        }

        r = adjNumRecruits + recruitExtras;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerCB(league.getRandName(), 1, 1, this);
        }

        Arrays.sort(recruits, new CompRecruit());
        return recruits;
    }

    public PlayerS[] getSRecruits(int rating) {
        int adjNumRecruits = numRecruits;
        PlayerS[] recruits = new PlayerS[adjNumRecruits + 2 * recruitExtras];
        int stars;

        for (int i = 0; i < adjNumRecruits; ++i) {
            stars = (int) (rating * (float) (adjNumRecruits - i / 2) / adjNumRecruits);
            recruits[i] = new PlayerS(league.getRandName(), 1, stars, this);
        }


        int r = adjNumRecruits;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerS(league.getRandName(), 1, 2, this);
        }

        r = adjNumRecruits + recruitExtras;
        for (int i = 0; i < recruitExtras; ++i) {
            recruits[r + i] = new PlayerS(league.getRandName(), 1, 1, this);
        }

        Arrays.sort(recruits, new CompRecruit());
        return recruits;
    }


    /**
     * Recruit all players given in a string
     */
    public void recruitPlayersFromStr(String playersStr) {
        if (playersStr == null || playersStr.isEmpty()) {
            recruitWalkOns();
            return;
        }
        String[] players = playersStr.split("%\n");
        if (players.length == 0) {
            recruitWalkOns();
            return;
        }
        int i = 0;
        String currLine = players[0];
        while (!currLine.equals("END_RECRUITS")) {
            loadPlayerSaveData(currLine, false);
            i++;
            if (i >= players.length) {
                break;
            }
            currLine = players[i];
        }

        recruitWalkOns();

    }

    /**
     * Strength index for the current signing class (true freshmen only, excluding RS-year zero).
     * Each freshman above {@link #two} contributes tier points ({@link #five}+ → 150 … {@link #two}+ → 30);
     * lower-rated freshmen still dilute the average slightly via the denominator.
     *
     * @return non-negative score; 0 if there are no eligible freshmen
     */
    public float getRecruitingClassRat() {
        double classStrength = 0;
        int numFreshman = 0;
        int numFreshmanScoring = 0;
        ArrayList<Player> allPlayers = getAllPlayers();
        for (Player p : allPlayers) {
            if (p.year == 1 && !p.wasRedshirt) {
                numFreshman++;
            }
            if (p.year == 1 && !p.wasRedshirt && p.ratOvr > two) {
                int pRat;
                if (p.ratOvr > five) {
                    pRat = 150;
                } else if (p.ratOvr > four) {
                    pRat = 120;
                } else if (p.ratOvr > three) {
                    pRat = 75;
                } else if (p.ratOvr > two) {
                    pRat = 30;
                } else {
                    pRat = 5;
                }

                classStrength += pRat;
                numFreshmanScoring++;
            }
        }
        if (numFreshman <= 0) {
            return 0;
        }
        double denom = numFreshmanScoring + (0.33 * (numFreshman - numFreshmanScoring));
        if (denom <= 0) {
            return 0;
        }
        float out = (float) (classStrength / denom);
        return Float.isFinite(out) ? out : 0f;
    }

    public void getLeagueFreshman() {
        ArrayList<Player> teamPlayers = getAllPlayers();
        for (int p = 0; p < teamPlayers.size(); ++p) {
            if (teamPlayers.get(p).year == 1 && !teamPlayers.get(p).isRedshirt) {
                league.addFreshman(teamPlayers.get(p));
            }
            if (teamPlayers.get(p).year == 1 && teamPlayers.get(p).isRedshirt) {
                league.addRedshirt(teamPlayers.get(p));
            }
        }
    }

    public String getTopRecruit() {
        String topRecruit="";

        ArrayList<Player> teamPlayers = getAllPlayers();
        ArrayList<Player> teamRecruits = new ArrayList<>();

        for (int p = 0; p < teamPlayers.size(); ++p) {
            if (teamPlayers.get(p).year == 1 && !teamPlayers.get(p).wasRedshirt && !teamPlayers.get(p).position.equals("K")) {
                teamRecruits.add(teamPlayers.get(p));
            }
        }
        Collections.sort(teamRecruits, new CompPlayer());

        if(teamRecruits.size() > 0) topRecruit = teamRecruits.get(0).position + " " + teamRecruits.get(0).name + " (" + teamRecruits.get(0).ratOvr + ")";
        else topRecruit = "No Recruits";

        return topRecruit;
    }


    //Set Redshirts
    public void setRedshirts(ArrayList<Player> redshirts, ArrayList<Player> unredshirt, int position) {
        switch (position) {
            case 0:
                for (Player p : redshirts) {
                    p.isRedshirt = true;
                }
                for (Player p : unredshirt) {
                    p.isRedshirt = false;
                }
                Collections.sort(teamQBs, new CompPlayer());
                break;
            case 1:
                for (Player p : redshirts) {
                    p.isRedshirt = true;
                }
                for (Player p : unredshirt) {
                    p.isRedshirt = false;
                }
                Collections.sort(teamRBs, new CompPlayer());
                break;
            case 2:
                for (Player p : redshirts) {
                    p.isRedshirt = true;
                }
                for (Player p : unredshirt) {
                    p.isRedshirt = false;
                }
                Collections.sort(teamWRs, new CompPlayer());
                break;
            case 3:
                for (Player p : redshirts) {
                    p.isRedshirt = true;
                }
                for (Player p : unredshirt) {
                    p.isRedshirt = false;
                }
                Collections.sort(teamTEs, new CompPlayer());
                break;
            case 4:
                for (Player p : redshirts) {
                    p.isRedshirt = true;
                }
                for (Player p : unredshirt) {
                    p.isRedshirt = false;
                }
                Collections.sort(teamOLs, new CompPlayer());
                break;
            case 5:
                for (Player p : redshirts) {
                    p.isRedshirt = true;
                }
                for (Player p : unredshirt) {
                    p.isRedshirt = false;
                }
                Collections.sort(teamKs, new CompPlayer());
                break;
            case 6:
                for (Player p : redshirts) {
                    p.isRedshirt = true;
                }
                for (Player p : unredshirt) {
                    p.isRedshirt = false;
                }
                Collections.sort(teamDLs, new CompPlayer());
                break;
            case 7:
                for (Player p : redshirts) {
                    p.isRedshirt = true;
                }
                for (Player p : unredshirt) {
                    p.isRedshirt = false;
                }
                Collections.sort(teamLBs, new CompPlayer());
                break;
            case 8:
                for (Player p : redshirts) {
                    p.isRedshirt = true;
                }
                for (Player p : unredshirt) {
                    p.isRedshirt = false;
                }
                Collections.sort(teamCBs, new CompPlayer());
                break;
            case 9:
                for (Player p : redshirts) {
                    p.isRedshirt = true;
                }
                for (Player p : unredshirt) {
                    p.isRedshirt = false;
                }
                Collections.sort(teamSs, new CompPlayer());
                break;
        }

        // Set ranks so that Off/Def Talent rankings are updated
        if (league.currentWeek < league.regSeasonWeeks+2) league.setTeamRanks();
    }

    public int countRedshirts() {
        return rosterManager.countRedshirts();
    }

    //Set Redshirts
    public int getActivePlayers(int position) {
        return rosterManager.getActivePlayers(position);
    }


    /**
     * Updates team history.
     */
    public void updateTeamHistory() {
        String histYear;
        if (teamPrestige > teamPrestigeStart)
            histYear = league.getYear() + ": #" + rankTeamPollScore + " " + name + " (" + wins + "-" + losses + ") "
                    + confChampion + " " + semiFinalWL + natChampWL + " Prs: " + teamPrestige + " (+" + (teamPrestige - teamPrestigeStart) + ")";
        else
            histYear = league.getYear() + ": #" + rankTeamPollScore + " " + name + " (" + wins + "-" + losses + ") "
                    + confChampion + " " + semiFinalWL + natChampWL + " Prs: " + teamPrestige + " (" + (teamPrestige - teamPrestigeStart) + ")";
        histYear += ">Head Coach: " + (HC != null ? HC.name : "Vacant");
        for (int i = League.REGULAR_SEASON_GAMES; i < gameSchedule.size(); ++i) {
            Game g = gameSchedule.get(i);
            histYear += ">" + g.gameName + ": ";
            String[] gameSum = getGameSummaryStr(i);
            histYear += gameSum[1] + " " + gameSum[2];
        }

        teamHistory.add(new TeamHistoryRecord(
                league.getYear(), wins, losses, 0, 0, rankTeamPollScore,
                teamPoints, teamOppPoints, teamYards, teamOppYards, teamTODiff,

                teamPrestige, teamPrestigeStart, histYear
        ));


    }

    public void updateCoachHistory(Staff c) {
        String histYear;
        if (teamPrestige > teamPrestigeStart)
            histYear = league.getYear() + ": [" + c.position + "] #" + rankTeamPollScore + " " + name + " (" + wins + "-" + losses + ") "
                    + confChampion + " " + semiFinalWL + natChampWL + " Prs: " + teamPrestige + " (+" + (teamPrestige - teamPrestigeStart) + ")";
        else
            histYear = league.getYear() + ": [" + c.position + "] #" + rankTeamPollScore + " " + name + " (" + wins + "-" + losses + ") "
                    + confChampion + " " + semiFinalWL + natChampWL + " Prs: " + teamPrestige + " (" + (teamPrestige - teamPrestigeStart) + ")";

        for (int i = League.REGULAR_SEASON_GAMES; i < gameSchedule.size(); ++i) {
            Game g = gameSchedule.get(i);
            histYear += ">" + g.gameName + ": ";
            String[] gameSum = getGameSummaryStr(i);
            histYear += gameSum[1] + " " + gameSum[2];
        }

        c.history.add(histYear);
    }

    /**
     * Gets the team history as a String array
     *
     * @return team history
     */
    public String[] getTeamHistoryList() {
        String[] hist = new String[teamHistory.size() + 8];
        hist[0] = "Location: " + league.getRegion(location);
        hist[1] = "Prestige: " + teamPrestige + " ("+ getRankStr(rankTeamPrestige) + ")";
        hist[2] = "Overall W-L: " + totalWins + "-" + totalLosses + " (" + df2.format(getWinPCT(totalWins, totalLosses)) + "%)";
        hist[3] = "Conf Champ Record: " + totalCCs + "-" + totalCCLosses + " (" + df2.format(getWinPCT(totalCCs, totalCCLosses)) + "%)";
        hist[4] = "Bowl Game Record: " + totalBowls + "-" + totalBowlLosses + " (" + df2.format(getWinPCT(totalBowls, totalBowlLosses)) + "%)";
        hist[5] = "National Champ Record: " + totalNCs + "-" + totalNCLosses + " (" + df2.format(getWinPCT(totalNCs, totalNCLosses)) + "%)";
        hist[6] = "Hall of Famers: " + HoFCount;
        hist[7] = " ";

        int j = 0;
        for (int i = teamHistory.size(); i >0; --i) {
            hist[j + 8] = teamHistory.get(i-1).toString();

            j++;
        }
        return hist;
    }

    public float getWinPCT(int w, int l) {
        if(w+l < 1) return 0;
        else {
            return (float)w/(w+l)*100;
        }
    }
    //DISCIPLINE SYSTEM

    public void disciplineSuccess() {
        HC.ratDiscipline += (int) (SimRandom.nextDouble() *3);
        OC.ratDiscipline += (int) (SimRandom.nextDouble() *2);
        DC.ratDiscipline += (int) (SimRandom.nextDouble() *2);
        
        adjustDisciplineScore((int) (SimRandom.nextDouble() * 3));
    }

    //Disipline the most likely player that committed offense based on disicpline rating
    public void disciplineFailure() {
        getLowDisciplinePlayers(65);

        if(!userControlled) {
            int random = (int) (SimRandom.nextDouble() * playersDis.size());
            if (random > playersDis.size()-1) random = playersDis.size()-1;
            Player player = playersDis.get(random);

            int duration = (int) (SimRandom.nextDouble() * (66 - player.character) / 2);
            if (duration <= 0) duration = 1;
            int issueNo = duration-1;
            if(issueNo >= issue.length) issueNo = issue.length - 1;
            String description = issue[issueNo];

            int choice = HC.ratDiscipline - (int)(80*SimRandom.nextDouble());
            if(choice > 15) {
                choice = 1;
                duration = duration*2;
            }
            else if (choice > -20) {
                choice = 2;
            }
            else choice = 3;

            disciplineAction(player, description, duration, choice);

        } else {
            disciplineAction = true;
        }
    }

    //Apply Suspensions to Player
    public void suspendPlayerSetup(GameUiBridge main) {
        GameUiBridge bridge = main == null ? GameUiBridge.NO_OP : main;
        if (playersDis == null || playersDis.isEmpty()) {
            getLowDisciplinePlayers(75);
        }
        if (playersDis == null || playersDis.isEmpty()) {
            disciplineAction = false;
            return;
        }
        int random = (int) (SimRandom.nextDouble() * playersDis.size());
        if (random > playersDis.size() - 1) random = playersDis.size() - 1;
        Player player = playersDis.get(random);

        int duration = (int) (SimRandom.nextDouble() * (65 - player.character) / 2);
        if (duration <= 0) duration = 1;
        int duration2 = duration * 2;
        int issueNo = duration-1;
        if(issueNo >= issue.length) issueNo = issue.length - 1;
        String description = issue[issueNo];

        bridge.disciplineAction(player, description, duration, duration2);
    }

    public void disciplineAction(Player player, String description, int duration, int choice) {
        //choice = 1 - good discipline 2- medium 3- ignore
        int penalty = (65-player.character)/2;

        if(choice == 1) {
            HC.ratDiscipline -= penalty*.75;
            if(player.offensePos.contains(player.position) || player.olPos.contains(player.position)) OC.ratDiscipline -= penalty*.50;
            if(player.defensePos.contains(player.position)) DC.ratDiscipline -= penalty*.50;
            disciplinePts --;
            adjustDisciplineScore(-penalty);
            teamBudget -= (penalty * 100);
        } else if(choice == 2) {
            HC.ratDiscipline -= penalty*1.25;
            if(player.offensePos.contains(player.position) || player.olPos.contains(player.position)) OC.ratDiscipline -= penalty*1.0;
            if(player.defensePos.contains(player.position)) DC.ratDiscipline -= penalty*1.0;
            disciplinePts --;
            adjustDisciplineScore(-penalty * 1.45);
            teamBudget -= (penalty * 175);
            
        } else {
            player.troubledTimes++;
            HC.ratDiscipline -= penalty*1.55;
            if(player.offensePos.contains(player.position) || player.olPos.contains(player.position)) OC.ratDiscipline -= penalty*1.40;
            if(player.defensePos.contains(player.position)) DC.ratDiscipline -= penalty*1.40;
            disciplinePts --;
            adjustDisciplineScore(-penalty * 1.65);
            teamBudget -= (penalty * 250);
        }
        teamBudget = Math.max(0, teamBudget);

        if(choice == 1 || choice == 2) {
            player.isSuspended = true;
            player.ratPot -= duration * 5;
            player.ratIntelligence -= duration * 3;
            player.weeksSuspended = duration;
            player.troubledTimes++;
            if (player.ratOvr > 84) {
                league.addNewsStory(player.team.league.currentWeek + 1, "Player Suspended!>" + player.team.name + "'s " + player.position + ", " + player.name + " was suspended from the team today. The team cited the reason as: " + description
                        + ". The player will be suspended for " + duration + (duration == 1 ? " week." : " weeks."));
                league.addNewsHeadline(player.team.name + "'s " + player.position + ", " + player.name + " was suspended for " + duration + (duration == 1 ? " week" : " weeks") + " due to " + description
                        + ".");
            }

            if(userControlled) {
                suspensionNews = "Player Suspended!\n\n" + player.team.name + "'s star " + player.position + ", " + player.name + " was suspended from the team today. The team cited the reason as: " + description
                        + ". The player will be suspended for " + duration + (duration == 1 ? " week." : " weeks.");
                league.addNewsHeadline(player.team.name + "'s " + player.position + ", " + player.name + " was suspended for " + duration + (duration == 1 ? " week" : " weeks") + " due to " + description
                        + ".");
                suspension = true;
            } else {
                // Integer division used to make this roll 0, so repeat offenders always stayed.
                if(player.troubledTimes > 1 && canSpare(player) && SimRandom.nextDouble() < HC.ratDiscipline / 100.0) {
                    removePlayer(player);
                    HC.ratDiscipline += 5;
                    disciplinePts ++;
                    adjustDisciplineScore(penalty * .5);
                }
            }
            sortPlayers();
        }
    }

    public void getLowDisciplinePlayers(int minRating) {
        playersDis = new ArrayList<>();
        checkSuspensionPosition(teamQBs, startersQB + subQB, minRating);
        checkSuspensionPosition(teamRBs, startersRB + subRB, minRating);
        checkSuspensionPosition(teamWRs, startersWR + subWR, minRating);
        checkSuspensionPosition(teamTEs, startersTE + subTE, minRating);
        checkSuspensionPosition(teamOLs, startersOL + subOL, minRating);
        checkSuspensionPosition(teamKs, startersK + subK, minRating);
        checkSuspensionPosition(teamDLs, startersDL + subDL, minRating);
        checkSuspensionPosition(teamLBs, startersLB + subLB, minRating);
        checkSuspensionPosition(teamCBs, startersCB + subCB, minRating);
        checkSuspensionPosition(teamSs, startersS + subS, minRating);
        if (playersDis.isEmpty() && minRating < 85) {
            getLowDisciplinePlayers(85);
        }
    }

    public void checkSuspensionPosition(ArrayList<? extends Player> players, int numStarters, int minRating) {
        int numInjured = 0;

        for (Player p : players) {
            if (p.injury != null && !p.isSuspended) {
                numInjured++;
            }
        }

        // Only suspend if there are people left
        if (numInjured < numStarters && players != null && !players.isEmpty()) {
            int limit = Math.min(numStarters, players.size());
            for (int i = 0; i < limit; ++i) {
                Player p = players.get(i);
                if (p.character < minRating) {
                    playersDis.add(p);
                }
            }
        }
    }

    /** Whether the depth chart still meets its minimum without {@code p}. */
    private boolean canSpare(Player p) {
        return recruitGroup(recruitPositionIndex(p.position)).size() > RosterRules.minForPosition(p.position);
    }

    public void updateSuspensions() {
        ArrayList<Player> allPlayers = getAllPlayers();
        for (int i = 0; i < allPlayers.size(); ++i) {
            if (allPlayers.get(i).isSuspended) {
                allPlayers.get(i).weeksSuspended--;
                if (allPlayers.get(i).weeksSuspended < 1) {
                    allPlayers.get(i).isSuspended = false;
                    sortPlayers();
                }
            }
        }
    }

    //Update Injury List
    public void healInjury(int w) {
        rosterManager.healInjury(w);
    }
    
    public void sortByPosition(Player p) {
        rosterManager.sortByPosition(p);
    }

    /**
     * Get rid of all injuries
     */
    public void curePlayers() {
        rosterManager.curePlayers();
    }

    public void curePlayersPosition(ArrayList<? extends Player> players) {
        rosterManager.curePlayersPosition(players);
    }

    public ArrayList<Player> getAllPlayers() {
        return rosterManager.getAllPlayers();
    }

    /**
     * Returns the internal position roster list for the given position abbreviation.
     * Useful for the desktop depth-chart editor; the list order determines depth.
     *
     * @param pos two-letter position code ("QB", "RB", "WR", "TE", "OL", "K", "DL", "LB", "CB", "S")
     * @return the live mutable list for that position, or {@code null} if unknown
     */
    public java.util.List<? extends Player> getPositionList(String pos) {
        return depthChartManager.getPositionList(pos);
    }

    public boolean swapDepthChartOrder(String pos, int idxA, int idxB) {
        return depthChartManager.swapDepthChartOrder(pos, idxA, idxB);
    }

    public HeadCoach getHC() {
        return depthChartManager.getHC();
    }

    public PlayerQB getQB(int depth) {
        return depthChartManager.getQB(depth);
    }

    public PlayerRB getRB(int depth) {
        return depthChartManager.getRB(depth);
    }

    public PlayerWR getWR(int depth) {
        return depthChartManager.getWR(depth);
    }

    public PlayerTE getTE(int depth) {
        return depthChartManager.getTE(depth);
    }

    public PlayerK getK(int depth) {
        return depthChartManager.getK(depth);
    }

    public PlayerOL getOL(int depth) {
        return depthChartManager.getOL(depth);
    }

    public PlayerDL getDL(int depth) {
        return depthChartManager.getDL(depth);
    }

    public PlayerLB getLB(int depth) {
        return depthChartManager.getLB(depth);
    }

    public PlayerCB getCB(int depth) {
        return depthChartManager.getCB(depth);
    }

    public PlayerS getS(int depth) {
        return depthChartManager.getS(depth);
    }


    /**
     * Get comma separated value of the team stats and their rankings.
     *
     * @return String of CSV stat,name,ranking
     */
    public String getTeamStatsStrCSV() {
        StringBuilder ts0 = new StringBuilder();

        ArrayList<Team> confTeams = new ArrayList<>();
        for (Conference c : league.getConferences()) {
            if (c.confName.equals(conference)) {
                confTeams.addAll(c.confTeams);
                Collections.sort(confTeams, new CompTeamConfWins());
                int confRank = 11;
                for (int i = 0; i < confTeams.size(); ++i) {
                    if (confTeams.get(i).equals(this)) {
                        confRank = i + 1;
                        break;
                    }
                }
                ts0.append(getConfWins() + "-" + getConfLosses() + ",");
                ts0.append("Conf W-L" + ",");
                ts0.append(getRankStr(confRank) + "%\n");
            }
        }

        ts0.append(df2.format(teamPollScore) + ",");
        ts0.append("Power Index" + ",");
        ts0.append(getRankStr(rankTeamPollScore) + "%\n");

        ts0.append(df3.format(teamRPI) + ",");
        ts0.append("RPI" + ",");
        ts0.append(getRankStr(rankTeamRPI) + "%\n");

        ts0.append(df3.format(teamSOS) + ",");
        ts0.append("Strength of Schedule" + ",");
        ts0.append(getRankStr(rankTeamSOS) + "%\n");

        ts0.append(teamStrengthOfWins + ",");
        ts0.append("Strength of Wins" + ",");
        ts0.append(getRankStr(rankTeamStrengthOfWins) + "%\n");

        ts0.append(df2.format((float) teamPoints / numGames()) + ",");
        ts0.append("Points" + ",");
        ts0.append(getRankStr(rankTeamPoints) + "%\n");

        ts0.append(df2.format((float) teamOppPoints / numGames()) + ",");
        ts0.append("Opp Points" + ",");
        ts0.append(getRankStr(rankTeamOppPoints) + "%\n");

        ts0.append(df2.format((float) teamYards / numGames()) + ",");
        ts0.append("Yards" + ",");
        ts0.append(getRankStr(rankTeamYards) + "%\n");

        ts0.append(df2.format((float) teamOppYards / numGames()) + ",");
        ts0.append("Opp Yards" + ",");
        ts0.append(getRankStr(rankTeamOppYards) + "%\n");

        ts0.append(df2.format((float) teamPassYards / numGames()) + ",");
        ts0.append("Pass Yards" + ",");
        ts0.append(getRankStr(rankTeamPassYards) + "%\n");

        ts0.append(df2.format((float) teamRushYards / numGames()) + ",");
        ts0.append("Rush Yards" + ",");
        ts0.append(getRankStr(rankTeamRushYards) + "%\n");

        ts0.append(df2.format((float) teamOppPassYards / numGames()) + ",");
        ts0.append("Opp Pass YPG" + ",");
        ts0.append(getRankStr(rankTeamOppPassYards) + "%\n");

        ts0.append(df2.format((float) teamOppRushYards / numGames()) + ",");
        ts0.append("Opp Rush YPG" + ",");
        ts0.append(getRankStr(rankTeamOppRushYards) + "%\n");

        if (teamTODiff > 0) ts0.append("+" + teamTODiff + ",");
        else ts0.append(teamTODiff + ",");
        ts0.append("TO Diff" + ",");
        ts0.append(getRankStr(rankTeamTODiff) + "%\n");

        ts0.append(df2.format(teamOffTalent) + ",");
        ts0.append("Off Talent" + ",");
        ts0.append(getRankStr(rankTeamOffTalent) + "%\n");

        ts0.append(df2.format(teamDefTalent) + ",");
        ts0.append("Def Talent" + ",");
        ts0.append(getRankStr(rankTeamDefTalent) + "%\n");

        ts0.append(df2.format(teamChemistry) + ",");
        ts0.append("Team Chemistry" + ",");
        ts0.append(getRankStr(rankTeamChemistry) + "%\n");

        ts0.append(teamPrestige + ",");
        ts0.append("Prestige" + ",");
        ts0.append(getRankStr(rankTeamPrestige) + "%\n");

        ts0.append(teamDisciplineScore + "%,");
        ts0.append("Discipline" + ",");
        ts0.append(getRankStr(rankTeamDisciplineScore) + "%\n");

        ts0.append(df2.format(getRecruitingClassRat()) + ",");
        ts0.append("Recruit Class" + ",");
        ts0.append(getRankStr(rankTeamRecruitClass) + "%\n");

        ts0.append("$" + teamBudget + ",");
        ts0.append("Team Budget" + ",");
        ts0.append(getRankStr(rankTeamBudget) + "%\n");

        ts0.append("L" + teamFacilities + ",");
        ts0.append("Facilities" + ",");
        ts0.append(getRankStr(rankTeamFacilities) + "%\n");

        return ts0.toString();
    }

    /**
     * Get the game summary of a played game.
     * [gameName, score summary, who they played]
     *
     * @param gameNumber number of the game desired
     * @return array of name, score, who was played
     */
    public String[] getGameSummaryStr(int gameNumber) {
        String[] gs = new String[3];
        Game g = gameSchedule.get(gameNumber);
        gs[0] = g.gameName;
        if (gameNumber < gameWLSchedule.size()) {
            if(g.gameName.equals("BYE WEEK")) {
                gs[1] = "BYE";
            } else {
                gs[1] = gameWLSchedule.get(gameNumber) + " " + gameSummaryStrScore(g);
                if (g.numOT > 0) gs[1] += " (" + g.numOT + "OT)";
            }
        } else {
            gs[1] = "---";
        }
        gs[2] = gameSummaryStrOpponent(g);
        return gs;
    }

    //Roster 2.0
    public ArrayList<String> getRoster() {
        ArrayList<String> roster = new ArrayList<>();

        roster.add(" , ,Coaching, , , ");
        if (HC != null) {
            String hs = " ";
            if(HC.coachStatus().equals("Hot Seat")) hs = " [Hot Seat]";
            String imp = getHeadCoachRatImprovement(HC);
            roster.add("HC," + HC.age + "," + HC.name + "," + hs + "," + HC.getStaffOverall(HC.overallWt) + "," + HC.getSeasonAwards() + "," + imp);
        }

        if (OC != null) {
            String hs = " ";
            if(OC.coachStatus().equals("Hot Seat")) hs = " [Hot Seat]";
            String imp = getHeadCoachRatImprovement(OC);
            roster.add("OC," + OC.age + "," + OC.name + "," + hs + "," + OC.getStaffOverall(OC.overallWt) + "," + OC.getSeasonAwards() + "," + imp);
        }

        if (DC != null) {
            String hs = " ";
            if(DC.coachStatus().equals("Hot Seat")) hs = " [Hot Seat]";
            String imp = getHeadCoachRatImprovement(DC);
            roster.add("DC," + DC.age + "," + DC.name + "," + hs + "," + DC.getStaffOverall(DC.overallWt) + "," + DC.getSeasonAwards() + "," + imp);
        }

        roster.add(" , , , , ");
        roster.add(" , ,Quarterbacks, , , ");
        int i = 0;
        for (Player p : teamQBs) {
            String starter = getRosterStatus(p, i, "QB");
            String imp = getRatImprovement(p);
            roster.add("QB,"  + p.getYrStr() + "," + p.name + "," + starter + "," + p.ratOvr + "," + p.getSeasonAwards() + "," + imp);
            i++;
        }

        roster.add(" , , , , ");
        roster.add(" , ,Running Backs, , , ");
        i=0;
        for (Player p : teamRBs) {
            String starter = getRosterStatus(p, i, "RB");
            String imp = getRatImprovement(p);
            roster.add("RB,"  + p.getYrStr() + "," + p.name + "," + starter + "," + p.ratOvr + "," + p.getSeasonAwards() + "," + imp);
            i++;
        }

        roster.add(" , , , , ");
        roster.add(" , ,Wide Receivers, , , ");
        i=0;
        for (Player p : teamWRs) {
            String starter = getRosterStatus(p, i, "WR");
            String imp = getRatImprovement(p);
            roster.add("WR,"  + p.getYrStr() + "," + p.name + "," + starter + "," + p.ratOvr + "," + p.getSeasonAwards() + "," + imp);
            i++;
        }

        roster.add(" , , , , ");
        roster.add(" , ,Tight Ends, , , ");
        i=0;
        for (Player p : teamTEs) {
            String starter = getRosterStatus(p, i, "TE");
            String imp = getRatImprovement(p);
            roster.add("TE,"  + p.getYrStr() + "," + p.name + "," + starter + "," + p.ratOvr + "," + p.getSeasonAwards() + "," + imp);
            i++;
        }

        roster.add(" , , , , ");
        roster.add(" , ,Offensive Linemen, , , ");
        i=0;
        for (Player p : teamOLs) {
            String starter = getRosterStatus(p, i, "OL");
            String imp = getRatImprovement(p);
            roster.add("OL,"  + p.getYrStr() + "," + p.name + "," + starter + "," + p.ratOvr + "," + p.getSeasonAwards() + "," + imp);
            i++;
        }

        roster.add(" , , , , ");
        roster.add(" , ,Kickers, , , ");
        i=0;
        for (Player p : teamKs) {
            String starter = getRosterStatus(p, i, "K");
            String imp = getRatImprovement(p);
            roster.add("K,"  + p.getYrStr() + "," + p.name + "," + starter + "," + p.ratOvr + "," + p.getSeasonAwards() + "," + imp);
            i++;
        }

        roster.add(" , , , , ");
        roster.add(" , ,Defensive Linemen, , , ");
        i=0;
        for (Player p : teamDLs) {
            String starter = getRosterStatus(p, i, "DL");
            String imp = getRatImprovement(p);
            roster.add("DL,"  + p.getYrStr() + "," + p.name + "," + starter + "," + p.ratOvr + "," + p.getSeasonAwards() + "," + imp);
            i++;
        }

        roster.add(" , , , , ");
        roster.add(" , ,Linebackers, , , ");
        i=0;
        for (Player p : teamLBs) {
            String starter = getRosterStatus(p, i, "LB");
            String imp = getRatImprovement(p);
            roster.add("LB,"  + p.getYrStr() + "," + p.name + "," + starter + "," + p.ratOvr + "," + p.getSeasonAwards() + "," + imp);
            i++;
        }

        roster.add(" , , , , ");
        roster.add(" , ,Cornerbacks, , , ");
        i=0;
        for (Player p : teamCBs) {
            String starter = getRosterStatus(p, i, "CB");
            String imp = getRatImprovement(p);
            roster.add("CB,"  + p.getYrStr() + "," + p.name + "," + starter + "," + p.ratOvr + "," + p.getSeasonAwards() + "," + imp);
            i++;
        }

        roster.add(" , , , , ");
        roster.add(" , ,Safeties, , , ");
        i=0;
        for (Player p : teamSs) {
            String starter = getRosterStatus(p, i, "S");
            String imp = getRatImprovement(p);
            roster.add("S,"  + p.getYrStr() + "," + p.name + "," + starter + "," + p.ratOvr + "," + p.getSeasonAwards() + "," + imp);
            i++;
        }

        return roster;
    }

    //Get Roster Season Stats
    public ArrayList<String> getRosterStats() {
        ArrayList<String> roster = new ArrayList<>();

        roster.add("Passing,Cmp%,Yrds,TD,INT,YPA,QBR");
        for (PlayerQB p : teamQBs) {
            if (p.getPassAtt() > 0) {
                roster.add(p.name + "," + df2.format(p.getPassPCT()) + "," + p.getPassYards() + "," + p.getPassTD()
                        + "," + p.getPassInt() + "," + df2.format(p.getYardsPerAttempt()) + ","
                        + df2.format(p.getPasserRating()));
            }
        }

        roster.add(" , , , , , , ");
        roster.add("Rushing,Att,Yrds,TD,Fum,YPC,YPG");
        for (PlayerRB p : teamRBs) {
            if(p.getRushAtt()>0)
                roster.add(p.name + "," + p.getRushAtt() + "," + p.getRushYards() + "," + p.getRushTDs() + "," + p.getFumbles() + "," + df2.format(p.getYardsperCarry()) + "," + df2.format((double) (p.getRushYardsPerGame())));
        }
        for (PlayerQB p : teamQBs) {
            if(p.getRushAtt()>0)
                roster.add(p.name + "," + p.getRushAtt() + "," + p.getRushYards() + "," + p.getRushTDs() + "," + p.getFumbles() + ", , ");
        }

        roster.add(" , , , , , , ");
        roster.add("Receiving,Rec,Yrds,TD,Drp,Cat%,YPC");
        for (PlayerWR p : teamWRs) {
            if(p.getTargets()>0)
                roster.add(p.name + "," + p.getReceptions() + "," + p.getRecYards() + "," + p.getRecTDs() + "," + p.getDrops() + "," + df2.format(p.getCatchPCT()) + "," + df2.format((p.getYPR())));
        }
        for (PlayerTE p : teamTEs) {
            if(p.getTargets()>0)
                roster.add(p.name + "," + p.getReceptions() + "," + p.getRecYards() + "," + p.getRecTDs() + "," + p.getDrops() + "," + df2.format(p.getCatchPCT()) + "," + df2.format((p.getYPR())));
        }
        for (PlayerRB p : teamRBs) {
            if(p.getReceptions()>0)
                roster.add(p.name + "," + p.getReceptions() + "," + p.getRecYards() + "," + p.getRecTDs() + ", , ," + df2.format((double) (p.getRecYards()/p.getReceptions())));
        }

        roster.add(" , , , , , , ");
        roster.add("Defense,Tckl,Sacks,Int,Fum, , ");
        for (PlayerDL p : teamDLs) {
            if(p.getTackles() > 0 || p.getSacks() > 0 || p.getInterceptions() > 0 || p.getFumblesRec() > 0)
                roster.add(p.name + "," + p.getTackles() + "," + p.getSacks() + "," + p.getInterceptions() + "," + p.getFumblesRec() + ", , ,");
        }
        for (PlayerLB p : teamLBs) {
            if(p.getTackles() > 0 || p.getSacks() > 0 || p.getInterceptions() > 0 || p.getFumblesRec() > 0)
                roster.add(p.name + "," + p.getTackles() + "," + p.getSacks() + "," + p.getInterceptions() + "," + p.getFumblesRec() + ", , ,");
        }
        for (PlayerCB p : teamCBs) {
            if(p.getTackles() > 0 || p.getSacks() > 0 || p.getInterceptions() > 0 || p.getFumblesRec() > 0)
                roster.add(p.name + "," + p.getTackles() + "," + p.getSacks() + "," + p.getInterceptions() + "," + p.getFumblesRec() + ", , ,");
        }
        for (PlayerS p : teamSs) {
            if(p.getTackles() > 0 || p.getSacks() > 0 || p.getInterceptions() > 0 || p.getFumblesRec() > 0)
                roster.add(p.name + "," + p.getTackles() + "," + p.getSacks() + "," + p.getInterceptions() + "," + p.getFumblesRec() + ", , ,");
        }

        roster.add(" , , , , , , ");
        roster.add("Kicking,FG%,Made,Att,PAT%,Made,Att");
        for (PlayerK p : teamKs) {
            if(p.getXPAtt()>0 || p.getFGAtt() > 0)
                roster.add(p.name + "," + df2.format(p.getFGpct()) + "," + p.getFGMade() + "," + p.getFGAtt() + "," + df2.format(p.getPATpct()) + "," + p.getXPMade() + "," + p.getXPAtt());
        }
        return roster;
    }


    /**
     * Players' rating changes are shown the week after mid-season growth and
     * once the offseason growth has run. The old check (week == R/2 or week > 21)
     * showed last offseason's numbers the week before mid-season growth, and
     * depended on a 13-week season. Coaches' changes show once staff advance.
     */
    boolean showsPlayerRatingChanges() {
        int r = league.regSeasonWeeks;
        return league.currentWeek == SeasonFlowOrder.midseasonWeek(r) + 1
                || league.currentWeek > SeasonFlowOrder.graduationWeek(r);
    }

    //Get Rating Improvements for Mid-Season and End of Season Display
    public String getRatImprovement(Player p) {
        String imp = " ";

        if (showsPlayerRatingChanges()) {
            if (p.ratImprovement > 0) imp = " (+" + p.ratImprovement + ")";
            if (p.ratImprovement < 0) imp = " (" + p.ratImprovement + ")";
        } else if(league.showPotential && HC != null && !p.position.equals("HC")) {
            imp = Integer.toString( p.getPotRating(HC.ratTalent) );
        }

        return imp;
    }

    public String getHeadCoachRatImprovement(Staff p) {
        String imp = " ";

        if (league.currentWeek > SeasonFlowOrder.contractsWeek(league.regSeasonWeeks)) {
            if (p.ratImprovement > 0) imp = " (+" + p.ratImprovement + ")";
            if (p.ratImprovement < 0) imp = " (" + p.ratImprovement + ")";
        }
        return imp;
    }

    public String getRosterStatus(Player p, int i, String pos) {
        String status = " ";

        if (pos.equals("QB")) {
            if(i < startersQB) {
                status = "*";
            }
        } else if (pos.equals("RB")) {
            if(i < startersRB) {
                status = "*";
            }
        } else if (pos.equals("WR")) {
            if(i < startersWR) {
                status = "*";
            }
        } else if (pos.equals("TE")) {
            if(i < startersTE) {
                status = "*";
            }
        } else if (pos.equals("OL")) {
            if(i < startersOL) {
                status = "*";
            }
        } else if (pos.equals("K")) {
            if(i < startersK) {
                status = "*";
            }
        } else if (pos.equals("DL")) {
            if(i < startersDL) {
                status = "*";
            }
        } else if (pos.equals("LB")) {
            if(i < startersLB) {
                status = "*";
            }
        } else if (pos.equals("CB")) {
            if(i < startersCB) {
                status = "*";
            }
        } else if (pos.equals("S")) {
            if(i < startersS) {
                status = "*";
            }
        }
        String tag = PlayerStatusCopy.rosterTag(p);
        if (!tag.isEmpty()) {
            return tag;
        }
        return status;
    }

    public Player findTeamPlayer(String line) {
        for (Player p : getAllPlayers()) {
            if(p.name.equals(line)) return p;
        }
        return null;
    }


    //Roster String for Team Scouting For HeadCoach Vacancies

    public String[] getTeamRosterString() {
        ArrayList<Player> rosters = getAllPlayers();
        String[] roster = new String[rosters.size()+19+8];

        roster[0] = "Conference: " + conference;
        roster[1] = "Prestige: " + teamPrestige + " ("+ getRankStr(rankTeamPrestige) + ")";
        roster[2] = "Discipline: " + teamDisciplineScore + "% | Facilities: L" + teamFacilities;
        roster[3] = "Overall W-L: " + totalWins + "-" + totalLosses + " (" + df2.format(getWinPCT(totalWins, totalLosses)) + "%)";
        roster[4] = "Conf Champ Record: " + totalCCs + "-" + totalCCLosses + " (" + df2.format(getWinPCT(totalCCs, totalCCLosses)) + "%)";
        roster[5] = "Bowl Game Record: " + totalBowls + "-" + totalBowlLosses + " (" + df2.format(getWinPCT(totalBowls, totalBowlLosses)) + "%)";
        roster[6] = "National Champ Record: " + totalNCs + "-" + totalNCLosses + " (" + df2.format(getWinPCT(totalNCs, totalNCLosses)) + "%)";
        roster[7] = " ";
        
        
        int i=8;
        roster[i] = "Quarterbacks";
        i++;
        for (Player p : teamQBs) {
            roster[i] = p.getPosNameYrOvrPot_OneLine();
            i++;
        }
        roster[i] = "";
        i++;
        roster[i] = "Running Backs";
        i++;
        for (Player p : teamRBs) {
            roster[i] = p.getPosNameYrOvrPot_OneLine();
            i++;        }

        roster[i] = "";
        i++;
        roster[i] = "Wide Receivers";
        i++;

        for (Player p : teamWRs) {
            roster[i] = p.getPosNameYrOvrPot_OneLine();
            i++;        }

        roster[i] = "";
        i++;
        roster[i] = "Tight Ends";
        i++;

        for (Player p : teamTEs) {
            roster[i] = p.getPosNameYrOvrPot_OneLine();
            i++;        }

        roster[i] = "";
        i++;
        roster[i] = "Offensive Linemen";
        i++;

        for (Player p : teamOLs) {
            roster[i] = p.getPosNameYrOvrPot_OneLine();
            i++;        }

        roster[i] = "";
        i++;
        roster[i] = "Kickers";
        i++;

        for (Player p : teamKs) {
            roster[i] = p.getPosNameYrOvrPot_OneLine();
            i++;        }

        roster[i] = "";
        i++;
        roster[i] = "Defensive Linemen";
        i++;

        for (Player p : teamDLs) {
            roster[i] = p.getPosNameYrOvrPot_OneLine();
            i++;        }

        roster[i] = "";
        i++;
        roster[i] = "Linebackers";
        i++;

        for (Player p : teamLBs) {
            roster[i] = p.getPosNameYrOvrPot_OneLine();
            i++;        }

        roster[i] = "";
        i++;
        roster[i] = "Cornerbacks";
        i++;

        for (Player p : teamCBs) {
            roster[i] = p.getPosNameYrOvrPot_OneLine();
            i++;        }

        roster[i] = "";
        i++;
        roster[i] = "Safeties";
        i++;

        for (Player p : teamSs) {
            roster[i] = p.getPosNameYrOvrPot_OneLine();
            i++;        }

        return roster;
    }



    /**
     * Gets rank str, i.e. 12 -> 12th, 3 -> 3rd
     *
     * @param num ranking
     * @return string of the ranking with correct ending
     */
    public String getRankStr(int num) {
        if (num == 11) {
            return "11th";
        } else if (num == 12) {
            return "12th";
        } else if (num == 13) {
            return "13th";
        } else if (num % 10 == 1) {
            return num + "st";
        } else if (num % 10 == 2) {
            return num + "nd";
        } else if (num % 10 == 3) {
            return num + "rd";
        } else {
            return num + "th";
        }
    }


    /**
     * Gets the number of games played so far
     *
     * @return number of games played
     */
    public int numGames() {
        if (wins + losses > 0) {
            return wins + losses;
        } else return 1;
    }

    public String getStrAbbrWL() {
        return name + " (" + wins + "-" + losses + ")";
    }

    public String getStrAbbrWL_2Lines() {
        return name + "\n(" + wins + "-" + losses + ")";
    }

    /**
     * Gets the number of in-conference wins, used for CCG rankings
     *
     * @return number of in-conf wins
     */
    public int getConfWins() {
        int confWins = 0;
        Game g;
        for (int i = 0; i < gameWLSchedule.size(); ++i) {
            g = gameSchedule.get(i);
            if (g.gameName.equals("Conference") || g.gameName.equals("Division")) {
                // in conference game, see if was won
                if (g.homeTeam == this && g.homeScore > g.awayScore) {
                    confWins++;
                } else if (g.awayTeam == this && g.homeScore < g.awayScore) {
                    confWins++;
                }
            }
        }
        return confWins;
    }

    /**
     * Gets the number of in-conference wins, used for CCG rankings
     *
     * @return number of in-conf wins
     */
    public int getDivWins() {
        int divWins = 0;
        Game g;
        for (int i = 0; i < gameWLSchedule.size(); ++i) {
            g = gameSchedule.get(i);
            if (g.gameName.equals("Division")) {
                // in conference game, see if was won
                if (g.homeTeam == this && g.homeScore > g.awayScore) {
                    divWins++;
                } else if (g.awayTeam == this && g.homeScore < g.awayScore) {
                    divWins++;
                }
            }
        }
        return divWins;
    }

    /**
     * Gets the number of in-conference losses, used for CCG rankings
     *
     * @return number of in-conf losses
     */
    public int getConfLosses() {
        int confLosses = 0;
        Game g;
        for (int i = 0; i < gameWLSchedule.size(); ++i) {
            g = gameSchedule.get(i);
            if (g.gameName.equals("Conference") || g.gameName.equals("Division")) {
                // in conference game, see if was won
                if (g.homeTeam == this && g.homeScore < g.awayScore) {
                    confLosses++;
                } else if (g.awayTeam == this && g.homeScore > g.awayScore) {
                    confLosses++;
                }
            }
        }
        return confLosses;
    }

    //Team Names for main display spinner
    public String strRankTeamRecord() {
        return "#" + rankTeamPollScore + " " + name + " (" + wins + "-" + losses + ")";
    }

    /**
     * Str rep of team, no bowl results
     *
     * @return ranking abbr (w-l)
     */
    public String strRep() {
        return "#" + rankTeamPollScore + " " + name;
    }


    public String strConfStandings() {
        if (rankTeamPollScore < 26) return "#" + rankTeamPollScore + " " + name;
        else return name;
    }

    /**
     * Str rep of team, with prestige
     *
     * @return ranking abbr (Pres: XX)
     */
    public String strRepWithPrestige() {
        return /*"#" + rankTeamPollScore + " " + */name + " [#" + rankTeamPrestige + "]";
    }

    public String strTeamRecord() {
        return "(" + wins + "-" + losses + ") " + confChampion + " " + sweet16 + qtFinalWL + semiFinalWL + natChampWL;
    }

    /**
     * Get what happened during the week for the team
     *
     * @return name W/L gameSum, new poll rank #1
     */
    public String weekSummaryStr(int week) {
        int i = week - 1;
        if (week > league.regSeasonWeeks && gameSchedule != null) {
            // Postseason: the most recent played game (the old wins+losses
            // arithmetic assumed a 13-week calendar and no byes).
            i = 0;
            for (int k = gameSchedule.size() - 1; k >= 0; k--) {
                Game g = gameSchedule.get(k);
                if (g != null && g.hasPlayed && !g.isByeWeek()) {
                    i = k;
                    break;
                }
            }
        }
        if (gameSchedule == null || gameSchedule.isEmpty()) {
            return name + " — no games scheduled\nNew poll rank: #" + rankTeamPollScore
                    + " " + name + " (" + wins + "-" + losses + ")";
        }
        if (i < 0) {
            i = 0;
        }
        if (i >= gameSchedule.size()) {
            i = gameSchedule.size() - 1;
        }
        Game g = gameSchedule.get(i);
        String gameSummary;
        if (g.isByeWeek()) {
            gameSummary = Game.BYE_WEEK_NAME;
        } else if (i < gameWLSchedule.size()) {
            gameSummary = gameWLSchedule.get(i) + " " + gameSummaryStr(g);
        } else {
            gameSummary = gameSummaryStr(g);
        }

        return name + " " + gameSummary + "\nNew poll rank: #" + rankTeamPollScore + " " + name + " (" + wins + "-" + losses + ")";
    }

    /**
     * Gets the one-line summary of a game
     *
     * @param g Game to get summary from
     * @return 31 - 43 @ GEO #60   POP UP MSG
     */
    public String gameSummaryStr(Game g) {
        if (g.homeTeam == this) {
            return g.homeScore + " - " + g.awayScore + " vs " + g.awayTeam.name + " #" + g.awayTeam.rankTeamPollScore;
        } else {
            return g.awayScore + " - " + g.homeScore + " at " + g.homeTeam.name + " #" + g.homeTeam.rankTeamPollScore;
        }
    }

    /**
     * Get just the score of the game
     *
     * @param g Game to get score from
     * @return "myTeamScore - otherTeamScore"
     */
    public String gameSummaryStrScore(Game g) {
        if (g.homeTeam == this) {
            return g.homeScore + " - " + g.awayScore;
        } else if(g.gameName.equals("BYE WEEK")) {
            return "";
        } else {
            return g.awayScore + " - " + g.homeScore;
        }
    }

    /**
     * Get the vs/@ part of the game summary
     *
     * @param g Game to get from
     * @return vs OPP #45
     */
    public String gameSummaryStrOpponent(Game g) {
        if (g.gameName.equals("BYE WEEK")) {
            return "BYE WEEK";
        } else {
            if (g.homeTeam == this) {
                return "vs " + g.awayTeam.name + " #" + g.awayTeam.rankTeamPollScore;
            } else {
                return "at " + g.homeTeam.name + " #" + g.homeTeam.rankTeamPollScore;
            }
        }
    }

    public String[] getGradPlayersList() {
        String[] playersLeavingList = new String[playersLeaving.size() + playersTransferring.size()];
        for (int i = 0; i < playersTransferring.size(); ++i) {
            playersLeavingList[i] = playersTransferring.get(i).getPosNameYrOvrPotTra_Str();
        }
        for (int i = 0; i < playersLeaving.size(); ++i) {
            playersLeavingList[i + playersTransferring.size()] = playersLeaving.get(i).getGraduatingPlayerInfo();
        }
        return playersLeavingList;
    }

    //Set Starters
    public void setStarters(ArrayList<Player> starters, int position) {
        depthChartManager.setStarters(starters, position);
        if (league.currentWeek < league.regSeasonWeeks+2) league.setTeamRanks();
    }

    public void setRosterDepth3 () {
        depthChartManager.setRosterDepth3();
    }

    //Adds a Game Start to each Starter
    public void addGamePlayedPlayers() {
        depthChartManager.addGamePlayedPlayers();
    }

    public void addGamesStartedPlayers() {
        depthChartManager.addGamesStartedPlayers();
    }

    public void addGamePlayedList(ArrayList<? extends Player> playerList, int starters) {
        depthChartManager.addGamePlayedList(playerList, starters);
    }


    /** Starting-QB speed a read-option book needs; without it CPU staffs run Multiple Pro. */
    public static final int READ_OPTION_QB_SPEED = 75;

    /**
     * Speed of the quarterback who would start today (the first one healthy and
     * eligible on the depth chart), 0 without one. It read the top of the chart,
     * so a hurt running QB kept a read-option book on for his slow backup.
     */
    public int starterQbSpeed() {
        if (teamQBs.isEmpty()) return 0;
        PlayerQB qb = Game.firstHealthy(teamQBs, 0);
        return qb == null ? 0 : qb.getRatSpeed();
    }

    // Generate CPU Strategy
    public int getCPUOffense() {
        if (OC == null || teamQBs.size() < 1) return 0;
        if (OC.offStrat < 0 || OC.offStrat > 5) OC.offStrat = 0;

        if (PlaybookOffense.forIndex(OC.offStrat).featuresQbRuns() && starterQbSpeed() < READ_OPTION_QB_SPEED) {
            return 0;
        }
        return OC.offStrat;
    }

    public int getCPUDefense() {
        if (DC == null) return 0;
        if (DC.defStrat < 0) DC.defStrat = 0;
        if (DC.defStrat > 4) DC.defStrat = 0;
        return DC.defStrat;
    }

    /** How a scheme sits with this staff; each step down costs coaching edge in Game.getCoachAdv. */
    public enum SchemeFit { COORDINATOR, HEAD_COACH_ONLY, NEITHER, NO_COORDINATOR }

    public SchemeFit schemeFit(boolean offense, int index) {
        staff.Staff coordinator = offense ? OC : DC;
        if (coordinator == null) return SchemeFit.NO_COORDINATOR;
        if (index == (offense ? coordinator.offStrat : coordinator.defStrat)) return SchemeFit.COORDINATOR;
        if (HC != null && index == (offense ? HC.offStrat : HC.defStrat)) return SchemeFit.HEAD_COACH_ONLY;
        return SchemeFit.NEITHER;
    }

    /** How a shell should colour a scheme's fit note. */
    public enum SchemeFitTone { GOOD, CAUTION, BAD, NEUTRAL }

    /**
     * Colour rule for {@link #schemeFitNote}: the coordinator's own book is good
     * unless it is a QB-run book with a slow starter (caution); the head coach's
     * book costs a little (caution); a book neither coach runs costs more (bad).
     */
    public SchemeFitTone schemeFitTone(boolean offense, int index) {
        boolean slowQb = offense && PlaybookOffense.forIndex(index).featuresQbRuns()
                && starterQbSpeed() < READ_OPTION_QB_SPEED;
        return switch (schemeFit(offense, index)) {
            case COORDINATOR -> slowQb ? SchemeFitTone.CAUTION : SchemeFitTone.GOOD;
            case HEAD_COACH_ONLY -> SchemeFitTone.CAUTION;
            case NEITHER -> SchemeFitTone.BAD;
            case NO_COORDINATOR -> SchemeFitTone.NEUTRAL;
        };
    }

    /** One line on how the scheme fits the staff (and, for read-option books, the quarterback). */
    public String schemeFitNote(boolean offense, int index) {
        staff.Staff coordinator = offense ? OC : DC;
        String role = offense ? "OC" : "DC";
        String note;
        switch (schemeFit(offense, index)) {
            case NO_COORDINATOR -> note = "No " + role + " on staff";
            case COORDINATOR -> note = "\u2713 Your " + role + "'s scheme"
                    + (HC != null && index == (offense ? HC.offStrat : HC.defStrat) ? " and your head coach's" : "");
            case HEAD_COACH_ONLY -> note = "Your head coach's scheme; your " + role + " runs "
                    + schemeName(offense, offense ? coordinator.offStrat : coordinator.defStrat) + " (small coaching penalty)";
            default -> note = "Your " + role + " runs " + schemeName(offense, offense ? coordinator.offStrat : coordinator.defStrat)
                    + "; neither coach runs this (coaching penalty)";
        }
        if (offense && PlaybookOffense.forIndex(index).featuresQbRuns() && starterQbSpeed() < READ_OPTION_QB_SPEED) {
            note += ". Built on QB runs: your starter's speed is " + starterQbSpeed()
                    + " (CPU staffs want " + READ_OPTION_QB_SPEED + "+)";
        }
        return note;
    }

    private static String schemeName(boolean offense, int index) {
        return offense ? PlaybookOffense.forIndex(index).getStratName() : PlaybookDefense.forIndex(index).getStratName();
    }

    /** Runs the books the coordinators would call (see getCPUOffense / getCPUDefense). */
    public void useCpuPlaybooks() {
        setPlaybookOffNum(getCPUOffense());
        setPlaybookDefNum(getCPUDefense());
    }

    //Pulls available playbooks
    public PlaybookOffense[] getPlaybookOff() {
        PlaybookOffense[] ts = new PlaybookOffense[playbookOff.numPlaybooks];

        for (int i = 0; i < playbookOff.numPlaybooks; ++i) {
            ts[i] = new PlaybookOffense(i + 1);
        }
        return ts;
    }


    //Pulls available playbooks
    public PlaybookDefense[] getPlaybookDef() {
        PlaybookDefense[] ts = new PlaybookDefense[playbookDef.numPlaybooks];

        for (int i = 0; i < playbookDef.numPlaybooks; ++i) {
            ts[i] = new PlaybookDefense(i + 1);
        }
        return ts;
    }


    //Hall of Fame Credentials
    public void checkHallofFame() {

        for (Player p : playersLeaving) {
            int allConf = p.getAllConference();
            int allAmer = p.getAllAmericans();
            int poty = p.getHeismans();
            int topF = p.getTopFreshman();
            int allFresh = p.getAllFreshman();
            int score = 10 * allConf + 25 * allAmer + 60 * poty + 15 * allFresh + 30 * topF;
            int statScore = p.getCareerScore();
            int totalScore = 10 * score + statScore;
            int avgScore = totalScore / (p.year);
            if (score > 99 || statScore > 28000 || totalScore > 28750 || avgScore > 7450) {
                // HOFer. The entry gets its own copy of the career arrays: sharing the
                // leaving player's made it change with him until the next season, but
                // not after a reload (the save writes the two apart).
                PlayerRecord record = p.toRecord().withCopiedCareer();
                hallOfFame.add(record);
                league.addToHallOfFame(record);
                HoFCount++;
            }

        }
    }


    //Checks if any of the league records were broken by this team.
    public void checkLeagueRecords(LeagueRecords records) {
        records.checkRecord("Team PPG", (float)teamPoints / numGames(), name + "%" + abbr, league.getYear());
        records.checkRecord("Team Opp PPG", (float)teamOppPoints / numGames(), name + "%" + abbr, league.getYear());
        records.checkRecord("Team YPG", (float)teamYards / numGames(), name + "%" + abbr, league.getYear());
        records.checkRecord("Team Opp YPG", (float)teamOppYards / numGames(), name + "%" + abbr, league.getYear());
        records.checkRecord("Team PPG", (float)teamPoints / numGames(), name + "%" + abbr, league.getYear());
        records.checkRecord("Team TO Diff", teamTODiff, name + "%" + abbr, league.getYear());

        for (int i = 0; i < teamQBs.size(); ++i) {
            if (getQB(i).getGamesStarted() > 6) {
                records.checkRecord("Pass Yards", getQB(i).getPassYards(), getQB(i).name + "%" + abbr, league.getYear());
                records.checkRecord("Pass TDs", getQB(i).getPassTD(), getQB(i).name + "%" + abbr, league.getYear());
                records.checkRecord("Ints Thrown", getQB(i).getPassInt(), getQB(i).name + "%" + abbr, league.getYear());
                records.checkRecord("Comp Percent", getQB(i).getPassPCT(), getQB(i).name + "%" + abbr, league.getYear());
                records.checkRecord("QB Rating", getQB(i).getPasserRating(), getQB(i).name + "%" + abbr, league.getYear());
                records.checkRecord("Rush Yards", getQB(i).getRushYards(), getQB(i).name + "%" + abbr, league.getYear());
                records.checkRecord("Rush TDs", getQB(i).getRushTDs(), getQB(i).name + "%" + abbr, league.getYear());
                records.checkRecord("Fumbles Lost", getQB(i).getFumbles(), getQB(i).name + "%" + abbr, league.getYear());
            }
        }


        for (int i = 0; i < teamRBs.size(); ++i) {
            records.checkRecord("Rush Yards", getRB(i).getRushYards(), getRB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Rush TDs", getRB(i).getRushTDs(), getRB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Fumbles Lost", getRB(i).getFumbles(), getRB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Kick Ret Yards", getRB(i).getKOYards(), getRB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Kick Ret TDs", getRB(i).getKOTDs(), getRB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Punt Ret Yards", getRB(i).getPuntYards(), getRB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Punt Ret TDs", getRB(i).getPuntTDs(), getRB(i).name + "%" + abbr, league.getYear());
        }

        for (int i = 0; i < teamWRs.size(); ++i) {
            records.checkRecord("Receptions", getWR(i).getReceptions(), getWR(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Rec Yards", getWR(i).getRecYards(), getWR(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Rec TDs", getWR(i).getRecTDs(), getWR(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Kick Ret Yards", getWR(i).getKOYards(), getWR(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Kick Ret TDs", getWR(i).getKOTDs(), getWR(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Punt Ret Yards", getWR(i).getPuntYards(), getWR(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Punt Ret TDs", getWR(i).getPuntTDs(), getWR(i).name + "%" + abbr, league.getYear());
        }

        for (int i = 0; i < teamTEs.size(); ++i) {
            records.checkRecord("Receptions", getTE(i).getReceptions(), getTE(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Rec Yards", getTE(i).getRecYards(), getTE(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Rec TDs", getTE(i).getRecTDs(), getTE(i).name + "%" + abbr, league.getYear());
        }
        for (int i = 0; i < teamDLs.size(); ++i) {
            records.checkRecord("Tackles", getDL(i).getTackles(), getDL(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Sacks", getDL(i).getSacks(), getDL(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Fumbles Recovered", getDL(i).getFumblesRec(), getDL(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Interceptions", getDL(i).getInterceptions(), getDL(i).name + "%" + abbr, league.getYear());
        }
        for (int i = 0; i < teamLBs.size(); ++i) {
            records.checkRecord("Tackles", getLB(i).getTackles(), getLB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Sacks", getLB(i).getSacks(), getLB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Fumbles Recovered", getLB(i).getFumblesRec(), getLB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Interceptions", getLB(i).getInterceptions(), getLB(i).name + "%" + abbr, league.getYear());
        }
        for (int i = 0; i < teamCBs.size(); ++i) {
            records.checkRecord("Tackles", getCB(i).getTackles(), getCB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Sacks", getCB(i).getSacks(), getCB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Fumbles Recovered", getCB(i).getFumblesRec(), getCB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Interceptions", getCB(i).getInterceptions(), getCB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Passes Defended", getCB(i).getDefended(), getCB(i).name + "%" + abbr, league.getYear());
        }
        for (int i = 0; i < teamSs.size(); ++i) {
            records.checkRecord("Tackles", getS(i).getTackles(), getS(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Sacks", getS(i).getSacks(), getS(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Fumbles Recovered", getS(i).getFumblesRec(), getS(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Interceptions", getS(i).getInterceptions(), getS(i).name + "%" + abbr, league.getYear());
        }
        for (int i = 0; i < teamKs.size(); ++i) {
            records.checkRecord("Field Goals", getK(i).getFGMade(), getK(i).name + "%" + abbr, league.getYear());
        }
    }

    // Checks the career records for all the leaving players. Must be done after playersLeaving is populated.
    public void checkCareerRecords(LeagueRecords records) {
        ArrayList<Player> allPlayers = new ArrayList<>();


        for (Player p : playersLeaving) {
            if (p instanceof PlayerQB) {
                PlayerQB qb = (PlayerQB) p;
                if (qb.getGamesStarted() > 6) {
                    records.checkRecord("Career Pass Yards", qb.getCareerPassYards(), qb.name + "%" + abbr, league.getYear() - 1);
                    records.checkRecord("Career Pass TDs", qb.getCareerPassTD(), qb.name + "%" + abbr, league.getYear() - 1);
                    records.checkRecord("Career Ints Thrown", qb.getCareerPassInt(), qb.name + "%" + abbr, league.getYear() - 1);
                    records.checkRecord("Career Comp PCT", qb.getCareerPassPCT(), qb.name + "%" + abbr, league.getYear() - 1);
                    records.checkRecord("Career QB Rating", qb.getCareerPasserRating(), qb.name + "%" + abbr, league.getYear() - 1);
                    records.checkRecord("Career Rush Yards", qb.getCareerRushYards(), qb.name + "%" + abbr, league.getYear() - 1);
                    records.checkRecord("Career Rush TDs", qb.getCareerRushTDs(), qb.name + "%" + abbr, league.getYear() - 1);
                    records.checkRecord("Career Fumbles Lost", qb.getCareerFumbles(), qb.name + "%" + abbr, league.getYear() - 1);
                }
            } else if (p instanceof PlayerRB) {
                PlayerRB rb = (PlayerRB) p;
                records.checkRecord("Career Rush Yards", rb.getCareerRushYards(), rb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Rush TDs", rb.getCareerRushTDs(), rb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Fumbles Lost", rb.getCareerFumbles(), rb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career KR Yards", rb.getCareerKOYards(), rb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career KR TDs", rb.getCareerKOTDs(), rb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career PR Yards", rb.getCareerPuntYards(), rb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career PR TDs",  rb.getCareerPuntTDs(), rb.name + "%" + abbr, league.getYear() - 1);
            } else if (p instanceof PlayerWR) {
                PlayerWR wr = (PlayerWR) p;
                records.checkRecord("Career Receptions", wr.getCareerReceptions(), wr.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Rec Yards", wr.getCareerRecYards(), wr.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Rec TDs", wr.getCareerRecTDs(), wr.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career KR Yards", wr.getCareerKOYards(), wr.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career KR TDs", wr.getCareerKOTDs(), wr.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career PR Yards",  wr.getCareerPuntYards(), wr.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career PR TDs", wr.getCareerPuntTDs(), wr.name + "%" + abbr, league.getYear() - 1);
            } else if (p instanceof PlayerTE) {
                PlayerTE te = (PlayerTE) p;
                records.checkRecord("Career Receptions", te.getCareerReceptions(), te.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Rec Yards", te.getCareerRecYards(), te.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Rec TDs", te.getCareerRecTDs(), te.name + "%" + abbr, league.getYear() - 1);
            } else if (p instanceof PlayerDL) {
                PlayerDL dl = (PlayerDL) p;
                records.checkRecord("Career Tackles", dl.getCareerTackles(), dl.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Sacks", dl.getCareerSacks(), dl.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Fumbles Rec", dl.getCareerFumblesRec(), dl.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Interceptions", dl.getCareerInterceptions(), dl.name + "%" + abbr, league.getYear() - 1);
            } else if (p instanceof PlayerLB) {
                PlayerLB lb = (PlayerLB) p;
                records.checkRecord("Career Tackles", lb.getCareerTackles(), lb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Sacks", lb.getCareerSacks(), lb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Fumbles Rec", lb.getCareerFumblesRec(), lb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Interceptions", lb.getCareerInterceptions(), lb.name + "%" + abbr, league.getYear() - 1);
            } else if (p instanceof PlayerCB) {
                PlayerCB cb = (PlayerCB) p;
                records.checkRecord("Career Tackles", cb.getCareerTackles(), cb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Sacks", cb.getCareerSacks(), cb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Fumbles Rec", cb.getCareerFumblesRec(), cb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Interceptions", cb.getCareerInterceptions(), cb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Defended", cb.getCareerDefended(), cb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career KR Yards", cb.getCareerKOYards(), cb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career KR TDs", cb.getCareerKOTDs(), cb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career PR Yards", cb.getCareerPuntYards(), cb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career PR TDs", cb.getCareerPuntTDs(), cb.name + "%" + abbr, league.getYear() - 1);
            } else if (p instanceof PlayerS) {
                PlayerS s = (PlayerS) p;
                records.checkRecord("Career Tackles", s.getCareerTackles(), s.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Sacks", s.getCareerSacks(), s.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Fumbles Rec", s.getCareerFumblesRec(), s.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Interceptions", s.getCareerInterceptions(), s.name + "%" + abbr, league.getYear() - 1);
            } else if (p instanceof PlayerK) {
                PlayerK k = (PlayerK) p;
                records.checkRecord("Career Field Goals", k.getCareerFGMade(), k.name + "%" + abbr, league.getYear() - 1);
            }
        }
    }


    //Checks if any of the league records were broken by this team.
    public void checkTeamRecords(TeamRecords records) {
        records.checkRecord("Team PPG", (float)teamPoints / numGames(), name + "%" + abbr, league.getYear());
        records.checkRecord("Team Opp PPG", (float)teamOppPoints / numGames(), name + "%" + abbr, league.getYear());
        records.checkRecord("Team YPG", (float)teamYards / numGames(), name + "%" + abbr, league.getYear());
        records.checkRecord("Team Opp YPG", (float)teamOppYards / numGames(), name + "%" + abbr, league.getYear());
        records.checkRecord("Team PPG", (float)teamPoints / numGames(), name + "%" + abbr, league.getYear());
        records.checkRecord("Team TO Diff", teamTODiff, name + "%" + abbr, league.getYear());

        for (int i = 0; i < teamQBs.size(); ++i) {
            if (getQB(i).getGamesStarted() > 6) {
                records.checkRecord("Pass Yards", getQB(i).getPassYards(), getQB(i).name + "%" + abbr, league.getYear());
                records.checkRecord("Pass TDs", getQB(i).getPassTD(), getQB(i).name + "%" + abbr, league.getYear());
                records.checkRecord("Ints Thrown", getQB(i).getPassInt(), getQB(i).name + "%" + abbr, league.getYear());
                records.checkRecord("Comp Percent", getQB(i).getPassPCT(), getQB(i).name + "%" + abbr, league.getYear());
                records.checkRecord("QB Rating", getQB(i).getPasserRating(), getQB(i).name + "%" + abbr, league.getYear());
                records.checkRecord("Rush Yards", getQB(i).getRushYards(), getQB(i).name + "%" + abbr, league.getYear());
                records.checkRecord("Rush TDs", getQB(i).getRushTDs(), getQB(i).name + "%" + abbr, league.getYear());
                records.checkRecord("Fumbles Lost", getQB(i).getFumbles(), getQB(i).name + "%" + abbr, league.getYear());
            }
        }


        for (int i = 0; i < teamRBs.size(); ++i) {
            records.checkRecord("Rush Yards", getRB(i).getRushYards(), getRB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Rush TDs", getRB(i).getRushTDs(), getRB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Fumbles Lost", getRB(i).getFumbles(), getRB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Kick Ret Yards", getRB(i).getKOYards(), getRB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Kick Ret TDs", getRB(i).getKOTDs(), getRB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Punt Ret Yards", getRB(i).getPuntYards(), getRB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Punt Ret TDs", getRB(i).getPuntTDs(), getRB(i).name + "%" + abbr, league.getYear());
        }

        for (int i = 0; i < teamWRs.size(); ++i) {
            records.checkRecord("Receptions", getWR(i).getReceptions(), getWR(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Rec Yards", getWR(i).getRecYards(), getWR(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Rec TDs", getWR(i).getRecTDs(), getWR(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Kick Ret Yards", getWR(i).getKOYards(), getWR(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Kick Ret TDs", getWR(i).getKOTDs(), getWR(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Punt Ret Yards", getWR(i).getPuntYards(), getWR(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Punt Ret TDs", getWR(i).getPuntTDs(), getWR(i).name + "%" + abbr, league.getYear());
        }

        for (int i = 0; i < teamTEs.size(); ++i) {
            records.checkRecord("Receptions", getTE(i).getReceptions(), getTE(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Rec Yards", getTE(i).getRecYards(), getTE(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Rec TDs", getTE(i).getRecTDs(), getTE(i).name + "%" + abbr, league.getYear());
        }
        for (int i = 0; i < teamDLs.size(); ++i) {
            records.checkRecord("Tackles", getDL(i).getTackles(), getDL(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Sacks", getDL(i).getSacks(), getDL(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Fumbles Recovered", getDL(i).getFumblesRec(), getDL(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Interceptions", getDL(i).getInterceptions(), getDL(i).name + "%" + abbr, league.getYear());
        }
        for (int i = 0; i < teamLBs.size(); ++i) {
            records.checkRecord("Tackles", getLB(i).getTackles(), getLB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Sacks", getLB(i).getSacks(), getLB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Fumbles Recovered", getLB(i).getFumblesRec(), getLB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Interceptions", getLB(i).getInterceptions(), getLB(i).name + "%" + abbr, league.getYear());
        }
        for (int i = 0; i < teamCBs.size(); ++i) {
            records.checkRecord("Tackles", getCB(i).getTackles(), getCB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Sacks", getCB(i).getSacks(), getCB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Fumbles Recovered", getCB(i).getFumblesRec(), getCB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Interceptions", getCB(i).getInterceptions(), getCB(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Passes Defended", getCB(i).getDefended(), getCB(i).name + "%" + abbr, league.getYear());
        }
        for (int i = 0; i < teamSs.size(); ++i) {
            records.checkRecord("Tackles", getS(i).getTackles(), getS(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Sacks", getS(i).getSacks(), getS(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Fumbles Recovered", getS(i).getFumblesRec(), getS(i).name + "%" + abbr, league.getYear());
            records.checkRecord("Interceptions", getS(i).getInterceptions(), getS(i).name + "%" + abbr, league.getYear());
        }
        for (int i = 0; i < teamKs.size(); ++i) {
            records.checkRecord("Field Goals", getK(i).getFGMade(), getK(i).name + "%" + abbr, league.getYear());
        }
    }

    // Checks the career records for all the leaving players. Must be done after playersLeaving is populated.
    public void checkCareerTeamRecords(TeamRecords records) {
        for (Player p : playersLeaving) {
            if (p instanceof PlayerQB) {
                PlayerQB qb = (PlayerQB) p;
                if (qb.getGamesStarted() > 6) {
                    records.checkRecord("Career Pass Yards", qb.getCareerPassYards(), qb.name + "%" + abbr, league.getYear() - 1);
                    records.checkRecord("Career Pass TDs", qb.getCareerPassTD(), qb.name + "%" + abbr, league.getYear() - 1);
                    records.checkRecord("Career Ints Thrown", qb.getCareerPassInt(), qb.name + "%" + abbr, league.getYear() - 1);
                    records.checkRecord("Career Comp PCT", qb.getCareerPassPCT(), qb.name + "%" + abbr, league.getYear() - 1);
                    records.checkRecord("Career QB Rating", qb.getCareerPasserRating(), qb.name + "%" + abbr, league.getYear() - 1);
                    records.checkRecord("Career Rush Yards", qb.getCareerRushYards(), qb.name + "%" + abbr, league.getYear() - 1);
                    records.checkRecord("Career Rush TDs", qb.getCareerRushTDs(), qb.name + "%" + abbr, league.getYear() - 1);
                    records.checkRecord("Career Fumbles Lost", qb.getCareerFumbles(), qb.name + "%" + abbr, league.getYear() - 1);
                }
            } else if (p instanceof PlayerRB) {
                PlayerRB rb = (PlayerRB) p;
                records.checkRecord("Career Rush Yards", rb.getCareerRushYards(), rb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Rush TDs", rb.getCareerRushTDs(), rb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Fumbles Lost", rb.getCareerFumbles(), rb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career KR Yards", rb.getCareerKOYards(), rb.name + "%" + abbr, league.getYear());
                records.checkRecord("Career KR TDs", rb.getCareerKOTDs(), rb.name + "%" + abbr, league.getYear());
                records.checkRecord("Career PR Yards", rb.getCareerPuntYards(), rb.name + "%" + abbr, league.getYear());
                records.checkRecord("Career PR TDs",  rb.getCareerPuntTDs(), rb.name + "%" + abbr, league.getYear());
            } else if (p instanceof PlayerWR) {
                PlayerWR wr = (PlayerWR) p;
                records.checkRecord("Career Receptions", wr.getCareerReceptions(), wr.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Rec Yards", wr.getCareerRecYards(), wr.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Rec TDs", wr.getCareerRecTDs(), wr.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career KR Yards", wr.getCareerKOYards(), wr.name + "%" + abbr, league.getYear());
                records.checkRecord("Career KR TDs", wr.getCareerKOTDs(), wr.name + "%" + abbr, league.getYear());
                records.checkRecord("Career PR Yards",  wr.getCareerPuntYards(), wr.name + "%" + abbr, league.getYear());
                records.checkRecord("Career PR TDs", wr.getCareerPuntTDs(), wr.name + "%" + abbr, league.getYear());
            } else if (p instanceof PlayerTE) {
                PlayerTE te = (PlayerTE) p;
                records.checkRecord("Career Receptions", te.getCareerReceptions(), te.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Rec Yards", te.getCareerRecYards(), te.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Rec TDs", te.getCareerRecTDs(), te.name + "%" + abbr, league.getYear() - 1);
            } else if (p instanceof PlayerDL) {
                PlayerDL dl = (PlayerDL) p;
                records.checkRecord("Career Tackles", dl.getCareerTackles(), dl.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Sacks", dl.getCareerSacks(), dl.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Fumbles Rec", dl.getCareerFumblesRec(), dl.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Interceptions", dl.getCareerInterceptions(), dl.name + "%" + abbr, league.getYear() - 1);
            } else if (p instanceof PlayerLB) {
                PlayerLB lb = (PlayerLB) p;
                records.checkRecord("Career Tackles", lb.getCareerTackles(), lb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Sacks", lb.getCareerSacks(), lb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Fumbles Rec", lb.getCareerFumblesRec(), lb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Interceptions", lb.getCareerInterceptions(), lb.name + "%" + abbr, league.getYear() - 1);
            } else if (p instanceof PlayerCB) {
                PlayerCB cb = (PlayerCB) p;
                records.checkRecord("Career Tackles", cb.getCareerTackles(), cb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Sacks", cb.getCareerSacks(), cb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Fumbles Rec", cb.getCareerFumblesRec(), cb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Interceptions", cb.getCareerInterceptions(), cb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Defended", cb.getCareerDefended(), cb.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career KR Yards", cb.getCareerKOYards(), cb.name + "%" + abbr, league.getYear());
                records.checkRecord("Career KR TDs", cb.getCareerKOTDs(), cb.name + "%" + abbr, league.getYear());
                records.checkRecord("Career PR Yards", cb.getCareerPuntYards(), cb.name + "%" + abbr, league.getYear());
                records.checkRecord("Career PR TDs", cb.getCareerPuntTDs(), cb.name + "%" + abbr, league.getYear());
            } else if (p instanceof PlayerS) {
                PlayerS s = (PlayerS) p;
                records.checkRecord("Career Tackles", s.getCareerTackles(), s.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Sacks", s.getCareerSacks(), s.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Fumbles Rec", s.getCareerFumblesRec(), s.name + "%" + abbr, league.getYear() - 1);
                records.checkRecord("Career Interceptions", s.getCareerInterceptions(), s.name + "%" + abbr, league.getYear() - 1);
            } else if (p instanceof PlayerK) {
                PlayerK k = (PlayerK) p;
                records.checkRecord("Career Field Goals", k.getCareerFGMade(), k.name + "%" + abbr, league.getYear() - 1);
            }
        }
    }

    public void getLeaderboard() {
        //Google Play Games Leaderboard Implementation

    }

    public String getTeamSaveString() {
        String teamSave;
        
        teamSave = (conference + "," + name + "," + abbr + "," + teamPrestige + "," + totalWins + "," + totalLosses
                + "," + totalCCs + "," + totalNCs + "," + division + "," + location + "," + totalNCLosses
                + "," + totalCCLosses + "," + totalBowls + "," + totalBowlLosses + "," + playbookOffNum + "," + playbookDefNum
                + "," + (showPopups ? 1 : 0) + "," + winStreak.getStreakCSV() + "," + teamBudget + "," + teamDisciplineScore + "," + recentPenalty + "," + teamFacilities + "," + teamStadium + "%\n");

        return teamSave;
    }

    //Saves generated recruits to a file for Recruiting Activity
    public String getRecruitsInfoSaveFile() {
        int rating = getUserRecruitStars();
        StringBuilder sb = new StringBuilder();

        appendRecruits(sb, getQBRecruits(rating));
        appendRecruits(sb, getRBRecruits(rating));
        appendRecruits(sb, getWRRecruits(rating));
        appendRecruits(sb, getTERecruits(rating));
        appendRecruits(sb, getKRecruits(rating));
        appendRecruits(sb, getOLRecruits(rating));
        appendRecruits(sb, getDLRecruits(rating));
        appendRecruits(sb, getLBRecruits(rating));
        appendRecruits(sb, getCBRecruits(rating));
        appendRecruits(sb, getSRecruits(rating));

        return sb.toString();
    }

    public void appendRecruits(StringBuilder sb, Player[] recruits) {
        for (Player p : recruits) {
            sb.append(Persistence.toCsv(p.toRecord())).append("%\n");
        }
    }


    //Creates a Save File for Team Roster
    public String getPlayerInfoSaveFile() {
        StringBuilder sb = new StringBuilder();

        sb.append(Persistence.toCsv(HC.toRecord()) + "%\n");
        sb.append(Persistence.toCsv(OC.toRecord()) + "%\n");
        sb.append(Persistence.toCsv(DC.toRecord()) + "%\n");

        for(Player p : getAllPlayers()) {
            sb.append(Persistence.toCsv(p.toRecord()) + "%\n");
        }

        return sb.toString();
    }


    public String midseasonTeamSave() {
        StringBuilder teamSave = new StringBuilder();

        //Save Team Data
        teamSave.append(conference + "," + name + "," + abbr + "," + teamPrestige + "," + totalWins + "," + totalLosses
                + "," + totalCCs + "," + totalNCs + "," + division + "," + location + "," + totalNCLosses
                + "," + totalCCLosses + "," + totalBowls + "," + totalBowlLosses + "," + playbookOffNum + "," + playbookDefNum
                + "," + (showPopups ? 1 : 0) + "," + winStreak.getStreakCSV() + "," + teamBudget + "," + teamDisciplineScore + "," + recentPenalty + "," + teamFacilities + "," + teamStadium + "%\n");

        //Save Team Season Data

        teamSave.append(wins + "," + losses + "," + teamPoints + "," + teamOppPoints + "," + teamYards + "," + teamOppYards
                + "," + teamRushYards + "," + teamOppRushYards + "," + teamPassYards + "," + teamOppPassYards + "," + teamTODiff
                + "," + teamPrestigeStart + "," + disciplinePts + "," + projectedWins + "," + projectedPollRank + "," + teamStartOffTal
                + "," + teamStartDefTal + "%\n");

        //Save Team Schedule

        teamSave.append("$");
        for(Game g : gameSchedule) {
            teamSave.append(g.saveGameData() + "!!");
        }

        teamSave.append("$");
        for(String g : gameWLSchedule) {
            teamSave.append(g + ",");
        }

        teamSave.append("$");
        for(Team g : gameWinsAgainst) {
            teamSave.append(g + ",");
        }

        teamSave.append("$");
        for(Team g : gameLossesAgainst) {
            teamSave.append(g + ",");
        }

        teamSave.append("$");
        teamSave.append(confChampion + "," + sweet16 + "," + qtFinalWL + "," + semiFinalWL + "," + natChampWL);


        //Save Team Injuries & Suspensions
        teamSave.append("$");
/*        for(Player p : playersInjured) {
            teamSave.append(p.injury.duration + ",");
        }*/



        return teamSave.toString();
    }


    //LOAD PLAYER DATA
    public void loadPlayerSaveData(String line, boolean isRedshirt) {
        String[] playerInfo = line.split(",");
        if (playerInfo.length > 0 && playerInfo[0].contains(":")) {
            String normalizedPosition = playerInfo[0].substring(playerInfo[0].indexOf(":") + 1).trim();
            line = normalizedPosition + line.substring(playerInfo[0].length());
            playerInfo[0] = normalizedPosition;
        }
        if (isPortablePlayerSaveData(line)) {
            addPlayer(Player.fromRecord(PlayerRecord.fromCsv(line), this));
            return;
        }
        //Position Check
        if (playerInfo[0].equals("HC")) {
            loadHCSaveData(line);
        } else if (playerInfo[0].equals("OC")) {
            loadOCSaveData(line);
        } else if (playerInfo[0].equals("DC")) {
            loadDCSaveData(line);
        } else if (playerInfo[0].equals("QB")) {
            loadQBSaveData(line);
        } else if (playerInfo[0].equals("RB")) {
            loadRBSaveData(line);
        } else if (playerInfo[0].equals("WR")) {
            loadWRSaveData(line);
        } else if (playerInfo[0].equals("TE")) {
            loadTESaveData(line);
        } else if (playerInfo[0].equals("OL")) {
            loadOLSaveData(line);
        } else if (playerInfo[0].equals("K")) {
            loadKSaveData(line);
        } else if (playerInfo[0].equals("DL")) {
            loadDLSaveData(line);
        } else if (playerInfo[0].equals("LB")) {
            loadLBSaveData(line);
        } else if (playerInfo[0].equals("CB")) {
            loadCBSaveData(line);
        } else if (playerInfo[0].equals("S")) {
            loadSSaveData(line);
        }
    }

    private boolean isPortablePlayerSaveData(String line) {
        String[] parts = line.split("&", -1);
        if (parts.length < 2) {
            return false;
        }
        String[] basic = parts[0].split(",", -1);
        return basic.length > 18 && isBooleanToken(basic[7]) && isBooleanToken(basic[8]);
    }

    private boolean isBooleanToken(String value) {
        return "true".equals(value) || "false".equals(value);
    }

    public void loadHCSaveData(String data) {
        HC = new HeadCoach(this, StaffRecord.fromCsv(data));
    }

    public void loadOCSaveData(String data) {
        OC = new OC(this, StaffRecord.fromCsv(data));
    }

    public void loadDCSaveData(String data) {
        DC = new DC(this, StaffRecord.fromCsv(data));
    }


    public void loadQBSaveData(String data) {
        teamQBs.add(new PlayerQB(this, data));
    }

    public void loadRBSaveData(String data) {
        teamRBs.add(new PlayerRB(this, data));
    }

    public void loadWRSaveData(String data) {
        teamWRs.add(new PlayerWR(this, data));
    }

    public void loadTESaveData(String data) {
        teamTEs.add(new PlayerTE(this, data));
    }

    public void loadOLSaveData(String data) {
        teamOLs.add(new PlayerOL(this, data));
    }

    public void loadKSaveData(String data) {
        teamKs.add(new PlayerK(this, data));
    }

    public void loadDLSaveData(String data) {
        teamDLs.add(new PlayerDL(this, data));
    }

    public void loadLBSaveData(String data) {
        teamLBs.add(new PlayerLB(this, data));
    }

    public void loadCBSaveData(String data) {
        teamCBs.add(new PlayerCB(this, data));
    }

    public void loadSSaveData(String data) {
        teamSs.add(new PlayerS(this, data));
    }

    // =========================================================================
    // Team Collections Accessors (Phase 2)
    // =========================================================================

    /**
     * Get an unmodifiable view of team history.
     */
    public java.util.List<TeamHistoryRecord> getTeamHistory() {
        return java.util.Collections.unmodifiableList(teamHistory);
    }

    /**
     * Add a team history record.
     */
    public void addTeamHistory(TeamHistoryRecord record) {
        if (record != null) {
            teamHistory.add(record);
        }
    }

    /**
     * Get an unmodifiable view of Hall of Fame players.
     * Use {@link #addToHallOfFame(PlayerRecord)} to add players.
     */
    public java.util.List<PlayerRecord> getHallOfFame() {
        return java.util.Collections.unmodifiableList(hallOfFame);
    }

    /**
     * Add a player to the team's Hall of Fame.
     */
    public void addToHallOfFame(PlayerRecord record) {
        if (record != null) {
            hallOfFame.add(record);
        }
    }

    /**
     * Get an unmodifiable view of the game schedule.
     * Use {@link #addGameToSchedule(Game)} and {@link #addGameToSchedule(int, Game)} to modify.
     */
    public java.util.List<Game> getGameSchedule() {
        return java.util.Collections.unmodifiableList(gameSchedule);
    }

    /**
     * Add a game to the schedule.
     */
    public void addGameToSchedule(Game game) {
        if (game != null) {
            gameSchedule.add(game);
        }
    }

    /**
     * Add a game to the schedule at a specific week.
     */
    public void addGameToSchedule(int week, Game game) {
        if (game != null && week >= 0 && week <= gameSchedule.size()) {
            gameSchedule.add(week, game);
        }
    }

    /**
     * Clear the game schedule.
     */
    public void clearGameSchedule() {
        gameSchedule.clear();
    }

    /**
     * Get an unmodifiable view of out-of-conference teams.
     */
    public java.util.List<Team> getOocTeams() {
        return java.util.Collections.unmodifiableList(oocTeams);
    }

    /**
     * Add an out-of-conference opponent.
     */
    public void addOocTeam(Team team) {
        if (team != null) {
            oocTeams.add(team);
        }
    }

    /**
     * Clear out-of-conference opponents.
     */
    public void clearOocTeams() {
        oocTeams.clear();
    }

    /**
     * Get an unmodifiable view of out-of-conference weeks.
     */
    public java.util.List<Integer> getOocWeeks() {
        return java.util.Collections.unmodifiableList(oocWeeks);
    }

    /**
     * Add an out-of-conference week.
     */
    public void addOocWeek(int week) {
        oocWeeks.add(week);
    }

    /**
     * Clear out-of-conference weeks.
     */
    public void clearOocWeeks() {
        oocWeeks.clear();
    }

    /**
     * Get an unmodifiable view of game W/L schedule.
     */
    public java.util.List<String> getGameWLSchedule() {
        return java.util.Collections.unmodifiableList(gameWLSchedule);
    }

    /**
     * Get an unmodifiable view of teams beaten.
     */
    public java.util.List<Team> getGameWinsAgainst() {
        return java.util.Collections.unmodifiableList(gameWinsAgainst);
    }

    /**
     * Get an unmodifiable view of teams lost to.
     */
    public java.util.List<Team> getGameLossesAgainst() {
        return java.util.Collections.unmodifiableList(gameLossesAgainst);
    }

    /**
     * Add a result to the game W/L schedule.
     */
    public void addToGameWLSchedule(String result) {
        gameWLSchedule.add(result);
    }

    /**
     * Record a win against the given team.
     */
    public void addGameWinAgainst(Team team) {
        gameWinsAgainst.add(team);
    }

    /**
     * Record a loss against the given team.
     */
    public void addGameLossAgainst(Team team) {
        gameLossesAgainst.add(team);
    }

    /**
     * Get an unmodifiable view of QBs on the team.
     * Use {@link #addPlayerQB(PlayerQB)} to add players.
     */
    public java.util.List<PlayerQB> getTeamQBs() {
        return java.util.Collections.unmodifiableList(teamQBs);
    }

    /**
     * Add a QB to the team. All addPlayerXX methods also make this team the
     * player's owner: transfer-portal moves used to add the player here while
     * {@code player.team} still pointed at the old school, so stat leaders,
     * awards and player cards credited the wrong program (and the stale
     * references accumulated season after season).
     */
    public void addPlayerQB(PlayerQB player) {
        if (player != null) {
            player.team = this;
            teamQBs.add(player);
        }
    }

    /**
     * Get an unmodifiable view of RBs on the team.
     * Use {@link #addPlayerRB(PlayerRB)} to add players.
     */
    public java.util.List<PlayerRB> getTeamRBs() {
        return java.util.Collections.unmodifiableList(teamRBs);
    }

    /**
     * Add a RB to the team.
     */
    public void addPlayerRB(PlayerRB player) {
        if (player != null) {
            player.team = this;
            teamRBs.add(player);
        }
    }

    /**
     * Get an unmodifiable view of WRs on the team.
     * Use {@link #addPlayerWR(PlayerWR)} to add players.
     */
    public java.util.List<PlayerWR> getTeamWRs() {
        return java.util.Collections.unmodifiableList(teamWRs);
    }

    /**
     * Add a WR to the team.
     */
    public void addPlayerWR(PlayerWR player) {
        if (player != null) {
            player.team = this;
            teamWRs.add(player);
        }
    }

    /**
     * Get an unmodifiable view of TEs on the team.
     * Use {@link #addPlayerTE(PlayerTE)} to add players.
     */
    public java.util.List<PlayerTE> getTeamTEs() {
        return java.util.Collections.unmodifiableList(teamTEs);
    }

    /**
     * Add a TE to the team.
     */
    public void addPlayerTE(PlayerTE player) {
        if (player != null) {
            player.team = this;
            teamTEs.add(player);
        }
    }

    /**
     * Get an unmodifiable view of Ks on the team.
     * Use {@link #addPlayerK(PlayerK)} to add players.
     */
    public java.util.List<PlayerK> getTeamKs() {
        return java.util.Collections.unmodifiableList(teamKs);
    }

    /**
     * Add a K to the team.
     */
    public void addPlayerK(PlayerK player) {
        if (player != null) {
            player.team = this;
            teamKs.add(player);
        }
    }

    /**
     * Get an unmodifiable view of OLs on the team.
     * Use {@link #addPlayerOL(PlayerOL)} to add players.
     */
    public java.util.List<PlayerOL> getTeamOLs() {
        return java.util.Collections.unmodifiableList(teamOLs);
    }

    /**
     * Add an OL to the team.
     */
    public void addPlayerOL(PlayerOL player) {
        if (player != null) {
            player.team = this;
            teamOLs.add(player);
        }
    }

    /**
     * Get an unmodifiable view of DLs on the team.
     * Use {@link #addPlayerDL(PlayerDL)} to add players.
     */
    public java.util.List<PlayerDL> getTeamDLs() {
        return java.util.Collections.unmodifiableList(teamDLs);
    }

    /**
     * Add a DL to the team.
     */
    public void addPlayerDL(PlayerDL player) {
        if (player != null) {
            player.team = this;
            teamDLs.add(player);
        }
    }

    /**
     * Get an unmodifiable view of LBs on the team.
     * Use {@link #addPlayerLB(PlayerLB)} to add players.
     */
    public java.util.List<PlayerLB> getTeamLBs() {
        return java.util.Collections.unmodifiableList(teamLBs);
    }

    /**
     * Add a LB to the team.
     */
    public void addPlayerLB(PlayerLB player) {
        if (player != null) {
            player.team = this;
            teamLBs.add(player);
        }
    }

    /**
     * Get an unmodifiable view of CBs on the team.
     * Use {@link #addPlayerCB(PlayerCB)} to add players.
     */
    public java.util.List<PlayerCB> getTeamCBs() {
        return java.util.Collections.unmodifiableList(teamCBs);
    }

    /**
     * Add a CB to the team.
     */
    public void addPlayerCB(PlayerCB player) {
        if (player != null) {
            player.team = this;
            teamCBs.add(player);
        }
    }

    /**
     * Get an unmodifiable view of Ss on the team.
     * Use {@link #addPlayerS(PlayerS)} to add players.
     */
    public java.util.List<PlayerS> getTeamSs() {
        return java.util.Collections.unmodifiableList(teamSs);
    }

    /**
     * Add an S to the team.
     */
    public void addPlayerS(PlayerS player) {
        if (player != null) {
            player.team = this;
            teamSs.add(player);
        }
    }

    /**
     * Clear all position rosters (for roster reload).
     */
    public void clearAllRosters() {
        teamQBs.clear();
        teamRBs.clear();
        teamWRs.clear();
        teamTEs.clear();
        teamKs.clear();
        teamOLs.clear();
        teamDLs.clear();
        teamLBs.clear();
        teamCBs.clear();
        teamSs.clear();
    }

    /**
     * Get an unmodifiable view of players leaving the team.
     */
    public java.util.List<Player> getPlayersLeaving() {
        return java.util.Collections.unmodifiableList(playersLeaving);
    }

    /**
     * Add a player to the leaving list.
     */
    public void addPlayerLeaving(Player player) {
        if (player != null) {
            playersLeaving.add(player);
        }
    }

    /**
     * Clear the players leaving list.
     */
    public void clearPlayersLeaving() {
        playersLeaving.clear();
    }

    /**
     * Unmodifiable view of players currently marked for the transfer portal.
     */
    public java.util.List<Player> getTransferringPlayers() {
        return java.util.Collections.unmodifiableList(playersTransferring);
    }

    /**
     * Add a player to the transferring list.
     */
    public void addPlayerTransferring(Player player) {
        if (player != null) {
            playersTransferring.add(player);
        }
    }

    /**
     * Clear the transferring players list.
     */
    public void clearPlayersTransferring() {
        playersTransferring.clear();
    }

    /**
     * Get an unmodifiable view of the redshirt list.
     */
    public java.util.List<String> getRedshirtList() {
        return java.util.Collections.unmodifiableList(redshirtList);
    }

    /**
     * Add a player to the redshirt list.
     */
    public void addRedshirt(String redshirtInfo) {
        if (redshirtInfo != null) {
            redshirtList.add(redshirtInfo);
        }
    }

    /**
     * Get an unmodifiable view of injured players.
     */
    public java.util.List<Player> getPlayersInjured() {
        return java.util.Collections.unmodifiableList(playersInjured);
    }

    // -------------------------------------------------------------------------
    // Encapsulated field accessors
    // -------------------------------------------------------------------------

    // Identity
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAbbr() { return abbr; }
    public void setAbbr(String abbr) { this.abbr = abbr; }
    public String getConference() { return conference; }
    public void setConference(String conference) { this.conference = conference; }
    public String getDivision() { return division; }
    public void setDivision(String division) { this.division = division; }
    public int getLocation() { return location; }
    public void setLocation(int location) { this.location = location; }

    // Config flags
    public TeamRecords getTeamRecords() { return teamRecords; }
    public void setTeamRecords(TeamRecords tr) { this.teamRecords = tr; }
    public boolean isUserControlled() { return userControlled; }
    public boolean getUserControlled() { return userControlled; }
    public void setUserControlled(boolean uc) { this.userControlled = uc; }
    public boolean isShowPopups() { return showPopups; }
    public void setShowPopups(boolean sp) { this.showPopups = sp; }
    public boolean isPenalized() { return penalized; }
    public void setPenalized(boolean p) { this.penalized = p; }
    public boolean isBowlBan() { return bowlBan; }
    public void setBowlBan(boolean bb) { this.bowlBan = bb; }
    public boolean isRecentPenalty() { return recentPenalty; }
    public void setRecentPenalty(boolean rp) { this.recentPenalty = rp; }
    public boolean isFacilityUpgrade() { return facilityUpgrade; }
    public void setFacilityUpgrade(boolean fu) { this.facilityUpgrade = fu; }
    public boolean isDisciplineAction() { return disciplineAction; }
    public void setDisciplineAction(boolean da) { this.disciplineAction = da; }
    public boolean isFired() { return fired; }
    public void setFired(boolean fired) { this.fired = fired; }
    public boolean isSuspension() { return suspension; }
    public void setSuspension(boolean suspension) { this.suspension = suspension; }

    // Playbook. The number is the team's scheme; the book the game plays is kept
    // in step with it. Game-day counters, coaching decisions and loads set only the
    // number, so the sim went on calling plays from whatever book object was there
    // (after a load, a random one).
    public PlaybookOffense getPlaybookOffense() {
        if (playbookOff == null || playbookOff.getIndex() != playbookOffNum) {
            setPlaybookOffNum(playbookOffNum);
        }
        return playbookOff;
    }
    /** Selects that book's scheme (books are identified by their index). */
    public void setPlaybookOffense(PlaybookOffense pb) {
        if (pb != null) {
            setPlaybookOffNum(pb.getIndex());
        }
    }
    public PlaybookDefense getPlaybookDefense() {
        if (playbookDef == null || playbookDef.getIndex() != playbookDefNum) {
            setPlaybookDefNum(playbookDefNum);
        }
        return playbookDef;
    }
    /** Selects that book's scheme (books are identified by their index). */
    public void setPlaybookDefense(PlaybookDefense pb) {
        if (pb != null) {
            setPlaybookDefNum(pb.getIndex());
        }
    }
    public int getPlaybookOffNum() { return playbookOffNum; }
    public void setPlaybookOffNum(int n) {
        this.playbookOffNum = n >= 0 && n < OFFENSE_PLAYBOOKS ? n : 0;
        if (playbookOff == null || playbookOff.getIndex() != playbookOffNum) {
            playbookOff = PlaybookOffense.forIndex(playbookOffNum);
        }
    }
    public int getPlaybookDefNum() { return playbookDefNum; }
    public void setPlaybookDefNum(int n) {
        this.playbookDefNum = n >= 0 && n < DEFENSE_PLAYBOOKS ? n : 0;
        if (playbookDef == null || playbookDef.getIndex() != playbookDefNum) {
            playbookDef = PlaybookDefense.forIndex(playbookDefNum);
        }
    }

    // Budget/facilities
    public int getTeamBudget() { return teamBudget; }
    /** Budgets never go below zero (a buyout or fine takes what is there). */
    public void setTeamBudget(int budget) { this.teamBudget = Math.max(0, budget); }
    public int getTeamRecruitBudget() { return teamRecruitBudget; }
    public void setTeamRecruitBudget(int budget) { this.teamRecruitBudget = budget; }
    public int getTeamDisciplineBudget() { return teamDiscplineBudget; }
    public void setTeamDisciplineBudget(int budget) { this.teamDiscplineBudget = budget; }
    public int getTeamDisciplineScore() { return teamDisciplineScore; }
    public void setTeamDisciplineScore(int score) { this.teamDisciplineScore = Math.max(0, Math.min(100, score)); }
    /** Moves the discipline score, keeping it in 0-100. */
    private void adjustDisciplineScore(double change) { setTeamDisciplineScore((int) (teamDisciplineScore + change)); }
    public int getTeamFacilities() { return teamFacilities; }
    public void setTeamFacilities(int f) { this.teamFacilities = f; }

    public int getNilCollectiveLevel() {
        return nilCollectiveLevel;
    }

    public void setNilCollectiveLevel(int nilCollectiveLevel) {
        this.nilCollectiveLevel = Math.max(0, nilCollectiveLevel);
    }
    public int getTeamStadium() { return teamStadium; }
    public void setTeamStadium(int s) { this.teamStadium = s; }

    public BudgetPlan getBudgetPlan() { return budgetPlan; }
    public void setBudgetPlan(BudgetPlan plan) { this.budgetPlan = plan != null ? plan : BudgetPlan.BALANCED; }

    // Postseason result strings
    public String getConfChampion() { return confChampion; }
    public void setConfChampion(String s) { this.confChampion = s; }
    public String getSweet16() { return sweet16; }
    public void setSweet16(String s) { this.sweet16 = s; }
    public String getQtFinalWL() { return qtFinalWL; }
    public void setQtFinalWL(String s) { this.qtFinalWL = s; }
    public String getSemiFinalWL() { return semiFinalWL; }
    public void setSemiFinalWL(String s) { this.semiFinalWL = s; }
    public String getNatChampWL() { return natChampWL; }
    public void setNatChampWL(String s) { this.natChampWL = s; }

    // Season/career record stats
    public int getWins() { return wins; }
    public void setWins(int wins) { this.wins = wins; }
    public void incrementWins() { statsTracker.incrementWins(); }
    public int getLosses() { return losses; }
    public void setLosses(int losses) { this.losses = losses; }
    public void incrementLosses() { statsTracker.incrementLosses(); }
    public int getTotalWins() { return totalWins; }
    public void setTotalWins(int tw) { this.totalWins = tw; }
    public void incrementTotalWins() { statsTracker.incrementTotalWins(); }
    public int getTotalLosses() { return totalLosses; }
    public void setTotalLosses(int tl) { this.totalLosses = tl; }
    public void incrementTotalLosses() { statsTracker.incrementTotalLosses(); }
    public int getTotalCCs() { return totalCCs; }
    public void setTotalCCs(int n) { this.totalCCs = n; }
    public void incrementTotalCCs() { statsTracker.incrementTotalCCs(); }
    public int getTotalNCs() { return totalNCs; }
    public void setTotalNCs(int n) { this.totalNCs = n; }
    public void incrementTotalNCs() { statsTracker.incrementTotalNCs(); }
    public int getTotalCCLosses() { return totalCCLosses; }
    public void setTotalCCLosses(int n) { this.totalCCLosses = n; }
    public void incrementTotalCCLosses() { statsTracker.incrementTotalCCLosses(); }
    public int getTotalNCLosses() { return totalNCLosses; }
    public void setTotalNCLosses(int n) { this.totalNCLosses = n; }
    public void incrementTotalNCLosses() { statsTracker.incrementTotalNCLosses(); }
    public int getTotalBowls() { return totalBowls; }
    public void setTotalBowls(int n) { this.totalBowls = n; }
    public void incrementTotalBowls() { statsTracker.incrementTotalBowls(); }
    public int getTotalBowlLosses() { return totalBowlLosses; }
    public void setTotalBowlLosses(int n) { this.totalBowlLosses = n; }
    public void incrementTotalBowlLosses() { statsTracker.incrementTotalBowlLosses(); }
    public TeamStreak getWinStreak() { return winStreak; }
    public void setWinStreak(TeamStreak ws) { this.winStreak = ws; }

    // Season performance stats
    public int getTeamPoints() { return teamPoints; }
    public void setTeamPoints(int pts) { this.teamPoints = pts; }
    public void addTeamPoints(int pts) { statsTracker.addTeamPoints(pts); }
    public int getTeamOppPoints() { return teamOppPoints; }
    public void setTeamOppPoints(int pts) { this.teamOppPoints = pts; }
    public void addTeamOppPoints(int pts) { statsTracker.addTeamOppPoints(pts); }
    public int getTeamYards() { return teamYards; }
    public void setTeamYards(int y) { this.teamYards = y; }
    public void addTeamYards(int y) { statsTracker.addTeamYards(y); }
    public int getTeamOppYards() { return teamOppYards; }
    public void setTeamOppYards(int y) { this.teamOppYards = y; }
    public void addTeamOppYards(int y) { statsTracker.addTeamOppYards(y); }
    public int getTeamPassYards() { return teamPassYards; }
    public void setTeamPassYards(int y) { this.teamPassYards = y; }
    public void addTeamPassYards(int y) { statsTracker.addTeamPassYards(y); }
    public int getTeamRushYards() { return teamRushYards; }
    public void setTeamRushYards(int y) { this.teamRushYards = y; }
    public void addTeamRushYards(int y) { statsTracker.addTeamRushYards(y); }
    public int getTeamOppPassYards() { return teamOppPassYards; }
    public void setTeamOppPassYards(int y) { this.teamOppPassYards = y; }
    public void addTeamOppPassYards(int y) { statsTracker.addTeamOppPassYards(y); }
    public int getTeamOppRushYards() { return teamOppRushYards; }
    public void setTeamOppRushYards(int y) { this.teamOppRushYards = y; }
    public void addTeamOppRushYards(int y) { statsTracker.addTeamOppRushYards(y); }
    public int getTeamTODiff() { return teamTODiff; }
    public void setTeamTODiff(int v) { this.teamTODiff = v; }
    public void addTeamTODiff(int v) { statsTracker.addTeamTODiff(v); }
    public int getTeamPrestige() { return teamPrestige; }
    public void setTeamPrestige(int prestige) { this.teamPrestige = prestige; }
    public int getTeamPrestigeStart() { return teamPrestigeStart; }
    public void setTeamPrestigeStart(int ps) { this.teamPrestigeStart = ps; }
    public void setTeamDiscipline(int d) { this.teamDiscipline = d; }
    public void setTeamChemistry(double c) { this.teamChemistry = c; }

    // Calculated stats field accessors (distinct from computed methods getSOS/getRPI/getOffTalent/getDefTalent/getTeamDiscipline/getTeamChemistry)
    public float getTeamOffTalent() { return teamOffTalent; }
    public void setTeamOffTalent(float t) { this.teamOffTalent = t; }
    public float getTeamDefTalent() { return teamDefTalent; }
    public void setTeamDefTalent(float t) { this.teamDefTalent = t; }
    public float getTeamPollScore() { return teamPollScore; }
    public void setTeamPollScore(float s) { this.teamPollScore = s; }
    public int getTeamStrengthOfWins() { return teamStrengthOfWins; }
    public void setTeamStrengthOfWins(int s) { this.teamStrengthOfWins = s; }
    public double getTeamSOS() { return teamSOS; }
    public void setTeamSOS(double s) { this.teamSOS = s; }
    public float getTeamRPI() { return teamRPI; }
    public void setTeamRPI(float r) { this.teamRPI = r; }

    // Rankings
    public int getRankTeamPoints() { return rankTeamPoints; }
    public void setRankTeamPoints(int r) { this.rankTeamPoints = r; }
    public int getRankTeamOppPoints() { return rankTeamOppPoints; }
    public void setRankTeamOppPoints(int r) { this.rankTeamOppPoints = r; }
    public int getRankTeamYards() { return rankTeamYards; }
    public void setRankTeamYards(int r) { this.rankTeamYards = r; }
    public int getRankTeamOppYards() { return rankTeamOppYards; }
    public void setRankTeamOppYards(int r) { this.rankTeamOppYards = r; }
    public int getRankTeamPassYards() { return rankTeamPassYards; }
    public void setRankTeamPassYards(int r) { this.rankTeamPassYards = r; }
    public int getRankTeamRushYards() { return rankTeamRushYards; }
    public void setRankTeamRushYards(int r) { this.rankTeamRushYards = r; }
    public int getRankTeamOppPassYards() { return rankTeamOppPassYards; }
    public void setRankTeamOppPassYards(int r) { this.rankTeamOppPassYards = r; }
    public int getRankTeamOppRushYards() { return rankTeamOppRushYards; }
    public void setRankTeamOppRushYards(int r) { this.rankTeamOppRushYards = r; }
    public int getRankTeamTODiff() { return rankTeamTODiff; }
    public void setRankTeamTODiff(int r) { this.rankTeamTODiff = r; }
    public int getRankTeamOffTalent() { return rankTeamOffTalent; }
    public void setRankTeamOffTalent(int r) { this.rankTeamOffTalent = r; }
    public int getRankTeamDefTalent() { return rankTeamDefTalent; }
    public void setRankTeamDefTalent(int r) { this.rankTeamDefTalent = r; }
    public int getRankTeamPrestige() { return rankTeamPrestige; }
    public void setRankTeamPrestige(int r) { this.rankTeamPrestige = r; }
    public int getRankTeamRecruitClass() { return rankTeamRecruitClass; }
    public void setRankTeamRecruitClass(int r) { this.rankTeamRecruitClass = r; }
    public int getRankTeamPollScore() { return rankTeamPollScore; }
    public void setRankTeamPollScore(int r) { this.rankTeamPollScore = r; }
    public int getPrevRankTeamPollScore() { return prevRankTeamPollScore; }
    public void setPrevRankTeamPollScore(int r) { this.prevRankTeamPollScore = r; }
    public String getRivalName() { return rivalName; }
    public void setRivalName(String rivalName) { this.rivalName = rivalName != null ? rivalName : ""; }
    public String getRivalryTrophyName() { return rivalryTrophyName; }
    public void setRivalryTrophyName(String trophyName) { this.rivalryTrophyName = trophyName != null ? trophyName : ""; }
    public int getRivalryWins() { return rivalryWins; }
    public void setRivalryWins(int wins) { this.rivalryWins = Math.max(0, wins); }
    public boolean holdsRivalryTrophy() { return holdsRivalryTrophy; }
    public void setHoldsRivalryTrophy(boolean holds) { this.holdsRivalryTrophy = holds; }
    public int getRankTeamStrengthOfWins() { return rankTeamStrengthOfWins; }
    public void setRankTeamStrengthOfWins(int r) { this.rankTeamStrengthOfWins = r; }
    public int getRankTeamSOS() { return rankTeamSOS; }
    public void setRankTeamSOS(int r) { this.rankTeamSOS = r; }
    public int getRankTeamDisciplineScore() { return rankTeamDisciplineScore; }
    public void setRankTeamDisciplineScore(int r) { this.rankTeamDisciplineScore = r; }
    public int getRankTeamBudget() { return rankTeamBudget; }
    public void setRankTeamBudget(int r) { this.rankTeamBudget = r; }
    public int getRankTeamFacilities() { return rankTeamFacilities; }
    public void setRankTeamFacilities(int r) { this.rankTeamFacilities = r; }
    public int getRankTeamChemistry() { return rankTeamChemistry; }
    public void setRankTeamChemistry(int r) { this.rankTeamChemistry = r; }
    public int getRankTeamRPI() { return rankTeamRPI; }
    public void setRankTeamRPI(int r) { this.rankTeamRPI = r; }

    // Projections/misc
    public int getConfPrestige() { return confPrestige; }
    public void setConfPrestige(int cp) { this.confPrestige = cp; }
    public int getDisciplinePts() { return disciplinePts; }
    public void setDisciplinePts(int dp) { this.disciplinePts = dp; }
    public int getProjectedWins() { return projectedWins; }
    public void setProjectedWins(int pw) { this.projectedWins = pw; }
    public int getProjectedPollRank() { return projectedPollRank; }
    public void setProjectedPollRank(int pr) { this.projectedPollRank = pr; }
    public float getProjectedPollScore() { return projectedPollScore; }
    public void setProjectedPollScore(float ps) { this.projectedPollScore = ps; }
    public float getTeamStartOffTal() { return teamStartOffTal; }
    public void setTeamStartOffTal(float t) { this.teamStartOffTal = t; }
    public float getTeamStartDefTal() { return teamStartDefTal; }
    public void setTeamStartDefTal(float t) { this.teamStartDefTal = t; }

    // Staff references
    public HeadCoach getHeadCoach() { return HC; }
    public void setHeadCoach(HeadCoach hc) { this.HC = hc; }
    public staff.OC getOC() { return OC; }
    public void setOC(staff.OC oc) { this.OC = oc; }
    public staff.DC getDC() { return DC; }
    public void setDC(staff.DC dc) { this.DC = dc; }
    public String getContractString() { return contractString; }
    public void setContractString(String cs) { this.contractString = cs; }

    // Misc
    public String getSuspensionNews() { return suspensionNews; }
    public void setSuspensionNews(String sn) { this.suspensionNews = sn; }
    public int getHoFCount() { return HoFCount; }
    public void setHoFCount(int count) { this.HoFCount = count; }
    public void incrementHoFCount() { HoFCount++; }
    public int getQbTransferNum() { return qbtransferNum; }
    public void setQbTransferNum(int n) { this.qbtransferNum = n; }
    public void incrementQbTransferNum() { qbtransferNum++; }

    // -------------------------------------------------------------------------
    // End encapsulated field accessors
    // -------------------------------------------------------------------------

    /**
     * Add a player to the injured list.
     */
    public void addPlayerInjured(Player player) {
        if (player != null) {
            playersInjured.add(player);
        }
    }

    /**
     * Remove a player from the injured list.
     */
    public void removePlayerInjured(Player player) {
        playersInjured.remove(player);
    }

    /**
     * Clear the injured players list.
     */
    public void clearPlayersInjured() {
        playersInjured.clear();
    }

}

