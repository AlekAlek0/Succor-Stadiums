package net.alek.succorstadiums.screen.mobarenagui.ui;

import net.alek.succorstadiums.config.Theme;
import net.alek.succorstadiums.screen.mobarenagui.ui.SuggestionManager;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Draws and handles the autocomplete list under a {@link ThemedField} ("minecraft:zomb" →
 * zombie, zombie_villager, ...). The list of matches itself comes from {@link SuggestionManager};
 * this class only decides where it goes, how it looks and what clicks and keys do to it.
 */
public final class SuggestionDropdown {

    private SuggestionDropdown() {}

    private static final int ROW_H = 11;

    /** The manager whose field has focus and has matches to show, or null. */
    public static @Nullable SuggestionManager open(List<SuggestionManager> managers) {
        for (SuggestionManager m : managers) {
            if (m.getEditBox().isFocused() && m.hasSuggestions() && m.getEditBox() instanceof ThemedField) return m;
        }
        return null;
    }

    /** {x, y, w, rows}: below the field, or above it when there's no room below. */
    private static int[] rect(SuggestionManager m, int bottomLimit) {
        ThemedField f = (ThemedField) m.getEditBox();
        int rows = m.getVisibleSuggestionsCount();
        int h = rows * ROW_H + 2;
        int y = f.outerY() + f.outerH();
        if (y + h > bottomLimit) y = f.outerY() - h;
        return new int[]{f.outerX(), y, Math.max(f.outerW(), 140), rows};
    }

    public static void render(GuiGraphicsExtractor g, Font font, List<SuggestionManager> managers, int bottomLimit) {
        SuggestionManager m = open(managers);
        if (m == null) return;
        ArenaUi.clearCuts(); // the list covers the form: text under it shouldn't show tooltips
        Theme t = ArenaUi.theme();
        int[] r = rect(m, bottomLimit);
        int x = r[0], y = r[1], w = r[2], rows = r[3];
        ArenaUi.box(g, x, y, w, rows * ROW_H + 2, ArenaUi.field(t), t.border.getRGB());
        String typed = m.getTypedText().trim().toLowerCase();
        for (int i = 0; i < rows; i++) {
            int idx = i + m.getSuggestionScrollOffset();
            if (idx >= m.getFilteredSuggestions().size()) break;
            int rowY = y + 1 + i * ROW_H;
            boolean selected = idx == m.getSelectedSuggestionIndex();
            if (selected) g.fill(x + 1, rowY, x + w - 1, rowY + ROW_H, ArenaUi.tint(t, t.accent.getRGB()));

            String s = ArenaUi.truncate(font, m.getSuggestion(i), w - 6);
            ArenaUi.noteCut(font, m.getSuggestion(i), s, x + 3, rowY + 2);
            int base = selected ? t.header.getRGB() : t.subtext.getRGB();
            int at = typed.isEmpty() ? -1 : s.toLowerCase().indexOf(typed);
            if (at >= 0 && at + typed.length() <= s.length()) {
                // Highlight the part that matches what was typed
                String before = s.substring(0, at);
                String match = s.substring(at, at + typed.length());
                String after = s.substring(at + typed.length());
                int tx = x + 3;
                g.text(font, before, tx, rowY + 2, base, false);
                tx += font.width(before);
                g.text(font, match, tx, rowY + 2, t.warning.getRGB(), false);
                tx += font.width(match);
                g.text(font, after, tx, rowY + 2, base, false);
            } else {
                g.text(font, s, x + 3, rowY + 2, base, false);
            }
        }
    }

    /**
     * Up / Down move through the list, Enter or Tab picks. Returns true if the key was used.
     * <p>
     * Tab only autocompletes while the list is open and would change the text: when the field
     * already holds the highlighted ID, or with Shift held, Tab falls through to the screen and
     * moves to the next (or previous) field as usual.
     */
    public static boolean keyPressed(List<SuggestionManager> managers, KeyEvent event) {
        SuggestionManager m = open(managers);
        if (m == null) return false;
        if (event.isDown()) { m.selectNextSuggestion(); return true; }
        if (event.isUp()) { m.selectPreviousSuggestion(); return true; }
        if (event.isConfirmation()) { m.applySuggestion(); return true; }
        if (event.key() == GLFW.GLFW_KEY_TAB && !event.hasShiftDown()) {
            String picked = m.getFilteredSuggestions().get(m.getSelectedSuggestionIndex());
            if (picked.equals(m.getTypedText())) return false;
            m.applySuggestion();
            return true;
        }
        return false;
    }

    /** Clicking a row picks it. Returns true if the click landed on the list. */
    public static boolean mouseClicked(List<SuggestionManager> managers, double mx, double my, int bottomLimit) {
        SuggestionManager m = open(managers);
        if (m == null) return false;
        int[] r = rect(m, bottomLimit);
        if (mx < r[0] || mx >= r[0] + r[2] || my < r[1] || my >= r[1] + r[3] * ROW_H + 2) return false;
        int clicked = (int) ((my - r[1] - 1) / ROW_H);
        if (clicked >= 0 && clicked < r[3]) {
            m.setSelectedSuggestion(clicked);
            m.applySuggestion();
        }
        return true;
    }

    /** Scrolling over the list scrolls the list. Returns true if the mouse was over it. */
    public static boolean mouseScrolled(List<SuggestionManager> managers, double mx, double my, double vertical, int bottomLimit) {
        SuggestionManager m = open(managers);
        if (m == null) return false;
        int[] r = rect(m, bottomLimit);
        if (mx < r[0] || mx >= r[0] + r[2] || my < r[1] || my >= r[1] + r[3] * ROW_H + 2) return false;
        m.scrollSuggestions(vertical);
        return true;
    }
}
