package simulation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The best marks of the league or of one school. Nothing is listed until it has been set.
 * {@link RecordBook} fills these at season's end and arranges them for the screens.
 */
public class RecordTable {

    /** Older saves wrote every unset record with this holder. */
    private static final String UNSET = "XXX%XXX";

    private final Map<String, DataRecord> records = new LinkedHashMap<>();

    /** Keeps the better mark. {@code holder} is "Name%ABBR", or "School%ABBR" for team records. */
    public void checkRecord(String key, float value, String holder, int year) {
        if (holder.split("%").length < 2) holder = holder + "% ";
        DataRecord now = records.get(key);
        boolean better = RecordBook.lowerIsBetter(key)
                ? value > 0 && (now == null || value < now.value())
                : value > (now == null ? 0 : now.value());
        if (better) records.put(key, new DataRecord(key, value, holder, year));
    }

    /** Takes over a saved record as it stands. */
    public void addRecord(DataRecord r) {
        if (r == null || r.holder() == null || UNSET.equals(r.holder())) return;
        String key = switch (r.key()) { // schools used to spell these two differently from the league
            case "Head Coach Year Score" -> "Coach Year Score";
            case "Head Coach Awards" -> "Coach Awards";
            default -> r.key();
        };
        records.put(key, new DataRecord(key, r.value(), r.holder(), r.year()));
    }

    /** The mark for {@code key}, or null when nobody has set it. */
    public DataRecord get(String key) {
        return records.get(key);
    }

    /** Everything that has been set, in a fixed order. */
    public ArrayList<DataRecord> toRecordList() {
        ArrayList<DataRecord> list = new ArrayList<>();
        for (String key : RecordBook.keys()) {
            if (records.containsKey(key)) list.add(records.get(key));
        }
        for (DataRecord r : records.values()) {
            if (!RecordBook.keys().contains(r.key())) list.add(r); // from another version of the game
        }
        return list;
    }

    void rename(String oldName, String oldAbbr, String newName, String newAbbr) {
        records.replaceAll((key, r) -> {
            int at = r.holder().lastIndexOf('%');
            if (at < 0 || !r.holder().substring(at + 1).equals(oldAbbr)) return r;
            String who = r.holder().substring(0, at);
            return new DataRecord(key, r.value(), (who.equals(oldName) ? newName : who) + "%" + newAbbr, r.year());
        });
    }

    /** Records this school set that year, like "Passing yards 4,102, Cole Hart". */
    public List<String> brokenRecords(int year, String abbr) {
        List<String> out = new ArrayList<>();
        for (DataRecord r : toRecordList()) {
            if (r.year() == year && r.holder().endsWith("%" + abbr)) {
                out.add(RecordBook.label(r.key()) + " " + RecordBook.format(r.value()) + ", " + RecordBook.holderName(r));
            }
        }
        return out;
    }
}
