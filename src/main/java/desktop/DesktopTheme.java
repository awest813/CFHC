package desktop;

import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JButton;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import javax.swing.JTree;
import javax.swing.JViewport;
import javax.swing.UIManager;
import javax.swing.border.TitledBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.prefs.Preferences;

/**
 * Light / dark appearance for the Swing desktop shell. Preference is stored in
 * {@link Preferences} so it survives restarts.
 *
 * <p>When FlatLaf is on the classpath (bundled in the desktop jar), light/dark
 * toggles install {@code FlatLightLaf} / {@code FlatDarkLaf}; otherwise the
 * system look-and-feel is kept and color hints still apply.
 */
public final class DesktopTheme {

    private static final String PREF_NODE = "cfhc/desktop";
    private static final String KEY_DARK = "dark_mode";
    private static final String KEY_HIGH_CONTRAST = "high_contrast";

    private static boolean dark;
    private static boolean highContrast;
    private static boolean loaded;

    private static Color _windowBg, _textPrimary, _textSecondary, _warningText;
    private static Color _headerBg, _confHeaderBg, _statusBg, _sidebarBg, _sidebarText;
    private static Color _sidebarSelBg, _borderSubtle, _userTeamRow, _nliBannerBg;
    private static Color _pollLeader, _tableBase, _tableStripe, _tableHdrBg, _tableHover;
    private static Color _menuBarBg, _launcherMain, _launcherFooter, _textAreaBg;
    private static Color _selectionAccent, _accentBlue, _successGreen, _dangerRed;
    private static Color _dialogSurface, _inputFieldBg, _inputListBg;

    /** Smallest text the desktop app draws. */
    private static final int MIN_FONT_SIZE = 11;
    private static final String SANS = registerFonts("Inter", Font.SANS_SERIF, "inter_regular", "inter_bold");
    private static final String MONO = registerFonts("JetBrains Mono", Font.MONOSPACED,
            "jetbrains_mono_regular", "jetbrains_mono_bold");

    private DesktopTheme() {}

    /**
     * Registers bundled faces so the app looks the same on every computer. The
     * logical "SansSerif" and "Monospaced" are Arial and Courier New on Windows.
     */
    private static String registerFonts(String family, String fallback, String... files) {
        try {
            for (String file : files) {
                try (java.io.InputStream in = openFont(file)) {
                    java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                            .registerFont(Font.createFont(Font.TRUETYPE_FONT, in));
                }
            }
            return family;
        } catch (Exception | LinkageError e) {
            simulation.PlatformLog.w("DesktopTheme", "Bundled font " + family + " unavailable: " + e.getMessage());
            return fallback;
        }
    }

    private static java.io.InputStream openFont(String file) throws java.io.IOException {
        java.io.InputStream in = DesktopTheme.class.getResourceAsStream("/fonts/" + file + ".ttf");
        if (in != null) return in;
        // Running from the source tree without the packaged resources.
        return new java.io.FileInputStream("src/main/res/font/" + file + ".ttf");
    }

    /** The app's text face. */
    public static Font font(int style, int size) {
        return new Font(SANS, style, Math.max(MIN_FONT_SIZE, size));
    }

    /** The app's face for figures. */
    public static Font mono(int style, int size) {
        return new Font(MONO, style, Math.max(MIN_FONT_SIZE, size));
    }

    /** Settings that make every stock control follow the app's palette. */
    private static java.util.Map<String, String> flatLafDefaults() {
        java.util.Map<String, String> d = new java.util.HashMap<>();
        d.put("defaultFont", "13 \"" + SANS + "\"");
        d.put("@background", hex(_windowBg));
        d.put("@foreground", hex(_textPrimary));
        d.put("@accentColor", hex(accent()));
        d.put("@selectionBackground", hex(_selectionAccent));
        d.put("@selectionForeground", "#ffffff");
        d.put("@selectionInactiveBackground", hex(_selectionAccent));
        d.put("@selectionInactiveForeground", "#ffffff");
        d.put("@componentBackground", hex(_inputFieldBg));
        d.put("@menuBackground", hex(_dialogSurface));
        d.put("Component.borderColor", hex(controlBorder()));
        d.put("Component.focusWidth", "1");
        d.put("Component.innerFocusWidth", "0");
        d.put("Component.arc", "8");
        d.put("Button.arc", "8");
        d.put("TextComponent.arc", "8");
        d.put("CheckBox.arc", "4");
        d.put("Popup.borderCornerRadius", "8");
        d.put("Button.background", hex(_tableStripe));
        d.put("Button.borderColor", hex(controlBorder()));
        d.put("ComboBox.buttonBackground", hex(_inputFieldBg));
        d.put("ComboBox.buttonStyle", "none");
        d.put("ComboBox.padding", "4,8,4,8");
        d.put("TextField.margin", "4,8,4,8");
        d.put("ScrollBar.width", "12");
        d.put("ScrollBar.track", hex(_windowBg));
        d.put("ScrollBar.thumb", hex(controlBorder()));
        d.put("ScrollBar.thumbArc", "999");
        d.put("ScrollBar.thumbInsets", "3,3,3,3");
        d.put("ScrollBar.hoverTrackColor", hex(_windowBg));
        d.put("SplitPaneDivider.style", "plain");
        d.put("SplitPane.dividerSize", "10");
        d.put("TabbedPane.underlineColor", hex(accent()));
        d.put("TabbedPane.inactiveUnderlineColor", hex(accent()));
        d.put("TabbedPane.selectedBackground", hex(_tableStripe));
        d.put("TabbedPane.hoverColor", hex(_tableHover));
        d.put("TabbedPane.contentAreaColor", hex(_borderSubtle));
        d.put("PopupMenu.borderColor", hex(controlBorder()));
        d.put("ToolTip.background", hex(_dialogSurface));
        d.put("ToolTip.foreground", hex(_textPrimary));
        return d;
    }

    /** Brand accent for controls: emerald on dark, the deep blue on light. */
    private static Color accent() {
        return dark && !highContrast ? new Color(0, 200, 104) : _selectionAccent;
    }

    /** Border of inputs and scroll thumbs: a step brighter than the hairlines. */
    private static Color controlBorder() {
        return dark && !highContrast ? new Color(51, 65, 85) : _borderSubtle;
    }

    private static String hex(Color c) {
        return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }

    private static void recache() {
        if (dark) {
            if (highContrast) {
                _windowBg = Color.BLACK;
                _textPrimary = Color.WHITE;
                _textSecondary = new Color(230, 230, 230);
                _warningText = new Color(255, 220, 80);
                _headerBg = Color.BLACK;
                _confHeaderBg = new Color(20, 20, 20);
                _statusBg = new Color(18, 18, 18);
                _sidebarBg = Color.BLACK;
                _sidebarText = Color.WHITE;
                _sidebarSelBg = new Color(0, 90, 200);
                _borderSubtle = new Color(200, 200, 200);
                _userTeamRow = new Color(0, 40, 90);
                _nliBannerBg = new Color(70, 50, 0);
                _pollLeader = new Color(28, 28, 28);
                _tableBase = Color.BLACK;
                _tableStripe = new Color(24, 24, 24);
                _tableHdrBg = new Color(36, 36, 36);
                _tableHover = new Color(40, 40, 40);
                _launcherMain = Color.BLACK;
                _launcherFooter = new Color(210, 210, 210);
                _textAreaBg = new Color(12, 12, 12);
                _menuBarBg = Color.BLACK;
            } else {
                // Dark obsidian broadcast theme. Previously this block ran
                // unconditionally (no else), overwriting the high-contrast
                // values above and making dark+HC a silent no-op.
                _windowBg = new Color(6, 12, 20);       // #060c14 midnight obsidian
                _textPrimary = new Color(248, 250, 252);
                _textSecondary = new Color(148, 163, 184);
                _warningText = new Color(245, 158, 11);  // trophy gold #f59e0b
                _headerBg = new Color(9, 18, 31);       // #09121f deep navy slate
                _confHeaderBg = new Color(13, 23, 38);
                _statusBg = new Color(5, 10, 18);
                _sidebarBg = new Color(9, 17, 28);       // #09111c obsidian sidebar
                _sidebarText = new Color(226, 232, 240);
                _sidebarSelBg = new Color(0, 230, 118, 40); // neon green selection fill
                _borderSubtle = new Color(30, 41, 59);   // #1e293b dark slate border
                _userTeamRow = new Color(0, 230, 118, 30);
                _nliBannerBg = new Color(70, 50, 0);
                _pollLeader = new Color(13, 23, 38);
                _tableBase = new Color(13, 23, 38);      // #0d1726 card slate
                _tableStripe = new Color(17, 28, 46);
                _tableHdrBg = new Color(9, 18, 31);
                _tableHover = new Color(22, 36, 59);
                _launcherMain = new Color(6, 12, 20);
                _launcherFooter = new Color(130, 145, 166); // was 100,116,139: 4.1:1 on the launcher, now ~6:1 (WCAG AA)
                _textAreaBg = new Color(13, 23, 38);
                _menuBarBg = new Color(9, 18, 31);
            }
        } else if (highContrast) {
            _windowBg = Color.WHITE;
            _textPrimary = Color.BLACK;
            _textSecondary = new Color(20, 20, 20);
            _warningText = new Color(120, 60, 0);
            _headerBg = Color.BLACK;
            _confHeaderBg = new Color(20, 20, 20);
            _statusBg = Color.WHITE;
            _sidebarBg = Color.WHITE;
            _sidebarText = Color.BLACK;
            _sidebarSelBg = new Color(0, 70, 160);
            _borderSubtle = Color.BLACK;
            _userTeamRow = new Color(200, 220, 255);
            _nliBannerBg = new Color(255, 240, 180);
            _pollLeader = new Color(235, 235, 235);
            _tableBase = Color.WHITE;
            _tableStripe = new Color(235, 235, 235);
            _tableHdrBg = new Color(220, 220, 220);
            _tableHover = new Color(210, 210, 210);
            _launcherMain = Color.WHITE;
            _launcherFooter = Color.BLACK;
            _textAreaBg = Color.WHITE;
            _menuBarBg = Color.WHITE;
        } else {
            _windowBg = Color.WHITE;
            _textPrimary = Color.BLACK;
            _textSecondary = new Color(80, 80, 80);
            _warningText = new Color(150, 90, 0);
            _headerBg = new Color(33, 37, 41);
            _confHeaderBg = new Color(52, 58, 64);
            _statusBg = new Color(240, 240, 240);
            _sidebarBg = new Color(246, 248, 251);
            _sidebarText = new Color(35, 42, 50);
            _sidebarSelBg = new Color(50, 100, 180);
            _borderSubtle = new Color(203, 213, 225); // slate-300: visible but not heavy on white
            _userTeamRow = new Color(220, 235, 255);
            _nliBannerBg = new Color(255, 248, 220);
            _pollLeader = new Color(245, 245, 250);
            _tableBase = Color.WHITE;
            _tableStripe = new Color(245, 247, 250);
            _tableHdrBg = new Color(240, 242, 245);
            _tableHover = new Color(235, 238, 244);
            _launcherMain = Color.WHITE;
            _launcherFooter = Color.LIGHT_GRAY;
            _textAreaBg = Color.WHITE;
            Color def = UIManager.getColor("MenuBar.background");
            _menuBarBg = def != null ? def : new Color(240, 240, 240);
        }
        // Dark selection is a deep emerald so white row text stays readable and
// matches the sidebar. Light and high-contrast keep a saturated blue.
_selectionAccent = highContrast
        ? new Color(0, 70, 160)
        : (dark ? new Color(0, 110, 72) : new Color(50, 100, 180));
        _accentBlue = highContrast ? new Color(0, 90, 200) : new Color(52, 152, 219);
        // Each theme's own shade, so both stay readable on its background.
        _successGreen = dark ? (highContrast ? new Color(74, 222, 128) : new Color(46, 204, 113))
                : (highContrast ? new Color(0, 100, 40) : new Color(21, 128, 61));
        _dangerRed = dark ? (highContrast ? new Color(255, 120, 110) : new Color(240, 90, 74))
                : (highContrast ? new Color(150, 0, 0) : new Color(185, 28, 28));
        _dialogSurface = dark
                ? (highContrast ? Color.BLACK : new Color(25, 32, 45))
                : (highContrast ? Color.WHITE : new Color(246, 248, 251));
        _inputFieldBg = dark
                ? (highContrast ? new Color(20, 20, 20) : new Color(9, 18, 31))
                : Color.WHITE;
        _inputListBg = dark
                ? (highContrast ? new Color(16, 16, 16) : new Color(13, 23, 38))
                : Color.WHITE;
    }

    /**
     * Reads stored preference, installs FlatLaf when available, and applies
     * {@link UIManager} hints. Call once at startup (see {@link Main#main}).
     */
    public static void load() {
        if (!loaded) {
            loaded = true;
            Preferences p = Preferences.userRoot().node(PREF_NODE);
            dark = p.getBoolean(KEY_DARK, true);
            highContrast = p.getBoolean(KEY_HIGH_CONTRAST, false);
        }
        recache();
        installLookAndFeel();
        applyGlobalHints();
    }

    public static boolean isDark() {
        return dark;
    }

    public static boolean isHighContrast() {
        return highContrast;
    }

