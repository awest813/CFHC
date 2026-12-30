package desktop;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import simulation.Team;
import simulation.TeamColors;

/** The small parts the home screen is built from, so every card lines up the same way. */
final class Hud {

    /** Text sizes: labels, rows, card headlines, big numbers. */
    static final int LABEL = 11;
    static final int ROW = 13;
    static final int LEAD = 16;
    static final int BIG = 40;
    /** Room a link row's hover shade takes on each side of its text. */
    static final int BLEED = 8;

    private Hud() {}

    static JLabel text(String s, int size, boolean bold, Color color) {
        JLabel l = new JLabel(s);
        l.setFont(DesktopTheme.font(bold ? Font.BOLD : Font.PLAIN, size));
        l.setForeground(color);
        return l;
    }

    static JLabel row(String s) {
        return text(s, ROW, false, DesktopTheme.textPrimary());
    }

    static JLabel muted(String s) {
        return text(s, 12, false, DesktopTheme.textSecondary());
    }

    static JLabel label(String s) {
        return text(s.toUpperCase(Locale.ROOT), LABEL, true, DesktopTheme.textSecondary());
    }

    /** Figures line up in columns, so they use the monospaced face. */
    static JLabel figure(String s, Color color) {
        JLabel l = new JLabel(s, JLabel.RIGHT);
        l.setFont(DesktopTheme.mono(Font.BOLD, ROW));
        l.setForeground(color);
        return l;
    }

    /** One line: something on the left, the main text, something on the right. */
    static JPanel line(Component west, Component center, Component east) {
        JPanel p = new JPanel(new BorderLayout(10, 0));
        p.setOpaque(false);
        if (west != null) p.add(west, BorderLayout.WEST);
        if (center != null) p.add(center, BorderLayout.CENTER);
        if (east != null) p.add(east, BorderLayout.EAST);
        return p;
    }

    /** Label on the left, figure on the right. */
    static JPanel stat(String label, JLabel value) {
        return line(muted(label), null, value);
    }

    static JLabel fixed(JLabel l, int width) {
        l.setPreferredSize(new Dimension(width, l.getPreferredSize().height));
        return l;
    }

    /** Cards stack their lines from the top, each at its own height. */
    static JPanel stack(int gap) {
        JPanel p = new JPanel(new StackLayout(gap, 0));
        p.setOpaque(false);
        return p;
    }

    /** What a card holds: like {@link #stack}, lined up with the title while link rows reach past it. */
    static JPanel body(int gap) {
        JPanel p = new JPanel(new StackLayout(gap, BLEED));
        p.setOpaque(false);
        return p;
    }

