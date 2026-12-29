package simulation;

import java.util.ArrayList;
import java.util.Collections;

import comparator.CompTeamPoll;

/**
 * Manages bowl game scheduling, playoff expansion, and bowl game execution.
 * Decoupled from League via the League reference passed at construction.
 */
public class BowlManager {

    private final League league;

    BowlManager(League league) {
        this.league = league;
    }

    /**
     * Picks the playoff field from the qualified pool without touching league state: automatic bids first,
     * then the best of the rest by poll, then (if the qualified pool is short) the best remaining teams;
     * seeded by poll.
     */
    ArrayList<Team> selectExpPlayoffField(ArrayList<Team> qualifiedTeams) {
        int size = league.playoffFormat.teams;
        ArrayList<Team> field = new ArrayList<>(getExpandedPlayoffAutoBids(qualifiedTeams));
        for (Team qualifiedTeam : qualifiedTeams) {
            if (field.size() >= size) break;
            if (!field.contains(qualifiedTeam)) field.add(qualifiedTeam);
        }
        if (field.size() < size) {
            ArrayList<Team> byPoll = new ArrayList<>(league.teamList);
            Collections.sort(byPoll, new CompTeamPoll());
            for (Team team : byPoll) {
                if (field.size() >= size) break;
                // Bowl-banned teams are not eligible for the postseason at all.
                if (!field.contains(team) && !team.isBowlBan()) field.add(team);
            }
        }
        Collections.sort(field, new CompTeamPoll());
        return field;
    }

    /**
     * Selection: sets the field, publishes it, and schedules the bowls for everyone else. Must only run
     * from the real postseason schedule path; previews use {@link #selectExpPlayoffField}.
     */
    private void selectTeams() {
        ArrayList<Team> qualifiedTeams = getQualifiedTeams();
        ArrayList<Team> field = selectExpPlayoffField(qualifiedTeams);
        league.playoffTeams.clear();
        league.playoffTeams.addAll(field);

        StringBuilder story = new StringBuilder("Playoff Teams Announced!>These ").append(field.size())
                .append(" teams will play for the national title. The top ").append(league.playoffFormat.byes)
                .append(" skip the first round.\n\n");
        for (int i = 0; i < field.size(); i++) {
            story.append(i + 1).append(". ").append(field.get(i).getStrAbbrWL()).append("\n");
        }
        league.newsStories.get(league.currentWeek + 1).add(story.toString());

        qualifiedTeams.removeAll(field);
        if (!league.hasScheduledBowls) bowlScheduleLogic(qualifiedTeams);
    }

    /** Twelve teams: the five best conference champions. Twenty-four: see {@link #majorConferenceBids}. */
    public ArrayList<Team> getExpandedPlayoffAutoBids(ArrayList<Team> qualifiedTeams) {
        if (league.playoffFormat == PlayoffFormat.TWENTY_FOUR) return majorConferenceBids(qualifiedTeams);
        ArrayList<Team> conferenceLeaders = new ArrayList<>();
        for (Conference c : league.conferences) {
            if (c.confName.equals("Independent") || c.confName.equals("FCS Division") || c.confTeams.isEmpty()) {
                continue;
            }
            Team leader = championOrLeader(c);
            if (qualifiedTeams.contains(leader)) conferenceLeaders.add(leader);
        }
        Collections.sort(conferenceLeaders, new CompTeamPoll());
        return new ArrayList<>(conferenceLeaders.subList(0, Math.min(AUTO_BIDS, conferenceLeaders.size())));
    }

    /**
     * The 24-team format: a place for each of the four major conference champions, wherever they rank, and
     * one for the highest-ranked team of the other conferences, champion or not.
     */
    private ArrayList<Team> majorConferenceBids(ArrayList<Team> qualifiedTeams) {
        ArrayList<Team> bids = new ArrayList<>();
        ArrayList<Conference> majors = majorConferences();
        Team best = null;
        for (Conference c : titleConferences()) {
            if (majors.contains(c)) {
                Team champion = championOrLeader(c);
                if (champion != null) bids.add(champion);
                continue;
            }
            for (Team t : c.confTeams) {
                if (qualifiedTeams.contains(t) && (best == null || new CompTeamPoll().compare(t, best) < 0)) best = t;
            }
        }
        if (best != null) bids.add(best);
        return bids;
    }

