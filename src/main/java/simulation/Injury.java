package simulation;


import positions.Player;


/**
 * One player's injury. A player who is {@code isInjured} is out; one with an
 * injury who is not is playing hurt (see {@link Injuries}).
 */
public class Injury {

    /** Weeks stored for a season-ending injury; the offseason heals everybody. */
    public static final int SEASON = 26;

    /** Which ratings an injury takes the most from when a player plays through it. */
    enum Area {
        /** Speed, agility, jumping: ratings 3 and 4. */
        LEGS,
        /** Throwing, catching, blocking, tackling: ratings 1 and 2. */
        UPPER,
        /** Nobody plays through a head injury. */
        HEAD
    }

    /** The injuries a player can pick up. Names are saved. */
    enum Type {
        ANKLE_SPRAIN("Ankle sprain", "an ankle sprain", Area.LEGS, 1, 3, 14),
        HAMSTRING("Hamstring strain", "a hamstring strain", Area.LEGS, 1, 4, 12),
        CONCUSSION("Concussion", "a concussion", Area.HEAD, 1, 2, 10),
        SHOULDER("Shoulder sprain", "a shoulder sprain", Area.UPPER, 1, 4, 10),
        RIBS("Bruised ribs", "bruised ribs", Area.UPPER, 1, 2, 8),
        KNEE("Knee sprain", "a knee sprain", Area.LEGS, 2, 6, 7),
        GROIN("Groin strain", "a groin strain", Area.LEGS, 1, 3, 6),
        WRIST("Sprained wrist", "a sprained wrist", Area.UPPER, 1, 3, 6),
        BACK("Back strain", "a back strain", Area.UPPER, 1, 3, 6),
        TURF_TOE("Turf toe", "turf toe", Area.LEGS, 2, 4, 5),
        HIGH_ANKLE("High ankle sprain", "a high ankle sprain", Area.LEGS, 3, 6, 5),
        HAND("Broken hand", "a broken hand", Area.UPPER, 3, 6, 4),
        SEPARATED_SHOULDER("Separated shoulder", "a separated shoulder", Area.UPPER, 4, 8, 3),
        MENISCUS("Torn meniscus", "a torn meniscus", Area.LEGS, 5, 9, 2),
        ACL("Torn ACL", "a torn ACL", Area.LEGS, SEASON, SEASON, 3),
        LEG("Broken leg", "a broken leg", Area.LEGS, SEASON, SEASON, 1),
        ACHILLES("Torn Achilles", "a torn Achilles", Area.LEGS, SEASON, SEASON, 1);

        final String title;
        final String phrase;
        final Area area;
        final int minWeeks;
        final int maxWeeks;
        final int weight;

        Type(String title, String phrase, Area area, int minWeeks, int maxWeeks, int weight) {
            this.title = title;
            this.phrase = phrase;
            this.area = area;
            this.minWeeks = minWeeks;
            this.maxWeeks = maxWeeks;
            this.weight = weight;
        }

        static Type draw() {
            int total = 0;
            for (Type t : values()) total += t.weight;
            int roll = SimRandom.nextInt(total);
            for (Type t : values()) {
                roll -= t.weight;
                if (roll < 0) return t;
            }
            return ANKLE_SPRAIN;
        }

        /** A knock that can take this many weeks (1 to 3), the common ones more often. No head injuries. */
        static Type lasting(int weeks) {
            for (int i = 0; i < 50; i++) {
                Type t = draw();
                if (t.area != Area.HEAD && t.minWeeks <= weeks && t.maxWeeks >= weeks && t.maxWeeks <= 4) return t;
            }
            return ANKLE_SPRAIN;
        }

        /** The type with this name, or null (saves from before injuries had types). */
        static Type named(String title) {
            for (Type t : values()) {
                if (t.title.equals(title)) return t;
            }
            return null;
        }
    }

    public League league;
    public int duration; // Games still to miss
    private final String description; // What the injury is
    private final Player player; // Player that has this injury
    /** Hurt in the game being played: this week's healing does not count yet. */
    private boolean fresh;

    public Injury(int dur, String descrip, Player p) {
        duration = dur;
        description = descrip.equals("Practice (intense)") ? "Practice knock" : descrip; // older saves
        player = p;
        player.isInjured = true;
    }

    /** An injury picked up in the game being played. */
    public Injury(Player p) {
        this(p, Type.draw());
    }

    Injury(Player p, Type type) {
        duration = type.minWeeks + SimRandom.nextInt(type.maxWeeks - type.minWeeks + 1);
        description = type.title;
        player = p;
        player.isInjured = true;
        fresh = true;
        leaveAMark(p, duration);

        League l = p.team.league;
        boolean medical = duration > (l.regSeasonWeeks - 1 - l.currentWeek)
                && l.currentWeek < SeasonFlowOrder.midseasonWeek(l.regSeasonWeeks)
                && p.getGamesStarted() < 4 && !p.wasRedshirt;
        if (medical) {
            // Season over before it really started: the NCAA gives the year back.
            p.isMedicalRS = true;
            duration = SEASON;
        }
        report(l, type, medical);
    }

    /** What an injury costs for good: nothing for a knock, some upside and durability for a serious one. */
    private static void leaveAMark(Player p, int weeks) {
        int potential = weeks >= SEASON ? 5 : weeks >= 5 ? 2 : weeks >= 3 ? 1 : 0;
        int durability = weeks >= SEASON ? 8 : weeks >= 5 ? 3 : 1;
        p.ratPot = Math.max(0, p.ratPot - potential);
        p.ratDurability = Math.max(0, p.ratDurability - durability);
    }

    private void report(League l, Type type, boolean medical) {
        String who = player.team.getName() + " " + player.position + " " + player.name;
        String out = isSeasonEnding() ? "is out for the season" : "will miss " + AwardText.count(duration, "week");
        boolean star = player.ratOvr >= 85 && duration >= 4;
        if (star || medical && (player.team.isUserControlled() || player.ratOvr > 79)
                || isSeasonEnding() && player.team.isUserControlled()) {
            l.addNewsStory(l.currentWeek + 1, (medical ? "Medical Redshirt>" : "Injury Report>") + who + " suffered "
                    + type.phrase + " and " + out + "."
                    + (medical ? " He has been granted a medical redshirt and keeps his year of eligibility." : ""));
            l.addNewsHeadline(who + " suffered " + type.phrase + " and " + out + ".");
        }
    }

    public int getDuration() {
        return duration;
    }

    public String getDescription() {
        return description;
    }

    Area area() {
        Type t = Type.named(description);
        return t == null ? null : t.area;
    }

    public boolean isSeasonEnding() {
        return duration >= PlayerStatusCopy.SEASON_WEEKS;
    }

    /** Playing on it made it worse: out again, for longer. */
    void aggravate(int weeks) {
        duration += weeks;
        fresh = true;
        player.isInjured = true;
        player.ratDurability = Math.max(0, player.ratDurability - 1);
    }

    public void advanceGame(int weeks) {
        if (fresh && weeks > 0) {
            fresh = false;
            weeks--;
        }
        duration -= weeks;
        if (duration <= 0) {
            // Done with injury
            player.isInjured = false;
            player.injury = null;
        }
    }

    public String toString() {
        return PlayerStatusCopy.injuryDetail(this, player != null && player.isMedicalRS);
    }
}
