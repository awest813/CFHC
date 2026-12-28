package staff;

import simulation.SimRandom;
import java.util.ArrayList;
import java.util.Arrays;

import positions.Archetypes;
import simulation.CoachSkills;
import simulation.PlaybookDefense;
import simulation.PlaybookOffense;
import simulation.Team;


public class Staff {
    public Team team;
    public String name;
    public String position;

    public Staff() {}

    public Staff(Team team, simulation.StaffRecord record) {
        this.team = team;

        this.position = record.position();
        this.name = record.name();
        this.age = record.age();
        this.year = record.year();
        this.ratOff = record.ratOff();
        this.ratDef = record.ratDef();
        this.ratTalent = record.ratTalent();
        this.ratDiscipline = record.ratDiscipline();
        this.offStrat = record.offStrat();
        this.defStrat = record.defStrat();
        this.contractYear = record.contractYear();
        this.contractLength = record.contractLength();
        this.baselinePrestige = record.baselinePrestige();
        this.retired = record.retired();
        this.ratOvr = record.ratOvr();
        this.ratImprovement = record.ratImprovement();
        this.user = record.user();
        this.stats = record.stats();
        this.awards = record.awards();
        this.coachSkillXp = record.coachSkillXp();
        this.coachSkillRanksBits = record.coachSkillRanksBits();
        this.history = new ArrayList<>(record.history());
        this.schemeArchetypes = record.schemeArchetypes() != null ? record.schemeArchetypes() : "";
    }


    public int[] stats;
    public ArrayList<String> history;
    public int[] awards;

    /**
     * Gives this coach its own copy of {@code from}'s career stats, history and awards.
     * The copy constructors (a coach re-hired, promoted or sent to the pool as a new
     * object) used to share the arrays, so the old object, still held as the coach of
     * the year, a rising star or a pool entry, kept changing with the new one; a save
     * wrote them apart and a reload stopped that, so the two paths diverged.
     */
    protected final void copyCareerFrom(Staff from) {
        stats = from.stats != null ? from.stats.clone() : null;
        history = from.history != null ? new ArrayList<>(from.history) : null;
        awards = from.awards != null ? from.awards.clone() : null;
    }

    private int statsCount = 10;
    private int awardCount = 7;

    public int[] overallWt = {1, 1, 1, 1};
    public String[] offPlaybook = {"Multiple Pro", "Power Spread", "Quick Game", "Air Raid", "Zone Read", "Spread RPO"};
    public String[] defPlaybook = {"Multiple 4-2-5", "Bear Front", "Zero Pressure", "Tampa 2", "Cover 3 Match"};

    public int age;
    public int year;
    public int contractYear;
    public int contractLength;
    public int baselinePrestige;
    public int ratOvr;

    public int ratOff;
    public int ratDef;
    /** Recruiting / player evaluation: drives user recruiting budget bonus, scout pricing, CPU signing quality, and rookie potential hints in roster text. */
    public int ratTalent;
    public int ratDiscipline;
    public int ratImprovement;
    public int offStrat;
    public int defStrat;
    public String schemeArchetypes;

    private final int max = 4;
    private final int min = 0;


    /** Skill tree XP (primarily used by head coaches). */
    public int coachSkillXp;
    /** Packed ranks for {@link CoachSkills} branches. */
    public int coachSkillRanksBits;

    public boolean promotionCandidate;
    public boolean retirement;
    public boolean wonConfHC;
    public boolean wonTopHC;
    public boolean retired;
    public boolean user;

    ///////////////////////////////////////////////////

    public String getName() {
        return name;
    }


    //SAVE DATA MAKER


    public String saveStaffData() {
        StringBuilder save = new StringBuilder();

        save.append(position + "," + name + "," + age + "," + year + "," + ratOff + "," + ratDef + "," + ratTalent + "," + ratDiscipline + "," + offStrat + "," + defStrat + "," + contractYear + ","
                + contractLength + "," + baselinePrestige + "," + retired + "," + ratOvr + "," + ratImprovement + "," + user + ","
                + coachSkillXp + "," + coachSkillRanksBits + ",&");

        save.append(Arrays.toString(stats).replace("[", "").replace("]", "").replace(" ", "") + "&");

        save.append(Arrays.toString(awards).replace("[", "").replace("]", "").replace(" ", ""));

        save.append("&");
        for (int i = 0; i < history.size(); i++) {
            if (i > 0) save.append("^");
            save.append(history.get(i));
        }

        return save.toString();
    }