    /** The four conferences with the most prestigious members: in a new league the ACC, Big Ten, Big 12 and SEC. */
    ArrayList<Conference> majorConferences() {
        ArrayList<Conference> all = titleConferences();
        all.sort((x, y) -> Double.compare(avgConfPrestige(y), avgConfPrestige(x)));
        return new ArrayList<>(all.subList(0, Math.min(4, all.size())));
    }

    private ArrayList<Conference> titleConferences() {
        ArrayList<Conference> out = new ArrayList<>();
        for (Conference c : league.conferences) if (c.hasTitleRace()) out.add(c);
        return out;
    }

    /**
     * The actual champion ("CC") once the title is settled, otherwise the leader by conference wins. The
     * field is built in the same pass that settles the titles, so this goes by the mark, not by the week.
     */
    private static Team championOrLeader(Conference c) {
        for (Team t : c.confTeams) if ("CC".equals(t.getConfChampion())) return t;
        ArrayList<Team> standings = c.titleStandings();
        return standings.isEmpty() ? null : standings.get(0);
    }

    /** The 12- and 24-team formats both hold five places for conferences. */
    static final int AUTO_BIDS = 5;

    /** Bowls are played in three tiers: top 6 (New Year's Six style), next 10, then the rest. */
    static final int TIER1_CUTOFF = 6;
    static final int TIER2_CUTOFF = 16;

    public void scheduleExpPlayoff() {
        league.playoffWeek = 0;
        selectTeams();
        PlayoffFormat format = league.playoffFormat;
        PlayoffFormat.Round first = format.rounds.get(0);
        for (int i = 0; i < first.to(); i++) {
            int host = format.firstRoundHost(i);
            announce(first, i, league.playoffTeams.get(host), league.playoffTeams.get(format.visitorOf(host)));
        }
        for (int i = 0; i < league.teamList.size(); i++)
            league.queuePostseasonRest(league.teamList.get(i), 1);
    }

    /** Sets up the round after {@code played}, or the title game after the semifinals. */
    private void scheduleRoundAfter(PlayoffFormat.Round played) {
        PlayoffFormat format = league.playoffFormat;
        int next = format.rounds.indexOf(played) + 1;
        if (next == format.rounds.size()) {
            scheduleTitleGame(getWinner(league.cfpGames[played.from()]), getWinner(league.cfpGames[played.from() + 1]));
            return;
        }
        PlayoffFormat.Round round = format.rounds.get(next);
        for (int slot = round.from(); slot < round.to(); slot++) {
            int i = slot - round.from();
            if (next == 1) {
                announce(round, slot, league.playoffTeams.get(format.byeSeeds()[i]), getWinner(league.cfpGames[i]));
            } else {
                announce(round, slot, getWinner(league.cfpGames[played.from() + 2 * i]),
                        getWinner(league.cfpGames[played.from() + 2 * i + 1]));
            }
        }
    }

    private void announce(PlayoffFormat.Round round, int slot, Team home, Team away) {
        Game g = new Game(home, away, round.gameName());
        league.cfpGames[slot] = g;
        home.addGameToSchedule(g);
        away.addGameToSchedule(g);
        String teams = "#" + away.getRankTeamPollScore() + " " + away.getStrAbbrWL();
        String host = "#" + home.getRankTeamPollScore() + " " + home.getStrAbbrWL();
        String where = " in the " + league.getYear() + " College Football Playoff "
                + round.title().toLowerCase(java.util.Locale.ROOT) + "!";
        String story;
        switch (round.gameName()) {
            case "Quarterfinal":
                story = "Quarterfinal Match-up Announced!>" + teams + " will take on " + host + where;
                break;
            case "Semifinal":
                story = "Semifinal Match-up Announced!>" + teams + " and " + host + " will play each other" + where;
                break;
            default:
                story = "Upcoming " + round.gameName() + " Playoff Game!>" + teams + " will battle with " + host + where;
                break;
        }
        league.newsStories.get(league.currentWeek + 1).add(story);
        postMatchup(SeasonFlowOrder.bowlWeek1(league.regSeasonWeeks) + round.offset(), g);
    }

