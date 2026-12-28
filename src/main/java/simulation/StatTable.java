package simulation;

import java.util.List;

/**
 * A small table on a player or coach card, the same on desktop and Android.
 * Every row starts with its label and then has one value per column.
 */
public record StatTable(String title, List<String> columns, List<List<String>> rows) {
}