    /////////////////////////////////////////////////////////////////

    //LOAD DATA

    public void loadAttributes(String data, int[] wt) {
        String[] a = data.split(",");
        position = a[0];
        name = a[1];
        age = Integer.parseInt(a[2]);
        year = Integer.parseInt(a[3]);
        ratOff = Integer.parseInt(a[4]);
        ratDef = Integer.parseInt(a[5]);
        ratTalent = Integer.parseInt(a[6]);
        ratDiscipline = Integer.parseInt(a[7]);
        offStrat = Integer.parseInt(a[8]);
        defStrat = Integer.parseInt(a[9]);
        contractYear = Integer.parseInt(a[10]);
        contractLength = Integer.parseInt(a[11]);
        baselinePrestige = Integer.parseInt(a[12]);
        retired = Boolean.parseBoolean(a[13]);
        if (a.length > 16) {
            user = Boolean.parseBoolean(a[16]);
        }
        if (a.length >= 19) {
            try {
                coachSkillXp = Integer.parseInt(a[17].trim());
                coachSkillRanksBits = Integer.parseInt(a[18].trim());
            } catch (NumberFormatException ex) {
                coachSkillXp = 0;
                coachSkillRanksBits = 0;
            }
        } else {
            coachSkillXp = 0;
            coachSkillRanksBits = 0;
        }
        schemeArchetypes = a.length > 19 ? a[19] : "";
        ratOvr = getStaffOverall(wt);
    }


    public void loadSeasonStats(String s) {
        stats = new int[statsCount];
        for (int j = 0; j < statsCount; j++) {
            stats[j] = Integer.parseInt(s.split(",")[j]);
        }
    }


    public void loadAwards(String awd) {
        String[] a = awd.split(",");
        awards = new int[awardCount];
        for (int i = 0; i < awards.length; i++) {
            awards[i] = Integer.parseInt(a[i]);
        }
    }

    /////////////////////////////////////////////////////



    public void createStaff(int stars) {
        if (age == 0) age = 30 + (int) (SimRandom.nextDouble() * 28);
        year = 0;
        contractYear = (int) (6 * SimRandom.nextDouble());
        contractLength = 6;

        if(position.equals("OC") || position.equals("DC")) {
            contractYear = (int) (3 * SimRandom.nextDouble());
            contractLength = 3;
        }

        ratOff = (int) (50 + stars * 5 - 15 * SimRandom.nextDouble());
        ratDef = (int) (50 + stars * 5 - 15 * SimRandom.nextDouble());

        // Same ceiling the yearly review holds; blue bloods used to hire 100+ rated staffs.
        ratOff = Math.min(95, ratOff);
        ratDef = Math.min(95, ratDef);

        if(position.equals("OC")) ratDef -= (int)(SimRandom.nextDouble()*25);
        if(position.equals("DC")) ratOff -= (int)(SimRandom.nextDouble()*25);

        ratTalent = (int) (45 + 50 * SimRandom.nextDouble());
        ratDiscipline = (int) (45 + 45 * SimRandom.nextDouble());

        offStrat = (int) (SimRandom.nextDouble()*6);
        if (offStrat > 5) offStrat = 5;

        defStrat = (int) (SimRandom.nextDouble()*5);
        if (defStrat > 4) defStrat = 4;

        assignSchemeArchetypes();
    }


    public void createStaffStats() {
        awards = new int[awardCount];
        stats = new int[statsCount];

        for (int i = 0; i < statsCount; i++) {
            stats[i] = 0;
        }

        for (int i = 0; i < awardCount; i++) {
            awards[i] = 0;
        }
    }

    //////////////////////////////////////////