    /** Lists a game to come on the scoreboard page of the week it is played. */
    private void postMatchup(int week, Game g) {
        league.weeklyScores.get(week + 1).add(g.gameName + ">" + g.awayTeam.strRankTeamRecord() + "\n"
                + g.homeTeam.strRankTeamRecord());
    }

    private void scheduleTitleGame(Team titleTeamA, Team titleTeamB) {
        league.ncg = new Game(titleTeamA, titleTeamB, "Championship");
        titleTeamA.addGameToSchedule(league.ncg);
        titleTeamB.addGameToSchedule(league.ncg);
        league.newsStories.get(league.currentWeek + 1).add("The Upcoming National Title Game!>"
                + titleTeamA.getStrAbbrWL() + " and " + titleTeamB.getStrAbbrWL()
                + " are the last two teams left in the " + league.getYear()
                + " College Football Playoffs. These teams will compete next weekend for the National Title!");
        postMatchup(SeasonFlowOrder.nationalChampionshipWeek(league.regSeasonWeeks), league.ncg);
        league.newsHeadlines.add(titleTeamA.getStrAbbrWL() + " and " + titleTeamB.getStrAbbrWL()
                + " to meet in the " + league.getYear() + " Championship.");
    }

    /** Plays the bowls and the playoff round of the current week, and sets up the round after it. */
    void playPostseasonWeek() {
        int week = league.currentWeek;
        int r = league.regSeasonWeeks;
        if (week == SeasonFlowOrder.bowlWeek1(r)) playBowlWeek1();
        else if (week == SeasonFlowOrder.bowlWeek2(r)) playBowlWeek2();
        else if (week == SeasonFlowOrder.bowlWeek3(r)) playBowlWeek3();
        PlayoffFormat.Round round = league.playoffFormat.roundAt(week, r);
        if (round == null) return;
        league.playoffWeek = league.playoffFormat.rounds.indexOf(round) + 1;
        for (int i = round.from(); i < round.to(); i++) playPlayoff(round, league.cfpGames[i]);
        scheduleRoundAfter(round);
    }

    /**
     * What a top seed waits for while the first round is played: "No. 1 seed. You rest this week, then host the
     * winner of Miami v Notre Dame." Null for everyone else, and once his first game is set.
     */
    String byeNote(Team team) {
        PlayoffFormat format = league.playoffFormat;
        int seed = league.playoffTeams.indexOf(team);
        if (seed < 0 || seed >= format.byes || league.cfpGames[0] == null || league.cfpGames[0].hasPlayed) return null;
        int slot = 0;
        while (format.byeSeeds()[slot] != seed) slot++;
        Game feeder = league.cfpGames[slot];
        return "No. " + (seed + 1) + " seed. You rest this week, then " + (format == PlayoffFormat.TWENTY_FOUR ? "host" : "play")
                + " the winner of " + feeder.awayTeam.getName() + " v " + feeder.homeTeam.getName() + ".";
    }

    /** A top seed whose first game is still to come: resting must not cost it its place in the poll. */
    boolean isRestingSeed(Team team) {
        PlayoffFormat format = league.playoffFormat;
        if (format.byes == 0 || league.cfpGames[0] == null || !league.cfpGames[0].hasPlayed) return false;
        int seed = league.playoffTeams.indexOf(team);
        return seed >= 0 && seed < format.byes && team.sweet16.isEmpty() && team.qtFinalWL.isEmpty()
                && team.semiFinalWL.isEmpty() && team.natChampWL.isEmpty();
    }

    public Team getWinner(Game game) {
        return game.homeScore > game.awayScore ? game.homeTeam : game.awayTeam;
    }

