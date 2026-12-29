package simulation;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import positions.Player;

/**
 * The transfer portal: who leaves, why, and where he goes.
 *
 * <p>Players enter during graduation week with a {@link Reason}. While the portal is
 * open ({@link #isOpen}) the user can make a limited number of offers, including to his
 * own players, to talk them into staying. The next step resolves it: best player first,
 * each ranks every school that has a role for him by that role, program prestige, NIL
 * and distance, weighted by why he left.
 *
 * <p>A player who would pick the user's program without an offer asks to come instead
 * ({@link GameUiBridge#transferPlayer}). He waits in {@code League.userTransferList}
 * until the host calls {@link #accept} or {@link #decline}; requests nobody answered
 * lapse when recruiting starts ({@link #settleRequests}).
 */
public final class TransferPortal {

    /** Why a player is in the portal. The names are saved; do not rename. */
    public enum Reason {
        PLAYING_TIME("Playing time"),
        STEPPING_UP("Bigger stage"),
        HOMESICK("Closer to home"),
        NEW_COACH("Coaching change"),
        GRAD("Grad transfer"),
        DISMISSED("Dismissed"),
        CUT("Released");

        private final String label;

        Reason(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    /** How the user's program compares with every other school that has a role for the player. */
    public enum Interest {
        HIGH("High"), MEDIUM("Medium"), LOW("Low"), NONE("None");

        private final String label;

        Interest(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private enum Role { STARTER, ROTATION, NONE }

    /** Lowest class year (after the offseason advance) that enters: true freshmen have just arrived. */
    static final int MIN_YEAR = 2;
    /** Backups below this rating stay put; there is no FBS market for them. */
    static final int MIN_BACKUP_OVR = 70;
    /** A starter this good at a mid-level program or below draws calls from bigger ones. */
    static final int STAR_OVR = 86;
    static final int STAR_PRESTIGE_MAX = 70;
    /** Most players one program loses in an offseason. */
    static final int MAX_EXITS = 6;
    static final int MAX_STAR_EXITS = 1;
    /** Most players one CPU program signs from the portal. */
    static final int MAX_CPU_SIGNINGS = 4;
    static final int MAX_PER_POSITION = 2;
    /** Prestige a bigger stage has to add over the school he left. */
    static final int STEP_UP_PRESTIGE = 5;
    /** Coaches at or above this discipline rating do not sign dismissed players. */
    static final int STRICT_COACH = 80;
    static final int BASE_OFFERS = 4;
    static final int NIL_TIERS_PER_OFFER = 3;
    static final double OFFER_BONUS = 12;
    static final int MAX_REQUESTS = 3;
    /** Transfers rated below this get a summary line but no story of their own. */
    static final int NEWS_OVR = 82;
    /** Share of players no school has a role for who leave for the FCS instead of going back. */
    private static final double FCS_CHANCE = 0.40;

    private TransferPortal() {
    }

    // ---- entering -----------------------------------------------------------

    /** Moves this offseason's departures from the roster to the portal. Call after the roster advances. */
    static void collectEntrants(Team t) {
        // Last year's results would read as this year's while the portal is open.
        t.league.userTransfers = "";
        t.league.sumTransfers = "";
        t.sortPlayers();
        double restless = restlessness(t);
        boolean newCoach = t.getHeadCoach().contractYear == 0;
        List<Player> leaving = new ArrayList<>();
        int stars = 0;
        for (String pos : Team.RECRUIT_POSITIONS) {
            int i = Team.recruitPositionIndex(pos);
            List<Player> depth = new ArrayList<>(t.getPositionList(pos));
            int left = depth.size();
            for (int rank = 0; rank < depth.size(); rank++) {
                Player p = depth.get(rank);
                if (left <= t.startersAt(i) || leaving.size() >= MAX_EXITS) break;
                Reason why = reasonToLeave(t, p, rank < t.startersAt(i), restless, newCoach, stars);
                if (why == null) continue;
                if (why == Reason.STEPPING_UP) stars++;
                leaving.add(p);
                left--;
                enter(t, p, why);
            }
        }
    }

    /** 1.0 for an average locker room without a collective; a good one, or NIL money, keeps players home. */
    static double restlessness(Team t) {
        double morale = 1.5 - t.getTeamMoraleSnapshot().overall() / 140.0;
        double nil = 1 - 0.035 * t.getNilCollectiveLevel();
        return Math.max(0.3, morale * nil);
    }

    private static Reason reasonToLeave(Team t, Player p, boolean starter, double restless,
                                        boolean newCoach, int stars) {
        if (p.year < MIN_YEAR || p.isMedicalRS) return null;
        if (p.troubledTimes > 0) {
            double chance = (p.troubledTimes > 1 ? 0.45 : 0.15) * t.getHeadCoach().ratDiscipline / 70.0;
            if (SimRandom.nextDouble() < chance) return Reason.DISMISSED;
        }
        boolean far = Math.abs(p.getRegion() - t.getLocation()) > 2;
        if (starter) {
            if (p.ratOvr >= STAR_OVR && t.getTeamPrestige() <= STAR_PRESTIGE_MAX && stars < MAX_STAR_EXITS
                    && SimRandom.nextDouble() < (0.02 + 0.01 * (p.ratOvr - STAR_OVR)) * restless) {
                return Reason.STEPPING_UP;
            }
        } else if (p.ratOvr >= MIN_BACKUP_OVR) {
            double chance = 0.09 + (p.year >= 3 ? 0.04 : 0) + (p.getGamesStarted() < 6 ? 0.03 : 0)
                    + (p.position.equals("QB") ? 0.12 : 0);
            if (SimRandom.nextDouble() < chance * restless) {
                return p.year >= 4 && p.character > t.gradTransferRat ? Reason.GRAD : Reason.PLAYING_TIME;
            }
        }
        if (p.ratOvr < MIN_BACKUP_OVR) return null;
        if (newCoach && SimRandom.nextDouble() < 0.04 * restless) return Reason.NEW_COACH;
        if (far && SimRandom.nextDouble() < 0.025 * restless) return Reason.HOMESICK;
        return null;
    }

    private static void enter(Team t, Player p, Reason why) {
        League l = t.league;
        String who = p.position + " " + p.name;
        p.isTransfer = true;
        if (why == Reason.DISMISSED) {
            l.addNewsStory(l.currentWeek + 1, t.getName() + " Player Dismissed>Following several incidents, "
                    + t.getName() + " has dismissed " + who
                    + ". The player will have to sit out a year if he transfers to a new program.");
            l.addNewsHeadline(t.getName() + " has dismissed " + who + ".");
            p.character += SimRandom.nextInt(15);
            t.setTeamDisciplineScore(t.getTeamDisciplineScore() + 3);
        } else if (why == Reason.GRAD) {
            p.isGradTransfer = true;
        }
        if (why == Reason.STEPPING_UP || t.isUserControlled() && why != Reason.DISMISSED) {
            l.addNewsStory(l.currentWeek + 1, "Portal Entry: " + who + ">" + p.getYrStr() + " " + who + " ("
                    + p.ratOvr + ") has entered the transfer portal from " + t.getName() + ". " + entryLine(why));
        }
        t.removePlayer(p);
        t.addPlayerTransferring(p);
        l.addToTransferPool(p);
        l.portalReasons.put(p, why);
    }

    private static String entryLine(Reason why) {
        switch (why) {
            case STEPPING_UP: return "Bigger programs have been calling since the season ended.";
            case HOMESICK: return "He wants to play closer to home.";
            case NEW_COACH: return "He was recruited by the previous staff.";
            case GRAD: return "He has his degree and one season left to play.";
            default: return "He is looking for a place to start.";
        }
    }

    /**
     * Players released during the season are in no roster, so nobody advanced them:
     * seniors are out of eligibility and the rest move up a class. Call before the
     * rosters advance, while the portal holds nobody else.
     */
    static void advanceReleased(League l) {
        for (Player p : players(l)) {
            if (p.year >= 4) {
                leavePortal(l, p);
            } else {
                p.seasonStatstoCareer();
                p.year++;
            }
        }
    }

    // ---- reading the portal ---------------------------------------------------

    /** Everyone in the portal, in position order. */
    public static List<Player> players(League l) {
        List<Player> out = new ArrayList<>();
        out.addAll(l.getTransferQBs());
        out.addAll(l.getTransferRBs());
        out.addAll(l.getTransferWRs());
        out.addAll(l.getTransferTEs());
        out.addAll(l.getTransferOLs());
        out.addAll(l.getTransferKs());
        out.addAll(l.getTransferDLs());
        out.addAll(l.getTransferLBs());
        out.addAll(l.getTransferCBs());
        out.addAll(l.getTransferSs());
        return out;
    }

    /** Why he is in the portal. Players from saves made before reasons were kept fall back to their flags. */
    public static Reason reason(League l, Player p) {
        Reason r = l.portalReasons.get(p);
        if (r != null) return r;
        if (p.isGradTransfer) return Reason.GRAD;
        return p.isTransfer ? Reason.PLAYING_TIME : Reason.CUT;
    }

    /** Whether offers can be made: the portal step is next and the user has a program. */
    public static boolean isOpen(League l) {
        return l != null && l.userTeam != null
                && l.currentWeek == SeasonFlowOrder.transferPortalWeek(l.regSeasonWeeks);
    }

    /** Offers the user may have out at once; a bigger collective can chase more players. */
    public static int offerLimit(Team t) {
        return BASE_OFFERS + t.getNilCollectiveLevel() / NIL_TIERS_PER_OFFER;
    }

    public static int offersLeft(League l) {
        return Math.max(0, offerLimit(l.userTeam) - l.portalOffers.size());
    }

    public static boolean hasOffer(League l, Player p) {
        return containsSame(l.portalOffers, p);
    }

    /** Why the user cannot offer this player, or null when he can. */
    public static String offerProblem(League l, Player p) {
        if (!isOpen(l) || !containsSame(players(l), p)) return "The portal is not open.";
        if (hasOffer(l, p)) return "You already have an offer out to him.";
        if (offersLeft(l) == 0) return "All " + offerLimit(l.userTeam) + " of your offers are out. Withdraw one first.";
        if (p.team == l.userTeam) {
            Reason why = reason(l, p);
            return why == Reason.DISMISSED || why == Reason.CUT ? "Your program let him go." : null;
        }
        return role(l.userTeam, p) == Role.NONE ? "He would not play for you, so he will not listen." : null;
    }

    /** Puts an offer out; false when {@link #offerProblem} has something to say. */
    public static boolean offer(League l, Player p) {
        if (offerProblem(l, p) != null) return false;
        l.portalOffers.add(p);
        return true;
    }

    public static boolean withdraw(League l, Player p) {
        return isOpen(l) && removeSame(l.portalOffers, p);
    }

    /** What he would do for the user's team: "Starter", "Rotation" or "No role". */
    public static String roleLabel(League l, Player p) {
        switch (role(l.userTeam, p)) {
            case STARTER: return "Starter";
            case ROTATION: return "Rotation";
            default: return "No role";
        }
    }

    /** His interest in the user's program if it makes an offer. Reads only; draws no random numbers. */
    public static Interest interest(League l, Player p) {
        Team user = l.userTeam;
        if (user == null) return Interest.NONE;
        if (p.team == user) {
            Reason why = reason(l, p);
            if (why == Reason.DISMISSED || why == Reason.CUT) return Interest.NONE;
            double stay = stayChance(l, p);
            return stay >= 0.5 ? Interest.HIGH : stay >= 0.3 ? Interest.MEDIUM : Interest.LOW;
        }
        if (!wouldSign(l, user, p)) return Interest.NONE;
        double mine = appeal(l, user, p) + OFFER_BONUS;
        int better = 0;
        for (Team t : l.teamList) {
            if (t != user && wouldSign(l, t, p) && appeal(l, t, p) > mine) better++;
        }
        return better < 3 ? Interest.HIGH : better < 12 ? Interest.MEDIUM : Interest.LOW;
    }

    // ---- choosing a school ----------------------------------------------------

    private static Role role(Team t, Player p) {
        int i = Team.recruitPositionIndex(p.position);
        List<? extends Player> depth = t.getPositionList(p.position);
        if (League.wouldStart(depth, t.startersAt(i), p)) return Role.STARTER;
        return League.wouldStart(depth, t.playingAt(i), p) ? Role.ROTATION : Role.NONE;
    }

    /** Whether there is a role, and the kind of school he is after. Signing limits are checked separately. */
    private static boolean wouldSign(League l, Team t, Player p) {
        Reason why = reason(l, p);
        if (t == p.team) return false;
        Role role = role(t, p);
        if (role == Role.NONE) return false;
        if (role == Role.ROTATION && t.getTeamPrestige() < p.team.getTeamPrestige() + STEP_UP_PRESTIGE) return false;
        if (why == Reason.PLAYING_TIME && role != Role.STARTER) return false;
        if (why == Reason.STEPPING_UP && t.getTeamPrestige() < p.team.getTeamPrestige() + STEP_UP_PRESTIGE) return false;
        return why != Reason.DISMISSED || t.isUserControlled() || t.getHeadCoach().ratDiscipline < STRICT_COACH;
    }

    /**
     * What the school has to offer him, before the user's offer and the luck of the
     * visit. A player after playing time looks for the biggest role, which spreads
     * the deep programs' backups to the schools that need them.
     */
    static double appeal(League l, Team t, Player p) {
        Reason why = reason(l, p);
        double distance = why == Reason.HOMESICK ? 14 : 3;
        double role = role(t, p) == Role.STARTER ? 20 + roleWeight(why) * Math.min(15, p.ratOvr - lastStarterOvr(t, p)) : 6;
        return role
                + prestigeWeight(why) * t.getTeamPrestige()
                + 1.5 * t.getNilCollectiveLevel()
                + 0.15 * t.getHeadCoach().ratTalent
                - distance * Math.abs(t.getLocation() - p.getRegion());
    }

    private static double prestigeWeight(Reason why) {
        switch (why) {
            case STEPPING_UP: return 0.7;
            case NEW_COACH: return 0.3;
            case GRAD: return 0.25;
            default: return 0.15;
        }
    }

    private static double roleWeight(Reason why) {
        return why == Reason.STEPPING_UP ? 0.3 : 1.0;
    }

    /** Rating of the last starter he would push out, or 0 with a starting job open. */
    private static int lastStarterOvr(Team t, Player p) {
        int n = t.startersAt(Team.recruitPositionIndex(p.position));
        List<? extends Player> depth = t.getPositionList(p.position);
        if (depth.size() < n) return 0;
        int[] ovrs = new int[depth.size()];
        for (int i = 0; i < ovrs.length; i++) ovrs[i] = depth.get(i).ratOvr;
        java.util.Arrays.sort(ovrs);
        return ovrs[ovrs.length - n];
    }

    /** Chance the user's offer talks one of his own players out of leaving. */
    static double stayChance(League l, Player p) {
        Team t = l.userTeam;
        double chance = 0.30 + 0.03 * t.getNilCollectiveLevel()
                + (t.getTeamMoraleSnapshot().overall() - 60) / 150.0;
        switch (reason(l, p)) {
            case STEPPING_UP: chance += (t.getTeamPrestige() - 60) / 150.0; break;
            case GRAD: chance -= 0.15; break;
            case PLAYING_TIME: chance += role(t, p) == Role.NONE ? -0.10 : 0.10; break;
            default: break;
        }
        return Math.max(0.05, Math.min(0.80, chance));
    }

    // ---- resolving ------------------------------------------------------------

    /** Finds every player in the portal a school and writes the news and summaries. */
    static void resolve(League l, GameUiBridge bridge) {
        l.transfersList = new ArrayList<>();
        l.userTransferList = new ArrayList<>();
        Map<Team, Map<String, Integer>> signed = new IdentityHashMap<>();
        StringBuilder out = new StringBuilder("Transfers Out:\n\n");
        StringBuilder in = new StringBuilder();
        List<Player> requests = new ArrayList<>();

        List<Player> order = players(l);
        order.sort((a, b) -> Integer.compare(b.ratOvr, a.ratOvr));
        for (Player p : order) {
            Team from = p.team;
            boolean mine = l.userTeam != null && from == l.userTeam;
            boolean offered = hasOffer(l, p);
            if (mine && offered && SimRandom.nextDouble() < stayChance(l, p)) {
                goBack(l, p);
                out.append(outLine(p, "Stayed"));
                l.addNewsStory(l.currentWeek + 1, "Staying Put: " + p.position + " " + p.name + ">"
                        + p.getYrStr() + " " + p.position + " " + p.name + " (" + p.ratOvr
                        + ") has withdrawn from the transfer portal and will return to " + from.getName() + ".");
                continue;
            }
            Team to = bestSchool(l, p, offered, true, signed);
            if (to != null && to == l.userTeam && !offered) {
                requests.add(p);
                l.userTransferList.add(p);
                continue;
            }
            if (to == null) {
                if (staysOut(l, p)) {
                    leaveForFcs(l, p);
                    if (mine) out.append(outLine(p, "FCS"));
                } else {
                    goBack(l, p);
                    if (mine) out.append(outLine(p, "Stayed"));
                }
                continue;
            }
            signed.computeIfAbsent(to, k -> new java.util.HashMap<>()).merge(p.position, 1, Integer::sum);
            if (mine) out.append(outLine(p, to.getName()));
            if (to == l.userTeam) in.append(inLine(p));
            join(l, p, to);
        }
        l.portalOffers.clear();
        for (Team t : l.teamList) {
            t.sortPlayers();
        }

        l.userTransfers = out + "\n\nTransfers In:\n\n" + in;
        l.transfersList.sort(java.util.Collections.reverseOrder());
        StringBuilder all = new StringBuilder();
        for (String line : l.transfersList) {
            all.append(line).append("\n\n");
        }
        l.sumTransfers = all.toString();
        l.addNewsStory(l.currentWeek + 1, "Transfers Summary>" + all);

        // Last, so a host that answers at once edits finished summaries.
        for (Player p : requests) {
            bridge.transferPlayer(p);
        }
    }

    /** The school he likes most among those with a role and room, or null. */
    private static Team bestSchool(League l, Player p, boolean offered, boolean userInvited,
                                   Map<Team, Map<String, Integer>> signed) {
        Team best = null;
        double top = Double.NEGATIVE_INFINITY;
        for (Team t : l.teamList) {
            boolean user = t == l.userTeam;
            if (user && !userInvited || !wouldSign(l, t, p) || !hasRoom(l, t, p, offered, signed)) continue;
            double score = appeal(l, t, p) + (SimRandom.nextDouble() - 0.5) * 24 + (user && offered ? OFFER_BONUS : 0);
            if (score > top) {
                top = score;
                best = t;
            }
        }
        return best;
    }

    private static boolean hasRoom(League l, Team t, Player p, boolean offered,
                                   Map<Team, Map<String, Integer>> signed) {
        if (t.getTeamSize() >= RosterRules.MAX_PLAYERS) return false;
        if (t == l.userTeam) {
            return offered || l.userTransferList.size() < MAX_REQUESTS
                    && t.getTeamSize() + l.userTransferList.size() < RosterRules.MAX_PLAYERS;
        }
        Map<String, Integer> mine = signed.get(t);
        if (mine == null) return true;
        int total = 0;
        for (int n : mine.values()) total += n;
        int here = mine.getOrDefault(p.position, 0);
        return total < MAX_CPU_SIGNINGS && here < (p.position.equals("QB") || p.position.equals("K") ? 1 : MAX_PER_POSITION);
    }

    /** Dismissed and released players never go back; others sometimes drop to the FCS to play. */
    private static boolean staysOut(League l, Player p) {
        Reason why = reason(l, p);
        return why == Reason.DISMISSED || why == Reason.CUT || SimRandom.nextDouble() < FCS_CHANCE;
    }

    /** Only a dismissed player sits out a year; everyone else can play right away. */
    private static void join(League l, Player p, Team to) {
        Team from = p.team;
        String who = p.getYrStr() + " " + p.position + " " + p.name + " (" + p.ratOvr + ")";
        if (p.ratOvr >= NEWS_OVR || to.isUserControlled() || from.isUserControlled()) {
            l.addNewsStory(l.currentWeek + 1, to.getName() + " Transfer News>" + who
                    + " has announced his transfer to " + to.getName() + ". He was previously enrolled at "
                    + from.getName() + ".");
            l.addNewsHeadline(who + " is transferring to " + to.getName() + ".");
        }
        record(l, leagueLine(p, to));
        p.isTransfer = reason(l, p) == Reason.DISMISSED;
        leavePortal(l, p);
        to.adoptPlayer(p);
    }

    private static void record(League l, String line) {
        if (l.transfersList == null) l.transfersList = new ArrayList<>();
        l.transfersList.add(line);
    }

    private static void leaveForFcs(League l, Player p) {
        record(l, p.ratOvr + " " + p.position + " " + p.name + " (FCS)");
        leavePortal(l, p);
    }

    private static void goBack(League l, Player p) {
        p.isTransfer = false;
        p.isGradTransfer = false;
        leavePortal(l, p);
        p.team.removePlayerTransferring(p);
        p.team.adoptPlayer(p);
    }

    private static void leavePortal(League l, Player p) {
        l.removeTransfer(p);
        l.portalReasons.remove(p);
        removeSame(l.portalOffers, p);
        if (l.userTransferList != null) removeSame(l.userTransferList, p);
    }

    // ---- the user's transfer requests -------------------------------------------

    /** Whether this player is still waiting for the user's answer. */
    public static boolean isWaiting(League l, Player p) {
        return l.userTransferList != null && containsSame(l.userTransferList, p);
    }

    /** Adds a player who asked to come to the user's roster; false when the request has lapsed. */
    public static boolean accept(League l, Player p) {
        if (!isWaiting(l, p) || l.userTeam == null) return false;
        l.userTransfers = l.userTransfers + inLine(p);
        l.sumTransfers = l.sumTransfers + leagueLine(p, l.userTeam) + "\n\n";
        join(l, p, l.userTeam);
        l.userTeam.sortPlayers();
        return true;
    }

    /** Turns him down: he signs with his next choice, or goes back to his old school. */
    public static boolean decline(League l, Player p) {
        if (!isWaiting(l, p)) return false;
        Team to = bestSchool(l, p, false, false, new IdentityHashMap<>());
        if (to != null) {
            l.sumTransfers = l.sumTransfers + leagueLine(p, to) + "\n\n";
            join(l, p, to);
            to.sortPlayers();
        } else if (reason(l, p) == Reason.DISMISSED || reason(l, p) == Reason.CUT) {
            leaveForFcs(l, p);
        } else {
            goBack(l, p);
            p.team.sortPlayers();
        }
        return true;
    }

    /** Declines every request still open, so no player is lost when the host never answered. */
    static void settleRequests(League l) {
        if (l.userTransferList == null) return;
        for (Player p : new ArrayList<>(l.userTransferList)) {
            decline(l, p);
        }
    }

    // ---- summary lines (read back by TransferSummaryLine) -------------------------

    private static String outLine(Player p, String to) {
        return p.position + " " + p.name + ", " + p.getYrStr() + "  Ovr: " + p.ratOvr + " (" + to + ")\n\n";
    }

    private static String inLine(Player p) {
        return p.position + " " + p.name + " " + p.getYrStr() + " Ovr: " + p.ratOvr + " (" + p.team.getName() + ")\n\n";
    }

    private static String leagueLine(Player p, Team to) {
        return p.ratOvr + " " + p.position + " " + p.name + " [" + p.getTransferStatus() + "] " + to.getName()
                + " (" + p.team.getAbbr() + ")";
    }

    // ---- saving -------------------------------------------------------------------

    /** Reason names in {@link #players} order, for the save. */
    static List<String> saveReasons(League l) {
        List<String> out = new ArrayList<>();
        for (Player p : players(l)) {
            out.add(reason(l, p).name());
        }
        return out;
    }

    static void loadReasons(League l, List<String> names) {
        l.portalReasons.clear();
        if (names == null) return;
        List<Player> ps = players(l);
        if (names.size() != ps.size()) return;
        for (int i = 0; i < ps.size(); i++) {
            try {
                l.portalReasons.put(ps.get(i), Reason.valueOf(names.get(i)));
            } catch (IllegalArgumentException unknown) {
                // A reason this version does not know: reason() falls back to his flags.
            }
        }
    }

    private static boolean containsSame(List<Player> list, Player p) {
        for (Player q : list) {
            if (q == p) return true;
        }
        return false;
    }

    private static boolean removeSame(List<Player> list, Player p) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) == p) {
                list.remove(i);
                return true;
            }
        }
        return false;
    }
}
