package net.alek.succorstadiums.screen.mobarenagui;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.ChatFormatting;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Objects;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.alek.succorstadiums.screen.mobarenagui.MobArenaScreen.DetailView;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton.Style;
import net.alek.succorstadiums.config.SuccorStadiumsConfigManager;
import net.alek.succorstadiums.config.SuccorStadiumsConfigScreen;
import net.alek.succorstadiums.network.arena.ArenaActionPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.config.SuccorStadiumsConfig;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.alek.succorstadiums.config.Theme;

/**
 * The left column of the Mob Arena GUI: the search box, the list of arenas (grouped, collapsible,
 * drag to reorder) and the New Arena button.
 */
final class ArenaSidebar {

    /** Height of one sidebar row, in GUI pixels. */
    static final int ROW_H = 13;

    private final MobArenaScreen screen;

    /** Which world's collapsed groups to load and save (see worldKey()). */
    private final String worldKey = worldKey();
    /**
     * Groups folded shut in this world. Starts from the client config and is saved back on every
     * change, so a group stays folded after closing the GUI or the game. Each world has its own list,
     * so same-named groups in two worlds don't share it. Only change it through the methods below.
     */
    private final Set<String> collapsedGroups = new HashSet<>(
            SuccorStadiumsConfigScreen.getConfig().mobArenaCollapsedGroupsByWorld.getOrDefault(worldKey, List.of()));
    /** The search box; kept between rebuilds so typing isn't interrupted. */
    @Nullable EditBox searchBox;
    /** What's typed in the search box ("" shows every arena). */
    String search = "";
    /** How many rows are scrolled past at the top. */
    private int scroll = 0;

    /*
     * Pressing a row and moving the mouse. A pressed row is a click on release, or a drag once the
     * mouse moves a few pixels.
     */
    /** The row the left button went down on, or null when it's up. */
    private @Nullable SideRow press = null;
    /** Mouse y when the button went down, to measure how far it has moved. */
    private double pressY = 0;
    /** True once the press has turned into a drag. */
    boolean dragging = false;
    /** Mouse y now, while dragging. */
    private double dragY = 0;
    /** The arena being dragged, or null. */
    private @Nullable String dragArena = null;
    /** The group being dragged, or null. */
    private @Nullable String dragGroup = null;

    ArenaSidebar(MobArenaScreen screen) {
        this.screen = screen;
    }

    private Font font() {
        return screen.font();
    }

    /** The arena list as the server last sent it. */
    private List<ArenaDataPayload.ArenaEntry> arenas() {
        return screen.arenas;
    }

    // ── Layout ───────────────────────────────────────────────────────────────

    // Where the arena list starts and ends, and how many rows fit in it
    private int listTop()     { return screen.guiTop() + 42; }
    private int listBottom()  { return screen.guiTop() + screen.guiHeight() - 28; }
    private int visibleRows() { return Math.max(1, (listBottom() - listTop()) / ROW_H); }

    /** Top of row i on screen (may be outside the list when scrolled away). */
    private int rowTop(int i) { return listTop() + (i - scroll) * ROW_H; }

    // ── Rows ─────────────────────────────────────────────────────────────────

    /** One line of the sidebar: a group header (arenaIdx == -1) or an arena. */
    record SideRow(String group, int arenaIdx, int count) {
        boolean header() { return arenaIdx < 0; }
    }