    public void advanceSeason(double offpts, double defpts) {
        int prestigeDiff = team.getTeamPrestige() - team.getTeamPrestigeStart() - team.getDisciplinePts();

        int oldOvr = getStaffOverall(overallWt);
        age++;
        year++;
        contractYear++;

        // Centred on a .500 season (the career "coach score" weights wins 3:1
        // and adds strength-of-wins, so it is positive for an average year and
        // pushed staff ratings up until ~30 head coaches sat at the 95 cap).
        // Graded against the league's average season (see League.advanceStaff).
        double relPrestige = prestigeDiff - team.league.staffEvalPrestigeMean;
        double coachScore = relPrestige
                + ((team.getWins() - team.getLosses()) - team.league.staffEvalRecordMean) / 5.0;
        if (coachScore < -4) coachScore = -4;
        if (coachScore > 4) coachScore = 4;


        // Rounded: int += double floors, so every small negative grade cost a full
        // point while small positive ones vanished (a steady downward creep).
        ratOff += (int) Math.round((2*relPrestige + offpts + coachScore)/4);
        if (ratOff > 95) ratOff = 95;
        if (ratOff < 20) ratOff = 20;

        ratDef += (int) Math.round((2*relPrestige + defpts + coachScore)/4);
        if (ratDef > 95) ratDef = 95;
        if (ratDef < 20) ratDef = 20;

        ratTalent += (int) Math.round((2*relPrestige  + coachScore)/3);
        if (ratTalent > 95) ratTalent = 95;
        if (ratTalent < 20) ratTalent = 20;

        if (ratDiscipline > 95) ratDiscipline = 95;
        if (ratDiscipline < 15) ratDiscipline = 15;


        if (age > 60 && team != null && !team.isUserControlled()) {
            ratOff -= (int) (SimRandom.nextDouble() * (age / 10));
            ratDef -= (int) (SimRandom.nextDouble() * (age / 10));
            ratTalent -= (int)(SimRandom.nextDouble() * (age / 10));
            ratDiscipline -= (int) (SimRandom.nextDouble() * (age / 10));
        }

        if (age > 60 && team != null && team.isUserControlled() && team.league.isCareerMode() && !team.league.neverRetire ) {
            ratOff -= (int) (SimRandom.nextDouble() * (age / 10));
            ratDef -= (int) (SimRandom.nextDouble() * (age / 10));
            ratTalent -= (int)(SimRandom.nextDouble() * (age / 10));
            ratDiscipline -= (int) (SimRandom.nextDouble() * (age / 10));
        }

        // The age-60+ decline ran after the clamps above, so ratings could sit
        // below their floors until the next season.
        if (ratOff < 20) ratOff = 20;
        if (ratDef < 20) ratDef = 20;
        if (ratTalent < 20) ratTalent = 20;
        if (ratDiscipline < 15) ratDiscipline = 15;

        ratOvr = getStaffOverall(overallWt);
        ratImprovement = ratOvr - oldOvr;

        recordCumulativePrestige(prestigeDiff);
    }


    public int getCoachScore() {
        int prestigeDiff;
        // The season's prestige change is projected until the offseason books it
        // (Team.enterOffSeason, at the season-summary step). This used a fixed
        // "week < 15", so from the second bowl week to the summary (weeks 15-18 of
        // a 14-week calendar) the score dropped its prestige part entirely: the
        // change was neither projected nor applied yet.
        int summaryWeek = simulation.SeasonFlowOrder.seasonSummaryWeek(team.league.regSeasonWeeks);
        int week = team.league.currentWeek;
        boolean booked = week > summaryWeek || (week == summaryWeek && team.isSeasonPrestigeBooked());
        if (!booked) {
            int[] newPrestige = team.calcSeasonPrestige();
            prestigeDiff = newPrestige[0] - team.getTeamPrestige();
        } else {
            prestigeDiff = team.getTeamPrestige() - team.getTeamPrestigeStart();
        }

        return prestigeDiff * 10 + (team.getTeamStrengthOfWins() / 20) + 3 * team.getWins() - 1 * team.getLosses() + team.getConfPrestige();
    }

    //For future implementation: tally up the total prestige change over the years for scoring
    public int getCoachCareerScore() {
        if (year < 1) return 0;
        else
            return (5 * (getWins()) - 2 * (getLosses()) + 10 * getNCWins() + 3 * getConfWins() + 10 * getCOTY() + 3 * getConfCOTY() + getAllConference() + 2 * getAllAmericans() + 8*getCumulativePrestige()) / year;
    }


//////////////////////////////////////////////////////////////
    // PROFILE