    private void playPlayoff(PlayoffFormat.Round round, Game g) {
        g.playGame();
        Team won = getWinner(g);
        Team lost = won == g.homeTeam ? g.awayTeam : g.homeTeam;
        String next;
        switch (round.gameName()) {
            case "First Round":
                won.setSweet16("FRW");
                lost.setSweet16("FRL");
                next = " wins first-round playoff game!";
                break;
            case "Second Round":
                won.setSweet16("SRW");
                lost.setSweet16("SRL");
                next = " advances to the quarterfinals!";
                break;
            case "Quarterfinal":
                won.setSweet16("");
                lost.setSweet16("");
                won.setQtFinalWL("QTW");
                lost.setQtFinalWL("QTL");
                next = " advances to the semifinals!";
                break;
            default:
                won.setQtFinalWL("");
                lost.setQtFinalWL("");
                won.setSemiFinalWL("SFW");
                lost.setSemiFinalWL("SFL");
                next = " reaches the national title game!";
                break;
        }
        won.incrementTotalBowls();
        lost.incrementTotalBowlLosses();
        won.getHeadCoach().recordBowlWins(1);
        lost.getHeadCoach().recordBowlLosses(1);
        league.newsStories.get(league.currentWeek + 1).add(won.getName() + " wins the " + g.gameName + "!>"
                + won.strRep() + " defeats " + lost.strRep() + " in the " + g.gameName + ", winning "
                + Math.max(g.homeScore, g.awayScore) + " to " + Math.min(g.homeScore, g.awayScore) + ".");
        league.newsHeadlines.add(won.getName() + next);
    }

    /**
     * The bowl-eligible teams in this week's poll order, without re-ranking the
     * league: the projection screens read. {@link #getQualifiedTeams()} re-ranks
     * and re-sorts the league's own team list (right for scheduling the real
     * postseason, but opening Playoff Watch used to do it too, mid-season).
     */
    ArrayList<Team> qualifiedTeamsByCurrentPoll() {
        ArrayList<Team> bowlTeams = new ArrayList<>();
        ArrayList<Team> byPoll = new ArrayList<>(league.teamList);
        Collections.sort(byPoll, new CompTeamPoll());
        for (Team t : byPoll) {
            if (!t.isBowlBan() && t.getWins() >= 6) bowlTeams.add(t);
        }
        return bowlTeams;
    }

    public ArrayList<Team> getQualifiedTeams() {
        ArrayList<Team> bowlTeams = new ArrayList<>();
        league.setTeamRanks();
        Collections.sort(league.teamList, new CompTeamPoll());

        for (int i = 0; i < league.teamList.size(); ++i) {
            if (!league.teamList.get(i).isBowlBan() && league.teamList.get(i).getWins() >= 6)
                bowlTeams.add(league.teamList.get(i));
        }

        Collections.sort(bowlTeams, new CompTeamPoll());
        return bowlTeams;
    }

    public void scheduleNormalCFP() {
        ArrayList<Team> bowlTeams = getQualifiedTeams();

        league.semiG14 = new Game(bowlTeams.get(0), bowlTeams.get(3), "Semis, 1v4");
        bowlTeams.get(0).addGameToSchedule(league.semiG14);
        bowlTeams.get(3).addGameToSchedule(league.semiG14);

        league.semiG23 = new Game(bowlTeams.get(1), bowlTeams.get(2), "Semis, 2v3");
        bowlTeams.get(1).addGameToSchedule(league.semiG23);
        bowlTeams.get(2).addGameToSchedule(league.semiG23);

        league.newsStories.get(league.currentWeek + 1).add("Playoff Teams Announced!>"
                + "#" + bowlTeams.get(0).getRankTeamPollScore() + " " + bowlTeams.get(0).getStrAbbrWL()
                + " will play #" + bowlTeams.get(3).getRankTeamPollScore() + " " + bowlTeams.get(3).getStrAbbrWL()
                + ", while " + "#" + bowlTeams.get(1).getRankTeamPollScore() + " " + bowlTeams.get(1).getStrAbbrWL()
                + " will play #" + bowlTeams.get(2).getRankTeamPollScore() + " " + bowlTeams.get(2).getStrAbbrWL()
                + " in next week's College Football Playoff semifinals. The winners will compete for this year's National Title!");

        league.weeklyScores.get(SeasonFlowOrder.bowlWeek3(league.regSeasonWeeks) + 1).add(league.semiG14.gameName + ">"
                + league.semiG14.awayTeam.strRankTeamRecord() + "\n" + league.semiG14.homeTeam.strRankTeamRecord());
        league.weeklyScores.get(SeasonFlowOrder.bowlWeek3(league.regSeasonWeeks) + 1).add(league.semiG23.gameName + ">"
                + league.semiG23.awayTeam.strRankTeamRecord() + "\n" + league.semiG23.homeTeam.strRankTeamRecord());

        for (int i = 0; i < 4; i++)
            league.queuePostseasonRest(bowlTeams.get(i), 3);

        bowlTeams.remove(league.semiG23.awayTeam);
        bowlTeams.remove(league.semiG23.homeTeam);
        bowlTeams.remove(league.semiG14.awayTeam);
        bowlTeams.remove(league.semiG14.homeTeam);
        bowlScheduleLogic(bowlTeams);
    }

