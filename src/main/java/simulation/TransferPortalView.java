package simulation;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import positions.Player;

/**
 * What the transfer-portal screens show, shared by Android and desktop. Make one when
 * the screen opens: it remembers each player's interest, which offers do not change.
 */
public final class TransferPortalView {
    public static final String FILTER_FITS = "Fits My Roster";
    public static final String FILTER_MINE = "Leaving My Team";
    public static final String FILTER_ALL = "All Positions";

    private static final String[] POSITIONS = {"QB", "RB", "WR", "TE", "OL", "K", "DL", "LB", "CB", "S"};

    private final League league;
    private final List<Player> players;
    private final Map<Player, TransferPortal.Interest> interest = new IdentityHashMap<>();

    public TransferPortalView(League league) {
        this.league = league;
        this.players = league == null ? new ArrayList<>() : TransferPortal.players(league);
        this.players.sort((a, b) -> Integer.compare(b.ratOvr, a.ratOvr));
    }

    /** Whether the user can make offers right now. */
    public boolean open() {
        return TransferPortal.isOpen(league) && !players.isEmpty();
    }

    /** Filter choices, the most useful first. The roster filters need an open portal. */
    public String[] filters() {
        List<String> out = new ArrayList<>();
        if (open()) {
            out.add(FILTER_FITS);
            out.add(FILTER_MINE);
        }
        out.add(FILTER_ALL);
        out.addAll(List.of(POSITIONS));
        return out.toArray(new String[0]);
    }

    /** Players matching a filter, best first. */
    public List<Player> players(String filter) {
        List<Player> out = new ArrayList<>();
        for (Player p : players) {
            boolean show;
            if (filter == null || filter.equals(FILTER_ALL)) show = true;
            else if (filter.equals(FILTER_FITS)) show = p.team != league.userTeam && interest(p) != TransferPortal.Interest.NONE;
            else if (filter.equals(FILTER_MINE)) show = p.team == league.userTeam;
            else show = filter.equals(p.position);
            if (show) out.add(p);
        }
        return out;
    }

    public TransferPortal.Interest interest(Player p) {
        return interest.computeIfAbsent(p, q -> TransferPortal.interest(league, q));
    }

    public String reason(Player p) {
        return TransferPortal.reason(league, p).label();
    }

    public boolean hasOffer(Player p) {
        return TransferPortal.hasOffer(league, p);
    }

    /** Players the user has an offer out to, his own first. */
    public List<Player> offered() {
        List<Player> out = new ArrayList<>();
        for (Player p : players) {
            if (hasOffer(p)) out.add(p.team == league.userTeam ? 0 : out.size(), p);
        }
        return out;
    }

    public boolean hasRequests() {
        for (Player p : players) {
            if (isRequest(p)) return true;
        }
        return false;
    }

    /** "2 of 5 offers out", or a line saying when offers can be made. */
    public String offersLine() {
        if (!open()) return hasRequests() ? "Waiting for your answer" : "Offers open after graduation";
        int limit = TransferPortal.offerLimit(league.userTeam);
        return (limit - TransferPortal.offersLeft(league)) + " of " + limit + " offers out";
    }

    /** Short enough to sit beside a name: the prompt has the rest. */
    public String statusLine(Player p) {
        if (isRequest(p)) return "Wants to join";
        if (open() && hasOffer(p)) return "Offer out";
        if (!open() || p.team == league.userTeam) return reason(p);
        TransferPortal.Interest i = interest(p);
        return i == TransferPortal.Interest.NONE ? "Not interested" : i.label() + " interest";
    }

    /** What the offer prompt says about a player. */
    public String details(Player p) {
        boolean mine = p.team == league.userTeam;
        StringBuilder sb = new StringBuilder();
        sb.append(p.getYrStr()).append("  \u00b7  ").append(p.ratOvr).append(" OVR  \u00b7  ")
                .append(p.team != null ? p.team.getName() : "No school").append("\n\n");
        sb.append("Why he's leaving: ").append(reason(p)).append("\n");
        if (open()) {
            sb.append("Role with you: ").append(TransferPortal.roleLabel(league, p)).append("\n");
            sb.append(mine ? "Chance he stays: " : "Interest in you: ").append(interest(p).label()).append("\n");
            if (TransferPortal.reason(league, p) == TransferPortal.Reason.DISMISSED && !mine) {
                sb.append("Sits out next season.\n");
            }
            sb.append("\n").append(offerNote(p));
        }
        return sb.toString().trim();
    }

    /** One sentence on where an offer to him stands, or why there cannot be one. */
    public String offerNote(Player p) {
        if (hasOffer(p)) return "Your offer is out. He decides when you advance.";
        String problem = TransferPortal.offerProblem(league, p);
        if (problem != null) return problem;
        return p.team == league.userTeam ? "An offer asks him to stay. He decides when you advance."
                : "He decides when you advance, and other schools are calling too.";
    }

    /** Whether he asked to join the user's team and is still waiting. */
    public boolean isRequest(Player p) {
        return TransferPortal.isWaiting(league, p);
    }

    /** Answers his request; either way he is out of the portal. */
    public void answer(Player p, boolean accept) {
        if (accept ? TransferPortal.accept(league, p) : TransferPortal.decline(league, p)) {
            players.removeIf(q -> q == p);
        }
    }

    /** Label for the offer button, or null when there is nothing to press. */
    public String offerAction(Player p) {
        if (!open()) return null;
        if (hasOffer(p)) return "Withdraw Offer";
        if (TransferPortal.offerProblem(league, p) != null) return null;
        return p.team == league.userTeam ? "Ask Him to Stay" : "Make Offer";
    }

    /** Makes or withdraws the offer, whichever {@link #offerAction} names. */
    public boolean toggleOffer(Player p) {
        return hasOffer(p) ? TransferPortal.withdraw(league, p) : TransferPortal.offer(league, p);
    }

    /** What the accept / decline prompt says about a player asking to join the user's team. */
    public static String requestText(League league, Player p) {
        return p.position + " " + p.name + "\n"
                + p.getYrStr() + "  \u00b7  " + p.ratOvr + " OVR  \u00b7  "
                + (p.team != null ? p.team.getName() : "No school") + "\n\n"
                + "Why he's leaving: " + TransferPortal.reason(league, p).label() + "\n"
                + "Role with you: " + TransferPortal.roleLabel(league, p) + "\n"
                + (TransferPortal.reason(league, p) == TransferPortal.Reason.DISMISSED ? "Sits out next season.\n" : "")
                + "\nHe wants to join your program. Accept him?";
    }
}