    /**
     * What Tab completes the search to: the first arena or group name, A to Z, that starts
     * with what was typed (ignoring case). Null when nothing does or the name is already typed in full.
     */
    @Nullable String searchCompletion(String typed) {
        if (typed.isEmpty()) return null;
        // Locale.ROOT: lowercase the same way on every computer (some languages change letters like "I")
        String lower = typed.toLowerCase(Locale.ROOT);
        // Every arena name and group name, A to Z
        List<String> names = new ArrayList<>();
        for (ArenaDataPayload.ArenaEntry a : arenas()) {
            names.add(a.name());
            if (a.group() != null && !a.group().isBlank()) names.add(a.group());
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        // The first one that starts with the typed text and is longer (so there's something to complete)
        for (String n : names) {
            if (n.length() > typed.length() && n.toLowerCase(Locale.ROOT).startsWith(lower)) return n;
        }
        return null;
    }

    /**
     * Every row the sidebar shows now, top to bottom: loose arenas (no group) first, then each group's
     * header followed by its arenas unless it's collapsed. While searching, only matching arenas are
     * listed (an arena matches if its name or its group's name contains the search).
     */
    List<SideRow> rows() {
        String q = search.trim().toLowerCase(Locale.ROOT);
        // Group name → its arenas' indexes. LinkedHashMap keeps groups in the order they're first seen.
        Map<String, List<Integer>> byGroup = new LinkedHashMap<>();
        List<Integer> ungrouped = new ArrayList<>();

        // Sort every arena that matches the search into its group (or the loose list)
        List<ArenaDataPayload.ArenaEntry> arenas = arenas();
        for (int i = 0; i < arenas.size(); i++) {
            ArenaDataPayload.ArenaEntry a = arenas.get(i);
            String g = a.group();
            boolean match = q.isEmpty()
                    || a.name().toLowerCase(Locale.ROOT).contains(q)
                    || (g != null && g.toLowerCase(Locale.ROOT).contains(q));
            if (!match) continue;
            if (g == null || g.isBlank()) ungrouped.add(i);
            else byGroup.computeIfAbsent(g, k -> new ArrayList<>()).add(i); // makes the group's list the first time it's seen
        }

        // Groups in the order their first arena appears (the saved order you can drag), not A to Z
        List<String> groups = new ArrayList<>(byGroup.keySet());

        List<SideRow> rows = new ArrayList<>();
        /*
         * Arenas with no group come first, loose, with no header: above every group they can't be
         * mistaken for part of one (at the bottom they'd look like members of the last group).
         */
        for (int i : ungrouped) rows.add(new SideRow("", i, 0));
        for (String g : groups) {
            List<Integer> members = byGroup.get(g);
            rows.add(new SideRow(g, -1, members.size())); // the header, showing how many arenas it holds
            // While searching, every group is open so matches are never hidden
            if (!q.isEmpty() || !collapsedGroups.contains(g)) {
                for (int i : members) rows.add(new SideRow(g, i, 0));
            }
        }
        return rows;
    }

    /** The row (group header or arena) under the mouse, or null. */
    @Nullable SideRow rowAt(double mx, double my) {
        int rx = screen.sidebarX() + 4, rw = screen.sidebarW() - 11;
        int top = listTop();
        if (mx < rx || mx >= rx + rw || my < top || my >= top + visibleRows() * ROW_H) return null;
        List<SideRow> rows = rows();
        // Which row on screen (pixels down ÷ row height), plus the rows scrolled past
        int i = scroll + (int) ((my - top) / ROW_H);
        return i < rows.size() ? rows.get(i) : null;
    }

    // ── Collapsed groups ─────────────────────────────────────────────────────

    boolean isCollapsed(String group) {
        return collapsedGroups.contains(group);
    }

    /** Opens a collapsed group, or collapses an open one (clicking its header). */
    void toggleGroup(String group) {
        // remove() returns false if it wasn't collapsed, so then collapse it
        if (!collapsedGroups.remove(group)) collapsedGroups.add(group);
        saveCollapsed();
        screen.rebuildWidgets();
    }

    /** Opens every group in the list. */
    void expandAll(List<String> groups) {
        groups.forEach(collapsedGroups::remove);
        saveCollapsed();
        screen.rebuildWidgets();
    }

    /** Folds every group in the list shut. */
    void collapseAll(List<String> groups) {
        collapsedGroups.addAll(groups);
        saveCollapsed();
        screen.rebuildWidgets();
    }

    /**
     * Writes this world's collapsed groups to config/succorstadiums.json (sorted so the file
     * doesn't reshuffle). A world with nothing collapsed is removed so the file doesn't fill up.
     */
    private void saveCollapsed() {
        // The one shared config object: change it, then write the whole thing to the file
        SuccorStadiumsConfig config = SuccorStadiumsConfigScreen.getConfig();
        if (collapsedGroups.isEmpty()) config.mobArenaCollapsedGroupsByWorld.remove(worldKey);
        else config.mobArenaCollapsedGroupsByWorld.put(worldKey, collapsedGroups.stream().sorted().toList());
        SuccorStadiumsConfigManager.save(config);
    }

    /**
     * Names the world you're in: "singleplayer:" + the save folder name (unique, unlike the world's
     * display name), or "server:" + the address you joined. LAN and Realms fall back to the server
     * address, or "unknown" when there is none.
     */
    private static String worldKey() {
        Minecraft mc = Minecraft.getInstance();
        // In singleplayer the game runs its own server inside the client; it knows the save folder
        IntegratedServer local = mc.getSingleplayerServer();
        if (local != null) {
            // The world's root path, tidied up, and just its last part: the folder's name
            Path folder = local.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
            if (folder != null) return "singleplayer:" + folder;
        }
        // Multiplayer: the server entry you joined; lowercased so "Play.Example.com" and "play.example.com" match
        ServerData server = mc.getCurrentServer();
        return server != null ? "server:" + server.ip.toLowerCase(Locale.ROOT) : "unknown";
    }

    // ── Order: dragging arenas and groups ────────────────────────────────────

    /*
     * The server keeps one ordered list of arenas. A group's place is where its first arena is,
     * so moving a group moves all its arenas as a block. Every move sends the whole new list.
     */

    /** An arena's group, or null when it has none (shown loose at the top of the sidebar). */
    static @Nullable String groupKey(ArenaDataPayload.ArenaEntry a) {
        return a.group() == null || a.group().isBlank() ? null : a.group();
    }

    /** The groups in sidebar order. */
    List<String> groupOrder() {
        // A LinkedHashSet ignores repeats and keeps first-seen order: each group once, where its first arena is
        Set<String> groups = new LinkedHashSet<>();
        for (ArenaDataPayload.ArenaEntry a : arenas()) if (groupKey(a) != null) groups.add(groupKey(a));
        return new ArrayList<>(groups);
    }

    /** The names of a group's arenas in order (null = the ungrouped arenas). */
    List<String> membersOf(@Nullable String group) {
        List<String> names = new ArrayList<>();
        for (ArenaDataPayload.ArenaEntry a : arenas()) if (Objects.equals(groupKey(a), group)) names.add(a.name());
        return names;
    }

    /** Sends every arena name in the new order: the arenas with no group, then group by group. */
    private void sendArenaOrder(List<String> groups, @Nullable String changedGroup, @Nullable List<String> changedMembers) {
        List<String> order = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        keys.add(null); // the arenas with no group come first, like in the sidebar
        keys.addAll(groups);
        // Each group's arenas in turn; the group being changed uses its new list instead of the current one
        for (String g : keys) {
            order.addAll(changedMembers != null && Objects.equals(g, changedGroup) ? changedMembers : membersOf(g));
        }
        ClientPlayNetworking.send(ArenaActionPayload.reorderArenas(order));
    }

    /** Moves an arena to position {@code to} among the arenas of its own group. */
    void moveArena(String name, int to) {
        ArenaDataPayload.ArenaEntry a = screen.arenaNamed(name);
        if (a == null) return;
        List<String> members = membersOf(groupKey(a));
        int from = members.indexOf(name);
        to = Math.clamp(to, 0, members.size() - 1);
        if (from < 0 || from == to) return; // not found, or already there: nothing to send
        // Take it out and put it back at its new place
        members.remove(from);
        members.add(to, name);
        sendArenaOrder(groupOrder(), groupKey(a), members);
    }

    /** Moves a group (with all its arenas) to position {@code to} among the groups. */
    void moveGroup(String group, int to) {
        List<String> groups = groupOrder();
        int from = groups.indexOf(group);
        to = Math.clamp(to, 0, groups.size() - 1);
        if (from < 0 || from == to) return;
        groups.remove(from);
        groups.add(to, group);
        sendArenaOrder(groups, null, null);
    }

    /**
     * Where a dragged row would land: the insertion index, the y of the drop line, and for an
     * arena the group it lands in (null = no group). The index counts the dragged row itself, like
     * List.add(index) before it's removed from its old spot.
     */
    private record SideDrop(int index, int lineY, @Nullable String group) {}

    /**
     * Where the dragged row would land if dropped now.
     * An arena can land in any group: just under a group's header (its top, which also works for
     * collapsed groups), above any arena, after a group's last arena, or above the first group to
     * have no group at all. The landing spot nearest the mouse wins.
     * A group header lands between the other groups.
     */
    private SideDrop drop(List<SideRow> rows) {
        if (dragArena != null) {
            // List every place the arena could land, then pick the one closest to the mouse
            List<SideDrop> spots = new ArrayList<>();
            for (int i = 0; i < rows.size(); i++) {
                SideRow r = rows.get(i);
                if (r.header()) {
                    // Above the first group when no arena is loose yet: drop here to take it out of its group
                    if (i == 0) spots.add(new SideDrop(0, rowTop(i), null));
                    spots.add(new SideDrop(0, rowTop(i) + ROW_H, r.group())); // just under the header: first in the group
                } else {
                    // Just above this arena: takes its place in its group
                    ArenaDataPayload.ArenaEntry a = arenas().get(r.arenaIdx());
                    String key = groupKey(a);
                    int pos = membersOf(key).indexOf(a.name());
                    spots.add(new SideDrop(pos, rowTop(i), key));
                    // After a group's last arena there's one more spot: the end of that group
                    boolean lastInGroup = i + 1 >= rows.size() || rows.get(i + 1).header();
                    if (lastInGroup) spots.add(new SideDrop(pos + 1, rowTop(i) + ROW_H, key));
                }
            }
            SideDrop best = null;
            for (SideDrop s : spots) {
                if (best == null || Math.abs(dragY - s.lineY()) < Math.abs(dragY - best.lineY())) best = s;
            }
            return best != null ? best : new SideDrop(0, listTop(), null);
        }

        List<Integer> headers = new ArrayList<>(); // group headers a dragged group can land between
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).header()) headers.add(i);
        // A group lands before the first header whose middle is below the mouse, or at the very end
        for (int k = 0; k < headers.size(); k++) {
            int top = rowTop(headers.get(k));
            if (dragY < top + ROW_H / 2.0) return new SideDrop(k, top, null);
        }
        return new SideDrop(headers.size(), rowTop(rows.size()), null);
    }

    /** Drops the dragged arena or group where drop() says. */
    private void dropDragged() {
        SideDrop drop = drop(rows());
        if (dragArena != null) {
            moveArenaTo(dragArena, drop.group(), drop.index());
        } else if (dragGroup != null) {
            // The drop index counts the group itself; moving it down, its old spot frees up, so one less
            int from = groupOrder().indexOf(dragGroup);
            moveGroup(dragGroup, drop.index() > from ? drop.index() - 1 : drop.index());
        }
    }

    /**
     * Puts an arena at insertion index {@code at} in a group (null = no group), which may be another
     * group than its own: then its group changes too, in the same packet as the new order.
     */
    private void moveArenaTo(String name, @Nullable String group, int at) {
        ArenaDataPayload.ArenaEntry a = screen.arenaNamed(name);
        if (a == null) return;
        String from = groupKey(a);

        // Every group's arena list, in sidebar order, so the arena can be moved from one to another
        List<String> groups = groupOrder();
        Map<String, List<String>> lists = new LinkedHashMap<>();
        lists.put(null, membersOf(null)); // the arenas with no group come first, like in the sidebar
        for (String g : groups) lists.put(g, membersOf(g));
        List<String> target = lists.get(group);
        if (target == null) return; // the group is gone (the list refreshed mid-drag)

        List<String> source = lists.get(from);
        int oldPos = source.indexOf(name);
        if (Objects.equals(from, group)) {
            if (at > oldPos) at--; // the row itself leaves its old spot first
            if (at == oldPos) return;
        }
        source.remove(name);
        target.add(Math.clamp(at, 0, target.size()), name);

        // Join all the lists back into one order for the server
        List<String> order = new ArrayList<>();
        for (List<String> list : lists.values()) order.addAll(list);
        // Same group: only the order changes. Another group: the packet also names the arena's new group ("" = none)
        if (Objects.equals(from, group)) {
            ClientPlayNetworking.send(ArenaActionPayload.reorderArenas(order));
        } else {
            ClientPlayNetworking.send(ArenaActionPayload.reorderArenas(order, name, group == null ? "" : group));
            if (group != null && collapsedGroups.remove(group)) saveCollapsed(); // show where it went
        }
    }

    // ── Widgets ──────────────────────────────────────────────────────────────

    /**
     * Adds the sidebar's widgets: the search box and New Arena. The arena rows aren't widgets; they're
     * drawn in render() and clicked through mousePressed / mouseReleased.
     */
    void build() {
        int x = screen.sidebarX() + 6;
        int w = screen.sidebarW() - 12;

        // The search box is created once and re-added on every rebuild, so its text and focus survive
        if (searchBox == null) {
            EditBox box = new EditBox(font(), 0, 0, 0, 0, Component.literal("Search arenas"));
            box.setBordered(false);
            box.setMaxLength(48);
            box.setHint(Component.literal("Search arenas").withStyle(ChatFormatting.DARK_GRAY));
            box.setResponder(text -> {
                search = text;
                scroll = 0;
                // Gray ghost text showing what Tab would complete to
                String done = searchCompletion(text);
                box.setSuggestion(done == null ? null : done.substring(text.length()));
                screen.rebuildWidgets();
            });
            searchBox = box;
        }
        // Placed every build (the window may have resized); 14 px in from the left leaves room for the magnifying glass
        int sy = screen.guiTop() + 22;
        searchBox.setRectangle(w - 18, 9, x + 14, sy + 3);
        searchBox.setTextColor(screen.theme().text.getRGB());
        screen.addStyledField(searchBox, x, sy, w, 14);

        screen.add(FlatButton.of(x, screen.guiTop() + screen.guiHeight() - 22, w, MobArenaScreen.BTN_H, "New Arena", Icon.PLUS,
                Style.NORMAL, () -> screen.confirmLeave(screen.editors::openNewArena)));
    }

    // ── Drawing ──────────────────────────────────────────────────────────────

    /**
     * Draws the title, the arena rows (selected, hovered, dragged and running states), the drop line
     * while dragging, and the scrollbar.
     */
    void render(GuiGraphicsExtractor g, Theme t, int mx, int my) {
        Font font = font();
        List<ArenaDataPayload.ArenaEntry> arenas = arenas();
        int sx = screen.sidebarX();
        int sw = screen.sidebarW();
        int gt = screen.guiTop();
        boolean dialogOpen = screen.dialogs.isOpen();

        // Title on the left, the number of arenas right-aligned
        g.text(font, Component.literal("Mob Arenas").withStyle(ChatFormatting.BOLD), sx + 7, gt + 9, t.header.getRGB(), false);
        String count = String.valueOf(arenas.size());
        g.text(font, count, sx + sw - 7 - font.width(count), gt + 9, t.subtext.getRGB(), false);

        if (dialogOpen) {
            // The search field isn't added as a widget while a dialog is open; draw its box anyway
            ArenaUi.box(g, sx + 6, gt + 22, sw - 12, 14, ArenaUi.field(t), t.border.getRGB());
            Icon.SEARCH.draw(g, sx + 10, gt + 26, t.subtext.getRGB());
            if (!search.isEmpty()) ArenaUi.text(g, font, search, sw - 32, sx + 20, gt + 25, t.text.getRGB());
        }

        List<SideRow> rows = rows();
        int top = listTop();
        int visible = visibleRows();
        scroll = Math.clamp(scroll, 0, Math.max(0, rows.size() - visible)); // the list may have shrunk (search, collapse)

        if (rows.isEmpty()) {
            String msg = arenas.isEmpty() ? "No arenas yet" : "No matches";
            g.text(font, msg, sx + 10, top + 4, t.subtext.getRGB(), false);
        }

        int rx = sx + 4, rw = sw - 8 - 3;
        SideDrop drop = dragging ? drop(rows) : null;
        for (int i = scroll; i < Math.min(rows.size(), scroll + visible); i++) {
            SideRow row = rows.get(i);
            int ry = top + (i - scroll) * ROW_H;
            // Hover only counts when nothing else is going on (no dialog, no drag); ROW_H - 1 leaves a 1 px gap
            boolean hot = !dialogOpen && !dragging && mx >= rx && mx < rx + rw && my >= ry && my < ry + ROW_H - 1;
            // The row being dragged stays tinted where it was, so you can see what you picked up
            boolean dragged = dragging && (row.header()
                    ? row.group().equals(dragGroup)
                    : arenas.get(row.arenaIdx()).name().equals(dragArena));
            if (dragged) g.fill(rx, ry, rx + rw, ry + ROW_H - 1, ArenaUi.tint(t, t.accent.getRGB()));
            // Dragging an arena: light up the header of the group it would land in
            if (drop != null && dragArena != null && row.header()
                    && row.group().equals(drop.group())) {
                g.fill(rx, ry, rx + rw, ry + ROW_H - 1, ArenaUi.hover(t, t.sidebar.getRGB()));
            }

            if (row.header()) {
                // Header: ▸ or ▾, the group name in capitals, and its arena count on the right
                boolean collapsed = search.isBlank() && collapsedGroups.contains(row.group());
                int col = hot ? t.text.getRGB() : t.subtext.getRGB();
                (collapsed ? Icon.CHEVRON_RIGHT : Icon.CHEVRON_DOWN)
                        .drawCentered(g, rx + 2, ry, 7, ROW_H - 1, col);
                String label = ArenaUi.truncate(font, row.group().toUpperCase(Locale.ROOT), rw - 30);
                g.text(font, label, rx + 12, ry + 3, col, false);
                // Shown in capitals, so only a shortened label counts; the tooltip gives the name as typed
                if (!label.equals(row.group().toUpperCase(Locale.ROOT))) ArenaUi.noteCut(font, row.group(), label, rx + 12, ry + 3);
                String n = String.valueOf(row.count());
                g.text(font, n, rx + rw - 3 - font.width(n), ry + 3, t.subtext.getRGB(), false);
            } else {
                // Arena row: a status dot, the name, and its wave count on the right
                ArenaDataPayload.ArenaEntry a = arenas.get(row.arenaIdx());
                // Not shown as selected while the New Arena form is open (it isn't about this arena)
                boolean selected = row.arenaIdx() == screen.selectedArena
                        && screen.detailView != DetailView.ADD_ARENA;
                if (selected) g.fill(rx, ry, rx + rw, ry + ROW_H - 1, ArenaUi.tint(t, t.accent.getRGB()));
                else if (hot) g.fill(rx, ry, rx + rw, ry + ROW_H - 1, ArenaUi.hover(t, t.sidebar.getRGB()));

                int dot = a.running() ? t.success.getRGB() : ArenaUi.mix(t.subtext.getRGB(), t.sidebar.getRGB(), 0.4f); // green while running
                g.fill(rx + 6, ry + 4, rx + 10, ry + 8, dot);

                String waves = String.valueOf(a.waves().size());
                int wavesW = font.width(waves);
                String name = ArenaUi.truncate(font, a.name(), rw - 18 - wavesW - 6);
                g.text(font, name, rx + 14, ry + 3, selected ? t.header.getRGB() : t.text.getRGB(), false);
                ArenaUi.noteCut(font, a.name(), name, rx + 14, ry + 3);
                g.text(font, waves, rx + rw - 3 - wavesW, ry + 3, t.subtext.getRGB(), false);
            }
        }
        // While dragging: an accent line where the arena or group will land (kept inside the list)
        if (drop != null) {
            int lineY = Math.clamp(drop.lineY(), top, top + visible * ROW_H);
            g.fill(rx, lineY - 1, rx + rw, lineY + 1, t.accent.getRGB());
        }
        ArenaUi.scrollbar(g, t, sx + sw - 4, top, visible * ROW_H, rows.size(), visible, scroll);
        // A divider line between the list and the New Arena button
        g.fill(sx + 1, listBottom() + 1, sx + sw, listBottom() + 2, ArenaUi.divider(t));
    }

    // ── Mouse ────────────────────────────────────────────────────────────────

    /** Left button pressed. A row only reacts on release: a click selects or collapses, a drag reorders. */
    boolean mousePressed(double mx, double my) {
        SideRow pressed = rowAt(mx, my);
        if (pressed == null) return false;
        // Remember what was pressed and where; mouseDragged / mouseReleased decide what it was
        press = pressed;
        pressY = my;
        dragY = my;
        dragging = false;
        // By name, since the arena list can refresh (and its indexes change) before the release
        dragArena = pressed.header() ? null : arenas().get(pressed.arenaIdx()).name();
        dragGroup = pressed.header() ? pressed.group() : null;
        return true;
    }

    /** The mouse moved with the button down. Returns true while a sidebar row is pressed. */
    boolean mouseDragged(double my) {
        if (press == null) return false;
        dragY = my;
        // A few pixels of movement turns the press into a drag, so a slightly shaky click still clicks
        if (!dragging && Math.abs(my - pressY) >= 4 && canDrag()) dragging = true;
        return true;
    }

    /** Button released: drops a dragged row, or clicks the row if it never moved far. */
    boolean mouseReleased() {
        if (press == null) return false;
        SideRow row = press;
        String arenaName = dragArena;
        if (dragging) dropDragged();
        else clickRow(row, arenaName);
        // Forget the press either way, ready for the next one
        press = null;
        dragging = false;
        dragArena = null;
        dragGroup = null;
        screen.rebuildWidgets();
        return true;
    }

    /** Scrolls the arena list when the mouse is over the sidebar. */
    boolean mouseScrolled(double mx, double my, double vertical) {
        if (mx < screen.sidebarX() || mx >= screen.sidebarX() + screen.sidebarW()
                || my < screen.guiTop() || my >= screen.guiTop() + screen.guiHeight()) {
            return false;
        }
        // One row per wheel notch, stopping when the last row is at the bottom
        int max = Math.max(0, rows().size() - visibleRows());
        scroll = (int) Math.clamp(scroll - vertical, 0, max);
        screen.rebuildWidgets();
        return true;
    }

    /** A row was clicked (pressed and released without dragging). */
    private void clickRow(SideRow row, @Nullable String arenaName) {
        AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
        if (row.header()) {
            toggleGroup(row.group());
        } else if (arenaName != null) {
            // By name: if the arena list refreshes while the Discard dialog is open, the index could change
            screen.confirmLeave(() -> screen.selectArenaNamed(arenaName));
        }
    }

    /**
     * Whether the pressed row can be dragged: not while searching (the list is filtered),
     * and only if there's something to swap with or another group to move into.
     */
    private boolean canDrag() {
        if (!search.isBlank() || screen.dialogs.isOpen()) return false;
        if (dragGroup != null) return groupOrder().size() > 1; // a group needs another group to swap with
        if (dragArena == null) return false;
        ArenaDataPayload.ArenaEntry a = screen.arenaNamed(dragArena);
        // Alone in its group, it can still go into another group (or out of every group)
        return a != null && (membersOf(groupKey(a)).size() > 1 || !groupOrder().isEmpty());
    }
}