    public void bowlScheduleLogic(ArrayList<Team> bowlTeams) {
        // Idempotence: bowls are scheduled exactly once per postseason.
        if (league.hasScheduledBowls) return;

        // Marquee bowls honor conference tie-ins before the at-large snake fill.
        int g = scheduleConferenceTieInBowls(bowlTeams);

        int bowlCount = (bowlTeams.size()) / 2;
        if (bowlCount > league.bowlNames.length - g) bowlCount = league.bowlNames.length - g;

        int r = 1;
        int t = 0;

        while (bowlCount / 4 >= r) {
            for (int i = t; i < t + 4; i++) {
                league.bowlGames[g] = new Game(bowlTeams.get(i), bowlTeams.get(i + 4), league.bowlNames[g]);
                bowlTeams.get(i).addGameToSchedule(league.bowlGames[g]);
                bowlTeams.get(i + 4).addGameToSchedule(league.bowlGames[g]);
                league.newsStories.get(league.currentWeek + 1).add(league.bowlGames[g].gameName + " Announced!>#"
                        + bowlTeams.get(i).getRankTeamPollScore() + " " + bowlTeams.get(i).getStrAbbrWL()
                        + " will compete with #" + bowlTeams.get(i + 4).getRankTeamPollScore() + " "
                        + bowlTeams.get(i + 4).getStrAbbrWL() + " in the " + league.getYear() + " "
                        + league.bowlGames[g].gameName + "!");
                if (g < TIER1_CUTOFF)
                    league.weeklyScores.get(SeasonFlowOrder.bowlWeek3(league.regSeasonWeeks) + 1).add(league.bowlGames[g].gameName + ">"
                            + league.bowlGames[g].awayTeam.strRankTeamRecord() + "\n"
                            + league.bowlGames[g].homeTeam.strRankTeamRecord());
                else if (g < TIER2_CUTOFF)
                    league.weeklyScores.get(SeasonFlowOrder.bowlWeek2(league.regSeasonWeeks) + 1).add(league.bowlGames[g].gameName + ">"
                            + league.bowlGames[g].awayTeam.strRankTeamRecord() + "\n"
                            + league.bowlGames[g].homeTeam.strRankTeamRecord());
                else
                    league.weeklyScores.get(SeasonFlowOrder.bowlWeek1(league.regSeasonWeeks) + 1).add(league.bowlGames[g].gameName + ">"
                            + league.bowlGames[g].awayTeam.strRankTeamRecord() + "\n"
                            + league.bowlGames[g].homeTeam.strRankTeamRecord());
                g++;
            }
            t += 8;
            r++;
        }

        league.hasScheduledBowls = true;

        int tmCount = bowlTeams.size();
        if (tmCount > 32) {
            for (int i = 0; i < 12; i++) league.queuePostseasonRest(bowlTeams.get(i), 3);
            for (int i = 12; i < 32; i++) league.queuePostseasonRest(bowlTeams.get(i), 2);
            for (int i = 32; i < bowlTeams.size(); i++) league.queuePostseasonRest(bowlTeams.get(i), 1);
        } else if (tmCount > 12) {
            for (int i = 0; i < 12; i++) league.queuePostseasonRest(bowlTeams.get(i), 3);
            for (int i = 12; i < tmCount; i++) league.queuePostseasonRest(bowlTeams.get(i), 2);
        } else {
            for (int i = 0; i < tmCount; i++) league.queuePostseasonRest(bowlTeams.get(i), 3);
        }
    }

    /** Average team prestige of a conference — the tie-in seeding order. */
    private static double avgConfPrestige(Conference c) {
        if (c.confTeams.isEmpty()) return 0;
        long sum = 0;
        for (Team t : c.confTeams) sum += t.getTeamPrestige();
        return (double) sum / c.confTeams.size();
    }