    public String getInitialName() {
        String[] names = name.split(" ");
        if (names.length > 1) {
            return names[0].substring(0, 1) + ". " + names[1];
        } else {
            return name;
        }
    }

    //@Override
    public String getHCProfileBasics() {
        String status = getCoachStatus();
        String tm = "none";
        if(getCoachStatus().contains("Active")) {
            status = coachStatus();
            tm = team.getName();
        }

        return position + ",Age: " + age + "," + tm + "," + ratOvr + "," + getWins() + "," + getLosses() + "," + status + ",Year " + (contractYear+1) + " of " + contractLength;
    }

    public String getHCRatings() {
        String off = Integer.toString(ratOff);
        String def = Integer.toString(ratDef);

        if(getCoachStatus().contains("Active")) {
            off = offPlaybook[offStrat] + "\n" + ratOff;
            def = defPlaybook[defStrat] + "\n" + ratDef;
        }

        return "Offense," + off + ",Recruiting," + ratTalent + ",Defense," + def + ",Discipline," + ratDiscipline;
    }

    public int getStaffOverall(int[] wt) {
        return (wt[0] * ratOff + wt[1] * ratDef + wt[2] * ratTalent + wt[3] * ratDiscipline) / Arrays.stream(wt).sum();
    }


    //@Override
    public ArrayList<String> getHCFeaturedStats() {
        ArrayList<String> pStats = new ArrayList<>();

        pStats.add("Prestige Change");
        StringBuilder sb = new StringBuilder();

        if(team != null && position.equals("HC")) sb.append(" Current: " + (team.getTeamPrestige() - baselinePrestige) + " (" + (baselinePrestige) + ")");
        else if(team != null && position.equals("OC")) sb.append(" Current: " + baselinePrestige);
        else if(team != null && position.equals("DC")) sb.append(" Current: " + baselinePrestige);

        pStats.add(" HC Total: " + getCumulativePrestige() +"\n" + " Coord Total: " + getCumulativeCoord() + "\n" + sb.toString());

        pStats.add("Coach Awards");
        sb = new StringBuilder();
        if (getCOTY() > 0) sb.append(getCOTY() + " COTY\n");
        if (getConfCOTY() > 0) sb.append(getConfCOTY() + " All-Conf\n");
        if (sb.toString().length() == 0) sb.append("none");
        pStats.add(sb.toString());


        pStats.add("Post-Season");
        pStats.add("Nat Titles: " + getNCWins() + " - " + getNCLosses() + "\nConf Titles: " + getConfWins() + " - " + getConfLosses() + "\nBowls: " + getBowlWins() + " - " + getBowlLosses());

        //AWARDS
        pStats.add("Player Awards");
        sb = new StringBuilder();
        if (getHeismans() > 0) sb.append(getHeismans() + " POTY\n");
        if (getAllAmericans() > 0) sb.append(getAllAmericans() + " All-Amer\n");
        if (getAllConference()> 0) sb.append(getAllConference() + " All-Conf\n");
        if (getTopFreshman() > 0) sb.append(getTopFreshman() + " Top Fresh\n");
        if (getAllFreshman() > 0) sb.append(getAllFreshman() + " All-Fresh\n");
        if (sb.toString().length() == 0) sb.append("none");
        pStats.add(sb.toString());

        return pStats;
    }


    //STRINGS

    public String getYrStr() {
        return " Seasons: " + year;
    }

    public String[] getCoachHistory() {
        String[] hist = new String[history.size()];

        for(int i = history.size(); i > 0; --i) {
            hist[history.size() - i] = history.get(i-1);
        }


        return hist;
    }

