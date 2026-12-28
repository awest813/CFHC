package simulation;


import staff.HeadCoach;
import staff.Staff;

public class TeamFinance {

    private final Team team;

    TeamFinance(Team team) {
        this.team = team;
    }

    public double getHomeGameRevenueMultiplier() {
        double m = 1.0 + team.NIL_HOME_REV_PER_TIER * team.nilCollectiveLevel;
        if (team.HC != null) {
            m += 0.01 * CoachSkills.getRank(team.HC.coachSkillRanksBits, CoachSkills.NIL_MARKETING);
        }
        return m;
    }

    public int getWeeklyCollectiveStipend() {
        int base = team.nilCollectiveLevel * team.NIL_WEEKLY_STIPEND_PER_TIER;
        if (team.HC != null) {
            base += team.HC.nilMarketingWeeklyStipend();
        }
        return base;
    }

    public void stabilizeDisciplineFromCoachSkills() {
        if (!team.userControlled || team.HC == null) {
            return;
        }
        int b = team.HC.disciplineCultureBonus();
        if (b > 0) {
            team.teamDisciplineScore = Math.min(100, team.teamDisciplineScore + b);
        }
    }

    private void refreshConfPrestige() {
        for (int i = 0; i < team.league.getConferences().size(); ++i) {
            team.league.getConferences().get(i).updateConfPrestige();
        }
    }

    private int applyConfBias(float level) {
        float confBias = team.confPrestige - team.league.getAverageConfPrestige();
        if (level < 4 && confBias < 0) level = 4;
        if (level > 6 && confBias < 0) level = 6;
        if (level < 7 && confBias > 0) level = 7;
        return Math.round(level);
    }

    public int getRecruitLevel() {
        refreshConfPrestige();
        float level = (team.league.getTeamList().size() - team.rankTeamPrestige) / (float)(team.league.getTeamList().size()/10.5);
        return applyConfBias(level);
    }

    public int getUserRecruitBudget() {
        refreshConfPrestige();
        float level = (team.league.getTeamList().size() - team.rankTeamPrestige) / (float)(team.league.getTeamList().size()/10);
        return (int) Math.round(applyConfBias(level) * 8.5);
    }

    public int getUserRecruitStars() {
        refreshConfPrestige();
        float level = (team.league.getTeamList().size() - team.rankTeamPrestige) / (float)(team.league.getTeamList().size()/10.5);
        return applyConfBias(level);
    }

    public int nudgeCpuFreshmanStarRating(int stars, int recruitChance) {
        if (recruitChance * SimRandom.nextDouble() > SimRandom.nextDouble() * 50) {
            stars += SimRandom.nextDouble() * (team.maxStarRating - stars);
        } else {
            stars -= SimRandom.nextDouble() * (stars);
        }
        return stars;
    }

    public int getMinCoachHireReq() {
        int req = (team.league.getTeamList().size() - team.rankTeamPrestige) / 2 + (int)Math.round(team.league.getTeamList().size()/3.6);
        if (req >= 87) req = 87;
        return req;
    }

    // ------------------------------------------------------------------
    // Coach money (derived — never persisted, so saves stay compatible)
    // ------------------------------------------------------------------

    /** Annual head-coach salary in $M, from program prestige and coach pedigree. */
    public double headCoachSalary() {
        return team.HC == null ? 0 : headCoachSalary(team.HC, team.HC.baselinePrestige);
    }

    /** What this school pays {@code coach} if he signs with the program at {@code signedAt} prestige. */
    double headCoachSalary(HeadCoach coach, int signedAt) {
        double salary = 0.8
                + team.teamPrestige * 0.055
                + Math.max(0, signedAt) * 0.10
                + (coach.ratOff + coach.ratDef) / 2.0 * 0.02;
        return Math.max(0.5, Math.min(12.0, salary));
    }

    /** Annual coordinator salary in $M. */
    public double coordinatorSalary(staff.Staff coord) {
        if (coord == null) {
            return 0;
        }
        double salary = 0.4
                + (coord.ratOff + coord.ratDef) / 2.0 * 0.012
                + Math.max(0, coord.baselinePrestige) * 0.05;
        return Math.max(0.2, Math.min(4.0, salary));
    }