    /**
     * Best bowl-eligible team from the given conference still in the pool:
     * the conference champion when present, otherwise its top-ranked member.
     */
    private static Team pickTieInTeam(Conference conf, ArrayList<Team> pool) {
        Team champion = null;
        for (Team t : pool) {
            if (t.getConference().equals(conf.confName)) {
                if (champion == null) champion = t;
                if ("CC".equals(t.getConfChampion())) return t;
            }
        }
        return champion;
    }

    /**
     * Conference tie-ins for the marquee (first-tier) bowls: the highest-prestige
     * conferences are paired off, each sending its champion (or best eligible
     * member) to that bowl. Returns how many tie-in slots were filled; paired
     * teams leave the at-large pool. The remaining slots go to the snake fill.
     */
    private int scheduleConferenceTieInBowls(ArrayList<Team> pool) {
        ArrayList<Conference> confs = new ArrayList<>();
        for (Conference c : league.conferences) {
            if (!c.confName.contains("FCS") && !c.confTeams.isEmpty()) confs.add(c);
        }
        confs.sort((x, y) -> Double.compare(avgConfPrestige(y), avgConfPrestige(x)));

        int g = 0;
        for (int i = 0; i + 1 < confs.size() && g < TIER1_CUTOFF; i += 2) {
            Team teamA = pickTieInTeam(confs.get(i), pool);
            Team teamB = pickTieInTeam(confs.get(i + 1), pool);
            if (teamA == null || teamB == null || teamA == teamB) continue;

            Game tie = teamA.getRankTeamPollScore() <= teamB.getRankTeamPollScore()
                    ? new Game(teamA, teamB, league.bowlNames[g])
                    : new Game(teamB, teamA, league.bowlNames[g]);
            tie.homeTeam.addGameToSchedule(tie);
            tie.awayTeam.addGameToSchedule(tie);
            league.bowlGames[g] = tie;

            league.newsStories.get(league.currentWeek + 1).add(league.bowlGames[g].gameName + " Announced!>#"
                    + teamA.getRankTeamPollScore() + " " + teamA.getStrAbbrWL()
                    + " will compete with #" + teamB.getRankTeamPollScore() + " "
                    + teamB.getStrAbbrWL() + " in the " + league.getYear() + " "
                    + league.bowlGames[g].gameName + "!");
            league.newsStories.get(league.currentWeek + 1).add("Bowl Bids>" + teamA.getName() + " and "
                    + teamB.getName() + " accepted their bids to the " + league.bowlNames[g]
                    + " — a showcase pairing of the " + confs.get(i).confName + " and "
                    + confs.get(i + 1).confName + ".");
            league.weeklyScores.get(SeasonFlowOrder.bowlWeek3(league.regSeasonWeeks) + 1).add(league.bowlGames[g].gameName + ">"
                    + league.bowlGames[g].awayTeam.strRankTeamRecord() + "\n"
                    + league.bowlGames[g].homeTeam.strRankTeamRecord());
            newsHeadlinesBid(tie);

            pool.remove(teamA);
            pool.remove(teamB);
            league.queuePostseasonRest(teamA, 3);
            league.queuePostseasonRest(teamB, 3);
            g++;
        }
        return g;
    }

    private void newsHeadlinesBid(Game tie) {
        league.newsHeadlines.add(tie.awayTeam.getName() + " and " + tie.homeTeam.getName()
                + " accept bids to the " + tie.gameName + ".");
    }

    public void playBowlWeek1() {
        for (int g = TIER2_CUTOFF; g < league.bowlGames.length; g++)
            if (league.bowlGames[g] != null) playBowl(league.bowlGames[g]);
    }

    public void playBowlWeek2() {
        int end = Math.min(TIER2_CUTOFF, league.bowlGames.length);
        for (int g = TIER1_CUTOFF; g < end; g++)
            if (league.bowlGames[g] != null) playBowl(league.bowlGames[g]);
    }