    public String coachStatus() {
        String status = "Normal";
        if(team == null) return "";
        // A sitting head coach reads the same rule that decides whether he is bought out.
        if(team.getHeadCoach() == this) status = simulation.JobSecurity.of(team).label();
        else if(baselinePrestige > (team.getTeamPrestige() + 5)) status = "Hot Seat";
        else if(baselinePrestige + 7 < (team.getTeamPrestige())) status = "Secure";
        else if(baselinePrestige + 3 < (team.getTeamPrestige())) status = "Safe";
        else if (baselinePrestige > (team.getTeamPrestige() + 3)) status = "Unsafe";
        else status = "OK";

        if(team.getTeamDisciplineScore() < 35) status = "Losing Control";
        if(team.getTeamDisciplineScore() < 15) status = "Dysfunctional";
        return status;
    }

    public String getCoachStatus() {
        String status = "Normal";
        if(retired) status = "Retired";
        else if(team == null) status = "Unemployed";
        else status = "Active";

        return status;
    }

    public int getSeasonAwards() {
        int award = 0;
        if(wonConfHC) award = 2;
        if(wonTopHC) award = 4;

        return award;
    }

    public double getWinPCT() {
       double pct = 0;
       if(getWins()+ getLosses() > 0) {
           pct = 100*(double)(getWins())/(getWins()+getLosses());
       }
       return pct;
    }

    public String getSeasonGrade() {
        String grade = "";
        int x = getCoachScore();

        if (x > 140) {
            grade = "A";
        } else if (x > 100) {
            grade = "B";
        } else if (x > 60) {
            grade = "C";
        } else if (x > 40) {
            grade = "D";
        } else {
            grade = "F";
        }

        return grade;
    }



