package desktop;

import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * Card grid for the home screen: 2 to 4 columns so no card gets too narrow, and
 * each row as tall as its tallest card. The scroll pane around it scrolls when
 * the rows don't fit; on a tall window the rows share the spare height.
 */
final class DashboardCardGrid extends JPanel implements Scrollable {

    static final int GAP = 12;
    static final int MIN_CARD_WIDTH = 300;
    private static final int MAX_COLUMNS = 4;
    private static final int MIN_COLUMNS = 2;

    DashboardCardGrid() {
        setLayout(new CardGridLayout());
        setOpaque(false);
    }

    /** Column count that keeps every card at least {@link #MIN_CARD_WIDTH} wide. */
    static int columnsFor(int width) {
        int cols = (width + GAP) / (MIN_CARD_WIDTH + GAP);
        return Math.max(MIN_COLUMNS, Math.min(MAX_COLUMNS, cols));
    }

    private int availableWidth() {
        Container parent = getParent();
        if (parent instanceof JViewport viewport && viewport.getWidth() > 0) {
            return viewport.getWidth();
        }
        return getWidth() > 0 ? getWidth() : MAX_COLUMNS * (MIN_CARD_WIDTH + GAP);
    }

    private List<Component> visibleCards() {
        List<Component> cards = new ArrayList<>();
        for (Component c : getComponents()) {
            if (c.isVisible()) {
                cards.add(c);
            }
        }
        return cards;
    }

    /** Height of each row: its tallest card. */
    private int[] rowHeights(List<Component> cards, int cols) {
        int[] heights = new int[rowsFor(cards.size(), cols)];
        for (int i = 0; i < cards.size(); i++) {
            heights[i / cols] = Math.max(heights[i / cols], cards.get(i).getPreferredSize().height);
        }
        return heights;
    }

    private static int rowsFor(int cardCount, int cols) {
        return Math.max(1, (cardCount + cols - 1) / cols);
    }

    @Override
    public Dimension getPreferredSize() {
        int width = availableWidth();
        int height = -GAP;
        for (int h : rowHeights(visibleCards(), columnsFor(width))) {
            height += h + GAP;
        }
        return new Dimension(width, Math.max(0, height));
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        return 24;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        return Math.max(24, visibleRect.height - 48);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        // Fill the viewport when it is taller than the minimum grid; scroll otherwise.
        Container parent = getParent();
        return parent instanceof JViewport viewport
                && viewport.getHeight() > getPreferredSize().height;
    }

    /** A partial last row shares the full width. */
    private final class CardGridLayout implements LayoutManager {

        @Override
        public void addLayoutComponent(String name, Component comp) {}

        @Override
        public void removeLayoutComponent(Component comp) {}

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            return getPreferredSize();
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return new Dimension(MIN_COLUMNS * MIN_CARD_WIDTH, 0);
        }

        @Override
        public void layoutContainer(Container parent) {
            Insets in = parent.getInsets();
            int width = parent.getWidth() - in.left - in.right;
            int height = parent.getHeight() - in.top - in.bottom;
            List<Component> cards = visibleCards();
            if (cards.isEmpty() || width <= 0) {
                return;
            }
            int cols = columnsFor(width);
            int[] heights = rowHeights(cards, cols);
            int used = (heights.length - 1) * GAP;
            for (int h : heights) used += h;
            int spare = Math.max(0, height - used) / heights.length;
            int y = in.top;
            for (int r = 0; r < heights.length; r++) {
                int first = r * cols;
                int count = Math.min(cols, cards.size() - first);
                for (int i = 0; i < count; i++) {
                    // Integer-exact column edges so the right edge never drifts.
                    int x0 = i * (width + GAP) / count;
                    int x1 = (i + 1) * (width + GAP) / count - GAP;
                    cards.get(first + i).setBounds(in.left + x0, y, x1 - x0, heights[r] + spare);
                }
                y += heights[r] + spare + GAP;
            }
        }
    }
}
