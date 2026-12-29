package net.alek.succorstadiums.screen.mobarenagui.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.Font;

import com.mojang.blaze3d.platform.InputConstants;

import org.jspecify.annotations.Nullable;

import java.util.List;

import net.alek.succorstadiums.screen.mobarenagui.ui.SuggestionManager;
import net.alek.succorstadiums.config.Theme;

/**
 * Draws and handles the autocomplete list under a {@link ThemedField} ("minecraft:zomb" →
 * zombie, zombie_villager, ...). The list of matches itself comes from {@link SuggestionManager};
 * this class only decides where it goes, how it looks and what clicks and keys do to it.
 */
public final class SuggestionDropdown {

    /** Private: this class is never created, it only has static methods. */
    private SuggestionDropdown() {}

    /** Height of one suggestion row, in GUI pixels. */
    private static final int ROW_H = 11;

    /** The manager whose field has focus and has matches to show, or null. */
    public static @Nullable SuggestionManager open(List<SuggestionManager> managers) {
        // Only one box can have focus, so at most one list is open at a time
        for (SuggestionManager m : managers) {
            if (m.getEditBox().isFocused() && m.hasSuggestions() && m.getEditBox() instanceof ThemedField) return m;
        }
        return null;
    }

    /** {x, y, w, rows}: below the field, or above it when there's no room below. */
    private static int[] rect(SuggestionManager m, int bottomLimit) {
        ThemedField f = (ThemedField) m.getEditBox();
        int rows = m.getVisibleSuggestionsCount();
        int h = rows * ROW_H + 2; // + 1 px border top and bottom
        // Start right under the box; if that would run past the bottom, put it above the box instead
        int y = f.outerY() + f.outerH();
        if (y + h > bottomLimit) y = f.outerY() - h;
        // At least 140 px wide, so long IDs fit even under a narrow box
        return new int[]{f.outerX(), y, Math.max(f.outerW(), 140), rows};
    }

    /**
     * Draws the open list, if any: one row per match, the selected row tinted, and the part that
     * matches what was typed in the warning color. bottomLimit is the lowest y the list may reach
     * before it flips above the field.
     */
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
            // i is the row on screen; idx is which match it shows once the list is scrolled
            int idx = i + m.getSuggestionScrollOffset();
            if (idx >= m.getFilteredSuggestions().size()) break;
            int rowY = y + 1 + i * ROW_H;
            boolean selected = idx == m.getSelectedSuggestionIndex();
            if (selected) g.fill(x + 1, rowY, x + w - 1, rowY + ROW_H, ArenaUi.tint(t, t.accent.getRGB()));

            // Cut long IDs with "…"; noteCut lets hovering show the whole ID
            String s = ArenaUi.truncate(font, m.getSuggestion(i), w - 6);
            ArenaUi.noteCut(font, m.getSuggestion(i), s, x + 3, rowY + 2);
            int base = selected ? t.header.getRGB() : t.subtext.getRGB();
            // Where the typed text appears in this ID (-1 if it doesn't, or was cut off by the "…")
            int at = typed.isEmpty() ? -1 : s.toLowerCase().indexOf(typed);
            if (at >= 0 && at + typed.length() <= s.length()) {
                /* Highlight the part that matches what was typed: draw the ID in three pieces,
                   moving tx right by each piece's width so they join up as one word. */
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
        if (event.key() == InputConstants.KEY_TAB && !event.hasShiftDown()) {
            // Already complete: let Tab move to the next box instead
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
        // Outside the list: not ours, so the click goes on to the widgets underneath
        if (mx < r[0] || mx >= r[0] + r[2] || my < r[1] || my >= r[1] + r[3] * ROW_H + 2) return false;
        // Which row: pixels down from the list's top (past its 1 px border), divided by the row height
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