    public static String salaryStr(double millions) {
        return "$" + String.format(java.util.Locale.ROOT, "%.1fM", millions);
    }

    /** Buyout owed when terminating a coach: half the salary times years remaining. */
    public double buyout(staff.Staff coach, double salary) {
        int yearsRemaining = Math.max(0, coach.contractLength - coach.contractYear);
        return Math.max(0.5, salary * 0.5 * yearsRemaining);
    }

    /** Athletic-budget units per $1M of salary. */
    private static final int BUDGET_PER_MILLION = 1000;

    /** What firing the head coach now would take out of the athletic budget. */
    int buyoutCharge(HeadCoach coach) {
        return team.league.isCareerMode() ? (int) (buyout(coach, headCoachSalary()) * BUDGET_PER_MILLION) : 0;
    }

    /**
     * Charges the firing buyout to the budget (career mode) and returns the news
     * sentence describing it. Empty string when money is off.
     */
    public String applyBuyout(staff.Staff coach, double salary) {
        if (!team.league.isCareerMode()) {
            return "";
        }
        double cost = buyout(coach, salary);
        team.setTeamBudget(team.getTeamBudget() - (int) (cost * BUDGET_PER_MILLION));
        return " The buyout is estimated at " + salaryStr(cost) + ".";
    }

    /**
     * Athletic-director approval (0-100): season prestige change, wins, and
     * program discipline. Drives the hot-seat copy and whether a struggling
     * coach earns a prove-it deal.
     */
    public int getAdApproval() {
        int prestigeDelta = team.teamPrestige - team.teamPrestigeStart;
        int games = team.getWins() + team.getLosses();
        double winPct = games > 0 ? team.getWins() / (double) games : 0.5;
        int disciplinePenalty = team.teamDisciplineScore < 60 ? (60 - team.teamDisciplineScore) / 3 : 0;
        int approval = 50 + 2 * prestigeDelta + Math.round((float) ((winPct - 0.5) * 40)) - disciplinePenalty;
        return Math.max(0, Math.min(100, approval));
    }

    /** The user's head coach can only lose the job when career movement is on. */
    private boolean userCanBeFired() {
        return !team.userControlled || team.league.isCareerMode();
    }

    public void coachContracts(int totalPDiff) {
        int max = 78;
        int min = 60;
        int retire = SimRandom.nextInt((max - min) + 1) + min;
        int age = team.HC.age;
        int wins = team.HC.getWins();
        int losses = team.HC.getLosses();

        //RETIREMENT
        if (team.HC.age > retire && !team.userControlled) {
            team.retired = true;
            team.HC.retired = true;
            if(team.HC.getCumulativePrestige() >= 25) team.teamPrestige = (int)(team.teamPrestige*team.knockdownRet);
            else team.teamPrestige = (int)(team.teamPrestige*team.knockdownFired);
            team.league.addCoachFreeAgent(new HeadCoach(team.HC, team));
            String oldCoach = team.HC.name;
            team.fired = true;
            // The retirement knockdown above is the prestige hit; newCoachTeamChanges()
            // used to apply the firing one on top of it.
            team.resetDisciplineForNewCoach();
            team.league.addNewsStory(team.league.currentWeek + 1,team.name + " Coaching Retirement>" + oldCoach + " has announced his retirement at the age of " + age +
                    ". His former team, " + team.name + " has not announced a new successor to replace the retired coach. Head Coach " + oldCoach + " had a career record of " + wins + "-" + losses + ".");
            team.league.addNewsHeadline(team.name + " coach " + oldCoach + " has announced his retirement at age " + age + ".");
            team.HC = null;
        }

        if (!team.retired) {
            if (!team.userControlled && ((team.teamPrestige > (team.HC.baselinePrestige + 9) && team.rankTeamPrestige > (int) (team.league.countTeam * 0.35) && team.HC.age < 50) || (team.teamPrestige > (team.HC.baselinePrestige + 12) && team.confPrestige < team.league.confAvg && team.rankTeamPrestige < (int) (team.league.countTeam * 0.20) && team.HC.age < 48))) {
                team.league.addNewsStory(team.league.currentWeek + 1,"Head Coach Rumor Mill>After another successful season at " + team.name + ", " + age + " year old head coach " + team.HC.name + " has moved to the top of" +
                        " many schools' lists for a head coaching vacancy. He has a career record of " + wins + "-" + losses + ".");
                team.league.addNewsHeadline(team.name + " " + team.HC.position + " " + team.HC.name + " rumored for a bigger program?");
                if (SimRandom.nextDouble() > 0.50) {
                    team.league.coachStarList.add(team.HC);
                }
            }
            CoachReview.Verdict verdict = CoachReview.of(team, totalPDiff);
            if (CoachReview.isDue(team, verdict)) {
                CoachReview.Outcome outcome = verdict.outcome();
                // Without career movement the user's coach is never let go; he gets the prove-it deal instead.
                if (outcome == CoachReview.Outcome.DISMISS && !userCanBeFired()) outcome = CoachReview.Outcome.PROVE_IT;
                switch (outcome) {
                    case EXTEND -> extend(verdict.years());
                    case PROVE_IT -> extend(CoachReview.PROVE_IT_YEARS);
                    case DISMISS -> dismiss("Head Coach Firing at ", " after " + AwardText.article(team.getWins()) + " " + team.getWins() + "-" + team.getLosses()
                            + " season. His contract was up, and the program had slipped since he signed it.");
                }
            } else if (userCanBeFired() && JobSecurity.warrantsBuyout(team, totalPDiff)) {
                int yearsLeft = team.HC.contractLength - team.HC.contractYear;
                dismiss("Head Coach Bought Out at ", ", with " + yearsLeft + (yearsLeft == 1 ? " year" : " years")
                        + " left on his contract. The school decided it could not wait as the program slid under his watch.");
            }
        }
    }