    /** A hairline between rows. */
    static <T extends JComponent> T divided(T c) {
        c.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, DesktopTheme.borderSubtle()),
                BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0), c.getBorder())));
        return c;
    }

    /** Makes a component clickable, by mouse or by Tab and Enter, with a shade under the pointer or the focus. */
    static <T extends JComponent> T click(T c, String hint, Runnable action) {
        if (action == null) return c;
        MouseAdapter m = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                action.run();
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                c.putClientProperty("hud.hover", Boolean.TRUE);
                c.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                c.putClientProperty("hud.hover", null);
                c.repaint();
            }
        };
        c.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        c.setToolTipText(hint);
        c.getAccessibleContext().setAccessibleDescription(hint);
        c.addMouseListener(m);
        c.setFocusable(true);
        c.addFocusListener(new java.awt.event.FocusListener() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                c.scrollRectToVisible(new java.awt.Rectangle(0, 0, c.getWidth(), c.getHeight()));
                c.repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                c.repaint();
            }
        });
        javax.swing.AbstractAction press = new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                action.run();
            }
        };
        for (String key : new String[]{"ENTER", "SPACE"}) c.getInputMap().put(javax.swing.KeyStroke.getKeyStroke(key), "hud.press");
        c.getActionMap().put("hud.press", press);
        if (c.getAccessibleContext().getAccessibleName() == null) c.getAccessibleContext().setAccessibleName(words(c));
        return c;
    }

    /** Everything written in a component, for a screen reader. */
    static String words(java.awt.Container c) {
        StringBuilder out = new StringBuilder();
        for (Component child : c.getComponents()) {
            String s = child instanceof JLabel l && l.getText() != null ? l.getText().replace("<br>", " ").replaceAll("<[^>]*>", "")
                    .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
                    : child instanceof java.awt.Container inner ? words(inner) : "";
            if (s.isBlank()) continue;
            if (out.length() > 0) out.append(", ");
            out.append(s.trim());
        }
        return out.toString();
    }

    static boolean hovered(JComponent c) {
        return c.getClientProperty("hud.hover") != null || c.isFocusOwner();
    }

    /** A clickable list row that lights up under the pointer. */
    static JPanel linkRow(Component west, Component center, Component east, String hint, Runnable action) {
        JPanel p = new JPanel(new BorderLayout(10, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                if (hovered(this)) {
                    Graphics2D g2 = smooth(g);
                    g2.setColor(DesktopTheme.tableHoverTint());
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                    if (isFocusOwner()) { // a shade alone is too faint to find with the keyboard
                        g2.setColor(DesktopTheme.textPrimary());
                        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                    }
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        };
        p.setOpaque(false);
        p.setBorder(BorderFactory.createEmptyBorder(4, BLEED, 4, BLEED));
        if (west != null) p.add(west, BorderLayout.WEST);
        if (center != null) p.add(center, BorderLayout.CENTER);
        if (east != null) p.add(east, BorderLayout.EAST);
        p.putClientProperty("hud.link", Boolean.TRUE);
        return click(p, hint, action);
    }

    /** Thin rounded meter for a 0-100 value. */
    static JComponent meter(int value, Color color) {
        JPanel c = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = smooth(g);
                int h = 6;
                int y = (getHeight() - h) / 2;
                Color track = DesktopTheme.textSecondary();
                g2.setColor(new Color(track.getRed(), track.getGreen(), track.getBlue(), 60));
                g2.fillRoundRect(0, y, getWidth(), h, h, h);
                g2.setColor(color);
                g2.fillRoundRect(0, y, getWidth() * Math.max(0, Math.min(100, value)) / 100, h, h, h);
                g2.dispose();
            }
        };
        c.setOpaque(false);
        c.setPreferredSize(new Dimension(60, 16));
        return c;
    }

    /** Text that wraps at {@code width}: a label only wraps as HTML. */
    static JLabel wrapped(String s, int width, Color color) {
        JLabel l = row("<html><div style='width:" + width + "px'>"
                + s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>") + "</div></html>");
        l.setForeground(color);
        return l;
    }

    static CustomCardPanel card(String title, JPanel body) {
        CustomCardPanel card = new CustomCardPanel(title);
        card.getContentArea().add(body, BorderLayout.CENTER);
        return card;
    }

    /** A column of cards that fills a dialog. */
    static JPanel page() {
        JPanel page = stack(12);
        page.setOpaque(true);
        page.setBackground(DesktopTheme.windowBackground());
        page.setBorder(BorderFactory.createEmptyBorder(16, 16, 8, 16));
        return page;
    }

    /** A screen: its title, optional controls under it, and content that scrolls. */
    static JPanel screen(String title, String subtitle, JComponent controls, JPanel content) {
        JPanel screen = new JPanel(new BorderLayout(0, 8));
        DesktopTheme.styleTabRoot(screen);
        screen.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JPanel top = new JPanel(new BorderLayout(0, 4));
        top.setOpaque(false);
        top.add(DesktopTheme.buildScreenHeader(title, subtitle), BorderLayout.NORTH);
        if (controls != null) top.add(controls, BorderLayout.SOUTH);
        screen.add(top, BorderLayout.NORTH);
        screen.add(scroll(new Anchor(content)), BorderLayout.CENTER);
        return screen;
    }

    static javax.swing.JScrollPane scroll(JComponent content) {
        javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(content instanceof javax.swing.Scrollable ? content : new Anchor(content),
                javax.swing.JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, javax.swing.JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(DesktopTheme.windowBackground());
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        return scroll;
    }

    /** Cards in two columns, each going to whichever is shorter so far. */
    static JPanel columns(java.util.List<? extends JComponent> cards) {
        JPanel left = stack(12);
        JPanel right = stack(12);
        for (JComponent card : cards) {
            (left.getPreferredSize().height <= right.getPreferredSize().height ? left : right).add(card);
        }
        JPanel both = new JPanel(new java.awt.GridLayout(1, 2, 12, 0));
        both.setOpaque(false);
        both.add(left);
        both.add(right);
        return both;
    }

    /** A bold line over a muted one. */
    static JPanel twoLines(String title, String detail, boolean accent) {
        JPanel p = stack(1);
        p.add(text(title, ROW, true, accent ? DesktopTheme.successGreen() : DesktopTheme.textPrimary()));
        if (!detail.isEmpty()) p.add(muted(detail));
        return p;
    }

    /** A fixed-width rank, so the names after it line up. */
    static JLabel rank(int rank) {
        return fixed(figure(rank > 0 ? String.valueOf(rank) : "", DesktopTheme.textSecondary()), 28);
    }

    /** A button that keeps its place in a row, and its height, even while it is hidden. */
    static JPanel steady(JComponent button) {
        JPanel p = new JPanel(new java.awt.GridBagLayout());
        p.setOpaque(false);
        if (button != null) {
            p.add(button);
            p.setPreferredSize(button.getPreferredSize());
        }
        return p;
    }

    /** Shows {@link #page} in a dialog that scrolls, with a Close button. */
    static void showPage(java.awt.Window owner, String title, JPanel page, int width, int height) {
        javax.swing.JButton close = new javax.swing.JButton("Close");
        DesktopTheme.styleSecondaryButton(close);
        javax.swing.JDialog d = dialog(owner, title, page, width, height, close);
        close.addActionListener(e -> d.dispose());
        d.setVisible(true);
    }

    /** A modal dialog around {@link #page}, not shown yet; {@code buttons} line up on the right, the default one last. */
    static javax.swing.JDialog dialog(java.awt.Window owner, String title, JPanel page, int width, int height,
                                      javax.swing.JButton... buttons) {
        javax.swing.JDialog d = new javax.swing.JDialog(owner, title, java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        d.setLayout(new BorderLayout());
        DesktopTheme.styleDialogContentPane(d.getContentPane());
        DesktopTheme.applyWindowIcon(d);
        javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(new Anchor(page),
                javax.swing.JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, javax.swing.JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(DesktopTheme.windowBackground());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        d.add(scroll, BorderLayout.CENTER);
        if (buttons.length > 0) {
            JPanel footer = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 8, 0));
            footer.setOpaque(false);
            footer.setBorder(BorderFactory.createEmptyBorder(8, 8, 12, 8));
            for (javax.swing.JButton b : buttons) footer.add(b);
            d.add(footer, BorderLayout.SOUTH);
            DesktopTheme.installDialogKeys(d, buttons[buttons.length - 1]);
        }
        d.pack();
        // As tall as the page needs, up to the given height.
        d.setSize(width, Math.min(height, d.getPreferredSize().height + 8));
        d.setLocationRelativeTo(owner);
        return d;
    }

    /** A grid of facts: a muted label over a bold value. */
    static JPanel facts(int columns, String... labelsAndValues) {
        JPanel grid = new JPanel(new java.awt.GridLayout(0, columns, 12, 10));
        grid.setOpaque(false);
        for (int i = 0; i + 1 < labelsAndValues.length; i += 2) {
            JPanel cell = stack(1);
            cell.add(muted(labelsAndValues[i]));
            cell.add(text(labelsAndValues[i + 1], LEAD, true, DesktopTheme.textPrimary()));
            grid.add(cell);
        }
        return grid;
    }

    /** Five stars, the unearned ones empty. */
    static String stars(int stars) {
        int n = Math.max(0, Math.min(5, stars));
        return "\u2605".repeat(n) + "\u2606".repeat(5 - n);
    }

    static JLabel pill(String s, Color color) {
        JLabel l = new JLabel(s, JLabel.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = smooth(g);
                g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 34));
                int h = Math.min(getHeight(), getPreferredSize().height); // a tall row does not stretch it
                g2.fillRoundRect(0, (getHeight() - h) / 2, getWidth(), h, h, h);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        l.setFont(DesktopTheme.font(Font.BOLD, LABEL));
        l.setForeground(color);
        l.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));
        return l;
    }

    /** Round badge in the school's own colours. */
    static JComponent crest(Team team, int size) {
        Color fill = team != null ? TeamColors.primary(team.getAbbr()) : DesktopTheme.tableStripe();
        Color ring = team != null ? TeamColors.secondary(team.getAbbr()) : DesktopTheme.borderSubtle();
        String abbr = team != null && team.getAbbr() != null ? team.getAbbr().toUpperCase(Locale.ROOT) : "?";
        String mono = abbr.substring(0, Math.min(3, abbr.length()));
        boolean light = 0.299 * fill.getRed() + 0.587 * fill.getGreen() + 0.114 * fill.getBlue() > 160;
        JPanel c = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = smooth(g);
                int x = (getWidth() - size) / 2;
                int y = (getHeight() - size) / 2;
                g2.setColor(ring);
                g2.fillOval(x, y, size, size);
                g2.setColor(fill);
                g2.fillOval(x + 2, y + 2, size - 4, size - 4);
                g2.setColor(light ? new Color(15, 23, 42) : Color.WHITE);
                g2.setFont(DesktopTheme.font(Font.BOLD, Math.max(11, size * (mono.length() > 2 ? 28 : 34) / 100)));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(mono, x + (size - fm.stringWidth(mono)) / 2,
                        y + (size + fm.getAscent() - fm.getDescent()) / 2);
                g2.dispose();
            }
        };
        c.setOpaque(false);
        c.setPreferredSize(new Dimension(size, size));
        c.getAccessibleContext().setAccessibleName(team != null ? team.getName() : "");
        return c;
    }

    /** Green for strong, gold for average, muted below. */
    static Color ratingColor(int rating) {
        if (rating >= 80) return DesktopTheme.successGreen();
        return rating >= 65 ? DesktopTheme.warningText() : DesktopTheme.textSecondary();
    }

    static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g2;
    }

    /** Holds content at the top of a scroll pane, exactly as wide as the pane. */
    private static final class Anchor extends JPanel implements javax.swing.Scrollable {
        Anchor(JComponent content) {
            super(new BorderLayout());
            setBackground(DesktopTheme.windowBackground());
            add(content, BorderLayout.NORTH);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return visible.height;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private record StackLayout(int gap, int inset) implements LayoutManager {
        @Override
        public void addLayoutComponent(String name, Component comp) {}

        @Override
        public void removeLayoutComponent(Component comp) {}

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            Insets in = parent.getInsets();
            int w = 0;
            int h = 0;
            for (Component c : parent.getComponents()) {
                Dimension d = c.getPreferredSize();
                w = Math.max(w, d.width);
                h += d.height + (h > 0 ? gap : 0);
            }
            return new Dimension(w + in.left + in.right + 2 * inset, h + in.top + in.bottom);
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return new Dimension(0, preferredLayoutSize(parent).height);
        }

        @Override
        public void layoutContainer(Container parent) {
            Insets in = parent.getInsets();
            int y = in.top;
            for (Component c : parent.getComponents()) {
                int h = c.getPreferredSize().height;
                int side = ((JComponent) c).getClientProperty("hud.link") == null ? inset : 0;
                c.setBounds(in.left + side, y, parent.getWidth() - in.left - in.right - 2 * side, h);
                y += h + gap;
            }
        }
    }
}
