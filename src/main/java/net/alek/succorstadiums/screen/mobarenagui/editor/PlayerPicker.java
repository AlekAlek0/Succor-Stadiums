package net.alek.succorstadiums.screen.mobarenagui.editor;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import java.util.function.Consumer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton.Style;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.alek.succorstadiums.config.Theme;

/**
 * Start Arena: pick which online players fight in the arena.
 * <p>
 * Shown in the detail panel; ArenaEditors passes in where to draw (dx, dw, guiTop, guiHeight)
 * and what the buttons do, so this class doesn't need to know about the screen.
 */
public class PlayerPicker {

    // Sizes in GUI pixels
    private static final int PAD = 8;                  // gap between the panel edge and the contents
    private static final int ROW_H = 16;               // height of one player row
    private static final int ROW_GAP = 3;              // space between rows
    private static final int PITCH = ROW_H + ROW_GAP;  // distance from one row's top to the next

    /** Names of the ticked players. Kept between rebuilds, so ticks survive the refresh. */
    private final List<String> selectedPlayers = new ArrayList<>();
    /** How many rows are scrolled past at the top. */
    private int scroll = 0;

    public List<String> getSelectedPlayers() { return selectedPlayers; }

    /** Unticks everyone and scrolls back to the top (when the picker opens). */
    public void clearSelection() {
        selectedPlayers.clear();
        scroll = 0;
    }

    /**
     * Names of the players on the server, A to Z. They come from the tab list the client already
     * has, so no packet is needed.
     */
    private static List<String> onlinePlayers() {
        List<String> online = new ArrayList<>();
        // The connection to the server; null if we somehow aren't connected
        var conn = Minecraft.getInstance().getConnection();
        if (conn != null) conn.getOnlinePlayers().forEach(p -> online.add(p.getProfile().name()));
        online.sort(String.CASE_INSENSITIVE_ORDER);
        return online;
    }

    // Layout: where the list starts, where the footer buttons go, and how many rows fit between
    private static int listTop(int guiTop) { return guiTop + 50; }
    private static int footerY(int guiTop, int guiHeight) { return guiTop + guiHeight - 22; }
    private static int visibleRows(int guiTop, int guiHeight) {
        /* The height between the list's top and the footer, divided by one row plus its gap.
           + ROW_GAP because the last row needs no gap under it. At least 1 row, even when tiny. */
        return Math.max(1, (footerY(guiTop, guiHeight) - 8 - listTop(guiTop) + ROW_GAP) / PITCH);
    }

