package net.alek.succorstadiums.config;

import java.awt.Color;

/**
 * Colors of the Mob Arena GUI. Every screen draws from a Theme instead of hard-coded colors.
 *
 * Only the Dark theme for now. To bring theme choice back later: add more constants here, a
 * Theme field to SuccorStadiumsConfig, an enum selector in SuccorStadiumsConfigScreen, and make
 * ArenaUi.theme() return the configured one.
 */
public enum Theme {

    DARK(
            new Color(0xFF1E1E2E, true), // Background
            new Color(0xFF181825, true), // Sidebar
            new Color(0xFF242436, true), // Panel
            new Color(0xFF44445A, true), // Border
            new Color(0xFFCDD6F4, true), // Header
            new Color(0xFFCDD6F4, true), // Text
            new Color(0xFF9399B2, true), // Subtext
            new Color(0xFF89B4FA, true)  // Accent
    );

    public final Color bg;
    public final Color sidebar;
    public final Color panel;
    public final Color border;
    public final Color header;
    public final Color text;
    public final Color subtext;
    public final Color accent;   // buttons, selection and highlights

    // Derived from the colors above, so every theme gets them for free
    public final boolean light;  // true when the background is bright
    public final Color success;  // running / start
    public final Color danger;   // stop / delete / errors
    public final Color warning;  // unsaved changes, countdowns

    Theme(
            Color bg,
            Color sidebar,
            Color panel,
            Color border,
            Color header,
            Color text,
            Color subtext,
            Color accent
    ) {
        this.bg = bg;
        this.sidebar = sidebar;
        this.panel = panel;
        this.border = border;
        this.header = header;
        this.text = text;
        this.subtext = subtext;
        this.accent = accent;

        // Perceived brightness of the background decides which status colors stay readable on it
        double luminance = (0.299 * bg.getRed() + 0.587 * bg.getGreen() + 0.114 * bg.getBlue()) / 255.0;
        this.light = luminance > 0.5;
        this.success = new Color(light ? 0xFF2E7D32 : 0xFFA6E3A1, true);
        this.danger  = new Color(light ? 0xFFC62828 : 0xFFF38BA8, true);
        this.warning = new Color(light ? 0xFFB45309 : 0xFFFAB387, true);
    }
}