    /** A new contract, with the news for the ones worth a story. What he is measured by moves part of the way up. */
    private void extend(int years) {
        HeadCoach hc = team.HC;
        hc.contractLength = years;
        hc.contractYear = 0;
        team.newContract = true;
        int week = team.league.currentWeek + 1;
        if (years == CoachReview.PROVE_IT_YEARS) {
            team.league.addNewsStory(week, "2-Year Prove-It Contract Given by " + team.name + ">" + team.name + " has given an additional 2-year contract to " + hc.name
                    + " despite a disappointing tenure. He has a career record of " + hc.getWins() + "-" + hc.getLosses() + ", and the school wants to see more.");
            return; // measured by the same mark as before
        }
        hc.baselinePrestige = Math.max(hc.baselinePrestige, (hc.baselinePrestige + 2 * team.teamPrestige) / 3);
        if (years >= 5) {
            team.league.addNewsStory(week, (years >= 7 ? "Long-Term Extension!>" : "New 5-Year Contract Awarded!>") + team.name + " has extended their head coach, " + hc.name
                    + " for " + years + " additional seasons for his successful tenure at the university.");
            team.league.addNewsHeadline(team.name + " has extended their head coach, " + hc.name + " for " + years + " additional seasons");
        }
    }

    /** Lets the head coach go. The user stays on the books until he picks another school. */
    private void dismiss(String headline, String why) {
        HeadCoach hc = team.HC;
        String buyout = applyBuyout(hc, headCoachSalary());
        String record = hc.year > 1 ? " He has a career record of " + hc.getWins() + "-" + hc.getLosses() + "." : "";
        team.fired = true;
        team.league.addNewsStory(team.league.currentWeek + 1, headline + team.name + ">" + team.strRankTeamRecord() + " has fired their head coach, " + hc.name
                + why + record + " The team is now searching for a new head coach." + buyout);
        team.league.addNewsHeadline(team.name + " has fired Head Coach " + hc.name + ".");
        team.newCoachTeamChanges();
        if (!team.userControlled) {
            team.league.addCoach(new HeadCoach(hc, team));
            team.HC = null;
        }
    }