    /**
     * Adds the picker's buttons: Back, Select all / none, a checkbox row per visible player, and
     * Cancel / Start Arena. Start Arena is greyed out until someone is ticked.
     *
     * @param add       adds a widget to the screen
     * @param onRebuild call after a tick changes, so the rows redraw
     * @param onCancel  Back / Cancel
     * @param onConfirm Start Arena
     */
    public void buildWidgets(Consumer<AbstractWidget> add,
                             int dx, int dw, int guiTop, int guiHeight,
                             Runnable onRebuild, Runnable onCancel, Runnable onConfirm) {
        Font font = Minecraft.getInstance().font;
        int left = dx + PAD;
        int right = dx + dw - PAD;
        List<String> online = onlinePlayers();
        // Players who left since they were ticked don't count any more
        selectedPlayers.retainAll(online);

        add.accept(FlatButton.of(left, guiTop + 6, FlatButton.fitWidth(font, "Back", Icon.CHEVRON_LEFT), 16,
                "Back", Icon.CHEVRON_LEFT, Style.NORMAL, onCancel).tooltip("Back without starting (Esc)"));

        // Select all / none, right of the "N of M picked" line
        // A HashSet makes containsAll quick: it checks each name without searching the whole list
        boolean allSelected = !online.isEmpty() && new HashSet<>(selectedPlayers).containsAll(online);
        String allLabel = allSelected ? "Select none" : "Select all";
        int allW = FlatButton.fitWidth(font, allLabel, null);
        add.accept(FlatButton.of(right - allW, guiTop + 32, allW, 14, allLabel, null, Style.NORMAL, () -> {
            // Either way, start empty; "Select all" then adds everyone back
            selectedPlayers.clear();
            if (!allSelected) selectedPlayers.addAll(online);
            onRebuild.run();
        }));

        // One checkbox row per online player
        int visible = visibleRows(guiTop, guiHeight);
        // Players may have left since the last build, so the scroll could now be past the end
        scroll = Math.clamp(scroll, 0, Math.max(0, online.size() - visible));
        int rowW = right - left - 4; // leave room for the scrollbar
        // Only the rows in view get a button: from the first scrolled-to player, at most `visible` of them
        for (int i = scroll; i < Math.min(online.size(), scroll + visible); i++) {
            String name = online.get(i);
            boolean sel = selectedPlayers.contains(name);
            // (i - scroll) is the row's place on screen, so the first visible player sits at the top
            add.accept(FlatButton.of(left, listTop(guiTop) + (i - scroll) * PITCH, rowW, ROW_H, name,
                    sel ? Icon.BOX_CHECKED : Icon.BOX, Style.ROW, () -> {
                        // Toggle: remove() returns false if the name wasn't there, so add it instead
                        if (!selectedPlayers.remove(name)) selectedPlayers.add(name);
                        onRebuild.run();
                    }).rightText(() -> sel ? "Playing" : ""));
        }

        // Footer: Cancel / Start Arena
        int by = footerY(guiTop, guiHeight);
        int startW = FlatButton.fitWidth(font, "Start Arena", Icon.PLAY);
        FlatButton start = FlatButton.of(right - startW, by, startW, 16, "Start Arena", Icon.PLAY, Style.SUCCESS, onConfirm);
        start.active = !selectedPlayers.isEmpty(); // an inactive button is greyed out and can't be clicked
        if (selectedPlayers.isEmpty()) start.tooltip("Pick at least one player");
        add.accept(start);
        add.accept(FlatButton.of(right - startW - 4 - 50, by, 50, 16, "Cancel", null, Style.NORMAL, onCancel));
    }

    /** Scrolls the player list when the mouse is over it. Returns true if it was. */
    public boolean mouseScrolled(double mx, double my, double vertical, int dx, int dw, int guiTop, int guiHeight, Runnable rebuild) {
        if (mx < dx || mx >= dx + dw || my < listTop(guiTop) || my >= footerY(guiTop, guiHeight)) return false;
        // Scrolls by whole rows: one row per wheel notch, stopping when the last player is on the bottom row
        int max = Math.max(0, onlinePlayers().size() - visibleRows(guiTop, guiHeight));
        int next = (int) Math.clamp(scroll - vertical, 0, max);
        if (next != scroll) {
            scroll = next;
            rebuild.run();
        }
        return true;
    }

    /** Draws what isn't a button: the header, the "N of M picked" line, the scrollbar and the footer divider. */
    public void render(GuiGraphicsExtractor g, Font font, Theme t,
                       int dx, int dw, int guiTop, int guiHeight, String arenaName) {
        int left = dx + PAD;
        ArenaUi.editorHeader(g, font, t, dx, dw, guiTop, left + FlatButton.fitWidth(font, "Back", Icon.CHEVRON_LEFT) + 10,
                arenaName, "Start Arena");

        List<String> online = onlinePlayers();
        String info = "Pick the players who will fight · " + selectedPlayers.size() + " of " + online.size() + " picked";
        ArenaUi.text(g, font, info, dw - PAD * 2 - 80, left, guiTop + 35, t.subtext.getRGB());
        if (online.isEmpty()) {
            g.text(font, "Nobody is online.", left + 2, listTop(guiTop) + 4, t.text.getRGB(), false);
        }
        // The scrollbar only draws when there are more players than rows
        int visible = visibleRows(guiTop, guiHeight);
        ArenaUi.scrollbar(g, t, dx + dw - PAD - 2, listTop(guiTop), visible * PITCH - ROW_GAP, online.size(), visible, scroll);

        int fy = footerY(guiTop, guiHeight);
        g.fill(dx, fy - 5, dx + dw, fy - 4, ArenaUi.divider(t));
    }
}