    public void assignSchemeArchetypes() {
        String[] offensiveTags = {
                Archetypes.QB_POCKET, Archetypes.QB_SCRAMBLER, Archetypes.QB_FIELD_GENERAL, Archetypes.QB_DUAL_THREAT,
                Archetypes.RB_SPEED, Archetypes.RB_POWER, Archetypes.RB_RECEIVING,
                Archetypes.WR_DEEP_THREAT, Archetypes.WR_ROUTE_RUNNER, Archetypes.WR_SLOT,
                Archetypes.TE_BLOCKING, Archetypes.TE_RECEIVING, Archetypes.TE_HYBRID,
                Archetypes.OL_RUN_BLOCKER, Archetypes.OL_PASS_PROTECTOR, Archetypes.OL_MAULER
        };
        String[] defensiveTags = {
                Archetypes.DL_RUN_STOPPER, Archetypes.DL_PASS_RUSHER, Archetypes.DL_NOSE,
                Archetypes.LB_RUN_STOPPER, Archetypes.LB_COVERAGE, Archetypes.LB_BLITZER,
                Archetypes.CB_SHUTDOWN, Archetypes.CB_SPEED, Archetypes.CB_PHYSICAL,
                Archetypes.S_BALL_HAWK, Archetypes.S_RUN_SUPPORT, Archetypes.S_HYBRID
        };

        String[] pool;
        if (position.equals("OC") || position.equals("HC")) {
            pool = offensiveTags;
        } else if (position.equals("DC")) {
            pool = defensiveTags;
        } else {
            schemeArchetypes = "";
            return;
        }

        int count = 2 + (int)(SimRandom.nextDouble() * 2);
        java.util.ArrayList<String> picks = new java.util.ArrayList<>(java.util.Arrays.asList(pool));
        SimRandom.shuffle(picks);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count && i < picks.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(picks.get(i));
        }
        schemeArchetypes = sb.toString();
    }

    public boolean hasSchemeFit(String archetypeTag) {
        if (schemeArchetypes == null || schemeArchetypes.isEmpty() || archetypeTag == null || archetypeTag.isEmpty()) {
            return false;
        }
        String[] tags = schemeArchetypes.split(",");
        for (String tag : tags) {
            if (tag.equals(archetypeTag)) return true;
        }
        return false;
    }

    //STATS

    public int getWins() {
        return stats[0];
    }

    public simulation.StaffRecord toRecord() {
        return new simulation.StaffRecord(
                position, name, age, year, ratOff, ratDef, ratTalent, ratDiscipline,
                offStrat, defStrat, contractYear, contractLength, baselinePrestige,
                retired, ratOvr, ratImprovement, user, coachSkillXp, coachSkillRanksBits,
                stats, awards, history != null ? new ArrayList<>(history) : new ArrayList<>(),
                schemeArchetypes != null ? schemeArchetypes : ""
        );
    }

    public void addCoachSkillXp(int amount) {
        if (amount > 0) {
            coachSkillXp += amount;
        }
    }

    public boolean tryPurchaseCoachSkillRank(int branch) {
        int cur = CoachSkills.getRank(coachSkillRanksBits, branch);
        int cost = CoachSkills.costForNextRank(cur);
        if (cur >= 3 || coachSkillXp < cost) {
            return false;
        }
        coachSkillXp -= cost;
        coachSkillRanksBits = CoachSkills.withRank(coachSkillRanksBits, branch, cur + 1);
        return true;
    }

    public int recruitingPitchBonus() {
        return CoachSkills.getRank(coachSkillRanksBits, CoachSkills.RECRUITING) * 2;
    }

    public int developmentBonusPoints() {
        return CoachSkills.getRank(coachSkillRanksBits, CoachSkills.DEVELOPMENT) * 2;
    }

    public int gamePrepBonus() {
        return CoachSkills.getRank(coachSkillRanksBits, CoachSkills.GAME_PREP);
    }

    public int disciplineCultureBonus() {
        return CoachSkills.getRank(coachSkillRanksBits, CoachSkills.DISCIPLINE_CULTURE);
    }

    /** Extra recruiting budget dollars during recruiting prep. */
    public int recruitingBudgetBonus() {
        return CoachSkills.getRank(coachSkillRanksBits, CoachSkills.RECRUITING) * 22;
    }

    /** Weekly booster stipend from NIL marketing skill. */
    public int nilMarketingWeeklyStipend() {
        return CoachSkills.getRank(coachSkillRanksBits, CoachSkills.NIL_MARKETING) * 85;
    }


    public void recordWins(int x) {
        stats[0] += x;
    }

    public int getLosses() {
        return stats[1];
    }

    public void recordLosses(int x) {
        stats[1] += x;
    }

    public int getConfWins() {
        return stats[2];
    }

    public void recordConfWins(int x) {
        stats[2] += x;
    }

    public int getConfLosses() {
        return stats[3];
    }

    public void recordConfLosses(int x) {
        stats[3] += x;
    }

    public int getBowlWins() {
        return stats[4];
    }

    public void recordBowlWins(int x) {
        stats[4] += x;
    }
    public int getBowlLosses() {
        return stats[5];
    }

    public void recordBowlLosses(int x) {
        stats[5] += x;
    }

    public int getNCWins() {
        return stats[6];
    }

    public void recordNCWins(int x) {
        stats[6] += x;
    }

    public int getNCLosses() {
        return stats[7];
    }

    public void recordNCLosses(int x) {
        stats[7] += x;
    }

    public int getCumulativePrestige() {
        return stats[8];
    }

    public void recordCumulativePrestige(int x) {
        stats[8] += x;
    }

    public int getCumulativeCoord() {
        return stats[9];
    }

    public void recordCumulativeCoord(int x) {
        stats[9] += x;
    }

    ///////////////////////////////////////////////////////////////////////////

    // AWARDS

    //Heismans
    public int getHeismans() {
        return awards[0];
    }

    public void recordHeismans(int x) {
        awards[0] = awards[0] + x;
    }

    //AllAmericans
    public int getAllAmericans() {
        return awards[1];
    }

    public void recordAllAmericans(int x) {
        awards[1] = awards[1] + x;
    }

    //AllConference
    public int getAllConference() {
        return awards[2];
    }

    public void recordAllConference(int x) {
        awards[2] = awards[2] + x;
    }

    //TopFreshman
    public int getTopFreshman() {
        return awards[3];
    }

    public void recordTopFreshman(int x) {
        awards[3] = awards[3] + x;
    }

    //AllFreshman
    public int getAllFreshman() {
        return awards[4];
    }

    public void recordAllFreshman(int x) {
        awards[4] = awards[4] + x;
    }

    //COTY
    public int getCOTY() {
        return awards[5];
    }

    public void recordCOTY(int x) {
        awards[5] = awards[5] + x;
    }

    //ConfCOTY
    public int getConfCOTY() {
        return awards[6];
    }

    public void recordConfCOTY(int x) {
        awards[6] = awards[6] + x;
    }


}
