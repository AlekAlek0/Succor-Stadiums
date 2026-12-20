package net.alek.succorstadiums.screen.mobarenagui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.alek.succorstadiums.screen.mobarenagui.ArenaClipboard.shortcut;
import net.alek.succorstadiums.screen.mobarenagui.MobArenaScreen.DetailView;
import net.alek.succorstadiums.client.render.arena.ArenaRadiusRenderer;
import net.alek.succorstadiums.screen.mobarenagui.ArenaSidebar.SideRow;
import net.alek.succorstadiums.screen.mobarenagui.ArenaOverview.Tab;
import net.alek.succorstadiums.screen.mobarenagui.editor.WaveEditor;
import net.alek.succorstadiums.screen.mobarenagui.ui.ContextMenu;
import net.alek.succorstadiums.network.arena.ArenaActionPayload;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;

/**
 * The right-click menus of the Mob Arena GUI.
 * <p>
 * Each menu is built fresh when it opens, from what's under the mouse at that moment, so it
 * only offers actions that make sense there. Every item calls the same code as the matching
 * button or shortcut; the menu is a second way in, not a second implementation.
 */
final class ArenaContextMenus {

    private final MobArenaScreen screen;

    /** The open menu, or null. It lives outside the widget list, so rebuilds don't close it. */
    private @Nullable ContextMenu menu = null;
    /** Wave row the menu was opened on, kept highlighted while the menu is open (-1 = none). */
    int menuWave = -1;
    /** Same for a reward row on the Rewards / Participation tabs. */
    int menuReward = -1;
    /** Same for a mob card in the wave editor. */
    int menuMob = -1;

    ArenaContextMenus(MobArenaScreen screen) {
        this.screen = screen;
    }

    /** True while a menu is open. */
    boolean isOpen() {
        return menu != null;
    }

    /** Closes the menu and stops highlighting the row it was opened on. */
    void close() {
        menu = null;
        menuWave = -1;
        menuReward = -1;
        menuMob = -1;
        screen.editors.rewardEditor.clearMenuRow();
    }

    /** Called when the arena the menu's actions are for has gone. */
    void dismiss() {
        menu = null;
    }

    /** Draws the open menu. MobArenaScreen calls this last, so the menu is on top of everything. */
    void render(GuiGraphicsExtractor g, int mx, int my) {
        if (menu != null) menu.render(g, screen.font(), mx, my);
    }

    // ── Input ────────────────────────────────────────────────────────────────

    /** An open menu gets every key first: arrows move, Enter picks, Escape closes it. */
    boolean keyPressed(KeyEvent event) {
        if (menu == null) return false;
        ContextMenu open = menu;
        // "menu == open": the action may have opened a new menu, which shouldn't be closed
        if (open.keyPressed(event) && menu == open) close();
        return true;
    }

    /**
     * An open menu takes the click: on an item it runs it, anywhere else it just closes the menu.
     * A right-click opens the menu for whatever is under the mouse.
     */
    boolean mouseClicked(MouseButtonEvent event) {
        double mx = event.x(), my = event.y();
        if (menu != null) {
            // Checked before the click is handled, since handling it may close the menu
            ContextMenu open = menu;
            boolean outside = !open.isMouseOver(mx, my);
            if (open.mouseClicked(mx, my) && menu == open) close();
            // Right-clicking somewhere else moves the menu there, as on a desktop
            if (!(outside && event.button() == 1)) return true;
        }
        // Button 1 is the right mouse button (0 is left). No menu while a wave is being dragged.
        return event.button() == 1 && screen.overview.dragWave < 0 && open(mx, my);
    }