    public void playBowlWeek3() {
        int end = Math.min(TIER1_CUTOFF, league.bowlGames.length);
        for (int g = 0; g < end; g++)
            if (league.bowlGames[g] != null) playBowl(league.bowlGames[g]);

        if (league.playoffFormat == PlayoffFormat.FOUR) {
            league.semiG14.playGame();
            league.semiG23.playGame();
            Team semi14winner, semi23winner;

            if (league.semiG14.homeScore > league.semiG14.awayScore) {
                league.semiG14.homeTeam.setSemiFinalWL("SFW");
                league.semiG14.awayTeam.setSemiFinalWL("SFL");
                league.semiG14.awayTeam.incrementTotalBowlLosses();
                league.semiG14.homeTeam.incrementTotalBowls();
                league.semiG14.homeTeam.getHeadCoach().recordBowlWins(1);
                league.semiG14.awayTeam.getHeadCoach().recordBowlLosses(1);
                semi14winner = league.semiG14.homeTeam;
                league.newsStories.get(league.currentWeek + 1).add(
                        league.semiG14.homeTeam.getName() + " wins the " + league.semiG14.gameName + "!>"
                                + league.semiG14.homeTeam.strRep() + " defeats " + league.semiG14.awayTeam.strRep()
                                + " in the semifinals, winning " + league.semiG14.homeScore + " to "
                                + league.semiG14.awayScore + ". " + league.semiG14.homeTeam.getName()
                                + " advances to the National Championship!");
                league.newsHeadlines.add(league.semiG14.homeTeam.strRep() + " defeats "
                        + league.semiG14.awayTeam.strRep() + " in the semifinals, winning "
                        + league.semiG14.homeScore + " to " + league.semiG14.awayScore + ". "
                        + league.semiG14.homeTeam.getName() + " advances to the National Championship!");
            } else {
                league.semiG14.homeTeam.setSemiFinalWL("SFL");
                league.semiG14.awayTeam.setSemiFinalWL("SFW");
                league.semiG14.homeTeam.incrementTotalBowlLosses();
                league.semiG14.awayTeam.incrementTotalBowls();
                league.semiG14.awayTeam.getHeadCoach().recordBowlWins(1);
                league.semiG14.homeTeam.getHeadCoach().recordBowlLosses(1);
                semi14winner = league.semiG14.awayTeam;
                league.newsStories.get(league.currentWeek + 1).add(
                        league.semiG14.awayTeam.getName() + " wins the " + league.semiG14.gameName + "!>"
                                + league.semiG14.awayTeam.strRep() + " defeats " + league.semiG14.homeTeam.strRep()
                                + " in the semifinals, winning " + league.semiG14.awayScore + " to "
                                + league.semiG14.homeScore + ". " + league.semiG14.awayTeam.getName()
                                + " advances to the National Championship!");
                league.newsHeadlines.add(league.semiG14.awayTeam.strRep() + " defeats "
                        + league.semiG14.homeTeam.strRep() + " in the semifinals, winning "
                        + league.semiG14.awayScore + " to " + league.semiG14.homeScore + ". "
                        + league.semiG14.awayTeam.getName() + " advances to the National Championship!");
            }

            if (league.semiG23.homeScore > league.semiG23.awayScore) {
                league.semiG23.homeTeam.setSemiFinalWL("SFW");
                league.semiG23.awayTeam.setSemiFinalWL("SFL");
                league.semiG23.homeTeam.incrementTotalBowls();
                league.semiG23.awayTeam.incrementTotalBowlLosses();
                league.semiG23.homeTeam.getHeadCoach().recordBowlWins(1);
                league.semiG23.awayTeam.getHeadCoach().recordBowlLosses(1);
                semi23winner = league.semiG23.homeTeam;
                league.newsStories.get(league.currentWeek + 1).add(
                        league.semiG23.homeTeam.getName() + " wins the " + league.semiG23.gameName + "!>"
                                + league.semiG23.homeTeam.strRep() + " defeats " + league.semiG23.awayTeam.strRep()
                                + " in the semifinals, winning " + league.semiG23.homeScore + " to "
                                + league.semiG23.awayScore + ". " + league.semiG23.homeTeam.getName()
                                + " advances to the National Championship!");
                league.newsHeadlines.add(league.semiG23.homeTeam.strRep() + " defeats "
                        + league.semiG23.awayTeam.strRep() + " in the semifinals, winning "
                        + league.semiG23.homeScore + " to " + league.semiG23.awayScore + ". "
                        + league.semiG23.homeTeam.getName() + " advances to the National Championship!");
            } else {
                league.semiG23.homeTeam.setSemiFinalWL("SFL");
                league.semiG23.awayTeam.setSemiFinalWL("SFW");
                league.semiG23.awayTeam.incrementTotalBowls();
                league.semiG23.homeTeam.incrementTotalBowlLosses();
                league.semiG23.awayTeam.getHeadCoach().recordBowlWins(1);
                league.semiG23.homeTeam.getHeadCoach().recordBowlLosses(1);
                semi23winner = league.semiG23.awayTeam;
                league.newsStories.get(league.currentWeek + 1).add(
                        league.semiG23.awayTeam.getName() + " wins the " + league.semiG23.gameName + "!>"
                                + league.semiG23.awayTeam.strRep() + " defeats " + league.semiG23.homeTeam.strRep()
                                + " in the semifinals, winning " + league.semiG23.awayScore + " to "
                                + league.semiG23.homeScore + ". " + league.semiG23.awayTeam.getName()
                                + " advances to the National Championship!");
                league.newsHeadlines.add(league.semiG23.awayTeam.strRep() + " defeats "
                        + league.semiG23.homeTeam.strRep() + " in the semifinals, winning "
                        + league.semiG23.awayScore + " to " + league.semiG23.homeScore + ". "
                        + league.semiG23.awayTeam.getName() + " advances to the National Championship!");
            }

            league.ncg = new Game(semi14winner, semi23winner, "NCG");
            semi14winner.addGameToSchedule(league.ncg);
            semi23winner.addGameToSchedule(league.ncg);
            league.newsStories.get(league.currentWeek + 1).add("Upcoming National Title Game!>"
                    + semi14winner.getStrAbbrWL() + " will compete with " + semi23winner.getStrAbbrWL()
                    + " for the " + league.getYear() + " College Football National Title!");
            league.newsHeadlines.add(semi14winner.getStrAbbrWL() + " will compete with "
                    + semi23winner.getStrAbbrWL() + " for the " + league.getYear()
                    + " College Football National Title!");
            league.weeklyScores.get(SeasonFlowOrder.nationalChampionshipWeek(league.regSeasonWeeks) + 1).add(league.ncg.gameName + ">"
                    + league.ncg.awayTeam.strRankTeamRecord() + "\n"
                    + league.ncg.homeTeam.strRankTeamRecord());
        }
    }