    public void coordinatorContracts(Staff coord) {
        final String pos = coord.position;
        int cpres = coord.baselinePrestige;
        int max = 78;
        int min = 60;
        int retire = SimRandom.nextInt((max - min) + 1) + min;
        int age = coord.age;

        //RETIREMENT
        if (coord.age > retire) {
            coord.retired = true;
            if(coord.getWins() > 0) team.league.addCoachFreeAgent(new HeadCoach(coord, team));
            String oldCoach = coord.name;
            team.league.addNewsStory(team.league.currentWeek + 1,team.name + " Coordinator Retirement>" + coord.position + " " + oldCoach + " has announced his retirement at the age of " + age +
                    ". His former team, " + team.name + " has not announced a new successor to replace the retired coordinator.");
            team.league.addNewsHeadline(team.name + " " + coord.position + " " + oldCoach + " has announced his retirement at age " + age + ".");
            if(pos.equals("OC")) team.OC = null;
            if(pos.equals("DC")) team.DC = null;
        } else if (!coord.retired) {
            int[] ovr = {1,1,1,1};
            // Graded before the contract review below (which resets baselinePrestige).
            boolean risingStar = coord.getStaffOverall(ovr) >= 75 || coord.baselinePrestige >= 5 || coord.baselinePrestige >= 2 && coord.getCumulativeCoord() >= 10;

            if(team.userControlled) {
                //SKIP TO DIALOG

            } else {
                //New Contracts or Firing
                if (coord.contractYear >= coord.contractLength || (coord.contractYear + 1 == coord.contractLength && SimRandom.nextDouble() < 0.38) || (coord.contractYear + 2 == coord.contractLength && SimRandom.nextDouble() < 0.23)) {
                    if (cpres > 5) {
                        coord.contractLength = 4;
                        coord.contractYear = 0;
                        coord.baselinePrestige = 0;
                    } else if (cpres > 3) {
                        coord.contractLength = 3;
                        coord.contractYear = 0;
                        coord.baselinePrestige = 0;
                    } else if ((cpres < -2 && team.rankTeamPollScore > 15) || (team.rankTeamPollScore > 25 && cpres < -1)) {
                        // Checked before the generic cpres < 0 coin flip, which used to catch
                        // every negative case first and made this branch unreachable.
                        team.league.addNewsStory(team.league.currentWeek + 1,"Coordinator Firing at " + team.name + ">" + team.strRankTeamRecord() + " has fired their " + coord.position + ", " + coord.name +
                                " after a disappointing tenure.");
                        team.league.addNewsHeadline(team.name + " has fired " + coord.position + " " + coord.name + ".");
                        team.league.addCoach(new HeadCoach(coord, team));
                        if(pos.equals("OC")) team.OC = null;
                        else if(pos.equals("DC")) team.DC = null;

                    } else if (cpres < 0) {
                        if (SimRandom.nextDouble() > 0.50) {
                            coord.contractLength = 1;
                            coord.contractYear = 0;
                            coord.baselinePrestige = 0;
                        } else {
                            team.league.addNewsStory(team.league.currentWeek + 1,"Coordinator Firing at " + team.name + ">" + team.strRankTeamRecord() + " has fired their " + coord.position + ", " + coord.name +
                                    " after a disappointing tenure.");
                            team.league.addNewsHeadline(team.name + " has fired " + coord.position + " " + coord.name + ".");
                            team.league.addCoach(new HeadCoach(coord, team));
                            if(pos.equals("OC")) team.OC = null;
                            else if(pos.equals("DC")) team.DC = null;
                        }
                    } else {
                        coord.contractLength = 2;
                        coord.contractYear = 0;
                        coord.baselinePrestige = 0;
                    }
                }
            }

            // Only a coordinator still on staff can be a rising star: one fired above
            // is already in the fired pool, and listing him too put him on two staffs.
            boolean stillOnStaff = pos.equals("OC") ? team.OC == coord : team.DC == coord;
            if (risingStar && stillOnStaff && SimRandom.nextDouble() > 0.50) {
                team.league.coachStarList.add(coord);
                if(coord.getStaffOverall(ovr) >= 80) {
                    team.league.addNewsStory(team.league.currentWeek + 1,"Coordinator Advancement Rumor>After another successful season at " + team.name + ", " + age + " year " + coord.position + " " + coord.name + " has sparked interest at many of the schools looking for a replacement at Head Coach. He has a career record of " + team.wins + "-" + team.losses + ". ");
                    team.league.addNewsHeadline(team.name + " " + coord.position + " " + coord.name + " heading for a possible HC job?");
                }
            }
        }

    }
}