    /** Opens the right menu for the spot that was right-clicked. Returns false if there's none. */
    private boolean open(double mx, double my) {
        close();
        // Which menu, checked from the most specific spot outward: a text box, then the sidebar, then the detail panel
        ContextMenu.Builder b;
        EditBox field = textFieldAt(mx, my);
        if (field != null) {
            b = textFieldMenu(field);                       // works inside dialogs and editors too
        } else if (screen.dialogs.isOpen()) {
            return false; // behind a dialog, nothing else gets a menu
        } else if (mx >= screen.sidebarX() && mx < screen.sidebarX() + screen.sidebarW()) {
            b = sidebarMenu(mx, my);
        } else if (mx >= screen.detailX() && mx < screen.detailX() + screen.detailW()
                && my >= screen.guiTop() && my < screen.guiTop() + screen.guiHeight()) {
            b = detailMenu(mx, my);
        } else {
            return false;
        }
        // No actions here: don't open an empty menu, and drop any row highlight the builder set
        if (b == null || b.isEmpty()) { menuWave = -1; menuReward = -1; return false; }
        // Place it at the mouse, kept inside the GUI
        menu = b.openAt(screen.font(), mx, my, screen.guiLeft(), screen.guiTop(),
                screen.guiLeft() + screen.guiWidth(), screen.guiTop() + screen.guiHeight());
        return true;
    }

    /** The text box under the mouse, counting the themed padding around it, or null. */
    private @Nullable EditBox textFieldAt(double mx, double my) {
        // First the screen's own widgets (ThemedFields count their whole painted box)
        for (var child : screen.children()) {
            if (child instanceof EditBox box && box.isVisible() && box.isMouseOver(mx, my)) return box;
        }
        // Then plain EditBoxes in a painted frame (the dialogs' boxes), using the frame's size
        for (MobArenaScreen.StyledField f : screen.styledFields) {
            if (mx >= f.x() && mx < f.x() + f.w() && my >= f.y() && my < f.y() + f.h()) return f.box();
        }
        return null;
    }

    // ── The menus ────────────────────────────────────────────────────────────

    /** Cut / Copy / Paste for any text box. Uses the real system clipboard, like Ctrl+C / Ctrl+V do. */
    private ContextMenu.Builder textFieldMenu(EditBox box) {
        screen.setFocused(box); // so the text cursor shows where Paste will go
        // Read now, while the menu is built, so items can be greyed out when they'd do nothing
        String selected = box.getHighlighted();
        String clip = ArenaClipboard.text();
        boolean hasText = !box.getValue().isEmpty();
        /* insertText replaces the selection, so Cut is "copy, then insert nothing". Select all moves
           the cursor to the end and the selection's other end to the start. */
        return ContextMenu.builder()
                .item("Cut", Icon.CUT, shortcut("X"), !selected.isEmpty(), () -> { ArenaClipboard.setText(selected); box.insertText(""); })
                .item("Copy", Icon.COPY, shortcut("C"), !selected.isEmpty(), () -> ArenaClipboard.setText(selected))
                .item("Paste", Icon.PASTE, shortcut("V"), !clip.isEmpty(), () -> box.insertText(clip))
                .separator()
                .item("Select all", null, shortcut("A"), hasText, () -> { box.moveCursorToEnd(false); box.setHighlightPos(0); })
                .item("Clear", Icon.CROSS, "", hasText, () -> box.setValue(""));
    }

    /**
     * The sidebar: an arena row gets the arena menu; a group header or empty space gets the group
     * actions (expand / collapse, move) and New Arena.
     */
    private ContextMenu.@Nullable Builder sidebarMenu(double mx, double my) {
        ArenaSidebar sidebar = screen.sidebar;
        SideRow row = sidebar.rowAt(mx, my);
        if (row != null && !row.header()) return arenaMenu(screen.arenas.get(row.arenaIdx()));

        ContextMenu.Builder b = ContextMenu.builder();
        // On a group header: actions for that one group
        if (row != null) {
            boolean collapsed = sidebar.isCollapsed(row.group());
            b.item(collapsed ? "Expand group" : "Collapse group", collapsed ? Icon.CHEVRON_DOWN : Icon.CHEVRON_RIGHT,
                    () -> sidebar.toggleGroup(row.group()));
            // Its place among the groups decides whether it can move up (not first) or down (not last)
            List<String> order = sidebar.groupOrder();
            int pos = order.indexOf(row.group());
            b.item("Move group up", Icon.ARROW_UP, "", pos > 0, () -> sidebar.moveGroup(row.group(), pos - 1));
            b.item("Move group down", Icon.ARROW_DOWN, "", pos >= 0 && pos < order.size() - 1,
                    () -> sidebar.moveGroup(row.group(), pos + 1));
        }
        // Expand / collapse every group at once, only offered when there are groups
        // Every group header shown in the sidebar, by name
        List<String> groups = sidebar.rows().stream().filter(SideRow::header).map(SideRow::group).toList();
        if (!groups.isEmpty()) {
            // Only groups shown here count (the saved list may still name a group that's been removed)
            b.item("Expand all groups", Icon.CHEVRON_DOWN, "", groups.stream().anyMatch(sidebar::isCollapsed),
                    () -> sidebar.expandAll(groups));
            b.item("Collapse all groups", Icon.CHEVRON_RIGHT, () -> sidebar.collapseAll(groups));
        }
        return b.separator().item("New Arena", Icon.PLUS, () -> screen.confirmLeave(screen.editors::openNewArena));
    }