    /**
     * @return {@code true} when FlatLaf was installed; {@code false} when falling
     *         back to the system (or default) look-and-feel.
     */
    public static boolean installLookAndFeel() {
        try {
            com.formdev.flatlaf.FlatLaf.setGlobalExtraDefaults(flatLafDefaults());
            if (dark) {
                com.formdev.flatlaf.FlatDarkLaf.setup();
            } else {
                com.formdev.flatlaf.FlatLightLaf.setup();
            }
            return true;
        } catch (Throwable t) {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // Keep whatever LAF is already installed.
            }
            return false;
        }
    }

    public static void setDark(boolean value) {
        if (dark == value) {
            return;
        }
        dark = value;
        Preferences.userRoot().node(PREF_NODE).putBoolean(KEY_DARK, value);
        recache();
        installLookAndFeel();
        applyGlobalHints();
    }

    public static void setHighContrast(boolean value) {
        if (highContrast == value) {
            return;
        }
        highContrast = value;
        Preferences.userRoot().node(PREF_NODE).putBoolean(KEY_HIGH_CONTRAST, value);
        recache();
        installLookAndFeel();
        applyGlobalHints();
    }

    /**
     * Best-effort hints so system LAF dialogs ( JOptionPane, file chooser panels )
     * stay readable in dark mode.
     */
    private static void applyGlobalHints() {
        if (dark) {
            Color bg = windowBackground();
            Color fg = textPrimary();
            UIManager.put("OptionPane.background", bg);
            UIManager.put("Panel.background", bg);
            UIManager.put("Label.foreground", fg);
            UIManager.put("TextField.background", _inputFieldBg);
            UIManager.put("TextField.foreground", fg);
            UIManager.put("TextArea.background", _inputFieldBg);
            UIManager.put("TextArea.foreground", fg);
            UIManager.put("List.background", _inputListBg);
            UIManager.put("List.foreground", fg);
            UIManager.put("ComboBox.background", _inputFieldBg);
            UIManager.put("ComboBox.foreground", fg);
            UIManager.put("CheckBox.foreground", fg);
            UIManager.put("RadioButton.foreground", fg);
            UIManager.put("TitledBorder.titleColor", fg);
            UIManager.put("Menu.foreground", fg);
            UIManager.put("MenuItem.foreground", fg);
            UIManager.put("PopupMenu.background", bg);
            UIManager.put("PopupMenu.foreground", fg);
            UIManager.put("OptionPane.messageForeground", fg);
            UIManager.put("Button.background", _tableStripe);
            UIManager.put("Button.foreground", fg);
            UIManager.put("ScrollPane.background", bg);
            UIManager.put("Viewport.background", bg);
            UIManager.put("FileChooser.background", bg);
            UIManager.put("FileChooser.listViewBackground", _inputListBg);
            UIManager.put("FileChooser.foreground", fg);
            // Extra keys used by some LAFs (Metal / cross-platform fallbacks)
            UIManager.put("FileChooser.previewBackground", _inputListBg);
            UIManager.put("FileChooser.detailsViewBackground", _inputListBg);
            UIManager.put("Separator.foreground", _borderSubtle);
        } else {
            Object[] keys = {
                    "OptionPane.background", "Panel.background", "Label.foreground",
                    "TextField.background", "TextField.foreground",
                    "TextArea.background", "TextArea.foreground",
                    "List.background", "List.foreground",
                    "ComboBox.background", "ComboBox.foreground",
                    "CheckBox.foreground", "RadioButton.foreground",
                    "TitledBorder.titleColor",
                    "Menu.foreground", "MenuItem.foreground",
                    "PopupMenu.background", "PopupMenu.foreground",
                    "OptionPane.messageForeground",
                    "Button.background", "Button.foreground",
                    "ScrollPane.background", "Viewport.background",
                    "FileChooser.background", "FileChooser.listViewBackground",
                    "FileChooser.foreground", "FileChooser.previewBackground",
                    "FileChooser.detailsViewBackground", "Separator.foreground"
            };
            for (Object k : keys) {
                UIManager.put(k, null);
            }
        }
    }

    public static Color windowBackground() { return _windowBg; }

    public static Color textPrimary() { return _textPrimary; }

    public static Color textSecondary() { return _textSecondary; }

    public static Color warningText() { return _warningText; }

    public static Color headerBackground() { return _headerBg; }

    /*
     * The broadcast header stays dark in every theme (black / navy / charcoal),
     * so its secondary text, accents and chips must be tuned for a dark
     * backdrop rather than following the light theme's dark-on-white values.
     */

    /** Muted text on the always-dark header bar. */
    public static Color headerSubtleText() {
        return highContrast ? new Color(230, 230, 230) : new Color(148, 163, 184);
    }

    /** Gold accent (status chip, unread count) on the always-dark header bar. */
    public static Color headerAccentGold() {
        return highContrast ? new Color(255, 220, 80) : new Color(245, 158, 11);
    }

    /** Positive accent on the always-dark header bar. */
    public static Color headerAccentGreen() {
        return highContrast ? new Color(120, 255, 160) : new Color(0, 230, 118);
    }

    /** Pill fill and border on the always-dark header bar. */
    public static Color headerChipFill() {
        return highContrast ? new Color(28, 28, 28) : new Color(17, 28, 46);
    }

    public static Color headerChipBorder() {
        return highContrast ? new Color(200, 200, 200) : new Color(42, 58, 82);
    }

    /** Primary text on the always-dark header bar. */
    public static Color headerText() { return Color.WHITE; }

    public static Color conferenceHeaderBackground() { return _confHeaderBg; }

    public static Color statusBackground() { return _statusBg; }

    public static Color sidebarBackground() { return _sidebarBg; }

    public static Color sidebarText() { return _sidebarText; }

    public static Color sidebarSelectionBackground() { return _sidebarSelBg; }

    public static Color borderSubtle() { return _borderSubtle; }

    public static Color userTeamRowTint() { return _userTeamRow; }

    public static Color nliBannerBackground() { return _nliBannerBg; }

    private static final Color _nliBannerBorder = new Color(200, 160, 60);

    public static Color nliBannerBorder() {
        return _nliBannerBorder;
    }

    public static Color pollLeaderCard() { return _pollLeader; }

    public static Color tableBase() { return _tableBase; }

    public static Color tableStripe() { return _tableStripe; }

    public static Color tableHeaderBackground() { return _tableHdrBg; }

    public static Color tableHoverTint() { return _tableHover; }

    public static Color menuBarBackground() { return _menuBarBg; }

    public static Color launcherMainPanel() { return _launcherMain; }

    public static Color launcherFooter() { return _launcherFooter; }

    /** Primary actions on the desktop launcher hub (contrasts in light vs dark). */
    /**
     * Launcher "hub tile": slate card with a 1px border and left-aligned
     * title + caption (HTML). The primary tile (client property
     * {@code cfhc.primary=true}) uses the primary-action fill instead.
     */
    public static void styleLauncherHubButton(JButton btn) {
        if (btn == null) {
            return;
        }
        boolean primary = Boolean.TRUE.equals(btn.getClientProperty("cfhc.primary"));
        if (primary) {
            btn.setBackground(primaryActionFill());
            btn.setForeground(primaryActionText());
        } else {
            btn.setBackground(dark ? new Color(13, 23, 38) : new Color(246, 248, 251));
            btn.setForeground(textPrimary());
        }
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
        btn.setFocusPainted(false);
        btn.setHorizontalAlignment(javax.swing.SwingConstants.LEFT);
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(primary ? primaryActionFill() : borderSubtle(), 1),
                BorderFactory.createEmptyBorder(10, 20, 10, 20)));
        btn.setFont(btn.getFont().deriveFont(Font.PLAIN, 14f));
        btn.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
    }

    /** Hover fill for launcher tiles. */
    public static Color launcherHubHover(boolean primary) {
        if (primary) {
            return dark ? (highContrast ? new Color(80, 160, 255) : new Color(0, 200, 102))
                    : new Color(40, 85, 160);
        }
        return dark ? new Color(22, 36, 59) : new Color(235, 238, 244);
    }

    /**
     * Fill for the one primary action on a screen: neon emerald on the dark
     * HUD (style_guide accent), the existing selection blue on light, and the
     * high-contrast blue in HC modes.
     */
    public static Color primaryActionFill() {
        if (highContrast) return _selectionAccent;
        return dark ? new Color(0, 230, 118) : _selectionAccent;
    }

    /** Text on {@link #primaryActionFill()}. */
    public static Color primaryActionText() {
        return dark && !highContrast ? new Color(6, 16, 24) : Color.WHITE;
    }

    /**
     * Styles a primary action button consistently across all dialogs:
     * emerald with dark text on the dark HUD, accent blue with white text on
     * light / high-contrast.
     */
    public static void stylePrimaryButton(JButton btn) {
        if (btn == null) return;
        styleButton(btn, primaryActionFill(), primaryActionText(), primaryActionFill());
        btn.setMargin(new java.awt.Insets(9, 22, 9, 22));
    }

    /**
     * Styles a secondary / cancel button with a subtle appearance.
     */
    public static void styleSecondaryButton(JButton btn) {
        if (btn == null) return;
        btn.setForeground(textSecondary());
        btn.setFont(btn.getFont().deriveFont(Font.BOLD, 12f));
        btn.setFocusPainted(false);
        btn.setContentAreaFilled(false);
        btn.setBorder(BorderFactory.createEmptyBorder(10, 24, 10, 24));
        btn.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
    }

    /**
     * Styles a dashboard quick navigation button with sleek HUD styling.
     */
    public static void styleHudQuickButton(JButton btn, boolean isAccent) {
        if (btn == null) return;
        if (isAccent) {
            styleButton(btn, primaryActionFill(), primaryActionText(), primaryActionFill());
        } else {
            styleButton(btn, _tableStripe, _textPrimary, controlBorder());
        }
    }

    /** Rounded button with hover and pressed shades, in the given colours. */
    static void styleButton(JButton btn, Color fill, Color text, Color border) {
        btn.setFont(font(Font.BOLD, 12));
        btn.setBackground(fill);
        btn.setForeground(text);
        btn.setFocusPainted(false);
        btn.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        btn.putClientProperty("FlatLaf.style", java.util.Map.of(
                "arc", 8,
                "borderColor", border,
                "hoverBorderColor", border,
                "hoverBackground", mix(fill, dark ? Color.WHITE : Color.BLACK, 0.10f),
                "pressedBackground", mix(fill, Color.BLACK, 0.15f),
                "disabledBackground", _tableBase,
                "disabledText", mix(text, fill, 0.55f)));
        btn.setMargin(new java.awt.Insets(5, 14, 5, 14));
    }

    private static Color mix(Color a, Color b, float t) {
        return new Color(Math.round(a.getRed() * (1 - t) + b.getRed() * t),
                Math.round(a.getGreen() * (1 - t) + b.getGreen() * t),
                Math.round(a.getBlue() * (1 - t) + b.getBlue() * t));
    }

    /**
     * Ensures foreground text color has sufficient contrast against a given background.
     * If contrast is too low, falls back to textPrimary().
     */
    public static Color ensureReadableText(Color fg, Color bg) {
        if (fg == null) return textPrimary();
        double lFg = (0.299 * fg.getRed() + 0.587 * fg.getGreen() + 0.114 * fg.getBlue()) / 255.0;
        double lBg = bg != null
                ? (0.299 * bg.getRed() + 0.587 * bg.getGreen() + 0.114 * bg.getBlue()) / 255.0
                : (dark ? 0.05 : 0.95);
        if (Math.abs(lFg - lBg) < 0.32) {
            return textPrimary();
        }
        return fg;
    }

    /**
     * Applies the window background to a content pane for a dialog.
     */
    public static void styleDialogContentPane(java.awt.Container pane) {
        if (pane == null) return;
        pane.setBackground(windowBackground());
    }

    /**
     * Builds a consistent dialog header panel with title and subtitle.
     */
    public static JPanel buildDialogHeader(String title, String subtitle) {
        JPanel header = new JPanel(new BorderLayout(0, 4));
        header.setOpaque(true);
        header.setBackground(_dialogSurface);
        header.setBorder(BorderFactory.createEmptyBorder(22, 30, 20, 30));

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(font(Font.BOLD, 20));
        titleLbl.setForeground(textPrimary());

        JLabel subLbl = new JLabel(subtitle);
        subLbl.setFont(font(Font.PLAIN, 12));
        subLbl.setForeground(textSecondary());

        header.add(titleLbl, BorderLayout.NORTH);
        header.add(subLbl, BorderLayout.SOUTH);
        return header;
    }

    /**
     * Builds a dialog bottom bar with Apply/Cancel buttons aligned right.
     */
    public static JPanel buildDialogBottomBar(JButton... buttons) {
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 16));
        bottom.setOpaque(true);
        bottom.setBackground(_dialogSurface);
        bottom.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0,
                isDark() ? new Color(255, 255, 255, 20) : new Color(200, 200, 200)));
        for (JButton btn : buttons) {
            bottom.add(btn);
        }
        return bottom;
    }

    public static Color textAreaEditorBackground() { return _textAreaBg; }

    /** Apply table + viewport colors after the table is inside a {@link javax.swing.JScrollPane}. */
    public static void styleDataTable(JTable table) {
        styleDataTable(table, null);
    }

    /** Like {@link #styleDataTable(JTable)} with an accessible name for screen readers. */
    public static void styleDataTable(JTable table, String accessibleName) {
        if (table == null) {
            return;
        }
        table.setOpaque(true);
        table.setBackground(tableBase());
        table.setForeground(textPrimary());
        table.setGridColor(borderSubtle());
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setSelectionBackground(selectionAccent());
        table.setSelectionForeground(Color.WHITE);
        if (table.getRowHeight() < 26) {
            table.setRowHeight(26);
        }
        javax.swing.table.JTableHeader header = table.getTableHeader();
        header.setOpaque(true);
        header.setBackground(tableHeaderBackground());
        header.setForeground(textSecondary());
        header.setFont(font(Font.BOLD, 11));
        header.setPreferredSize(new Dimension(0, 30));
        header.setReorderingAllowed(false);
        javax.swing.table.TableCellRenderer existing = header.getDefaultRenderer();
        if (!(existing instanceof BroadcastHeaderRenderer)) {
            header.setDefaultRenderer(new BroadcastHeaderRenderer(existing));
        }
        if (accessibleName != null && !accessibleName.isBlank()) {
            table.getAccessibleContext().setAccessibleName(accessibleName);
        }
        Container p = table.getParent();
        if (p instanceof JViewport vp) {
            vp.setBackground(tableBase());
        }
    }

    /**
     * Sizes a short-value column (position, class year, rating, rank...) so it keeps
     * room for its header and values but does not soak up spare width: extra space
     * goes to the name/team columns instead of padding "QB" out to 300px while names
     * ellipsize.
     */
    public static void compactColumn(JTable table, int column, int width) {
        if (table == null || column < 0 || column >= table.getColumnModel().getColumnCount()) {
            return;
        }
        javax.swing.table.TableColumn c = table.getColumnModel().getColumn(column);
        c.setMinWidth(Math.max(24, width - 12));
        c.setPreferredWidth(width);
        c.setMaxWidth(width + 40);
    }

    /**
     * Styles a data table after it is the viewport view of {@code scroll}. Prefer this over
     * calling {@link #styleDataTable(JTable)} before the table is mounted in a scroll pane.
     */
    public static void styleDataTableInScroll(JScrollPane scroll, JTable table) {
        styleDataTableInScroll(scroll, table, null);
    }

    public static void styleDataTableInScroll(JScrollPane scroll, JTable table, String accessibleName) {
        if (scroll == null || table == null) {
            return;
        }
        styleDataTable(table, accessibleName);
        scroll.getViewport().setBackground(tableBase());
        scroll.setOpaque(true);
        scroll.setBackground(windowBackground());
    }

    /**
     * Styles a picker/selection table (coordinator hiring, redshirt management, etc.)
     * with a consistent row height, single-selection mode, and styled header.
     */
    public static JTable stylePickerTable(DefaultTableModel model, int rowHeight, int headerFontSize) {
        return stylePickerTable(model, rowHeight, headerFontSize, null);
    }

    public static JTable stylePickerTable(DefaultTableModel model, int rowHeight, int headerFontSize,
                                         String accessibleName) {
        JTable table = new JTable(model);
        table.setRowHeight(rowHeight);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setBackground(windowBackground());
        table.setForeground(textPrimary());
        table.setGridColor(borderSubtle());
        table.setShowVerticalLines(false);
        table.setSelectionBackground(accentBlue());
        if (accessibleName != null && !accessibleName.isBlank()) {
            table.getAccessibleContext().setAccessibleName(accessibleName);
        }

        table.getTableHeader().setBackground(tableBase());
        table.getTableHeader().setForeground(textSecondary());
        table.getTableHeader().setFont(font(Font.BOLD, headerFontSize));
        table.getTableHeader().setPreferredSize(new Dimension(0, rowHeight + 5));
        table.getTableHeader().setBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, borderSubtle()));
        installBroadcastHeader(table);
        return table;
    }

    /**
     * Uppercase, column-aligned header (the data-table treatment) for tables that keep
     * their own colors, such as the offseason picker tables.
     */
    public static void installBroadcastHeader(JTable table) {
        if (table == null || table.getTableHeader() == null) {
            return;
        }
        javax.swing.table.JTableHeader header = table.getTableHeader();
        header.setReorderingAllowed(false);
        if (!(header.getDefaultRenderer() instanceof BroadcastHeaderRenderer)) {
            header.setDefaultRenderer(new BroadcastHeaderRenderer(header.getDefaultRenderer()));
        }
    }

    /** League tab / analytics page root so the content pane never shows default white in dark mode. */
    public static void styleTabRoot(JPanel panel) {
        if (panel == null) {
            return;
        }
        panel.setOpaque(true);
        panel.setBackground(windowBackground());
    }

    /** Filter / nav row: background plus label and compact control colors. */
    public static void styleToolbar(JPanel row) {
        if (row == null) {
            return;
        }
        row.setOpaque(true);
        row.setBackground(windowBackground());
        for (Component ch : row.getComponents()) {
            if (ch instanceof JLabel lb) {
                lb.setForeground(textPrimary());
            }
            styleFormControl(ch);
        }
    }

    /** Text fields and combo boxes on tab toolbars (dark mode only; light leaves LAF defaults). */
    public static void styleFormControl(Component c) {
        if (!dark || c == null) {
            return;
        }
        if (c instanceof JTextField tf) {
            tf.setBackground(_inputFieldBg);
            tf.setForeground(textPrimary());
            tf.setCaretColor(textPrimary());
        } else if (c instanceof JComboBox<?> cb) {
            cb.setBackground(_inputFieldBg);
            cb.setForeground(textPrimary());
        }
    }

    /**
     * HUD card border: 1px theme line with the title drawn inside the box as a
     * small upper-case muted label (style_guide "Card Title M"), matching the
     * dashboard cards, instead of the classic Swing caption cut into the line.
     */
    public static javax.swing.border.Border titledBorder(String title) {
        TitledBorder tb = BorderFactory.createTitledBorder(
                BorderFactory.createEmptyBorder(),
                title == null ? "" : title.toUpperCase(java.util.Locale.ROOT),
                TitledBorder.LEADING, TitledBorder.TOP);
        tb.setTitleColor(textSecondary());
        tb.setTitleFont(font(Font.BOLD, 11));
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(borderSubtle()),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createEmptyBorder(6, 8, 0, 8),
                        BorderFactory.createCompoundBorder(tb,
                                BorderFactory.createEmptyBorder(4, 0, 6, 0))));
    }

    /** Non-table lists inside league tabs (poll sidebar, news headlines, etc.). */
    public static void styleListShell(JList<?> list) {
        if (list == null) {
            return;
        }
        list.setOpaque(true);
        list.setBackground(textAreaEditorBackground());
        list.setForeground(textPrimary());
        list.setSelectionBackground(selectionAccent());
        list.setSelectionForeground(Color.WHITE);
    }

    /** Settings tab checkboxes and plain labels. */
    public static void styleLeagueSettingsPanel(JPanel panel) {
        styleTabRoot(panel);
        applyLeagueSettingsTheme(panel);
    }

    private static void applyLeagueSettingsTheme(Container root) {
        if (root == null) {
            return;
        }
        for (Component ch : root.getComponents()) {
            if (ch instanceof JCheckBox cb) {
                cb.setOpaque(false);
                cb.setForeground(textPrimary());
            } else if (ch instanceof JLabel jl) {
                jl.setForeground(textPrimary());
            }
            if (ch instanceof Container inner) {
                applyLeagueSettingsTheme(inner);
            }
        }
    }

    /**
     * List row appearance after {@link javax.swing.DefaultListCellRenderer} super call.
     * Use {@code unselectedOverrideBg != null} only when the row is not selected (e.g. user-team tint).
     */
    public static void decorateListCellLabel(javax.swing.JLabel label, int index, boolean isSelected,
                                            Color unselectedOverrideBg) {
        label.setOpaque(true);
        if (isSelected) {
            label.setBackground(selectionAccent());
            label.setForeground(Color.WHITE);
            return;
        }
        if (unselectedOverrideBg != null) {
            label.setBackground(unselectedOverrideBg);
        } else {
            label.setBackground(index % 2 == 0 ? tableBase() : tableStripe());
        }
        label.setForeground(textPrimary());
    }

    /** Sets every {@link JLabel} under {@code root} to {@code fg} (e.g. coach / form tabs). */
    public static void styleLabelsDeep(Container root, Color fg) {
        if (root == null) {
            return;
        }
        for (Component ch : root.getComponents()) {
            if (ch instanceof JLabel jl) {
                jl.setForeground(fg);
            }
            if (ch instanceof Container inner) {
                styleLabelsDeep(inner, fg);
            }
        }
    }

    public static void styleTextContent(javax.swing.JTextArea area) {
        area.setOpaque(true);
        area.setBackground(textAreaEditorBackground());
        area.setForeground(textPrimary());
        area.setCaretColor(textPrimary());
    }

    /**
     * Wraps plain-string JOptionPane messages so dark mode never shows black-on-white
     * blocks. Non-strings (existing components, scroll panes) pass through unchanged.
     */
    public static Object messageForDialog(Object message) {
        if (message == null) {
            return null;
        }
        if (message instanceof String s) {
            boolean longText = s.split("\n", -1).length > LONG_MESSAGE_LINES;
            if (!dark && !longText) {
                return message;
            }
            JTextArea a = new JTextArea(s);
            a.setEditable(false);
            a.setWrapStyleWord(true);
            a.setLineWrap(true);
            a.setColumns(42);
            a.setRows(0);
            styleTextContent(a);
            if (longText) {
                // Week-in-review digests run 40+ lines: cap the dialog height and scroll
                // instead of growing past the bottom of a laptop screen.
                a.setColumns(48);
                a.setCaretPosition(0);
                JScrollPane scroll = new JScrollPane(a);
                scroll.setBorder(BorderFactory.createEmptyBorder());
                scroll.getViewport().setBackground(textAreaEditorBackground());
                scroll.setPreferredSize(new Dimension(
                        a.getPreferredSize().width + 24, 460));
                return scroll;
            }
            // A wrapping JTextArea reports its unwrapped height until it has a width,
            // so JOptionPane packed the dialog 1-3 lines short and clipped the end of
            // the message. Give it its column width first so the height counts wraps.
            a.setSize(a.getPreferredSize().width, Short.MAX_VALUE);
            return a;
        }
        return message;
    }

    /**
     * Grows a fixed-size dialog's height to its content (e.g. the redshirt dialog
     * once the season's redshirt list is added above the tables) without going past
     * the usable screen height. Width is left alone: HTML hint labels report their
     * unwrapped width as preferred.
     */
    public static void fitDialogHeight(java.awt.Window w) {
        if (w == null) {
            return;
        }
        int prefH = w.getPreferredSize().height;
        int maxH = Integer.MAX_VALUE;
        try {
            maxH = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment()
                    .getMaximumWindowBounds().height - 40;
        } catch (java.awt.HeadlessException ignored) {
            // keep the content height
        }
        int h = Math.max(w.getHeight(), Math.min(prefH, maxH));
        if (h != w.getHeight()) {
            w.setSize(w.getWidth(), h);
        }
    }

    /** Plain dialog messages longer than this scroll inside a fixed-height pane. */
    static final int LONG_MESSAGE_LINES = 24;

    /** Strong list / table selection color (same in light and dark). */
    public static Color selectionAccent() { return _selectionAccent; }

    /** CSS {@code rgb(r,g,b)} for inline HTML in {@link javax.swing.JLabel}. */
    public static String cssRgb(Color c) {
        if (c == null) {
            return "inherit";
        }
        return "rgb(" + c.getRed() + "," + c.getGreen() + "," + c.getBlue() + ")";
    }

    /**
     * Escapes text embedded in minimal {@code <html>} fragments so engine copy cannot
     * break markup (e.g. accidental {@code <b>} or stray ampersands).
     */
    /**
     * CSS width that makes a Swing HTML body fill {@code pixels} real pixels.
     * Swing's HTML renderer draws CSS {@code px} at 1.3x, so a body sized to a
     * component's pixel width wraps 30% wider than the component and clips.
     */
    public static int htmlWrapWidth(int pixels) {
        return Math.max(1, Math.round(pixels / 1.3f));
    }

    public static String escapeForHtml(String s) {
        if (s == null || s.isEmpty()) {
            return s == null ? "" : s;
        }
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Walks a {@link JFileChooser} hierarchy so dark (and light) mode does not leave
     * unstyled white panels on system LAF. Safe in either theme.
     */
    public static void styleFileChooser(JFileChooser fc) {
        if (fc == null) {
            return;
        }
        Color shell = windowBackground();
        Color fg = textPrimary();
        Color fieldBg = dark ? _inputFieldBg : new Color(250, 250, 252);
        Color listBg = dark ? _inputListBg : Color.WHITE;
        if (fieldBg == null) fieldBg = dark ? _inputFieldBg : new Color(250, 250, 252);
        if (listBg == null) listBg = dark ? new Color(42, 44, 50) : Color.WHITE;
        fc.setOpaque(true);
        fc.setBackground(shell);
        fc.setForeground(fg);
        applyFileChooserSubtreeColors(fc, shell, fg, fieldBg, listBg);
        // Re-apply after the native accessory finishes building its UI.
        fc.addPropertyChangeListener(evt -> {
            if ("ancestor".equals(evt.getPropertyName()) || "UI".equals(evt.getPropertyName())) {
                applyFileChooserSubtreeColors(fc, windowBackground(), textPrimary(),
                        dark ? _inputFieldBg : new Color(250, 250, 252),
                        dark ? new Color(42, 44, 50) : Color.WHITE);
            }
        });
    }

    private static void applyFileChooserSubtreeColors(Component c, Color shell, Color fg,
                                                      Color fieldBg, Color listBg) {
        if (c instanceof JComponent jc) {
            if (c instanceof JList<?> list) {
                list.setOpaque(true);
                list.setBackground(listBg);
                list.setForeground(fg);
            } else if (c instanceof JTree tree) {
                tree.setOpaque(true);
                tree.setBackground(listBg);
                tree.setForeground(fg);
            } else if (c instanceof JTextField tf) {
                tf.setBackground(fieldBg);
                tf.setForeground(fg);
                tf.setCaretColor(fg);
            } else if (c instanceof JScrollPane sp) {
                sp.setOpaque(true);
                sp.setBackground(shell);
                JViewport vp = sp.getViewport();
                if (vp != null) {
                    vp.setBackground(listBg);
                    Component v = vp.getView();
                    if (v instanceof JList<?> || v instanceof JTree) {
                        vp.setBackground(listBg);
                    } else if (v instanceof JTextField tf) {
                        vp.setBackground(fieldBg);
                        tf.setBackground(fieldBg);
                        tf.setForeground(fg);
                    } else {
                        vp.setBackground(shell);
                    }
                }
            } else if (c instanceof JLabel lb) {
                lb.setForeground(fg);
            } else if (c instanceof JComboBox<?> cb) {
                cb.setBackground(fieldBg);
                cb.setForeground(fg);
            } else if (c instanceof JTable tbl) {
                tbl.setOpaque(true);
                tbl.setBackground(listBg);
                tbl.setForeground(fg);
                tbl.setGridColor(borderSubtle());
            } else if (c instanceof JButton || c instanceof javax.swing.JToggleButton) {
                jc.setForeground(fg);
            } else if (c instanceof JPanel || c instanceof javax.swing.JLayeredPane
                    || c instanceof javax.swing.JToolBar) {
                jc.setOpaque(true);
                jc.setBackground(shell);
            }
        }
        if (c instanceof Container box) {
            for (Component child : box.getComponents()) {
                applyFileChooserSubtreeColors(child, shell, fg, fieldBg, listBg);
            }
        }
    }

    /** Brand-constant HUD accents (style_guide.md); theme-independent by design. */
    public static Color emerald() { return new Color(0, 230, 118); }

    public static Color gold() { return new Color(245, 158, 11); }

    public static Color accentBlue() { return _accentBlue; }

    public static Color successGreen() { return _successGreen; }

    public static Color dangerRed() { return _dangerRed; }

    public static Color dialogSurface() { return _dialogSurface; }

    private static volatile java.util.List<java.awt.Image> _cachedWindowIcons = null;
    private static final Object ICON_LOCK = new Object();

    public static void applyWindowIcon(java.awt.Window window) {
        if (window == null) return;
        try {
            if (_cachedWindowIcons == null) {
                synchronized (ICON_LOCK) {
                    if (_cachedWindowIcons == null) {
                        try (java.io.InputStream iconStream = Thread.currentThread()
                                .getContextClassLoader()
                                .getResourceAsStream("assets/cfhc_icon.png")) {
                            if (iconStream != null) {
                                java.awt.image.BufferedImage base = javax.imageio.ImageIO.read(iconStream);
                                if (base != null) {
                                    java.util.List<java.awt.Image> list = new java.util.ArrayList<>();
                                    list.add(base);
                                    int[] sizes = {256, 128, 64, 48, 32, 16};
                                    for (int s : sizes) {
                                        if (s < base.getWidth()) {
                                            list.add(base.getScaledInstance(s, s, java.awt.Image.SCALE_SMOOTH));
                                        }
                                    }
                                    _cachedWindowIcons = java.util.Collections.unmodifiableList(list);
                                }
                            }
                        }
                    }
                }
            }
            if (_cachedWindowIcons != null && !_cachedWindowIcons.isEmpty()) {
                window.setIconImages(_cachedWindowIcons);
                applyTaskbarIcon(_cachedWindowIcons.get(0));
            }
        } catch (Exception ignored) {
        }
    }

    private static volatile boolean taskbarIconSet;

    /**
     * macOS takes the Dock icon from {@link java.awt.Taskbar}, not from window
     * icons, so the Dock showed Java's generic icon. Set once; unsupported
     * platforms are skipped.
     */
    private static void applyTaskbarIcon(java.awt.Image icon) {
        if (taskbarIconSet || icon == null) {
            return;
        }
        taskbarIconSet = true;
        try {
            if (java.awt.Taskbar.isTaskbarSupported()) {
                java.awt.Taskbar taskbar = java.awt.Taskbar.getTaskbar();
                if (taskbar.isSupported(java.awt.Taskbar.Feature.ICON_IMAGE)) {
                    taskbar.setIconImage(icon);
                }
            }
        } catch (RuntimeException ignored) {
            // SecurityException / UnsupportedOperationException: keep the default.
        }
    }

    public static void showScrollableText(java.awt.Component parent, String title, String text) {
        javax.swing.JTextArea area = new javax.swing.JTextArea(text);
        area.setEditable(false);
        area.setFont(mono(java.awt.Font.PLAIN, 13));
        DesktopTheme.styleTextContent(area);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setCaretPosition(0);
        javax.swing.JScrollPane scroll = new javax.swing.JScrollPane(area);
        scroll.getViewport().setBackground(DesktopTheme.textAreaEditorBackground());
        scroll.setPreferredSize(new java.awt.Dimension(650, 450));
        javax.swing.JOptionPane.showMessageDialog(parent, scroll, title, javax.swing.JOptionPane.INFORMATION_MESSAGE);
    }

    public static JButton createGlassButton(String text, Color bg) {
        JButton btn = new JButton(text) {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                // Disabled: muted slate fill. The bright fill stayed and the LAF's
                // grey disabled text was unreadable on it (green "GRANT REDSHIRT").
                g2.setColor(isEnabled() ? getBackground() : tableHeaderBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
                if (!isEnabled()) {
                    g2.setColor(borderSubtle());
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 6, 6);
                }
                super.paintComponent(g);
                g2.dispose();
            }
        };
        btn.setFont(font(Font.BOLD, 12));
        btn.setForeground(Color.WHITE);
        btn.setBackground(bg);
        btn.setFocusPainted(false);
        btn.setContentAreaFilled(false);
        btn.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(10, 25, 10, 25));
        return btn;
    }

    public static String yearAbbreviation(int year) {
        return switch (year) {
            case 0 -> "RS";
            case 1 -> "FR";
            case 2 -> "SO";
            case 3 -> "JR";
            case 4 -> "SR";
            case 5 -> "5SR";
            default -> String.valueOf(year);
        };
    }

    public static JPanel buildScreenHeader(String title, String subtitle) {
        JPanel header = new JPanel(new BorderLayout(0, 2));
        header.setOpaque(false);
        JPanel titleRow = new JPanel(new BorderLayout(8, 0));
        titleRow.setOpaque(false);
        JPanel mark = new JPanel() {
            @Override
            protected void paintComponent(java.awt.Graphics g) {
                g.setColor(isHighContrast() ? textPrimary() : emerald());
                int barH = Math.max(12, getHeight() - 6);
                g.fillRect(0, (getHeight() - barH) / 2, 3, barH);
            }

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(8, 22);
            }
        };
        mark.setOpaque(false);
        JLabel titleLabel = new JLabel(title == null ? "" : title.toUpperCase(java.util.Locale.ROOT));
        titleLabel.setFont(font(Font.BOLD, 16));
        titleLabel.setForeground(textPrimary());
        titleRow.add(mark, BorderLayout.WEST);
        titleRow.add(titleLabel, BorderLayout.CENTER);
        JLabel subtitleLabel = new JLabel(subtitle == null ? "" : subtitle);
        subtitleLabel.setFont(font(Font.PLAIN, 12));
        subtitleLabel.setForeground(textSecondary());
        subtitleLabel.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 11, 0, 0));
        header.add(titleRow, BorderLayout.NORTH);
        header.add(subtitleLabel, BorderLayout.SOUTH);
        // Breathing room between the header and the table/content below it
        // (the subtitle used to sit flush against table headers).
        header.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 0, 10, 0));
        return header;
    }

    public static void paintHeaderGradient(java.awt.Graphics g, int width, int height, Color accent) {
        java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
        Color top = accent != null ? accent : _headerBg;
        Color bot = darkerClamped(top, 0.25f, 30);
        g2.setPaint(new java.awt.GradientPaint(0, 0, top, 0, height, bot));
        g2.fillRect(0, 0, width, height);
        g2.dispose();
    }

    public static void paintSidebarGradient(java.awt.Graphics g, int width, int height) {
        java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
        Color top = _sidebarBg;
        Color bot = new Color(
            Math.max(0, top.getRed() - 12),
            Math.max(0, top.getGreen() - 12),
            Math.max(0, top.getBlue() - 12));
        g2.setPaint(new java.awt.GradientPaint(0, 0, top, 0, height, bot));
        g2.fillRect(0, 0, width, height);
        g2.dispose();
    }

    public static void paintCardGradient(java.awt.Graphics g, int width, int height, Color accent) {
        java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
        g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        Color base = accent != null ? accent : _selectionAccent;
        Color top = transparent(base, 0.20f);
        Color bot = transparent(darker(base, 0.25f), 0.12f);
        g2.setPaint(new java.awt.GradientPaint(0, 0, top, 0, height, bot));
        g2.fillRoundRect(0, 0, width, height, 12, 12);
        g2.dispose();
    }

    public static void paintTableRowGradient(java.awt.Graphics g, int width, int height, Color accent, boolean selected) {
        if (accent == null) return;
        java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
        Color tint = selected ? _selectionAccent : transparent(accent, 0.35f);
        g2.setPaint(new java.awt.GradientPaint(0, 0, tint, width * 0.6f, 0, selected ? tint : transparent(tint, 0f)));
        g2.fillRect(0, 0, width, height);
        g2.dispose();
    }

    private static Color darker(Color c, float factor) {
        return new Color(
            Math.max(0, (int)(c.getRed() * (1f - factor))),
            Math.max(0, (int)(c.getGreen() * (1f - factor))),
            Math.max(0, (int)(c.getBlue() * (1f - factor))));
    }

    private static Color darkerClamped(Color c, float factor, int minBrightness) {
        return new Color(
            Math.max(minBrightness, (int)(c.getRed() * (1f - factor))),
            Math.max(minBrightness, (int)(c.getGreen() * (1f - factor))),
            Math.max(minBrightness, (int)(c.getBlue() * (1f - factor))));
    }

    private static Color brighter(Color c, float factor) {
        int r = c.getRed();
        int g = c.getGreen();
        int b = c.getBlue();
        int i = (int)(1.0f / (1.0f - factor));
        if (r == 0 && g == 0 && b == 0) {
            return new Color(i, i, i);
        }
        if (r > 0 && r < i) r = i;
        if (g > 0 && g < i) g = i;
        if (b > 0 && b < i) b = i;
        return new Color(
            Math.min(255, (int)(r / (1f - factor))),
            Math.min(255, (int)(g / (1f - factor))),
            Math.min(255, (int)(b / (1f - factor))));
    }

    private static Color transparent(Color c, float alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(),
            Math.min(255, Math.max(0, (int)(alpha * 255f))));
    }


    /**
     * Uppercase, padded table header that still delegates painting (including
     * sort arrows) to the look-and-feel renderer.
     */
    private static final class BroadcastHeaderRenderer implements javax.swing.table.TableCellRenderer {
        private final javax.swing.table.TableCellRenderer delegate;

        BroadcastHeaderRenderer(javax.swing.table.TableCellRenderer delegate) {
            this.delegate = delegate;
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            Object shown = value instanceof String s ? s.toUpperCase(java.util.Locale.ROOT) : value;
            Component c = delegate.getTableCellRendererComponent(table, shown, isSelected, hasFocus, row, column);
            c.setFont(font(Font.BOLD, 11));
            c.setForeground(textSecondary());
            if (c instanceof JComponent jc) {
                jc.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, borderSubtle()),
                        BorderFactory.createEmptyBorder(4, 10, 4, 10)));
            }
            if (c instanceof javax.swing.JLabel jl && table != null && column >= 0) {
                jl.setHorizontalAlignment(columnAlignment(table, column));
            }
            return c;
        }

        /**
         * Header text sits over its column's values: right-aligned numbers get a
         * right-aligned header instead of a centred label floating over them.
         */
        private static int columnAlignment(JTable table, int column) {
            if (table.getRowCount() > 0) {
                try {
                    Component cell = table.prepareRenderer(table.getCellRenderer(0, column), 0, column);
                    if (cell instanceof javax.swing.JLabel label) {
                        int a = label.getHorizontalAlignment();
                        if (a == javax.swing.SwingConstants.LEADING) {
                            return javax.swing.SwingConstants.LEFT;
                        }
                        if (a == javax.swing.SwingConstants.TRAILING) {
                            return javax.swing.SwingConstants.RIGHT;
                        }
                        return a;
                    }
                } catch (RuntimeException ignored) {
                    // fall through to the column class
                }
            }
            Class<?> cls = table.getColumnClass(column);
            return cls != null && Number.class.isAssignableFrom(cls)
                    ? javax.swing.SwingConstants.RIGHT : javax.swing.SwingConstants.LEFT;
        }
    }

    /**
     * Keyboard support for custom dialogs: Enter triggers {@code defaultButton},
     * Esc disposes. Career dialogs are the weekly interaction surface — they
     * should be drivable without the mouse.
     */
    public static void installDialogKeys(javax.swing.JDialog dialog, javax.swing.JButton defaultButton) {
        if (defaultButton != null) {
            dialog.getRootPane().setDefaultButton(defaultButton);
        }
        javax.swing.JRootPane rp = dialog.getRootPane();
        rp.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                        "cfhcDialogClose");
        rp.getActionMap().put("cfhcDialogClose", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                dialog.dispose();
            }
        });
    }
}
