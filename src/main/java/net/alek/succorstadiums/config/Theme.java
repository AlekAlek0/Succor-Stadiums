package net.alek.succorstadiums.config;

import java.awt.Color;

public enum Theme {

    LIGHT(
            new Color(0xFFF0F0F0, true), // Background
            new Color(0xFFDDDDDD, true), // Sidebar
            new Color(0xFFFFFFFF, true), // Panel
            new Color(0xFFAAAAAA, true), // Border
            new Color(0xFF333333, true), // Header
            new Color(0xFF222222, true), // Text
            new Color(0xFF666666, true), // Subtext
            new Color(0xFF1E66F5, true)  // Accent
    ),

    DARK(
            new Color(0xFF1E1E2E, true), // Background
            new Color(0xFF181825, true), // Sidebar
            new Color(0xFF242436, true), // Panel
            new Color(0xFF44445A, true), // Border
            new Color(0xFFCDD6F4, true), // Header
            new Color(0xFFCDD6F4, true), // Text
            new Color(0xFF9399B2, true), // Subtext
            new Color(0xFF89B4FA, true)  // Accent
    ),

    CATPPUCCIN(
            new Color(0xFF1E1E2E, true), // Background
            new Color(0xFF181825, true), // Sidebar
            new Color(0xFF313244, true), // Panel
            new Color(0xFF585B70, true), // Border
            new Color(0xFFF5E0DC, true), // Header
            new Color(0xFFCDD6F4, true), // Text
            new Color(0xFFBAC2DE, true), // Subtext
            new Color(0xFFCBA6F7, true)  // Accent
    ),

    OCEAN(
            new Color(0xFF0B1220, true), // Background
            new Color(0xFF132238, true), // Sidebar
            new Color(0xFF1E3A5F, true), // Panel
            new Color(0xFF4F83CC, true), // Border
            new Color(0xFFE3F2FD, true), // Header
            new Color(0xFFF8FBFF, true), // Text
            new Color(0xFFAFC9E8, true), // Subtext
            new Color(0xFF64B5F6, true)  // Accent
    ),

    FOREST(
            new Color(0xFF102418, true), // Background
            new Color(0xFF183423, true), // Sidebar
            new Color(0xFF22553A, true), // Panel
            new Color(0xFF3F8F62, true), // Border
            new Color(0xFFDFF8E6, true), // Header
            new Color(0xFFF2FFF5, true), // Text
            new Color(0xFFAED9BB, true), // Subtext
            new Color(0xFF6FCF97, true)  // Accent
    ),

    SUNSET(
            new Color(0xFF331514, true), // Background
            new Color(0xFF4B1E1B, true), // Sidebar
            new Color(0xFF70312B, true), // Panel
            new Color(0xFFF28C28, true), // Border
            new Color(0xFFFFE0B2, true), // Header
            new Color(0xFFFFF7F0, true), // Text
            new Color(0xFFFFC58A, true), // Subtext
            new Color(0xFFF28C28, true)  // Accent
    ),

    CRIMSON(
            new Color(0xFF2B0E12, true), // Background
            new Color(0xFF42131A, true), // Sidebar
            new Color(0xFF5C1C26, true), // Panel
            new Color(0xFFC0392B, true), // Border
            new Color(0xFFFFD8D8, true), // Header
            new Color(0xFFFFF2F2, true), // Text
            new Color(0xFFE6B5B5, true), // Subtext
            new Color(0xFFFF6B6B, true)  // Accent
    ),

    PURPLE(
            new Color(0xFF20152F, true), // Background
            new Color(0xFF302044, true), // Sidebar
            new Color(0xFF473066, true), // Panel
            new Color(0xFF8E63D2, true), // Border
            new Color(0xFFF1E5FF, true), // Header
            new Color(0xFFFFF7FF, true), // Text
            new Color(0xFFD6B7F5, true), // Subtext
            new Color(0xFFB388FF, true)  // Accent
    ),

    EMERALD(
            new Color(0xFF0D2118, true), // Background
            new Color(0xFF133125, true), // Sidebar
            new Color(0xFF1D4D38, true), // Panel
            new Color(0xFF3CB878, true), // Border
            new Color(0xFFD7FFE8, true), // Header
            new Color(0xFFF3FFF8, true), // Text
            new Color(0xFFA5DDBD, true), // Subtext
            new Color(0xFF3CB878, true)  // Accent
    ),

    MIDNIGHT(
            new Color(0xFF090B12, true), // Background
            new Color(0xFF101521, true), // Sidebar
            new Color(0xFF1A2233, true), // Panel
            new Color(0xFF3A4B67, true), // Border
            new Color(0xFFE6ECF8, true), // Header
            new Color(0xFFF8FAFF, true), // Text
            new Color(0xFFA6B4CC, true), // Subtext
            new Color(0xFF7AA2F7, true)  // Accent
    ),

    BEIGE(
            new Color(0xFFF5F0E6, true), // Background
            new Color(0xFFEDE4D3, true), // Sidebar
            new Color(0xFFE3D7C0, true), // Panel
            new Color(0xFFC9B896, true), // Border
            new Color(0xFF3A2E1F, true), // Header
            new Color(0xFF2B2118, true), // Text
            new Color(0xFF7A6A52, true), // Subtext
            new Color(0xFF8B5E34, true)  // Accent
    ),

    OLIVE(
            new Color(0xFF3C3C2E, true), // Background
            new Color(0xFF2C291F, true), // Sidebar
            new Color(0xFF323024, true), // Panel
            new Color(0xFF847B42, true), // Border
            new Color(0xFFF0EAD6, true), // Header
            new Color(0xFFF5F1E3, true), // Text
            new Color(0xFFA79F7C, true), // Subtext
            new Color(0xFFC2B65A, true)  // Accent
    ),

    ROSE(
            new Color(0xFFFDD1D0, true), // Background
            new Color(0xFFFBB7B5, true), // Sidebar
            new Color(0xFFFA9A98, true), // Panel
            new Color(0xFFF98986, true), // Border
            new Color(0xFFF55854, true), // Header
            new Color(0xFF700D0D, true), // Text
            new Color(0xFFA51A1A, true), // Subtext
            new Color(0xFFB3261E, true)  // Accent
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
    public final boolean light;  // true when the background is bright (Light, Beige, Rose)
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

    public String getDisplayName() {
        return switch (this) {
            case LIGHT -> "Light";
            case DARK -> "Dark";
            case CATPPUCCIN -> "Catppuccin";
            case OCEAN -> "Ocean";
            case FOREST -> "Forest";
            case SUNSET -> "Sunset";
            case CRIMSON -> "Crimson";
            case PURPLE -> "Purple";
            case EMERALD -> "Emerald";
            case MIDNIGHT -> "Midnight";
            case BEIGE -> "Beige";
            case  OLIVE -> "Olive";
            case ROSE -> "Rose";
        };
    }
}