    /**
     * Everything you can do to one arena; used by its sidebar row and the overview header.
     * Actions that switch to another view go through confirmLeave(), so an editor with unsaved
     * changes (open next to the sidebar) asks before it's left.
     */
    private ContextMenu.Builder arenaMenu(ArenaDataPayload.ArenaEntry a) {
        /* The actions run later, after the list may have been refreshed, so they find the arena
           again by name (selectArenaNamed) instead of keeping this ArenaEntry. */
        String name = a.name();
        ArenaDataPayload.ArenaEntry current = screen.arena();
        // "Open" is pointless when this arena's overview is already what's showing
        boolean selected = current != null && current.name().equals(name)
                && screen.detailView == DetailView.OVERVIEW && !screen.showPlayerPicker;
        ContextMenu.Builder b = ContextMenu.builder();
        if (!selected) b.item("Open", Icon.CHEVRON_RIGHT, () -> screen.confirmLeave(() -> screen.selectArenaNamed(name))).separator();

        // Stop while running, otherwise Start (greyed out, with a reason, when there are no waves)
        if (a.running()) {
            b.item("Stop Arena", Icon.STOP, () -> ClientPlayNetworking.send(ArenaActionPayload.stopArena(name)));
        } else {
            b.item("Start Arena…", Icon.PLAY, a.waves().isEmpty() ? "no waves" : "", !a.waves().isEmpty(), () -> screen.confirmLeave(() -> {
                if (screen.selectArenaNamed(name)) { screen.showPlayerPicker = true; screen.rebuildWidgets(); }
            }));
        }
        b.item("Settings", Icon.PENCIL, () -> screen.confirmLeave(() -> {
            if (screen.selectArenaNamed(name)) screen.editors.openSettings();
        }));
        b.item(ArenaRadiusRenderer.isEnabled(name) ? "Hide Area" : "Show Area", Icon.EYE,
                () -> { ArenaRadiusRenderer.toggle(a); screen.rebuildWidgets(); });
        b.separator();

        b.item("Add Wave…", Icon.PLUS, () -> screen.confirmLeave(() -> {
            if (screen.selectArenaNamed(name)) { screen.overview.tab = Tab.WAVES; screen.dialogs.openNewWave(); }
        }));
        b.item(pasteWaveLabel(), Icon.PASTE, "", ArenaClipboard.wave != null, () -> screen.overview.pasteWave(a));
        b.item("Duplicate arena", Icon.COPY, () -> screen.confirmLeave(() -> screen.overview.duplicateArena(a)));
        b.item("Copy name", Icon.COPY, () -> ArenaClipboard.setText(name));
        // Move within its group in the sidebar (dragging the row does the same)
        List<String> members = screen.sidebar.membersOf(ArenaSidebar.groupKey(a));
        int pos = members.indexOf(name);
        b.item("Move up", Icon.ARROW_UP, "", pos > 0, () -> screen.sidebar.moveArena(name, pos - 1));
        b.item("Move down", Icon.ARROW_DOWN, "", pos >= 0 && pos < members.size() - 1, () -> screen.sidebar.moveArena(name, pos + 1));
        b.separator();

        b.danger("Delete arena…", Icon.TRASH, () -> screen.confirmLeave(() -> {
            if (screen.selectArenaNamed(name)) screen.dialogs.openDeleteArena();
        }));
        return b;
    }