    public void playBowl(Game g) {
        if (!g.hasPlayed) {
            g.playGame();
            if (g.homeScore > g.awayScore) {
                g.homeTeam.setSemiFinalWL("BW");
                g.awayTeam.setSemiFinalWL("BL");
                g.homeTeam.incrementTotalBowls();
                g.awayTeam.incrementTotalBowlLosses();
                g.homeTeam.getHeadCoach().recordBowlWins(1);
                g.awayTeam.getHeadCoach().recordBowlLosses(1);
                league.newsStories.get(league.currentWeek + 1).add(
                        g.homeTeam.getName() + " wins the " + g.gameName + "!>"
                                + g.homeTeam.strRep() + " defeats " + g.awayTeam.strRep()
                                + " in the " + g.gameName + ", winning " + g.homeScore + " to " + g.awayScore + ".");
                league.newsHeadlines.add(g.homeTeam.getName() + " wins the " + g.gameName + "!");
            } else {
                g.homeTeam.setSemiFinalWL("BL");
                g.awayTeam.setSemiFinalWL("BW");
                g.homeTeam.incrementTotalBowlLosses();
                g.awayTeam.incrementTotalBowls();
                g.awayTeam.getHeadCoach().recordBowlWins(1);
                g.homeTeam.getHeadCoach().recordBowlLosses(1);
                league.newsStories.get(league.currentWeek + 1).add(
                        g.awayTeam.getName() + " wins the " + g.gameName + "!>"
                                + g.awayTeam.strRep() + " defeats " + g.homeTeam.strRep()
                                + " in the " + g.gameName + ", winning " + g.awayScore + " to " + g.homeScore + ".");
                league.newsHeadlines.add(g.awayTeam.getName() + " wins the " + g.gameName + "!");
            }
        }
    }
}
