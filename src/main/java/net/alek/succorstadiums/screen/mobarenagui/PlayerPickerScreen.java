package net.alek.succorstadiums.screen.mobarenagui;

import net.alek.succorstadiums.config.Theme;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton.Style;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Consumer;

/** Start Arena: pick which online players fight in the arena. */
public class PlayerPickerScreen {

    private static final int PAD = 8;
    private static final int ROW_H = 16;
    private static final int ROW_GAP = 3;
    private static final int PITCH = ROW_H + ROW_GAP;

    private final List<String> selectedPlayers = new ArrayList<>();
    private int scroll = 0;

    public List<String> getSelectedPlayers() { return selectedPlayers; }

    public void clearSelection() {
        selectedPlayers.clear();
        scroll = 0;
    }

    private static List<String> onlinePlayers() {
        List<String> online = new ArrayList<>();
        var conn = Minecraft.getInstance().getConnection();
        if (conn != null) conn.getOnlinePlayers().forEach(p -> online.add(p.getProfile().name()));
        online.sort(String.CASE_INSENSITIVE_ORDER);
        return online;
    }

    private static int listTop(int guiTop) { return guiTop + 50; }
    private static int footerY(int guiTop, int guiHeight) { return guiTop + guiHeight - 22; }
    private static int visibleRows(int guiTop, int guiHeight) {
        return Math.max(1, (footerY(guiTop, guiHeight) - 8 - listTop(guiTop) + ROW_GAP) / PITCH);
    }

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
        boolean allSelected = !online.isEmpty() && new HashSet<>(selectedPlayers).containsAll(online);
        String allLabel = allSelected ? "Select none" : "Select all";
        int allW = FlatButton.fitWidth(font, allLabel, null);
        add.accept(FlatButton.of(right - allW, guiTop + 32, allW, 14, allLabel, null, Style.NORMAL, () -> {
            selectedPlayers.clear();
            if (!allSelected) selectedPlayers.addAll(online);
            onRebuild.run();
        }));

        // One checkbox row per online player
        int visible = visibleRows(guiTop, guiHeight);
        scroll = Math.clamp(scroll, 0, Math.max(0, online.size() - visible));
        int rowW = right - left - 4;
        for (int i = scroll; i < Math.min(online.size(), scroll + visible); i++) {
            String name = online.get(i);
            boolean sel = selectedPlayers.contains(name);
            add.accept(FlatButton.of(left, listTop(guiTop) + (i - scroll) * PITCH, rowW, ROW_H, name,
                    sel ? Icon.BOX_CHECKED : Icon.BOX, Style.ROW, () -> {
                        if (!selectedPlayers.remove(name)) selectedPlayers.add(name);
                        onRebuild.run();
                    }).rightText(() -> sel ? "Playing" : ""));
        }

        // Footer: Cancel / Start Arena
        int by = footerY(guiTop, guiHeight);
        int startW = FlatButton.fitWidth(font, "Start Arena", Icon.PLAY);
        FlatButton start = FlatButton.of(right - startW, by, startW, 16, "Start Arena", Icon.PLAY, Style.SUCCESS, onConfirm);
        start.active = !selectedPlayers.isEmpty();
        if (selectedPlayers.isEmpty()) start.tooltip("Pick at least one player");
        add.accept(start);
        add.accept(FlatButton.of(right - startW - 4 - 50, by, 50, 16, "Cancel", null, Style.NORMAL, onCancel));
    }

    public boolean mouseScrolled(double mx, double my, double vertical, int dx, int dw, int guiTop, int guiHeight, Runnable rebuild) {
        if (mx < dx || mx >= dx + dw || my < listTop(guiTop) || my >= footerY(guiTop, guiHeight)) return false;
        int max = Math.max(0, onlinePlayers().size() - visibleRows(guiTop, guiHeight));
        int next = (int) Math.clamp(scroll - vertical, 0, max);
        if (next != scroll) {
            scroll = next;
            rebuild.run();
        }
        return true;
    }

    public void render(GuiGraphicsExtractor g, Font font, Theme t,
                       int dx, int dw, int guiTop, int guiHeight, String arenaName) {
        int left = dx + PAD;
        ArenaUi.editorHeader(g, font, t, dx, dw, guiTop, left + FlatButton.fitWidth(font, "Back", Icon.CHEVRON_LEFT) + 10,
                arenaName, "Start Arena");

        List<String> online = onlinePlayers();
        String info = "Pick the players who will fight · " + selectedPlayers.size() + " of " + online.size() + " picked";
        g.text(font, ArenaUi.truncate(font, info, dw - PAD * 2 - 80), left, guiTop + 35, t.subtext.getRGB(), false);
        if (online.isEmpty()) {
            g.text(font, "Nobody is online.", left + 2, listTop(guiTop) + 4, t.text.getRGB(), false);
        }
        int visible = visibleRows(guiTop, guiHeight);
        ArenaUi.scrollbar(g, t, dx + dw - PAD - 2, listTop(guiTop), visible * PITCH - ROW_GAP, online.size(), visible, scroll);

        int fy = footerY(guiTop, guiHeight);
        g.fill(dx, fy - 5, dx + dw, fy - 4, ArenaUi.divider(t));
    }
}