    /** "Paste wave", or "Paste "Wave 3"" naming the copied wave. */
    private String pasteWaveLabel() {
        ArenaDataPayload.WaveEntry copied = ArenaClipboard.wave;
        return copied == null ? "Paste wave"
                : "Paste \"" + ArenaUi.truncate(screen.font(), ArenaOverview.waveLabel(copied), 90) + "\"";
    }

    /** The detail panel: picks the menu for the overview part or editor under the mouse. */
    private ContextMenu.@Nullable Builder detailMenu(double mx, double my) {
        if (screen.showPlayerPicker) return null;
        ArenaDataPayload.ArenaEntry a = screen.arena();
        ArenaEditors editors = screen.editors;

        // Which view is showing decides the menu; the arena form and mob editor have none
        if (screen.detailView == DetailView.EDIT_WAVE) return waveEditorMenu(a, mx, my);
        if (screen.detailView == DetailView.REWARD_ARENA || screen.detailView == DetailView.REWARD_ARENA_PARTICIPATION
                || screen.detailView == DetailView.REWARD_WAVE) {
            // The reward editor (arena, participation and wave rewards): only its list of rewards has a menu
            int dx = screen.detailX(), dw = screen.detailW(), gt = screen.guiTop(), gh = screen.guiHeight();
            if (!editors.rewardEditor.isOverList(mx, my, dx, dw, gt, gh)) return null;
            // The editor builds its own menu; it's given the clipboard and lambdas to copy into it
            return editors.rewardEditor.contextMenu(mx, my, dx, dw, gt, gh,
                    ArenaClipboard.rewards, rewards -> ArenaClipboard.rewards = List.copyOf(rewards), ArenaClipboard::setText);
        }
        if (screen.detailView != DetailView.OVERVIEW) return null;
        if (a == null) return ContextMenu.builder().item("New Arena", Icon.PLUS, editors::openNewArena); // no arenas yet

        // In the overview: above the tabs is the header; below them, the open tab's list
        ArenaOverview overview = screen.overview;
        if (my < overview.tabsY(a)) return arenaMenu(a);            // the header: name, chips, live progress
        if (overview.tab != Tab.WAVES) {
            // A reward row gets its own menu; empty space on the tab gets the whole-list menu
            boolean participation = overview.tab == Tab.PARTICIPATION;
            int idx = overview.rewardAt(a, participation ? a.participationRewards() : a.rewards(), mx, my);
            return idx >= 0 ? rewardMenu(a, participation, idx) : rewardsMenu(a, participation);
        }

        int idx = overview.waveAt(a, mx, my);
        if (idx >= 0) return waveMenu(a, idx);
        // Empty space in the waves list
        return ContextMenu.builder()
                .item("Add Wave…", Icon.PLUS, screen.dialogs::openNewWave)
                .item(pasteWaveLabel(), Icon.PASTE, shortcut("V"), ArenaClipboard.wave != null, () -> overview.pasteWave(a));
    }

