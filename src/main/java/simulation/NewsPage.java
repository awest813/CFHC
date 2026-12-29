package simulation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One page of the league's news, arranged for reading: your team first, then the big stories, what is
 * coming up, rankings, coaching, players and the rest. A dozen stories of the same kind ("Injury
 * Report") become one with a line each. The shells only draw it; stories themselves stay
 * {@code "Headline>Body"} strings in {@link League#getNewsStories()}, so old saves read the same.
 */
public final class NewsPage {

    /** Lines a shell shows before "Show all"; a list just over it is shown whole. */
    private static final int PREVIEW = 6;
    private static final int PREVIEW_RANKING = 10;

    /** One entry of a list; {@code yours} when it is about the user's team. */
    public record Line(String text, boolean yours) {
    }

    /** A headline with prose (a line break between paragraphs), a list, or both. */
    public record Story(String title, String text, List<Line> lines, int preview) {
        /** True when only the first {@link #preview} lines should show until asked for the rest. */
        public boolean isLong() {
            return lines.size() > preview + 2;
        }

        /** What to show before "Show all": the top of the list, and your team's lines wherever they are. */
        public List<Line> shortList() {
            if (!isLong()) return lines;
            List<Line> out = new ArrayList<>(lines.subList(0, preview));
            for (Line line : lines.subList(preview, lines.size())) if (line.yours()) out.add(line);
            return out;
        }
    }

    public record Section(String title, List<Story> stories) {
    }

    static final String TOP = "Top stories";
    private static final String NEXT = "Coming up";
    private static final String POLLS = "Rankings";
    private static final String COACHES = "Coaching";
    private static final String PLAYERS = "Players";
    private static final String LEAGUE = "Around the league";
    private static final List<String> ORDER = List.of(TOP, NEXT, POLLS, COACHES, PLAYERS, LEAGUE);

    /** Which headlines belong together, where, and how one of them reads as a line; null keeps the story whole. */
    private record Kind(Pattern headline, String section, String title, BiFunction<String, String, String> line) {
    }

    private static final String TEAM = "((?:#\\d+ )?[^#]+?)";

    private static final List<Kind> KINDS = List.of(
            story(".* wins the National Championship!", TOP, null),
            list("Upset! .*", TOP, "Upsets", b -> rewrite(b,
                    TEAM + " was able to pull off the upset (at home|on the road) against " + TEAM + ", winning (\\d+) to (\\d+)\\.",
                    m -> m.group(1) + " beat " + m.group(3) + ", " + score(m, 4) + (m.group(2).equals("at home") ? "" : " on the road"))),
            listOf("#\\d+ .* defeats #\\d+ .*", TOP, "Ranked v ranked", (h, b) -> rewrite(b, ".*? (\\d+) - (\\d+),.*",
                    m -> h.replace(" defeats ", " beat ") + ", " + score(m, 1))),
            list(".* wins the (?:First Round|Second Round|Quarterfinal|Semifinal|Semis, .*)!", TOP, "Playoff results", NewsPage::beat),
            list(".* wins the .* Bowl!", TOP, "Bowl results", b -> rewrite(b, TEAM + " defeats " + TEAM + " in the (.+?), winning (\\d+) to (\\d+)\\.",
                    m -> m.group(3) + ": " + m.group(1) + " beat " + m.group(2) + ", " + score(m, 4))),
            listOf(".* wins the .*!", TOP, "Champions", (h, b) -> h.replaceFirst(".* wins the (.*)!", "$1") + ": " + champion(b)),
            list("Undefeated no more!.*", TOP, "Unbeaten no more", b -> rewrite(b,
                    "(.+?) hands (.+?) their first loss of the season, winning (\\d+) to (\\d+)\\.",
                    m -> m.group(2) + " lost to " + m.group(1) + ", " + score(m, 3))),
            list("\\d+OT Thriller!", TOP, "Overtime thrillers", b -> rewrite(b,
                    "(.+?) and (.+?) played .* went to (\\d+) overtimes, with (.+?) finally .* (\\d+) to (\\d+)\\.",
                    m -> (m.group(1).startsWith(m.group(4) + " (") ? m.group(1) + " beat " + m.group(2) : m.group(2) + " beat " + m.group(1))
                            + ", " + score(m, 5) + " in " + m.group(3) + " overtimes")),
            story(".* of the Year.*", TOP, null),

            listOf("(?:Upcoming Game|Kick-Off): .*", NEXT, "Games to watch", (h, b) -> h.substring(h.indexOf(':') + 2).replace(" vs ", " at ")),
            listOf("Upcoming: .* Championship Game", NEXT, "Conference championship games",
                    (h, b) -> h.replaceFirst("Upcoming: (.*) Championship Game", "$1") + ": "
                            + rewrite(b, "(.+?) will host (.+?) in the conference .*", m -> m.group(2) + " at " + m.group(1))),
            list("(?:Upcoming (?:First|Second) Round Playoff Game|Quarterfinal Match-up Announced|Semifinal Match-up Announced)!", NEXT,
                    "Playoff games", b -> rewrite(b, TEAM + " (?:will battle with|will take on|and) " + TEAM + "(?: will play each other)? in the .*",
                            m -> m.group(1) + " v " + m.group(2))),
            list("(?!Playoff Teams).* Announced!", NEXT, "Bowl games", b -> rewrite(b,
                    TEAM + " will compete with " + TEAM + " in the \\d+ (.+)!", m -> m.group(3) + ": " + m.group(1) + " v " + m.group(2))),
            list("Bowl Bids", NEXT, "Conference pairings", b -> rewrite(b,
                    ".* bids to the (.+?) \u2014 a showcase pairing of the (.+) and (.+)\\.", m -> m.group(1) + ": " + m.group(2) + " v " + m.group(3))),
            story("(?:The )?Upcoming National Title Game!|Playoff Teams Announced!", NEXT, null),

            story("Committee .*", POLLS, "Playoff committee"),
            story("New Top 25 Released", POLLS, "Top 25"),
            story("Media Polls", POLLS, null),
            story("Conference Prestige", POLLS, "Conference prestige"),

            list("(?:Polarizing )?Head Coach (?:Firing|Bought Out) at .*", COACHES, "Head coaches fired", b -> rewrite(b,
                    "(.+?) has fired their head coach, (.+?)(?:, with| after| despite) .*?(?:The buyout is estimated at (\\$[\\d.]+[MK]?)\\.)?",
                    m -> m.group(1) + ": " + m.group(2) + (m.group(3) == null ? "" : ", " + m.group(3) + " buyout"))),
            list("(?:Rising Star Head Coach Hired|Coaching Switch|Coaching Promotion|Coaching Hire|Return to the Sidelines): .*",
                    COACHES, "New head coaches", NewsPage::headCoachHire),
            list(".* (?:Extension|Contract Awarded)!|2-Year Prove-It Contract .*", COACHES, "Contracts", b -> rewrite(b,
                    "(.+?) has (?:extended their head coach, |(?:given )?an additional (?:2-year contract to )?)(.+?)(?: for (\\d+) additional.*| despite .*)",
                    m -> m.group(1) + ": " + m.group(2) + ", " + (m.group(3) == null ? "2" : m.group(3)) + " more years")),
            list("Coordinator Firing at .*|.* New HC Lets [OD]C Go", COACHES, "Coordinators let go", b -> {
                String s = rewrite(b, "(.+?) has fired their (OC|DC), (.+?) (?:after|despite) .*", m -> m.group(1) + ": " + m.group(2) + " " + m.group(3));
                return !s.equals(b) ? s : rewrite(b, "(?:The )?(.+?) ha(?:s|ve) let go of their (OC|DC) (.+?) after .*",
                        m -> m.group(1) + ": " + m.group(2) + " " + m.group(3) + " (new head coach)");
            }),
            list("(?:Off|Def) Coord Change: .*", COACHES, "New coordinators", b -> rewrite(b,
                    "After an extensive search for a new coordinator, (.+?) has hired (.+?) to lead the (offense|defense)\\.",
                    m -> m.group(1) + ": " + m.group(2) + ", " + m.group(3))),
            list("Replacement Promoted: .*", COACHES, "Promoted from within", b -> rewrite(b,
                    "(.+?) hopes to continue .* (?:(?:his )?assistant coach|his Coordinator) (.+?) to the (Off Coordinator|Def Coordinator|head coaching) job .*",
                    m -> m.group(1) + ": " + m.group(2) + ", " + switch (m.group(3)) {
                        case "Off Coordinator" -> "offense";
                        case "Def Coordinator" -> "defense";
                        default -> "head coach";
                    })),
            list(".* (?:Coaching|Coordinator) Retirement", COACHES, "Retirements", b -> b),
            list("Head Coach Rumor Mill|Coordinator Advancement Rumor", COACHES, "Rumors", NewsPage::rumor),
            list("Coaching Hot Seat: .*", COACHES, "On the hot seat", b -> {
                String s = rewrite(b, "Head Coach (.+?)'s future is in jeopardy at (.+? \\(\\d+-\\d+\\))\\..*", m -> m.group(2) + ": " + m.group(1));
                return !s.equals(b) ? s : rewrite(b, "Head Coach (.+?) has struggled over the course of (?:his current|this) contract with (.+?) and has failed .*",
                        m -> m.group(2).replaceFirst(" \\(0-0\\)$", "") + ": " + m.group(1)
                                + (b.contains("final") ? ", final year of the contract" : ", could be bought out"));
            }),
            list("Coaching Rising Star: .*", COACHES, "Rising stars", b -> rewrite(b,
                    "(.+?) head coach (.+?) has been building a strong program .*", m -> m.group(1).replaceFirst(" \\(0-0\\)$", "") + ": " + m.group(2))),
            story("Coaching .*|FIRED!.*", COACHES, null),

            list("Portal Entry: .*", PLAYERS, "Entering the portal", b -> rewrite(b,
                    "(\\w+) (\\w+ .+?) \\((\\d+)\\) has entered the transfer portal from (.+?)\\. (.*)",
                    m -> m.group(4) + " " + m.group(2) + " (" + m.group(3) + ", " + m.group(1) + ")"
                            // Nearly every player in the league news leaves for this; the others are yours.
                            + (m.group(5).startsWith("Bigger programs") ? "" : ". " + m.group(5)))),
            list(".* Transfer News", PLAYERS, "Notable transfers", b -> rewrite(b,
                    "(\\w+) (\\w+ .+?) \\((\\d+)\\) has announced his transfer to (.+?)\\. He was previously enrolled at (.+)\\.",
                    m -> m.group(2) + " (" + m.group(3) + ", " + m.group(1) + "): " + m.group(5) + " to " + m.group(4))),
            list(".* Player Dismissed", PLAYERS, "Dismissed", b -> rewrite(b,
                    ".*, (.+?) has dismissed (.+?)\\. The player .*", m -> m.group(1) + " " + m.group(2))),
            list("Player Suspended!", PLAYERS, "Suspended", b -> rewrite(b,
                    "(.+?)'s (\\w+), (.+?) was suspended from .* the reason as: (.+?)\\. The player will be suspended for (.+)\\.",
                    m -> m.group(1) + " " + m.group(2) + " " + m.group(3) + ": " + m.group(5) + ", " + (m.group(4).equals(m.group(4).toUpperCase(java.util.Locale.ROOT))
                            ? m.group(4) : m.group(4).toLowerCase(java.util.Locale.ROOT)))),
            list("Injury Report|Medical Redshirt", PLAYERS, "Injuries", b -> b.replace(
                    " He has been granted a medical redshirt and keeps his year of eligibility.", " Medical redshirt.")),
            story("Transfers Summary", PLAYERS, "All transfers"),
            story("Impact Freshmen", PLAYERS, "Freshmen to watch"),
            story("Top Incoming .*", PLAYERS, "Best redshirts"),
            story("Player Spotlight|Draft Night|Training Camp .*|Signing Day", PLAYERS, null),

            list("RIVALRY WEEK", LEAGUE, "Rivalry games", b -> b.replaceAll("(?<=\\.) .*? now leads their trophy case .*", "")),
            list(".* TV Contract(?: Expires)?|.* TV Re-Branding|.* Annual Distribution", LEAGUE, "TV contracts", NewsPage::television),
            list("Stadium Expansion: .*", LEAGUE, "Stadium expansions", b -> rewrite(b,
                    "(.+?) has finished a stadium expansion, raising capacity to ([\\d,]+) seats\\.", m -> m.group(1) + ": " + m.group(2) + " seats")),
            story("In-Season Disciplinary Action", LEAGUE, "Discipline problems"),
            story("Post-Season Ban!|Minor Infractions!|Upgraded Facilities!|NIL Collective Investments!", LEAGUE, null));

    private NewsPage() {
    }

    /** Many stories, one list: {@code line} shortens each story's body. */
    private static Kind list(String headline, String section, String title, Function<String, String> line) {
        return new Kind(Pattern.compile(headline), section, title, (h, b) -> line.apply(b));
    }

    /** As {@link #list}, with the headline to work from too. */
    private static Kind listOf(String headline, String section, String title, BiFunction<String, String, String> line) {
        return new Kind(Pattern.compile(headline), section, title, line);
    }

    /** A story of its own, under its own headline or a shorter {@code title} that makes the intro needless. */
    private static Kind story(String headline, String section, String title) {
        return new Kind(Pattern.compile(headline), section, title, null);
    }

    /** The page's sections in reading order; empty when nothing was filed there. */
    public static List<Section> of(League league, int page) {
        List<List<String>> pages = league.getNewsStories();
        if (page < 0 || page >= pages.size()) return List.of();

        TeamMention user = new TeamMention(league);
        String yours = league.userTeam == null ? "" : league.userTeam.getName();
        Map<String, List<Filed>> sections = new LinkedHashMap<>();
        if (!yours.isEmpty()) sections.put(yours, new ArrayList<>());
        for (String s : ORDER) sections.put(s, new ArrayList<>());

        for (String raw : pages.get(page)) {
            int gt = raw.indexOf('>');
            String headline = (gt < 0 ? raw : raw.substring(0, gt)).trim();
            String body = gt < 0 ? "" : raw.substring(gt + 1).trim();
            int at = kindOf(headline);
            Kind kind = at < 0 ? null : KINDS.get(at);
            boolean mine = body.indexOf('\n') < 0 && user.in(body);
            List<Filed> section = sections.get(mine ? yours : kind == null ? TOP : kind.section());

            if (kind == null || kind.line() == null) {
                for (Story story : whole(headline, body, kind, user)) section.add(new Filed(at, story));
                continue;
            }
            Story list = null;
            for (Filed f : section) if (f.kind() == at) list = f.story();
            if (list == null) {
                list = new Story(kind.title(), "", new ArrayList<>(), PREVIEW);
                section.add(new Filed(at, list));
            }
            Line line = new Line(kind.line().apply(headline, body), mine);
            // The worst injuries lead their list.
            int season = 0;
            while (season < list.lines().size() && list.lines().get(season).text().contains("out for the season")) season++;
            list.lines().add(line.text().contains("out for the season") ? season : list.lines().size(), line);
        }

        List<Section> out = new ArrayList<>();
        sections.forEach((title, filed) -> {
            if (filed.isEmpty()) return;
            filed.sort(java.util.Comparator.comparingInt(Filed::kind)); // the same order every week
            out.add(new Section(title, stories(filed)));
        });
        return out;
    }

    private record Filed(int kind, Story story) {
    }

    private static List<Story> stories(List<Filed> filed) {
        List<Story> out = new ArrayList<>();
        for (Filed f : filed) out.add(f.story());
        return out; // Stream.toList() needs Android 14
    }

    /** The pages worth opening, oldest first: those with news, up to this week. Never empty in a running league. */
    public static List<Integer> pages(League league) {
        List<Integer> out = new ArrayList<>();
        List<List<String>> all = league.getNewsStories();
        for (int i = 0; i < all.size() && i <= league.currentWeek; i++) {
            if (!all.get(i).isEmpty()) out.add(i);
        }
        return out;
    }

    private static int kindOf(String headline) {
        for (int i = 0; i < KINDS.size(); i++) {
            if (KINDS.get(i).headline().matcher(headline).matches()) return i;
        }
        return -1;
    }

    /** A story told whole: prose, or a list ("Intro:\n\n1. Alabama (3-0)\n...") split into its lines. */
    private static List<Story> whole(String headline, String body, Kind kind, TeamMention user) {
        String title = kind == null || kind.title() == null ? headline : kind.title();
        if (body.indexOf('\n') < 0) {
            // A list whose names never came ("These teams had issues:") says nothing.
            return body.endsWith(":") ? List.of() : List.of(new Story(title, body, List.of(), PREVIEW));
        }
        List<String> rows = new ArrayList<>();
        for (String row : body.split("\n")) {
            if (!row.isBlank()) rows.add(row.trim());
        }
        if (kind == null && rows.stream().filter(r -> r.matches(".*[.!]")).count() * 2 > rows.size()) {
            return List.of(new Story(title, String.join("\n", rows), List.of(), PREVIEW)); // paragraphs, not a list
        }
        String intro = rows.get(0).length() > 24 && rows.get(0).matches(".*[.:!]") ? rows.remove(0) : "";
        if (headline.equals("In-Season Disciplinary Action")) {
            return List.of(new Story(title, String.join(", ", rows) + ".", List.of(), PREVIEW));
        }
        if (!title.equals(headline)) intro = "";

        int preview = kind == null ? Integer.MAX_VALUE / 2 : kind.section().equals(POLLS) ? PREVIEW_RANKING : PREVIEW;
        List<Story> out = new ArrayList<>();
        Story current = null;
        for (String row : rows) {
            if (kind != null && row.endsWith(" Top 10:")) { // two polls in one story
                current = null;
                title = row.substring(0, row.length() - 1);
                continue;
            }
            if (current == null) {
                current = new Story(title, intro, new ArrayList<>(), preview);
                out.add(current);
            }
            current.lines().add(new Line(row, user.in(row)));
        }
        return out;
    }

    // ------------------------------------------------------------ one story, one line

    /** The rewritten body, or the body itself when a story is worded another way (older saves). */
    private static String rewrite(String body, String pattern, Function<Matcher, String> to) {
        Matcher m = Pattern.compile(pattern).matcher(body);
        return m.matches() ? to.apply(m) : body;
    }

    private static String score(Matcher m, int group) {
        return m.group(group) + "-" + m.group(group + 1);
    }

    /** "#8 Alabama defeats #9 UCLA in the First Round, winning 42 to 24." */
    private static String beat(String body) {
        return rewrite(body, TEAM + " defeats " + TEAM + " in the (.+?), winning (\\d+) to (\\d+)\\..*",
                m -> m.group(1) + " beat " + m.group(2) + ", " + score(m, 4));
    }

    private static String champion(String body) {
        String s = rewrite(body, TEAM + " finished first in the .+? standings at (\\d+-\\d+)\\.", m -> m.group(1) + ", " + m.group(2));
        if (!s.equals(body)) return s;
        return rewrite(body, TEAM + " (?:took care of business|surprised many) in the conference championship against " + TEAM
                + ", winning (at home|on the road) with a score of (\\d+) to (\\d+)\\.", m -> m.group(1) + " beat " + m.group(2) + ", " + score(m, 4));
    }

    private static String headCoachHire(String body) {
        String s = rewrite(body, "Coach (.+?) (?:has announced his departure from|is leaving) (.+?) after being selected by (.+?) as their new head coach\\..*",
                m -> m.group(3) + ": " + m.group(1) + ", from " + m.group(2));
        if (!s.equals(body)) return s;
        s = rewrite(body, "Following the departure .*?, ((?:#\\d+ )?[^,]+?) has promoted assistant (.+?) to lead the team\\.",
                m -> m.group(1) + ": " + m.group(2) + ", promoted from within");
        if (!s.equals(body)) return s;
        return rewrite(body, "After an extensive search for a new head coach, (.+?) has hired (.+?) to lead the team\\.(.*)", m -> {
            String past = m.group(3);
            Matcher from = Pattern.compile("previously coached at (.+?), before").matcher(past);
            return m.group(1) + ": " + m.group(2) + (from.find() ? ", let go by " + from.group(1)
                    : past.contains("out of football") ? ", back in football" : "");
        });
    }

    private static String rumor(String body) {
        String s = rewrite(body, "After another successful season at (.+?), (\\d+) year (?:old )?(head coach|OC|DC) (.+?) has (?:sparked|moved) .*",
                m -> m.group(1) + " " + m.group(3) + " " + m.group(4) + ", " + m.group(2) + ", is a candidate for head jobs");
        return s;
    }

    private static String television(String body) {
        String s = rewrite(body, "A new television contract has been worked out with the (.+?) conference\\. .* is for (\\d+) years(.*?),? and will .* up to (\\$\\d+) .*",
                m -> m.group(1) + ": " + m.group(2) + " years" + m.group(3) + ", up to " + m.group(4) + " a season for each team");
        if (!s.equals(body)) return s;
        s = rewrite(body, "The (.+?) conference has announced .* known as (.+)\\.", m -> m.group(1) + ": the network is now " + m.group(2));
        if (!s.equals(body)) return s;
        s = rewrite(body, "Each member of the (.+?) Conference will be receiving (\\$\\d+) .* expire in (\\d+) years\\.",
                m -> m.group(1) + ": " + m.group(2) + " to each team, contract ends in " + m.group(3) + (m.group(3).equals("1") ? " year" : " years"));
        if (!s.equals(body)) return s;
        return rewrite(body, "The parent company of the (.+?) Network .*", m -> m.group(1) + ": no deal, so no TV money until next season's talks");
    }

    // ------------------------------------------------------------ is it about your team?

    /**
     * Finds the user's team in a sentence without tripping over longer names ("Miami OH", "Michigan
     * State") or players and coaches who share the name ("QB Kamar Rice", "Troy Smith").
     */
    static final class TeamMention {
        private final String name;
        private final List<String> longer = new ArrayList<>();

        TeamMention(League league) {
            name = league.userTeam == null ? "" : league.userTeam.getName();
            for (Team t : league.getTeamList()) {
                if (!t.getName().equals(name) && t.getName().contains(name)) longer.add(t.getName());
            }
        }

        boolean in(String text) {
            if (name.isEmpty()) return false;
            for (String other : longer) text = text.replace(other, "...");
            for (int at = text.indexOf(name); at >= 0; at = text.indexOf(name, at + 1)) {
                int end = at + name.length();
                if (at > 0 && Character.isLetterOrDigit(text.charAt(at - 1))) continue;
                if (end < text.length() && Character.isLetterOrDigit(text.charAt(end))) continue;
                if (!partOfAName(text.substring(0, at), text.substring(end))) return true;
            }
            return false;
        }

        /** "Kamar Rice" and "Troy Smith" are people; "Congratulations Rice", "#4 Rice" and "Rice LB" are not. */
        private static boolean partOfAName(String before, String after) {
            Matcher first = Pattern.compile("(\\w+) $").matcher(before);
            if (first.find() && first.group(1).matches("[A-Z][a-z]+") && !first.group(1).matches("The|Congratulations")) return true;
            return Pattern.compile("^ [A-Z][a-z]").matcher(after).find();
        }
    }
}
