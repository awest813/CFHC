package recruiting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class RecruitingSessionData {
    public final String teamName;
    public int recruitingBudget;
    public final int coachTalent;

    public final ArrayList<RecruitingPlayerRecord> playersRecruited = new ArrayList<>();

    public final ArrayList<RecruitingPlayerRecord> teamPlayers = new ArrayList<>();

    public final ArrayList<RecruitingPlayerRecord> teamQBs = new ArrayList<>();
    public final ArrayList<RecruitingPlayerRecord> teamRBs = new ArrayList<>();
    public final ArrayList<RecruitingPlayerRecord> teamWRs = new ArrayList<>();
    public final ArrayList<RecruitingPlayerRecord> teamTEs = new ArrayList<>();
    public final ArrayList<RecruitingPlayerRecord> teamOLs = new ArrayList<>();
    public final ArrayList<RecruitingPlayerRecord> teamKs = new ArrayList<>();
    public final ArrayList<RecruitingPlayerRecord> teamDLs = new ArrayList<>();
    public final ArrayList<RecruitingPlayerRecord> teamLBs = new ArrayList<>();
    public final ArrayList<RecruitingPlayerRecord> teamCBs = new ArrayList<>();
    public final ArrayList<RecruitingPlayerRecord> teamSs = new ArrayList<>();

    public final ArrayList<RecruitingPlayerRecord> availAll = new ArrayList<>();

    private final Set<RecruitingPlayerRecord> scouted = new java.util.LinkedHashSet<>();
    /** Tells this board from any other, for {@link #restoreProgress}. */
    private String boardKey = "";

    /**
     * Where a national-pool prospect stands: committed to another program, or
     * open with a rival he commits to once the user has made {@code decisionPoint}
     * signings without him (0: no decision point).
     */
    private static final class ProspectStatus {
        final RecruitingPlayerRecord recruit;
        String committedTo;
        final String rival;
        final int decisionPoint;

        ProspectStatus(RecruitingPlayerRecord recruit, String committedTo, String rival, int decisionPoint) {
            this.recruit = recruit;
            this.committedTo = committedTo;
            this.rival = rival;
            this.decisionPoint = decisionPoint;
        }
    }

    /** True when the board is the national pool ({@code @POOL} payload): prospects can sign elsewhere. */
    private boolean sharedPool;
    private int poolCommitted;
    private int poolSize;
    private final Map<String, ProspectStatus> statusByKey = new HashMap<>();
    /** Board order of the statuses, so decisions are applied in a fixed order. */
    private final ArrayList<ProspectStatus> statuses = new ArrayList<>();
    /** Prospects who committed to a rival during this session, in order. */
    private final ArrayList<RecruitingPlayerRecord> lostToRivals = new ArrayList<>();
    private final ArrayList<RecruitingPlayerRecord> lastDecisions = new ArrayList<>();

    private RecruitingSessionData(String teamName, int recruitingBudget, int coachTalent) {
        this.teamName = teamName;
        this.recruitingBudget = recruitingBudget;
        this.coachTalent = coachTalent;
    }

    /**
     * Parses head coach recruiting skill from the first line of {@code userTeamStr}
     * (same token Android/desktop send before the {@code %\n} line break).
     * Strips non-digits so stray punctuation never breaks recruiting.
     */
    static int parseCoachTalentField(String raw) {
        if (raw == null) {
            return 70;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return 70;
        }
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            }
        }
        if (digits.length() == 0) {
            return 70;
        }
        try {
            int v = Integer.parseInt(digits.toString());
            return Math.min(95, Math.max(20, v));
        } catch (NumberFormatException e) {
            return 70;
        }
    }

    static int parseRecruitBudgetUnits(String raw, int defaultUnits) {
        int units = parsePositiveIntLoose(raw, defaultUnits);
        return Math.min(20, Math.max(1, units));
    }

    private static int parsePositiveIntLoose(String raw, int defaultValue) {
        if (raw == null || raw.trim().isEmpty()) {
            return defaultValue;
        }
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            }
        }
        if (digits.length() == 0) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(digits.toString());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static RecruitingSessionData fromUserTeamInfo(String userTeamStr) {
        String[] lines = userTeamStr.split("%\n");
        String[] teamInfo = lines[0].split(",", -1);
        String teamNm = teamInfo.length > 1 && !teamInfo[1].isEmpty() ? teamInfo[1] : "Team";
        int budgetUnits = parseRecruitBudgetUnits(teamInfo.length > 3 ? teamInfo[3] : "", 5);
        int coachTalent = parseCoachTalentField(teamInfo.length > 4 ? teamInfo[4] : "");
        RecruitingSessionData session = new RecruitingSessionData(
                teamNm,
                budgetUnits * 15,
                coachTalent
        );
        session.recruitingBudget += parsePositiveIntLoose(teamInfo.length > 5 ? teamInfo[5] : "", 0) * simulation.SimulationFacade.RECRUITING_BUDGET_PER_NIL_TIER;
        session.recruitingBudget += parsePositiveIntLoose(teamInfo.length > 6 ? teamInfo[6] : "", 0);

        int i = 1;
        while (i < lines.length && !lines[i].equals("END_TEAM_INFO")) {
            session.addExistingPlayer(lines[i]);
            ++i;
        }

        ++i;
        RecruitingPlayerRecord last = null;
        while (i < lines.length) {
            String line = lines[i].trim();
            if (line.startsWith(simulation.SimulationFacade.RECRUITING_POOL_MARKER)) {
                String[] f = line.split("\\|", -1);
                session.sharedPool = true;
                session.poolCommitted = f.length > 1 ? parsePositiveIntLoose(f[1], 0) : 0;
                session.poolSize = f.length > 2 ? parsePositiveIntLoose(f[2], 0) : 0;
            } else if (line.startsWith(simulation.SimulationFacade.RECRUITING_STATUS_PREFIX)) {
                if (last != null) {
                    String[] f = line.split("\\|", -1);
                    String committed = f.length > 1 && !f[1].isEmpty() ? f[1] : null;
                    String rival = f.length > 2 && !f[2].isEmpty() ? f[2] : null;
                    int decision = f.length > 3 ? parsePositiveIntLoose(f[3], 0) : 0;
                    ProspectStatus st = new ProspectStatus(last, committed, rival, decision);
                    session.statusByKey.put(last.listKey(), st);
                    session.statuses.add(st);
                }
            } else if (!line.isEmpty() && !line.equals("END_RECRUITS")) {
                last = session.addRecruit(line);
            }
            ++i;
        }

        session.sortTeamByOverall();
        List<String> keys = new ArrayList<>();
        for (RecruitingPlayerRecord r : session.availAll) keys.add(r.listKey());
        Collections.sort(keys);
        session.boardKey = teamNm + " " + keys.size() + " " + Integer.toHexString(keys.hashCode());
        return session;
    }

    public void applyBudgetBonuses(int minPlayers) {
        applyBudgetBonuses(minPlayers, teamPlayers.size());
    }

    /** As {@link #applyBudgetBonuses(int)} with an explicit roster size (budget previews carry no roster). */
    public void applyBudgetBonuses(int minPlayers, int rosterSize) {
        int recBonus = (int) ((minPlayers - rosterSize) * 27.5);
        int coachBonus = (int) (coachTalent * 3.5);
        recruitingBudget += Math.max(0, recBonus + coachBonus);
    }

    /** The signed class, as {@code League.applyRecruitingSignings} takes it. */
    public String buildRecruitsSaveData() {
        StringBuilder sb = new StringBuilder();
        for (RecruitingPlayerRecord player : playersRecruited) {
            sb.append(player.raw()).append("%\n");
        }
        sb.append("END_RECRUITS%\n");
        return sb.toString();
    }

    public int projectedRosterSize() {
        return teamPlayers.size() + playersRecruited.size();
    }

    public boolean canRecruitMore() {
        return projectedRosterSize() < simulation.RosterRules.MAX_PLAYERS;
    }

    /**
     * Roster spots that walk-ons will take after signing day if {@code recruit}
     * signs: one for each player a position is still short of its
     * {@link simulation.RosterRules} minimum. Signing day fills those spots with
     * walk-ons whatever the roster size, so they count against the cap here.
     */
    int spotsStillNeededAfter(RecruitingPlayerRecord recruit) {
        int needed = 0;
        for (String position : simulation.Team.RECRUIT_POSITIONS) {
            int have = teamAt(position).size() + (recruit != null && position.equals(recruit.position()) ? 1 : 0);
            needed += Math.max(0, simulation.RosterRules.minForPosition(position) - have);
        }
        return needed;
    }

    /**
     * Why {@code recruit} cannot sign, or null when they can: the roster is full,
     * the budget is short, or the last open spots are needed for positions below
     * their minimum (signing someone else there used to leave the walk-ons that
     * fill those positions pushing the roster past the cap).
     */
    public String signingBlockReason(RecruitingPlayerRecord recruit) {
        int max = simulation.RosterRules.MAX_PLAYERS;
        String elsewhere = committedTo(recruit);
        if (elsewhere != null) {
            return "Committed to " + elsewhere;
        }
        if (!canRecruitMore()) {
            return "Roster is full (" + projectedRosterSize() + "/" + max + ")";
        }
        if (recruit.cost() > recruitingBudget) {
            return "He costs $" + recruit.cost() + " and you have $" + recruitingBudget;
        }
        int reserved = spotsStillNeededAfter(recruit);
        if (projectedRosterSize() + 1 + reserved > max) {
            return "The spots left are needed at thin positions ("+ new RecruitingBoard(this).shortPositions() + ")";
        }
        return null;
    }

    public void recruitPlayer(RecruitingPlayerRecord recruit) {
        String elsewhere = committedTo(recruit);
        if (elsewhere != null) {
            throw new IllegalStateException(recruit.name() + " has committed to " + elsewhere);
        }
        if (!canRecruitMore()) {
            throw new IllegalStateException(
                    "Roster is full (" + projectedRosterSize() + "/" + simulation.RosterRules.MAX_PLAYERS + ")");
        }
        if (projectedRosterSize() + 1 + spotsStillNeededAfter(recruit) > simulation.RosterRules.MAX_PLAYERS) {
            throw new IllegalStateException(signingBlockReason(recruit));
        }
        int cost = recruit.cost();
        if (cost > recruitingBudget) {
            throw new IllegalArgumentException(
                    "Recruit cost $" + cost + " exceeds remaining budget $" + recruitingBudget);
        }
        recruitingBudget -= cost;
        availAll.remove(recruit);
        playersRecruited.add(recruit);

        teamAt(recruit.position()).add(recruit);
        sortTeamByOverall();

        if (sharedPool) {
            // Rivals sign prospects as signing day goes on: whoever's decision point
            // this signing reached commits elsewhere (no random disappearances).
            applyDecisions();
        }
    }

    public boolean scoutPlayer(RecruitingPlayerRecord recruit) {
        if (isScouted(recruit)) {
            return true;
        }
        int scoutCost = scoutCost(recruit);
        if (recruitingBudget < scoutCost) {
            return false;
        }

        recruitingBudget -= scoutCost;
        scouted.add(recruit);
        return true;
    }

    /** A tenth of his price, less what the head coach's recruiting skill saves. */
    public int scoutCost(RecruitingPlayerRecord recruit) {
        return Math.max(5, Math.max(10, recruit.cost() / 10) - Math.min(8, coachTalent / 12));
    }

    public boolean isScouted(RecruitingPlayerRecord recruit) {
        return scouted.contains(recruit);
    }

    private void addExistingPlayer(String playerCsv) {
        if (playerCsv.startsWith("HC,") || playerCsv.startsWith("OC,") || playerCsv.startsWith("DC,")) {
            return;
        }
        RecruitingPlayerRecord player = RecruitingPlayerRecord.fromRosterCsv(playerCsv);
        if (player.isGraduating()) {
            return;
        }
        teamPlayers.add(player);
        teamAt(player.position()).add(player);
    }

    private RecruitingPlayerRecord addRecruit(String recruitCsv) {
        RecruitingPlayerRecord player = RecruitingPlayerRecord.fromRecruitCsv(recruitCsv);
        availAll.add(player);
        return player;
    }

    // ------------------------------------------------------------------
    // National pool: competition for prospects
    // ------------------------------------------------------------------

    /** True when the board is the shared national pool: rival programs sign prospects too. */
    public boolean isSharedPool() {
        return sharedPool;
    }

    /** Prospects in the national pool. */
    public int poolSize() {
        return poolSize;
    }

    /** National-pool prospects already committed when the board opened (the early signing wave). */
    public int poolCommittedAtOpen() {
        return poolCommitted;
    }

    /** The program {@code recruit} has committed to (never the user's), or null while he is open. */
    public String committedTo(RecruitingPlayerRecord recruit) {
        ProspectStatus st = recruit != null ? statusByKey.get(recruit.listKey()) : null;
        return st != null ? st.committedTo : null;
    }

    public boolean isCommittedElsewhere(RecruitingPlayerRecord recruit) {
        return committedTo(recruit) != null;
    }

    /** The rival program an open prospect leans to, or null. */
    public String rivalFor(RecruitingPlayerRecord recruit) {
        ProspectStatus st = recruit != null ? statusByKey.get(recruit.listKey()) : null;
        return st != null && st.committedTo == null ? st.rival : null;
    }

    /**
     * How many more signings the user can make before an open prospect commits to
     * his rival: 1 means sign him next or lose him. -1 when he has no deadline.
     */
    public int signingsUntilDecision(RecruitingPlayerRecord recruit) {
        ProspectStatus st = recruit != null ? statusByKey.get(recruit.listKey()) : null;
        if (st == null || st.committedTo != null || st.rival == null || st.decisionPoint <= 0
                || playersRecruited.contains(recruit)) {
            return -1;
        }
        return Math.max(1, st.decisionPoint - playersRecruited.size());
    }

    /** Prospects who committed to a rival while the user was signing, oldest first. */
    public List<RecruitingPlayerRecord> lostToRivals() {
        return Collections.unmodifiableList(lostToRivals);
    }

    /** Prospects who committed to a rival on the user's last signing (for a notice). */
    public List<RecruitingPlayerRecord> lastDecisions() {
        return Collections.unmodifiableList(lastDecisions);
    }

    /** Commits every open prospect whose decision point the user's signings have reached. */
    private void applyDecisions() {
        lastDecisions.clear();
        int signed = playersRecruited.size();
        for (ProspectStatus st : statuses) {
            if (st.committedTo == null && st.rival != null && st.decisionPoint > 0 && st.decisionPoint <= signed
                    && !playersRecruited.contains(st.recruit)) {
                st.committedTo = st.rival;
                lastDecisions.add(st.recruit);
            }
        }
        lostToRivals.addAll(lastDecisions);
    }

    /** The players at a position, the best first, with those signed among them. */
    public List<RecruitingPlayerRecord> teamAt(String position) {
        switch (position) {
            case "QB": return teamQBs;
            case "RB": return teamRBs;
            case "WR": return teamWRs;
            case "TE": return teamTEs;
            case "OL": return teamOLs;
            case "K": return teamKs;
            case "DL": return teamDLs;
            case "LB": return teamLBs;
            case "CB": return teamCBs;
            case "S": return teamSs;
            default: return new ArrayList<>();
        }
    }

    private void sortTeamByOverall() {
        for (String position : simulation.Team.RECRUIT_POSITIONS) Collections.sort(teamAt(position), new CompRecruitTeamRosterOvr());
    }

    // ------------------------------------------------------------------
    // Progress: what was signed and scouted so far, for a later visit
    // ------------------------------------------------------------------

    private static final String BOARD = "board ";
    private static final String BUDGET = "budget ";
    private static final String SIGNED = "signed ";
    private static final String SCOUTED = "scouted ";

    /** Everything done on this board so far, for {@link #restoreProgress}. */
    public String progress() {
        StringBuilder sb = new StringBuilder(BOARD).append(boardKey).append('\n').append(BUDGET).append(recruitingBudget).append('\n');
        for (RecruitingPlayerRecord r : playersRecruited) sb.append(SIGNED).append(r.listKey()).append('\n');
        for (RecruitingPlayerRecord r : scouted) sb.append(SCOUTED).append(r.listKey()).append('\n');
        return sb.toString();
    }

    /** Whether {@code progress} was made on this same board. */
    public boolean canRestore(String progress) {
        return progress != null && progress.startsWith(BOARD + boardKey + "\n");
    }

    /** Signs and scouts the same players again, on a board just opened. Progress on another board changes nothing. */
    public void restoreProgress(String progress) {
        if (!canRestore(progress)) return;
        Map<String, RecruitingPlayerRecord> byKey = new HashMap<>();
        for (RecruitingPlayerRecord r : availAll) byKey.put(r.listKey(), r);
        for (String line : progress.split("\n")) {
            if (line.startsWith(SCOUTED)) {
                RecruitingPlayerRecord r = byKey.get(line.substring(SCOUTED.length()));
                if (r != null) scouted.add(r);
            } else if (line.startsWith(SIGNED)) {
                RecruitingPlayerRecord r = byKey.get(line.substring(SIGNED.length()));
                if (r != null && signingBlockReason(r) == null) recruitPlayer(r);
            }
        }
        for (String line : progress.split("\n")) {
            if (line.startsWith(BUDGET)) recruitingBudget = parsePositiveIntLoose(line, recruitingBudget);
        }
    }
}