    /** One wave row in the overview. */
    private ContextMenu.Builder waveMenu(ArenaDataPayload.ArenaEntry a, int idx) {
        ArenaOverview overview = screen.overview;
        ArenaDataPayload.WaveEntry wave = a.waves().get(idx);
        int last = a.waves().size() - 1;
        int number = wave.waveNumber(); // the wave's number (1, 2, ...), which the server uses; idx is its place in the list
        menuWave = idx; // keep the row lit while the menu is open
        return ContextMenu.builder()
                .item("Edit wave", Icon.PENCIL, "Click", () -> screen.editors.openWave(number))
                .item("Wave rewards", Icon.GIFT, () -> screen.editors.openWaveRewards(number))
                .separator()
                .item("Copy", Icon.COPY, shortcut("C"), () -> overview.copyWave(a, wave))
                .item("Paste below", Icon.PASTE, "", ArenaClipboard.wave != null,
                        () -> overview.pasteWaveAt(a, ArenaClipboard.wave, number + 1))
                .item("Duplicate", Icon.COPY, () -> overview.pasteWaveAt(a, wave, number + 1))
                .separator()
                .item("Move up", Icon.ARROW_UP, "", idx > 0, () -> overview.moveWave(a, idx, idx - 1))
                .item("Move down", Icon.ARROW_DOWN, "", idx < last, () -> overview.moveWave(a, idx, idx + 1))
                .item("Move to top", Icon.ARROW_UP, "", idx > 0, () -> overview.moveWave(a, idx, 0))
                .item("Move to bottom", Icon.ARROW_DOWN, "", idx < last, () -> overview.moveWave(a, idx, last))
                .separator()
                .danger("Delete wave…", Icon.TRASH, () -> screen.dialogs.openDeleteWave(number));
    }

    /** The Rewards / Participation tabs, empty space: copy a reward list from one arena and paste it into another. */
    private ContextMenu.Builder rewardsMenu(ArenaDataPayload.ArenaEntry a, boolean participation) {
        ArenaOverview overview = screen.overview;
        List<ArenaDataPayload.RewardEntry> rewards = participation ? a.participationRewards() : a.rewards();
        List<ArenaDataPayload.RewardEntry> clip = ArenaClipboard.rewards;
        return ContextMenu.builder()
                .item("Edit Rewards", Icon.PENCIL, () -> screen.editors.openArenaRewards(a, participation))
                .separator()
                .item("Copy all rewards", Icon.COPY, "", !rewards.isEmpty(), () -> ArenaClipboard.rewards = List.copyOf(rewards))
                .item("Paste at end", Icon.PASTE, clip == null ? "" : "adds " + clip.size(), clip != null,
                        () -> overview.pasteRewardsAt(a, participation, clip, rewards.size()))
                .item("Paste, replacing all", Icon.PASTE, clip == null || rewards.isEmpty() ? "" : "replaces " + rewards.size(),
                        clip != null, () -> overview.saveArenaRewards(a, participation, clip));
    }

    /** One reward row on the Rewards / Participation tabs. Every action saves straight away. */
    private ContextMenu.Builder rewardMenu(ArenaDataPayload.ArenaEntry a, boolean participation, int idx) {
        ArenaOverview overview = screen.overview;
        List<ArenaDataPayload.RewardEntry> rewards = participation ? a.participationRewards() : a.rewards();
        ArenaDataPayload.RewardEntry r = rewards.get(idx);
        List<ArenaDataPayload.RewardEntry> clip = ArenaClipboard.rewards;
        int last = rewards.size() - 1;
        menuReward = idx; // keep the row lit while the menu is open

        ContextMenu.Builder b = ContextMenu.builder()
                .item("Edit Rewards", Icon.PENCIL, () -> screen.editors.openArenaRewards(a, participation))
                .separator()
                .item("Copy reward", Icon.COPY, () -> ArenaClipboard.rewards = List.of(r))
                .item("Paste below", Icon.PASTE, clip == null ? "" : "adds " + clip.size(), clip != null,
                        () -> overview.pasteRewardsAt(a, participation, clip, idx + 1))
                .item("Duplicate", Icon.COPY, () -> overview.pasteRewardsAt(a, participation, List.of(r), idx + 1))
                .separator();

        // Amounts only make sense for items and XP; an advancement is either granted or not
        if (!r.isAdvancement()) {
            b.item("Add 1", Icon.PLUS, () -> overview.changeRewardCount(a, participation, idx, 1))
                    .item("Add 5", Icon.PLUS, () -> overview.changeRewardCount(a, participation, idx, 5))
                    .item("Add 10", Icon.PLUS, () -> overview.changeRewardCount(a, participation, idx, 10))
                    .item("Remove 1", Icon.MINUS, "", r.count() > 1, () -> overview.changeRewardCount(a, participation, idx, -1))
                    .item("Remove 5", Icon.MINUS, "", r.count() > 5, () -> overview.changeRewardCount(a, participation, idx, -5))
                    .item("Remove 10", Icon.MINUS, "", r.count() > 10, () -> overview.changeRewardCount(a, participation, idx, -10))
                    .separator();
        }

        // Moving only makes sense with at least two rewards
        if (last > 0) {
            b.item("Move up", Icon.ARROW_UP, "", idx > 0, () -> overview.moveReward(a, participation, idx, idx - 1))
                    .item("Move down", Icon.ARROW_DOWN, "", idx < last, () -> overview.moveReward(a, participation, idx, idx + 1))
                    .separator();
        }

        // The ID worth copying: the advancement's or the item's; XP has none
        String id = r.isAdvancement() ? r.advancementId() : r.xp() ? null : r.itemId();
        if (id != null && !id.isEmpty()) {
            b.item(r.isAdvancement() ? "Copy advancement ID" : "Copy item ID", Icon.COPY, () -> ArenaClipboard.setText(id)).separator();
        }

        return b.danger("Remove reward", Icon.TRASH, () -> overview.removeReward(a, participation, idx));
    }

    /** The wave editor: a mob card, or the empty space in the mob list. */
    private ContextMenu.@Nullable Builder waveEditorMenu(ArenaDataPayload.@Nullable ArenaEntry a, double mx, double my) {
        ArenaEditors editors = screen.editors;
        WaveEditor waveEditor = editors.waveEditor;
        int dx = screen.detailX(), dw = screen.detailW(), gt = screen.guiTop(), gh = screen.guiHeight();
        if (a == null || editors.selectedWave() == null) return null;
        if (!waveEditor.isOverMobList(mx, my, dx, dw, gt, gh)) return null;
        // The same actions the wave editor's buttons use, so the menu does exactly what they do
        WaveEditor.Actions actions = editors.waveEditorActions(a);
        // Paste names what it would paste ("Paste Zombie ×3")
        ArenaDataPayload.MobEntry copied = ArenaClipboard.mob;
        String pasteLabel = copied == null ? "Paste mob"
                : "Paste " + ArenaUi.mobName(copied.mobType()) + " ×" + copied.count();

        // -1 = empty space in the list rather than a mob card
        int idx = waveEditor.mobAt(mx, my, dx, dw, gt, gh);
        if (idx < 0) {
            return ContextMenu.builder()
                    .item("Add Mob…", Icon.PLUS, actions::addMob)
                    .item(pasteLabel, Icon.PASTE, "", copied != null, editors::pasteMob)
                    .separator()
                    .item("Wave rewards", Icon.GIFT, actions::editRewards);
        }
        menuMob = idx; // keep the right-clicked mob card lit while the menu is open
        ArenaDataPayload.MobEntry mob = waveEditor.mobs().get(idx);
        return ContextMenu.builder()
                .item("Edit mob", Icon.PENCIL, () -> actions.editMob(mob))
                .item("Duplicate…", Icon.COPY, () -> actions.duplicateMob(mob))
                .separator()
                .item("Copy mob", Icon.COPY, () -> ArenaClipboard.mob = mob)
                .item(pasteLabel, Icon.PASTE, "", copied != null, editors::pasteMob)
                .separator()
                .item("Add 1", Icon.PLUS, () -> actions.changeCount(mob, 1))
                .item("Add 5", Icon.PLUS, () -> actions.changeCount(mob, 5))
                .item("Add 10", Icon.PLUS, () -> actions.changeCount(mob, 10))
                .item("Remove 1", Icon.MINUS, "", mob.count() > 1, () -> actions.changeCount(mob, -1))
                .item("Remove 5", Icon.MINUS, "", mob.count() > 5, () -> actions.changeCount(mob, -5))
                .item("Remove 10", Icon.MINUS, "", mob.count() > 10, () -> actions.changeCount(mob, -10))
                .separator()
                .danger("Remove from wave", Icon.TRASH, () -> actions.removeMob(mob));
    }
}
