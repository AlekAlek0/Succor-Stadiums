package net.alek.succorstadiums.screen.mobarenagui;

import net.alek.succorstadiums.client.ModKeyBindings;
import net.alek.succorstadiums.client.render.arena.ArenaRadiusRenderer;
import net.alek.succorstadiums.config.Theme;
import net.alek.succorstadiums.network.arena.ArenaActionPayload;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.network.arena.ArenaPasteWavePayload;
import net.alek.succorstadiums.network.arena.ArenaSaveWavePayload;
import net.alek.succorstadiums.network.arena.ArenaSetRewardsPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.screen.mobarenagui.ui.ContextMenu;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton.Style;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.alek.succorstadiums.screen.mobarenagui.ui.ThemedField;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The Mob Arena manager: a sidebar listing every arena, and a detail panel for the selected one.
 * <p>
 * The detail panel's overview (header, live progress, Waves / Rewards / Participation tabs) is drawn
 * here. The editors it opens (arena form, wave editor, add mob, reward editor, player picker) live in
 * their own classes and are shown in the same panel.
 * <p>
 * How Minecraft screens work, in short: {@link #rebuildWidgets()} creates the clickable widgets
 * (buttons, text boxes) for the current state, and {@link #extractRenderState} runs every frame to
 * draw everything else. Whenever the state changes we rebuild the widgets.
 */
public class MobArenaScreen extends Screen {

    // ── Layout constants (GUI pixels) ────────────────────────────────────────

    private static final int PAD = 8;
    private static final int BTN_H = 16;
    private static final int SIDE_ROW_H = 13;
    private static final int WAVE_ROW_H = 24;
    private static final int WAVE_ROW_GAP = 3;
    private static final int WAVE_PITCH = WAVE_ROW_H + WAVE_ROW_GAP;
    private static final int REWARD_ROW_H = 20;
    private static final int GRIP_W = 12;
    private static final int ROW_ICON_BTN = 14;
    private static final int ROW_ACTIONS_W = ROW_ICON_BTN * 3 + 2 * 2;

    // ── Editors shown in the detail panel ────────────────────────────────────

    private final ArenaFormScreen arenaFormScreen = new ArenaFormScreen();
    private final WaveFormScreen waveFormScreen = new WaveFormScreen();
    private final PlayerPickerScreen playerPickerScreen = new PlayerPickerScreen();
    private final RewardScreen rewardScreen = new RewardScreen();
    private final AddMobScreen addMobScreen = new AddMobScreen();

    private Theme theme() {
        return ArenaUi.theme();
    }

    // ── State ────────────────────────────────────────────────────────────────

    private List<ArenaDataPayload.ArenaEntry> arenas = new ArrayList<>();
    private int selectedArena = -1;
    // Remembered by name too, so the selection follows the arena when the list order changes
    private @Nullable String selectedArenaName = null;
    private int selectedWave = -1;

    private enum DetailView { OVERVIEW, ADD_ARENA, ADD_MOB, EDIT_ARENA, EDIT_WAVE, REWARD_ARENA, REWARD_ARENA_PARTICIPATION, REWARD_WAVE }
    private DetailView detailView = DetailView.OVERVIEW;

    private enum Tab { WAVES, REWARDS, PARTICIPATION }
    private Tab tab = Tab.WAVES;

    // Pop-up dialogs drawn over the whole GUI
    private enum Dialog { NONE, NEW_WAVE, DELETE_ARENA, DELETE_WAVE, DISCARD_CHANGES }
    private Dialog dialog = Dialog.NONE;
    private int pendingDeleteWave = -1;
    private @Nullable Runnable afterDiscard; // what "Discard" does in the Discard changes? dialog
    private @Nullable EditBox newWaveNameBox;
    private @Nullable EditBox newWaveDelayBox;
    private String newWaveError = "";

    private boolean showPlayerPicker = false;

    // True while Enter is held down. A held key repeats, so without this, holding Enter on
    // "Delete arena…" in a right-click menu would open the dialog and then confirm it too.
    private boolean enterHeld = false;

    private ArenaDataPayload.@Nullable MobEntry editingMobOriginal = null;

    private List<ArenaDataPayload.RewardEntry> pendingArenaRewards = new ArrayList<>();
    private List<ArenaDataPayload.RewardEntry> pendingParticipationRewards = new ArrayList<>();
    private DetailView rewardReturnView = DetailView.OVERVIEW;

    // Wave clipboard: kept across screen openings, so you can copy a wave from one arena into another
    private static ArenaDataPayload.@Nullable WaveEntry copiedWave = null;
    private static @Nullable String copiedFromArena = null;
    // Mob and reward clipboards, filled from the right-click menu, also kept across screen openings
    private static ArenaDataPayload.@Nullable MobEntry copiedMob = null;
    private static @Nullable List<ArenaDataPayload.RewardEntry> copiedRewards = null;

    // The open right-click menu, or null. It lives outside the widget list, so rebuilds don't close it.
    private @Nullable ContextMenu contextMenu = null;
    private int menuWave = -1; // wave the menu was opened on, kept highlighted while the menu is open
    private int menuReward = -1; // same for a reward row on the Rewards / Participation tabs
    private int menuMob = -1; // same for a mob card in the wave editor

    // Sidebar
    private final Set<String> collapsedGroups = new HashSet<>();
    private @Nullable EditBox searchBox;   // kept between rebuilds so typing isn't interrupted
    private String search = "";

    // Scrolling, polling, dragging
    private int arenaScroll = 0;
    private int waveScroll = 0;
    private int tickCounter = 0;
    private int dragWave = -1;        // index of the wave being dragged, -1 when not dragging
    private double dragMouseY = 0;
    private int dragGrabOffset = 0;   // where inside the row the mouse grabbed it

    // Sidebar: a pressed row is a click on release, or a drag once the mouse moves a few pixels
    private @Nullable SideRow sidePress = null;
    private double sidePressY = 0;
    private boolean sideDragging = false;
    private double sideDragY = 0;
    private @Nullable String sideDragArena = null; // the arena being dragged, or null
    private @Nullable String sideDragGroup = null; // the group being dragged, or null
    private boolean rebuildAfterDrag = false;
    private int hoveredWave = -1;     // updated every frame, used by Ctrl+C

    // Text boxes drawn with our own field background: the EditBox draws only the text
    private record StyledField(EditBox box, int x, int y, int w, int h) {}
    private final List<StyledField> styledFields = new ArrayList<>();

    public MobArenaScreen(Component title) {
        super(title);
    }

    // ── Lifecycle ────────────────────────────────────────────────────────────

    @Override
    protected void init() {
        enterHeld = false; // an Enter released while the screen was closed never reached keyReleased
        ClientPlayNetworking.send(ArenaActionPayload.requestData());
        rebuildWidgets();
    }

    @Override
    public void tick() {
        super.tick();
        // Refresh once a second while the overview is showing, so the live progress bar moves.
        // Editors aren't refreshed: a rebuild there would overwrite what you're typing.
        if (detailView != DetailView.OVERVIEW) return;
        if (++tickCounter >= 20) {
            tickCounter = 0;
            ClientPlayNetworking.send(ArenaActionPayload.requestData());
        }
    }

    /** The server sent a new mob preset list: redraw the Add Mob form so its Loadout presets section shows it. */
    public void presetsChanged() {
        if (detailView == DetailView.ADD_MOB && dialog == Dialog.NONE) rebuildWidgets();
    }

    public void receiveData(ArenaDataPayload payload) {
        this.arenas = new ArrayList<>(payload.arenas());
        ArenaRadiusRenderer.onArenaData(payload);

        // Find the selected arena again by name (its index may have changed)
        selectedArena = -1;
        if (selectedArenaName != null) {
            for (int i = 0; i < arenas.size(); i++) {
                if (arenas.get(i).name().equals(selectedArenaName)) { selectedArena = i; break; }
            }
            if (selectedArena < 0 && detailView != DetailView.ADD_ARENA) {
                // The arena was deleted (or renamed by someone else): go back to the empty overview
                selectedArenaName = null;
                detailView = DetailView.OVERVIEW;
                showPlayerPicker = false;
                dialog = Dialog.NONE;
                contextMenu = null; // its actions were for the arena that's gone
            }
        }
        if (selectedArena >= 0) {
            int waves = arenas.get(selectedArena).waves().size();
            waveScroll = Math.clamp(waves - visibleWaveRows(), 0, waveScroll);
        }

        // Don't rebuild under the user's hands: it would reset the New Wave fields or cancel a drag
        if (dialog == Dialog.NEW_WAVE) return;
        if (dragWave >= 0) { rebuildAfterDrag = true; return; }
        rebuildWidgets();
    }

    private ArenaDataPayload.@Nullable ArenaEntry arena() {
        return selectedArena >= 0 && selectedArena < arenas.size() ? arenas.get(selectedArena) : null;
    }

    private void selectArena(int idx) {
        selectedArena = idx;
        selectedArenaName = arenas.get(idx).name();
        selectedWave = -1;
        waveScroll = 0;
        detailView = DetailView.OVERVIEW;
        showPlayerPicker = false;
        rebuildWidgets();
    }

    // ── Layout ───────────────────────────────────────────────────────────────

    private int guiWidth()  { return Math.min(width - 20, 900); }
    private int guiHeight() { return Math.min(height - 20, 560); }
    private int guiLeft()   { return (width - guiWidth()) / 2; }
    private int guiTop()    { return (height - guiHeight()) / 2; }
    private int sidebarW()  { return Math.clamp(guiWidth() / 4, 120, 170); }
    private int sidebarX()  { return guiLeft(); }
    private int detailX()   { return guiLeft() + sidebarW() + 1; }
    private int detailW()   { return guiWidth() - sidebarW() - 1; }

    private int sideListTop()    { return guiTop() + 42; }
    private int sideListBottom() { return guiTop() + guiHeight() - 28; }
    private int sideVisibleRows() { return Math.max(1, (sideListBottom() - sideListTop()) / SIDE_ROW_H); }

    private int footerY() { return guiTop() + guiHeight() - 14; }

    /** Info chips shown under the arena name. */
    private List<String> infoChips(ArenaDataPayload.ArenaEntry a) {
        List<String> chips = new ArrayList<>();
        chips.add(ArenaUi.prettyId(a.dimension()));
        chips.add(ArenaUi.coord(a.x()) + ", " + ArenaUi.coord(a.y()) + ", " + ArenaUi.coord(a.z()));
        chips.add(a.width() + " × " + a.length() + " blocks");
        chips.add(a.delaySeconds() + "s between waves");
        if (a.group() != null && !a.group().isBlank()) chips.add("Group: " + a.group());
        return chips;
    }

    /** How many lines the info chips wrap onto (max 2). */
    private int chipLines(ArenaDataPayload.ArenaEntry a) {
        int maxX = detailX() + detailW() - PAD - 2;
        int x = detailX() + 10;
        int lines = 1;
        for (String c : infoChips(a)) {
            int w = font.width(c) + 8;
            if (x + w > maxX && x > detailX() + 10) {
                if (lines == 2) break;
                lines++;
                x = detailX() + 10;
            }
            x += w + 4;
        }
        return lines;
    }

    private int headerBottom(ArenaDataPayload.ArenaEntry a) { return guiTop() + 30 + chipLines(a) * 15 + 3; }
    private int stripY(ArenaDataPayload.ArenaEntry a)      { return headerBottom(a) + 6; }
    private int tabsY(ArenaDataPayload.ArenaEntry a)       { return (a.session() != null ? stripY(a) + 18 : headerBottom(a)) + 6; }
    private int listTop(ArenaDataPayload.ArenaEntry a)     { return tabsY(a) + 16 + 5; }
    private int listBottom()                               { return footerY() - 4; }
    private int rowX()                                     { return detailX() + PAD; }
    private int rowW()                                     { return detailW() - PAD * 2 - 4; }

    private int visibleWaveRows() {
        ArenaDataPayload.ArenaEntry a = arena();
        if (a == null) return 1;
        return Math.max(1, (listBottom() - listTop(a) + WAVE_ROW_GAP) / WAVE_PITCH);
    }

    // ── Sidebar rows ─────────────────────────────────────────────────────────

    /** One line of the sidebar: a group header (arenaIdx == -1) or an arena. */
    private record SideRow(String group, int arenaIdx, int count) {
        boolean header() { return arenaIdx < 0; }
    }

    /**
     * What Tab completes the sidebar search to: the first arena or group name, A to Z, that starts
     * with what was typed (ignoring case). Null when nothing does or the name is already typed in full.
     */
    private @Nullable String searchCompletion(String typed) {
        if (typed.isEmpty()) return null;
        String lower = typed.toLowerCase(Locale.ROOT);
        List<String> names = new ArrayList<>();
        for (ArenaDataPayload.ArenaEntry a : arenas) {
            names.add(a.name());
            if (a.group() != null && !a.group().isBlank()) names.add(a.group());
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        for (String n : names) {
            if (n.length() > typed.length() && n.toLowerCase(Locale.ROOT).startsWith(lower)) return n;
        }
        return null;
    }

    private List<SideRow> sidebarRows() {
        String q = search.trim().toLowerCase(Locale.ROOT);
        Map<String, List<Integer>> byGroup = new LinkedHashMap<>();
        List<Integer> ungrouped = new ArrayList<>();

        for (int i = 0; i < arenas.size(); i++) {
            ArenaDataPayload.ArenaEntry a = arenas.get(i);
            String g = a.group();
            boolean match = q.isEmpty()
                    || a.name().toLowerCase(Locale.ROOT).contains(q)
                    || (g != null && g.toLowerCase(Locale.ROOT).contains(q));
            if (!match) continue;
            if (g == null || g.isBlank()) ungrouped.add(i);
            else byGroup.computeIfAbsent(g, k -> new ArrayList<>()).add(i);
        }

        // Groups in the order their first arena appears (the saved order you can drag), not A to Z
        List<String> groups = new ArrayList<>(byGroup.keySet());

        List<SideRow> rows = new ArrayList<>();
        // Arenas with no group come first, loose, with no header: above every group they can't be
        // mistaken for part of one (at the bottom they'd look like members of the last group)
        for (int i : ungrouped) rows.add(new SideRow("", i, 0));
        for (String g : groups) {
            List<Integer> members = byGroup.get(g);
            rows.add(new SideRow(g, -1, members.size()));
            // While searching, every group is open so matches are never hidden
            if (!q.isEmpty() || !collapsedGroups.contains(g)) {
                for (int i : members) rows.add(new SideRow(g, i, 0));
            }
        }
        return rows;
    }

    // ── Sidebar order: dragging arenas and groups ────────────────────────────
    //
    // The server keeps one ordered list of arenas. A group's place is where its first arena is,
    // so moving a group moves all its arenas as a block. Every move sends the whole new list.

    /** An arena's group, or null when it has none (shown loose at the top of the sidebar). */
    private static @Nullable String groupKey(ArenaDataPayload.ArenaEntry a) {
        return a.group() == null || a.group().isBlank() ? null : a.group();
    }

    /** The groups in sidebar order. */
    private List<String> groupOrder() {
        Set<String> groups = new LinkedHashSet<>();
        for (ArenaDataPayload.ArenaEntry a : arenas) if (groupKey(a) != null) groups.add(groupKey(a));
        return new ArrayList<>(groups);
    }

    /** The names of a group's arenas in order (null = the ungrouped arenas). */
    private List<String> membersOf(@Nullable String group) {
        List<String> names = new ArrayList<>();
        for (ArenaDataPayload.ArenaEntry a : arenas) if (Objects.equals(groupKey(a), group)) names.add(a.name());
        return names;
    }

    /** Sends every arena name in the new order: the arenas with no group, then group by group. */
    private void sendArenaOrder(List<String> groups, @Nullable String changedGroup, @Nullable List<String> changedMembers) {
        List<String> order = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        keys.add(null); // the arenas with no group come first, like in the sidebar
        keys.addAll(groups);
        for (String g : keys) {
            order.addAll(changedMembers != null && Objects.equals(g, changedGroup) ? changedMembers : membersOf(g));
        }
        ClientPlayNetworking.send(ArenaActionPayload.reorderArenas(order));
    }

    /** Moves an arena to position {@code to} among the arenas of its own group. */
    private void moveArena(String name, int to) {
        ArenaDataPayload.ArenaEntry a = arenas.stream().filter(e -> e.name().equals(name)).findFirst().orElse(null);
        if (a == null) return;
        List<String> members = membersOf(groupKey(a));
        int from = members.indexOf(name);
        to = Math.clamp(to, 0, members.size() - 1);
        if (from < 0 || from == to) return;
        members.remove(from);
        members.add(to, name);
        sendArenaOrder(groupOrder(), groupKey(a), members);
    }

    /** Moves a group (with all its arenas) to position {@code to} among the groups. */
    private void moveGroup(String group, int to) {
        List<String> groups = groupOrder();
        int from = groups.indexOf(group);
        to = Math.clamp(to, 0, groups.size() - 1);
        if (from < 0 || from == to) return;
        groups.remove(from);
        groups.add(to, group);
        sendArenaOrder(groups, null, null);
    }

    /** Top of sidebar row i on screen (may be outside the list when scrolled away). */
    private int sideRowTop(int i) { return sideListTop() + (i - arenaScroll) * SIDE_ROW_H; }

    /**
     * Where a dragged sidebar row would land: the insertion index, the y of the drop line, and for an
     * arena the group it lands in (null = no group). The index counts the dragged row itself, like
     * List.add(index) before it's removed from its old spot.
     */
    private record SideDrop(int index, int lineY, @Nullable String group) {}

    /**
     * Where the dragged row would land if dropped now.
     * An arena can land in any group: just under a group's header (its top, which also works for
     * collapsed groups), above any arena, after a group's last arena, or above the first group to
     * have no group at all. The landing
     * spot nearest the mouse wins. A group header lands between the other groups.
     */
    private SideDrop sideDrop(List<SideRow> rows) {
        if (sideDragArena != null) {
            List<SideDrop> spots = new ArrayList<>();
            for (int i = 0; i < rows.size(); i++) {
                SideRow r = rows.get(i);
                if (r.header()) {
                    // Above the first group when no arena is loose yet: drop here to take it out of its group
                    if (i == 0) spots.add(new SideDrop(0, sideRowTop(i), null));
                    spots.add(new SideDrop(0, sideRowTop(i) + SIDE_ROW_H, r.group()));
                } else {
                    ArenaDataPayload.ArenaEntry a = arenas.get(r.arenaIdx());
                    String key = groupKey(a);
                    int pos = membersOf(key).indexOf(a.name());
                    spots.add(new SideDrop(pos, sideRowTop(i), key));
                    boolean lastInGroup = i + 1 >= rows.size() || rows.get(i + 1).header();
                    if (lastInGroup) spots.add(new SideDrop(pos + 1, sideRowTop(i) + SIDE_ROW_H, key));
                }
            }
            SideDrop best = null;
            for (SideDrop s : spots) {
                if (best == null || Math.abs(sideDragY - s.lineY()) < Math.abs(sideDragY - best.lineY())) best = s;
            }
            return best != null ? best : new SideDrop(0, sideListTop(), null);
        }

        List<Integer> headers = new ArrayList<>(); // group headers a dragged group can land between
        for (int i = 0; i < rows.size(); i++) if (rows.get(i).header()) headers.add(i);
        for (int k = 0; k < headers.size(); k++) {
            int top = sideRowTop(headers.get(k));
            if (sideDragY < top + SIDE_ROW_H / 2.0) return new SideDrop(k, top, null);
        }
        return new SideDrop(headers.size(), sideRowTop(rows.size()), null);
    }

    /** Drops the dragged arena or group where sideDrop() says. */
    private void dropSideRow() {
        SideDrop drop = sideDrop(sidebarRows());
        if (sideDragArena != null) {
            moveArenaTo(sideDragArena, drop.group(), drop.index());
        } else if (sideDragGroup != null) {
            int from = groupOrder().indexOf(sideDragGroup);
            moveGroup(sideDragGroup, drop.index() > from ? drop.index() - 1 : drop.index());
        }
    }

    /**
     * Puts an arena at insertion index {@code at} in a group (null = no group), which may be another
     * group than its own: then its group changes too, in the same packet as the new order.
     */
    private void moveArenaTo(String name, @Nullable String group, int at) {
        ArenaDataPayload.ArenaEntry a = arenas.stream().filter(e -> e.name().equals(name)).findFirst().orElse(null);
        if (a == null) return;
        String from = groupKey(a);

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

        List<String> order = new ArrayList<>();
        for (List<String> list : lists.values()) order.addAll(list);
        if (Objects.equals(from, group)) {
            ClientPlayNetworking.send(ArenaActionPayload.reorderArenas(order));
        } else {
            ClientPlayNetworking.send(ArenaActionPayload.reorderArenas(order, name, group == null ? "" : group));
            if (group != null) collapsedGroups.remove(group); // show where it went
        }
    }

    // ── Widgets ──────────────────────────────────────────────────────────────

    @Override
    protected void rebuildWidgets() {
        // Rebuilding makes new text boxes; remember which one had focus so typing isn't interrupted
        String focusedKey = getFocused() instanceof ThemedField f && f.isFocused() ? f.key : null;

        clearWidgets();
        styledFields.clear();

        // Dialogs take over: only their own buttons are clickable while one is open
        if (dialog == Dialog.NEW_WAVE)          { buildNewWaveDialog(); return; }
        if (dialog == Dialog.DELETE_ARENA
                || dialog == Dialog.DELETE_WAVE) { buildDeleteDialog(); return; }
        if (dialog == Dialog.DISCARD_CHANGES)   { buildDiscardDialog(); return; }

        buildSidebar();

        if (showPlayerPicker)                                         buildPlayerPicker();
        else if (detailView == DetailView.ADD_ARENA)                  buildAddArena();
        else if (detailView == DetailView.EDIT_ARENA)                 buildEditArena();
        else if (detailView == DetailView.EDIT_WAVE)                  buildEditWave();
        else if (detailView == DetailView.ADD_MOB)                    buildAddMob();
        else if (detailView == DetailView.REWARD_ARENA)               buildRewardEditor(false);
        else if (detailView == DetailView.REWARD_ARENA_PARTICIPATION) buildRewardEditor(true);
        else if (detailView == DetailView.REWARD_WAVE)                buildWaveRewardEditor();
        else                                                          buildOverview();

        if (focusedKey != null) {
            for (var child : children()) {
                if (child instanceof ThemedField f && f.key.equals(focusedKey)) { setFocused(f); break; }
            }
        }
    }

    /** Adds an EditBox that we draw a themed background for, instead of vanilla's black box. */
    private EditBox addStyledField(int x, int y, int w, int h, String hint) {
        EditBox box = new EditBox(font, x + 4, y + (h - 8) / 2, w - 8, h - (h - 8) / 2, Component.literal(hint));
        box.setBordered(false);
        box.setHint(Component.literal(hint).withStyle(ChatFormatting.DARK_GRAY));
        box.setTextColor(theme().text.getRGB());
        styledFields.add(new StyledField(box, x, y, w, h));
        addRenderableWidget(box);
        return box;
    }

    private void buildSidebar() {
        int x = sidebarX() + 6;
        int w = sidebarW() - 12;

        // The search box is created once and re-added on every rebuild, so its text and focus survive
        if (searchBox == null) {
            searchBox = new EditBox(font, 0, 0, 0, 0, Component.literal("Search arenas"));
            searchBox.setBordered(false);
            searchBox.setMaxLength(48);
            searchBox.setHint(Component.literal("Search arenas").withStyle(ChatFormatting.DARK_GRAY));
            searchBox.setResponder(text -> {
                search = text;
                arenaScroll = 0;
                // Gray ghost text showing what Tab would complete to
                String done = searchCompletion(text);
                searchBox.setSuggestion(done == null ? null : done.substring(text.length()));
                rebuildWidgets();
            });
        }
        int sy = guiTop() + 22;
        searchBox.setRectangle(w - 18, 9, x + 14, sy + 3);
        searchBox.setTextColor(theme().text.getRGB());
        styledFields.add(new StyledField(searchBox, x, sy, w, 14));
        addRenderableWidget(searchBox);

        addRenderableWidget(FlatButton.of(x, guiTop() + guiHeight() - 22, w, BTN_H, "New Arena", Icon.PLUS, Style.NORMAL,
                () -> confirmLeave(this::openNewArena)));
    }

    private void openNewArena() {
        detailView = DetailView.ADD_ARENA;
        showPlayerPicker = false;
        pendingArenaRewards = new ArrayList<>();
        pendingParticipationRewards = new ArrayList<>();
        arenaFormScreen.reset();
        rebuildWidgets();
    }

    private void buildOverview() {
        ArenaDataPayload.ArenaEntry a = arena();
        if (a == null) return;

        int right = detailX() + detailW() - PAD;
        int top = guiTop() + 6;

        // ── Header buttons, right to left ──
        boolean compact = detailW() < 430;
        String areaLabel = ArenaRadiusRenderer.isEnabled(a.name()) ? "Hide Area" : "Show Area";
        int bx = right;

        FlatButton startStop;
        if (a.running()) {
            String label = "Stop Arena";
            int w = FlatButton.fitWidth(font, label, Icon.STOP);
            startStop = FlatButton.of(bx - w, top, w, BTN_H, label, Icon.STOP, Style.DANGER,
                    () -> ClientPlayNetworking.send(ArenaActionPayload.stopArena(a.name())));
        } else {
            String label = "Start Arena";
            int w = FlatButton.fitWidth(font, label, Icon.PLAY);
            startStop = FlatButton.of(bx - w, top, w, BTN_H, label, Icon.PLAY, Style.SUCCESS,
                    () -> { showPlayerPicker = true; rebuildWidgets(); });
            startStop.active = !a.waves().isEmpty();
            if (a.waves().isEmpty()) startStop.tooltip("Add a wave first");
        }
        addRenderableWidget(startStop);
        bx = startStop.getX() - 4;

        addRenderableWidget(FlatButton.of(bx - 16, top, 16, BTN_H, "", Icon.TRASH, Style.DANGER_OUTLINE,
                () -> { dialog = Dialog.DELETE_ARENA; rebuildWidgets(); }).tooltip("Delete arena"));
        bx -= 20;

        int settingsW = compact ? 16 : FlatButton.fitWidth(font, "Settings", Icon.PENCIL);
        addRenderableWidget(FlatButton.of(bx - settingsW, top, settingsW, BTN_H, compact ? "" : "Settings", Icon.PENCIL, Style.NORMAL,
                () -> { arenaFormScreen.reset(); detailView = DetailView.EDIT_ARENA; rebuildWidgets(); })
                .tooltip("Name, group, position, size and delay"));
        bx -= settingsW + 4;

        int areaW = compact ? 16 : FlatButton.fitWidth(font, areaLabel, Icon.EYE);
        addRenderableWidget(FlatButton.of(bx - areaW, top, areaW, BTN_H, compact ? "" : areaLabel, Icon.EYE, Style.NORMAL,
                () -> { ArenaRadiusRenderer.toggle(a); rebuildWidgets(); })
                .tooltip(areaLabel + ": outline the arena in the world"));

        // ── Tabs, and the buttons at the right end of their line ──
        // On a narrow panel (small window or big GUI scale) they wouldn't all fit, so step by step:
        // the buttons become icons (their names move to tooltips), then "Participation" is shortened,
        // and last the tabs share the room that's left (cut with "…", full name on hover).
        int ty = tabsY(a);
        String[] fullTabs = {"Waves (" + a.waves().size() + ")", "Rewards (" + a.rewards().size() + ")",
                "Participation (" + a.participationRewards().size() + ")"};
        String[] shortTabs = {fullTabs[0], fullTabs[1], "Particip. (" + a.participationRewards().size() + ")"};
        String pasteLabel = copiedWave == null ? "Paste"
                : "Paste \"" + ArenaUi.truncate(font, waveLabel(copiedWave), 70) + "\"";
        int addW = FlatButton.fitWidth(font, "Add Wave", Icon.PLUS);
        int pasteW = FlatButton.fitWidth(font, pasteLabel, Icon.COPY);
        int editW = FlatButton.fitWidth(font, "Edit Rewards", Icon.PENCIL);
        int fullButtonsW = tab == Tab.WAVES ? addW + 4 + pasteW : editW;
        int iconButtonsW = tab == Tab.WAVES ? 16 + 4 + 16 : 16;

        int tabsRoom = right - fullButtonsW - 8 - rowX();
        boolean iconButtons = tabsWidth(fullTabs) > tabsRoom;
        if (iconButtons) tabsRoom = right - iconButtonsW - 8 - rowX();
        String[] labels = tabsWidth(fullTabs) > tabsRoom ? shortTabs : fullTabs;
        int maxTabW = tabsWidth(labels) > tabsRoom ? Math.max(24, (tabsRoom - 4) / 3) : Integer.MAX_VALUE;

        int tx = rowX();
        tx = addTab(tx, ty, Tab.WAVES, labels[0], fullTabs[0], maxTabW);
        tx = addTab(tx, ty, Tab.REWARDS, labels[1], fullTabs[1], maxTabW);
        addTab(tx, ty, Tab.PARTICIPATION, labels[2], fullTabs[2], maxTabW);

        int tbRight = right;
        int tbY = ty + 1;
        if (tab == Tab.WAVES) {
            if (iconButtons) { addW = 16; pasteW = 16; }
            FlatButton add = FlatButton.of(tbRight - addW, tbY, addW, 14, iconButtons ? "" : "Add Wave", Icon.PLUS,
                    Style.PRIMARY, this::openNewWaveDialog);
            if (iconButtons) add.tooltip("Add Wave");
            addRenderableWidget(add);

            FlatButton paste = FlatButton.of(tbRight - addW - 4 - pasteW, tbY, pasteW, 14, iconButtons ? "" : pasteLabel,
                    Icon.COPY, Style.DASHED, () -> pasteWave(a));
            paste.active = copiedWave != null;
            String pasteTip = copiedWave == null ? "Copy a wave first (the copy icon on a wave, or Ctrl+C)"
                    : "Add a copy of \"" + waveLabel(copiedWave) + "\" to the end of this arena";
            paste.tooltip(iconButtons ? "Paste wave: " + pasteTip : pasteTip);
            addRenderableWidget(paste);

            buildWaveRowButtons(a);
        } else {
            boolean participation = tab == Tab.PARTICIPATION;
            if (iconButtons) editW = 16;
            FlatButton edit = FlatButton.of(tbRight - editW, tbY, editW, 14, iconButtons ? "" : "Edit Rewards", Icon.PENCIL,
                    Style.NORMAL, () -> openArenaRewardEditor(a, participation));
            if (iconButtons) edit.tooltip("Edit Rewards");
            addRenderableWidget(edit);
        }
    }

    /** How wide the three tabs are with these labels, gaps included. */
    private int tabsWidth(String[] labels) {
        int w = 4; // two 2px gaps
        for (String l : labels) w += font.width(l) + 14;
        return w;
    }

    /**
     * @param fullLabel shown as a tooltip when label is a shortened version of it
     * @param maxW      the most the tab may take; a longer label is cut with "…" (full text on hover)
     */
    private int addTab(int x, int y, Tab which, String label, String fullLabel, int maxW) {
        int w = Math.min(font.width(label) + 14, maxW);
        FlatButton b = FlatButton.of(x, y, w, 16, label, null, tab == which ? Style.TAB_SELECTED : Style.TAB,
                () -> { tab = which; rebuildWidgets(); });
        if (!label.equals(fullLabel)) b.tooltip(fullLabel);
        addRenderableWidget(b);
        return x + w + 2;
    }

    /** Copy / edit / delete icons on each visible wave row (not while dragging: rows move around then). */
    private void buildWaveRowButtons(ArenaDataPayload.ArenaEntry a) {
        if (dragWave >= 0) return;
        int top = listTop(a);
        int bx = rowX() + rowW() - 5 - ROW_ACTIONS_W;
        int end = Math.min(a.waves().size(), waveScroll + visibleWaveRows());
        for (int i = waveScroll; i < end; i++) {
            ArenaDataPayload.WaveEntry wave = a.waves().get(i);
            int by = top + (i - waveScroll) * WAVE_PITCH + (WAVE_ROW_H - ROW_ICON_BTN) / 2;
            addRenderableWidget(FlatButton.of(bx, by, ROW_ICON_BTN, ROW_ICON_BTN, "", Icon.COPY, Style.GHOST,
                    () -> copyWave(a, wave)).tooltip("Copy wave (Ctrl+C)"));
            addRenderableWidget(FlatButton.of(bx + ROW_ICON_BTN + 2, by, ROW_ICON_BTN, ROW_ICON_BTN, "", Icon.PENCIL, Style.GHOST,
                    () -> openWaveEditor(wave.waveNumber())).tooltip("Edit wave"));
            addRenderableWidget(FlatButton.of(bx + (ROW_ICON_BTN + 2) * 2, by, ROW_ICON_BTN, ROW_ICON_BTN, "", Icon.TRASH, Style.GHOST,
                    () -> { pendingDeleteWave = wave.waveNumber(); dialog = Dialog.DELETE_WAVE; rebuildWidgets(); })
                    .tooltip("Delete wave"));
        }
    }

    // ── Dialogs ──────────────────────────────────────────────────────────────

    private static final int NEW_WAVE_W = 220, NEW_WAVE_H = 118;
    private static final int DELETE_W = 250, DELETE_H = 92;

    private int dialogX(int w) { return guiLeft() + (guiWidth() - w) / 2; }
    private int dialogY(int h) { return guiTop() + (guiHeight() - h) / 2; }

    private void openNewWaveDialog() {
        ArenaDataPayload.ArenaEntry a = arena();
        if (a == null) return;
        newWaveError = "";
        dialog = Dialog.NEW_WAVE;
        newWaveNameBox = null; // fresh fields with default values
        rebuildWidgets();
    }

    private void buildNewWaveDialog() {
        ArenaDataPayload.ArenaEntry a = arena();
        if (a == null) { dialog = Dialog.NONE; rebuildWidgets(); return; }
        int x = dialogX(NEW_WAVE_W), y = dialogY(NEW_WAVE_H);
        int fw = NEW_WAVE_W - 20;

        String oldName = newWaveNameBox != null ? newWaveNameBox.getValue() : "Wave " + (a.waves().size() + 1);
        String oldDelay = newWaveDelayBox != null ? newWaveDelayBox.getValue() : String.valueOf(a.delaySeconds());

        newWaveNameBox = addStyledField(x + 10, y + 42, fw, 16, "Wave name");
        newWaveNameBox.setMaxLength(24);
        newWaveNameBox.setValue(oldName);

        newWaveDelayBox = addStyledField(x + 10, y + 74, fw, 16, "Seconds");
        newWaveDelayBox.setMaxLength(6);
        newWaveDelayBox.setValue(oldDelay);

        setFocused(newWaveNameBox);

        int by = y + NEW_WAVE_H - 24;
        addRenderableWidget(FlatButton.of(x + NEW_WAVE_W - 10 - 60, by, 60, BTN_H, "Create", Icon.CHECK, Style.PRIMARY,
                this::submitNewWave));
        addRenderableWidget(FlatButton.of(x + NEW_WAVE_W - 10 - 60 - 4 - 56, by, 56, BTN_H, "Cancel", null, Style.NORMAL,
                this::closeDialog));
    }

    private void submitNewWave() {
        ArenaDataPayload.ArenaEntry a = arena();
        if (a == null || newWaveNameBox == null || newWaveDelayBox == null) return;
        String name = newWaveNameBox.getValue().trim();
        String delayText = newWaveDelayBox.getValue().trim();
        int delay = -1; // -1 = use the arena's default delay
        if (!delayText.isEmpty()) {
            try {
                delay = Integer.parseInt(delayText);
            } catch (NumberFormatException e) {
                newWaveError = "Delay must be a whole number of seconds.";
                return;
            }
            if (delay < 0) {
                newWaveError = "Delay can't be negative.";
                return;
            }
        }
        ClientPlayNetworking.send(ArenaActionPayload.addWaveFull(a.name(), name, delay));
        closeDialog();
    }

    private void buildDeleteDialog() {
        ArenaDataPayload.ArenaEntry a = arena();
        if (a == null) { dialog = Dialog.NONE; rebuildWidgets(); return; }
        int x = dialogX(DELETE_W), y = dialogY(DELETE_H);
        int by = y + DELETE_H - 24;

        addRenderableWidget(FlatButton.of(x + DELETE_W - 10 - 60, by, 60, BTN_H, "Delete", Icon.TRASH, Style.DANGER,
                this::confirmDelete));
        addRenderableWidget(FlatButton.of(x + DELETE_W - 10 - 60 - 4 - 56, by, 56, BTN_H, "Cancel", null, Style.NORMAL,
                this::closeDialog));
    }

    /** The Delete button of the Delete arena / Delete wave dialog (also Enter). */
    private void confirmDelete() {
        ArenaDataPayload.ArenaEntry a = arena();
        if (a != null) {
            if (dialog == Dialog.DELETE_WAVE) {
                ClientPlayNetworking.send(ArenaActionPayload.removeWave(a.name(), pendingDeleteWave));
            } else {
                ClientPlayNetworking.send(ArenaActionPayload.removeArena(a.name()));
                selectedArena = -1;
                selectedArenaName = null;
            }
        }
        closeDialog();
    }

    /** "Discard changes?": shown by goBack() when the editor being left has unsaved changes. */
    private void buildDiscardDialog() {
        int x = dialogX(DELETE_W), y = dialogY(DELETE_H);
        int by = y + DELETE_H - 24;
        int discardW = FlatButton.fitWidth(font, "Discard", Icon.TRASH);
        int keepW = FlatButton.fitWidth(font, "Keep editing", null);
        addRenderableWidget(FlatButton.of(x + DELETE_W - 10 - discardW, by, discardW, BTN_H, "Discard", Icon.TRASH, Style.DANGER,
                this::confirmDiscard));
        addRenderableWidget(FlatButton.of(x + DELETE_W - 10 - discardW - 4 - keepW, by, keepW, BTN_H, "Keep editing", null,
                Style.NORMAL, this::closeDialog));
    }

    /** The Discard button of the Discard changes? dialog (also Enter). */
    private void confirmDiscard() {
        Runnable leave = afterDiscard;
        afterDiscard = null;
        dialog = Dialog.NONE;
        setFocused(null);
        if (leave != null) leave.run();
        else leaveEditor();
    }

    private void closeDialog() {
        dialog = Dialog.NONE;
        pendingDeleteWave = -1;
        afterDiscard = null;
        newWaveNameBox = null;
        newWaveDelayBox = null;
        newWaveError = "";
        setFocused(null);
        rebuildWidgets();
    }

    // ── Wave actions ─────────────────────────────────────────────────────────

    private static String waveLabel(ArenaDataPayload.WaveEntry w) {
        return w.name() != null && !w.name().isEmpty() ? w.name() : "Wave " + w.waveNumber();
    }

    private void copyWave(ArenaDataPayload.ArenaEntry a, ArenaDataPayload.WaveEntry wave) {
        copiedWave = wave;
        copiedFromArena = a.name();
        rebuildWidgets();
    }

    /** Pastes the copied wave at the end of the arena. */
    private void pasteWave(ArenaDataPayload.ArenaEntry a) {
        if (copiedWave != null) pasteWaveAt(a, copiedWave, 0);
    }

    /**
     * Adds a copy of a wave (mobs, delay and rewards) to an arena.
     * position is the wave number the copy gets (1 = first); 0 puts it at the end.
     * The server does the inserting, so it stays right even if our copy of the list is a moment old.
     */
    private void pasteWaveAt(ArenaDataPayload.ArenaEntry a, ArenaDataPayload.WaveEntry wave, int position) {
        ClientPlayNetworking.send(new ArenaPasteWavePayload(
                a.name(), wave.name(),
                wave.delaySeconds() != null ? wave.delaySeconds() : -1,
                wave.mobs(), wave.rewards(), position));
    }

    private void openWaveRewards(int waveNumber) {
        openWaveEditor(waveNumber);
        ArenaDataPayload.WaveEntry wave = selectedWaveEntry();
        if (wave == null) return;
        rewardScreen.prefill(wave.rewards());
        rewardReturnView = DetailView.EDIT_WAVE;
        detailView = DetailView.REWARD_WAVE;
        rebuildWidgets();
    }

    /**
     * Makes a copy of an arena: same place, size, delay, group and rewards, and a copy of every wave.
     * Each step is its own packet; the server handles them in the order they were sent.
     */
    private void duplicateArena(ArenaDataPayload.ArenaEntry a) {
        String name = a.name() + " copy";
        for (int n = 2; arenaNamed(name) != null; n++) name = a.name() + " copy " + n;

        ClientPlayNetworking.send(ArenaActionPayload.createArena(name, a.x(), a.y(), a.z(), a.width(), a.length(), a.delaySeconds()));
        if (a.group() != null && !a.group().isBlank()) ClientPlayNetworking.send(ArenaActionPayload.setArenaGroup(name, a.group()));
        if (!a.rewards().isEmpty()) ClientPlayNetworking.send(new ArenaSetRewardsPayload(name, 0, false, a.rewards()));
        if (!a.participationRewards().isEmpty()) ClientPlayNetworking.send(new ArenaSetRewardsPayload(name, 0, true, a.participationRewards()));
        ArenaDataPayload.ArenaEntry target = new ArenaDataPayload.ArenaEntry(name, a.x(), a.y(), a.z(), a.width(), a.length(),
                a.delaySeconds(), false, a.group(), List.of(), List.of(), List.of(), a.dimension(), null);
        for (ArenaDataPayload.WaveEntry w : a.waves()) pasteWaveAt(target, w, 0);

        // Select the copy as soon as the server sends it back
        selectedArenaName = name;
        selectedWave = -1;
        waveScroll = 0;
        detailView = DetailView.OVERVIEW;
        showPlayerPicker = false;
        rebuildWidgets();
    }

    private ArenaDataPayload.@Nullable ArenaEntry arenaNamed(String name) {
        for (ArenaDataPayload.ArenaEntry a : arenas) if (a.name().equals(name)) return a;
        return null;
    }

    /** Selects an arena by name (if it still exists). Returns false if it's gone. */
    private boolean selectArenaNamed(String name) {
        for (int i = 0; i < arenas.size(); i++) {
            if (arenas.get(i).name().equals(name)) {
                if (i != selectedArena || detailView != DetailView.OVERVIEW || showPlayerPicker) selectArena(i);
                return true;
            }
        }
        return false;
    }

    private void openWaveEditor(int waveNumber) {
        ArenaDataPayload.ArenaEntry a = arena();
        if (a == null) return;
        selectedWave = waveNumber;
        ArenaDataPayload.WaveEntry wave = selectedWaveEntry();
        if (wave == null) return;
        waveFormScreen.open(wave, a.delaySeconds());
        detailView = DetailView.EDIT_WAVE;
        setFocused(null);
        rebuildWidgets();
    }

    /** Moves a wave from one position to another using the existing one-step up/down actions. */
    private void moveWave(ArenaDataPayload.ArenaEntry a, int from, int to) {
        if (from == to) return;
        int number = from + 1;
        if (to < from) {
            for (int k = 0; k < from - to; k++) ClientPlayNetworking.send(ArenaActionPayload.moveWaveUp(a.name(), number - k));
        } else {
            for (int k = 0; k < to - from; k++) ClientPlayNetworking.send(ArenaActionPayload.moveWaveDown(a.name(), number + k));
        }
    }

    /** Index the dragged wave would land on if dropped now. */
    private int dropIndex(ArenaDataPayload.ArenaEntry a) {
        double floatingTop = dragMouseY - dragGrabOffset;
        int slot = (int) Math.round((floatingTop - listTop(a)) / WAVE_PITCH) + waveScroll;
        return Math.clamp(slot, 0, a.waves().size() - 1);
    }

    /** Top of the first reward row on the Rewards / Participation tabs (below the one-line "about" text). */
    private int rewardListTop(ArenaDataPayload.ArenaEntry a) { return listTop(a) + 2 + 16; }

    /** How many reward rows fit before the list runs into the footer. */
    private int visibleRewardRows(ArenaDataPayload.ArenaEntry a) {
        return Math.max(0, (listBottom() - rewardListTop(a)) / REWARD_ROW_H);
    }

    /** Index of the reward row under the mouse on the Rewards / Participation tabs, or -1. */
    private int rewardAt(ArenaDataPayload.ArenaEntry a, List<ArenaDataPayload.RewardEntry> rewards, double mx, double my) {
        if (mx < rowX() || mx >= rowX() + rowW()) return -1;
        int top = rewardListTop(a);
        if (my < top) return -1;
        int idx = (int) (my - top) / REWARD_ROW_H;
        // When the list doesn't fit, the last line is "+N more", not a reward
        int shown = Math.min(rewards.size(), visibleRewardRows(a));
        return idx < shown ? idx : -1;
    }

    private int waveAt(ArenaDataPayload.ArenaEntry a, double mx, double my) {
        if (mx < rowX() || mx >= rowX() + rowW()) return -1;
        int top = listTop(a);
        if (my < top || my >= listBottom()) return -1;
        int rel = (int) (my - top);
        if (rel % WAVE_PITCH >= WAVE_ROW_H) return -1; // in the gap between rows
        int idx = waveScroll + rel / WAVE_PITCH;
        return idx < a.waves().size() && idx < waveScroll + visibleWaveRows() ? idx : -1;
    }

    // ── Editors (unchanged screens, shown in the detail panel) ───────────────

    private void buildAddArena() {
        arenaFormScreen.buildWidgets(this::addRenderableWidget, font,
                detailX(), detailW(), guiTop(), guiHeight(), null,
                pendingArenaRewards.size(), pendingParticipationRewards.size(),
                (name, x, y, z, width, length, delay, group) -> {
                    ClientPlayNetworking.send(ArenaActionPayload.createArena(name, x, y, z, width, length, delay));
                    if (!group.isEmpty()) ClientPlayNetworking.send(ArenaActionPayload.setArenaGroup(name, group));
                    if (!pendingArenaRewards.isEmpty())
                        ClientPlayNetworking.send(new ArenaSetRewardsPayload(name, 0, false, pendingArenaRewards));
                    if (!pendingParticipationRewards.isEmpty())
                        ClientPlayNetworking.send(new ArenaSetRewardsPayload(name, 0, true, pendingParticipationRewards));
                    pendingArenaRewards = new ArrayList<>();
                    pendingParticipationRewards = new ArrayList<>();
                    arenaFormScreen.reset();
                    // Select the new arena as soon as the server sends it back
                    selectedArenaName = name;
                    detailView = DetailView.OVERVIEW;
                    rebuildWidgets();
                },
                this::goBack,
                () -> openRewardEditorFromForm(DetailView.ADD_ARENA, false),
                () -> openRewardEditorFromForm(DetailView.ADD_ARENA, true));
    }

    private void buildEditArena() {
        ArenaDataPayload.ArenaEntry a = arena();
        if (a == null) return;
        arenaFormScreen.buildWidgets(this::addRenderableWidget, font,
                detailX(), detailW(), guiTop(), guiHeight(), a,
                a.rewards().size(), a.participationRewards().size(),
                (newName, x, y, z, width, length, delay, group) -> {
                    ClientPlayNetworking.send(ArenaActionPayload.editArena(a.name(), newName, x, y, z, width, length, delay));
                    String targetName = newName.isEmpty() ? a.name() : newName;
                    ClientPlayNetworking.send(ArenaActionPayload.setArenaGroup(targetName, group));
                    selectedArenaName = targetName; // keep it selected after a rename
                    arenaFormScreen.reset();
                    detailView = DetailView.OVERVIEW;
                    rebuildWidgets();
                },
                this::goBack,
                () -> openRewardEditorFromForm(DetailView.EDIT_ARENA, false),
                () -> openRewardEditorFromForm(DetailView.EDIT_ARENA, true));
    }

    private void openRewardEditorFromForm(DetailView from, boolean participation) {
        ArenaDataPayload.ArenaEntry a = arena();
        if (from == DetailView.ADD_ARENA) {
            rewardScreen.prefill(participation ? pendingParticipationRewards : pendingArenaRewards);
        } else if (a != null) {
            rewardScreen.prefill(participation ? a.participationRewards() : a.rewards());
        }
        rewardReturnView = from;
        detailView = participation ? DetailView.REWARD_ARENA_PARTICIPATION : DetailView.REWARD_ARENA;
        rebuildWidgets();
    }

    private boolean isRewardView() {
        return !showPlayerPicker && (detailView == DetailView.REWARD_ARENA
                || detailView == DetailView.REWARD_ARENA_PARTICIPATION || detailView == DetailView.REWARD_WAVE);
    }

    /** True when the reward editor is editing an existing arena (not the New Arena form). */
    private boolean rewardsForExistingArena() {
        return rewardReturnView != DetailView.ADD_ARENA && arena() != null;
    }

    private void buildRewardEditor(boolean participation) {
        boolean existing = rewardsForExistingArena();
        ArenaDataPayload.ArenaEntry a = arena();
        rewardScreen.buildWidgets(this::addRenderableWidget, font,
                detailX(), detailW(), guiTop(), guiHeight(),
                rewards -> {
                    if (existing && a != null) {
                        ClientPlayNetworking.send(new ArenaSetRewardsPayload(a.name(), 0, participation, rewards));
                    } else if (participation) {
                        pendingParticipationRewards = rewards;
                    } else {
                        pendingArenaRewards = rewards;
                    }
                    detailView = rewardReturnView;
                    rebuildWidgets();
                },
                this::goBack, // asks first if there are unsaved changes
                this::rebuildWidgets);
    }

    private void buildWaveRewardEditor() {
        ArenaDataPayload.ArenaEntry a = arena();
        if (a == null) { detailView = DetailView.OVERVIEW; rebuildWidgets(); return; }
        rewardScreen.buildWidgets(this::addRenderableWidget, font,
                detailX(), detailW(), guiTop(), guiHeight(),
                rewards -> {
                    // Into the wave editor's draft; saved with the rest of the wave by Save Wave
                    waveFormScreen.setRewards(rewards);
                    detailView = DetailView.EDIT_WAVE;
                    rebuildWidgets();
                },
                this::goBack, // asks first if there are unsaved changes
                this::rebuildWidgets);
    }

    private ArenaDataPayload.@Nullable WaveEntry selectedWaveEntry() {
        ArenaDataPayload.ArenaEntry a = arena();
        if (a == null) return null;
        return a.waves().stream().filter(w -> w.waveNumber() == selectedWave).findFirst().orElse(null);
    }

    private void buildEditWave() {
        ArenaDataPayload.ArenaEntry a = arena();
        ArenaDataPayload.WaveEntry wave = selectedWaveEntry();
        if (a == null || wave == null) { detailView = DetailView.OVERVIEW; rebuildWidgets(); return; }

        waveFormScreen.buildWidgets(this::addRenderableWidget, font,
                detailX(), detailW(), guiTop(), guiHeight(), a, wave, waveEditorActions(a, wave));
    }

    /** What the wave editor's buttons (and its right-click menu) do. */
    private WaveFormScreen.Actions waveEditorActions(ArenaDataPayload.ArenaEntry a, ArenaDataPayload.WaveEntry wave) {
        return new WaveFormScreen.Actions() {
                    @Override public void save(String name, @Nullable Integer delay,
                                               List<ArenaDataPayload.MobEntry> mobs, List<ArenaDataPayload.RewardEntry> rewards) {
                        // The whole draft in one packet; the server replaces the wave with it
                        ClientPlayNetworking.send(new ArenaSaveWavePayload(a.name(), selectedWave, name,
                                delay != null ? delay : -1, mobs, rewards));
                        detailView = DetailView.OVERVIEW;
                        rebuildWidgets();
                    }
                    @Override public void back() { goBack(); }
                    @Override public void openWave(int waveNumber) { openWaveEditor(waveNumber); }
                    // Mob changes only touch the editor's draft; nothing is sent until Save Wave
                    @Override public void changeCount(ArenaDataPayload.MobEntry mob, int delta) {
                        waveFormScreen.changeCount(mob, delta);
                        rebuildWidgets();
                    }
                    @Override public void removeMob(ArenaDataPayload.MobEntry mob) {
                        waveFormScreen.removeMob(mob);
                        rebuildWidgets();
                    }
                    @Override public void editMob(ArenaDataPayload.MobEntry mob) {
                        editingMobOriginal = mob;
                        addMobScreen.prefill(mob);
                        openAddMob();
                    }
                    @Override public void duplicateMob(ArenaDataPayload.MobEntry mob) {
                        editingMobOriginal = null;
                        addMobScreen.prefillAsNew(mob);
                        openAddMob();
                    }
                    @Override public void addMob() {
                        editingMobOriginal = null;
                        addMobScreen.reset();
                        openAddMob();
                    }
                    @Override public void editRewards() {
                        rewardScreen.prefill(waveFormScreen.rewards());
                        rewardReturnView = DetailView.EDIT_WAVE;
                        detailView = DetailView.REWARD_WAVE;
                        rebuildWidgets();
                    }
                };
    }

    /** Adds the copied mob to the wave editor's draft (merged into an identical mob if there is one). */
    private void pasteMob() {
        ArenaDataPayload.MobEntry m = copiedMob;
        if (m == null) return;
        waveFormScreen.addMob(m);
        rebuildWidgets();
    }

    private void openAddMob() {
        detailView = DetailView.ADD_MOB;
        setFocused(null);
        rebuildWidgets();
    }

    private void buildPlayerPicker() {
        playerPickerScreen.buildWidgets(this::addRenderableWidget,
                detailX(), detailW(), guiTop(), guiHeight(),
                this::rebuildWidgets,
                () -> { showPlayerPicker = false; playerPickerScreen.clearSelection(); rebuildWidgets(); },
                () -> {
                    List<String> selected = playerPickerScreen.getSelectedPlayers();
                    ArenaDataPayload.ArenaEntry a = arena();
                    if (!selected.isEmpty() && a != null) {
                        ClientPlayNetworking.send(ArenaActionPayload.startArena(a.name(), selected));
                    }
                    showPlayerPicker = false;
                    rebuildWidgets();
                });
    }

    private void buildAddMob() {
        ArenaDataPayload.ArenaEntry a = arena();
        if (a == null) return;
        addMobScreen.buildWidgets(this::addRenderableWidget, font,
                detailX(), detailW(), guiTop(), guiHeight(), selectedWave,
                (mobType, count, size, ridingMob, mainHandItem, offHandItem, armorItems, potionEffects, enchantments) -> {
                    // Add Mob is always opened from the wave editor: the mob goes into its draft, saved with Save Wave
                    ArenaDataPayload.MobEntry mob = new ArenaDataPayload.MobEntry(mobType, count, size,
                            blankToNull(ridingMob), blankToNull(mainHandItem), blankToNull(offHandItem),
                            armorItems == null ? List.of() : armorItems,
                            blankToNull(potionEffects), blankToNull(enchantments));
                    if (editingMobOriginal != null) waveFormScreen.replaceMob(editingMobOriginal, mob);
                    else waveFormScreen.addMob(mob);
                    editingMobOriginal = null;
                    detailView = DetailView.EDIT_WAVE;
                    rebuildWidgets();
                },
                this::goBack,
                this::rebuildWidgets);
    }

    /**
     * Steps back one level, like a Back button: closes a dialog, the player picker or the current
     * editor. Returns false when already on the overview (so Escape then closes the whole screen).
     * Every Back, Cancel and Escape comes through here, so this is the one place that asks
     * "Discard changes?" before an editor with unsaved changes is left.
     */
    private boolean goBack() {
        if (dialog != Dialog.NONE) { closeDialog(); return true; } // Escape on the dialog = Keep editing
        if (editorHasUnsavedChanges()) {
            confirmLeave(this::leaveEditor);
            return true;
        }
        return leaveEditor();
    }

    /**
     * Runs an action that leaves the editor on screen (like picking another arena in the sidebar),
     * but if the editor has unsaved changes, asks "Discard changes?" first and only runs it on Discard.
     */
    private void confirmLeave(Runnable leave) {
        if (!editorHasUnsavedChanges()) {
            leave.run();
            return;
        }
        afterDiscard = leave;
        dialog = Dialog.DISCARD_CHANGES;
        setFocused(null);
        rebuildWidgets();
    }

    /** True when the editor on screen shows "Unsaved changes". */
    private boolean editorHasUnsavedChanges() {
        if (showPlayerPicker) return false;
        return switch (detailView) {
            case EDIT_WAVE -> waveFormScreen.hasUnsavedChanges();
            case EDIT_ARENA -> arenaFormScreen.hasUnsavedChanges();
            case ADD_MOB -> addMobScreen.hasUnsavedChanges();
            case REWARD_ARENA, REWARD_ARENA_PARTICIPATION, REWARD_WAVE -> rewardScreen.hasUnsavedChanges();
            default -> false;
        };
    }

    /** goBack() without asking: closes the player picker or the current editor, dropping its changes. */
    private boolean leaveEditor() {
        if (showPlayerPicker) {
            showPlayerPicker = false;
            playerPickerScreen.clearSelection();
            rebuildWidgets();
            return true;
        }
        switch (detailView) {
            case OVERVIEW -> { return false; }
            case ADD_ARENA, EDIT_ARENA -> {
                if (detailView == DetailView.ADD_ARENA) {
                    pendingArenaRewards = new ArrayList<>();
                    pendingParticipationRewards = new ArrayList<>();
                }
                arenaFormScreen.reset();
                detailView = DetailView.OVERVIEW;
            }
            case REWARD_ARENA, REWARD_ARENA_PARTICIPATION -> detailView = rewardReturnView;
            case REWARD_WAVE -> detailView = DetailView.EDIT_WAVE;
            case ADD_MOB -> {
                editingMobOriginal = null;
                addMobScreen.reset();
                detailView = DetailView.EDIT_WAVE;
            }
            default -> detailView = DetailView.OVERVIEW;
        }
        rebuildWidgets();
        return true;
    }

    // ── Rendering ────────────────────────────────────────────────────────────

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor g, int mx, int my, float delta) {
        // While a right-click menu is open, everything under it acts as if the mouse were away:
        // no hover highlights or tooltips peeking out from behind the menu
        int menuMx = mx, menuMy = my;
        if (contextMenu != null) { mx = -10000; my = -10000; }
        ArenaUi.beginFrame(); // forget last frame's shortened text (see the tooltip at the end)

        Theme t = theme();
        int gl = guiLeft(), gt = guiTop(), gw = guiWidth(), gh = guiHeight();

        // Frame: sidebar, divider, detail panel
        g.fill(gl, gt, gl + gw, gt + gh, t.bg.getRGB());
        g.fill(sidebarX(), gt, sidebarX() + sidebarW(), gt + gh, t.sidebar.getRGB());
        g.fill(sidebarX() + sidebarW(), gt, sidebarX() + sidebarW() + 1, gt + gh, t.border.getRGB());
        g.fill(detailX(), gt, detailX() + detailW(), gt + gh, t.panel.getRGB());

        hoveredWave = -1;
        String chipTooltip = null;

        renderSidebar(g, t, mx, my);

        if (showPlayerPicker) {
            ArenaDataPayload.ArenaEntry picked = arena();
            playerPickerScreen.render(g, font, t, detailX(), detailW(), gt, gh, picked != null ? picked.name() : "");
        } else if (detailView == DetailView.OVERVIEW) {
            chipTooltip = renderOverview(g, t, mx, my);
        } else {
            renderEditor(g, t, mx, my);
        }

        if (dialog != Dialog.NONE) {
            ArenaUi.clearCuts(); // the dialog covers the panel: text under it shouldn't show tooltips
            renderDialog(g, t);
        }
        renderStyledFields(g, t);

        super.extractRenderState(g, mx, my, delta);

        // Drawn last so they sit on top of the widgets
        ArenaDataPayload.ArenaEntry a = arena();
        if (dragWave >= 0 && a != null && dragWave < a.waves().size()) {
            int y = (int) Math.round(dragMouseY) - dragGrabOffset;
            y = Math.clamp(y, listTop(a) - 4, listBottom() - WAVE_ROW_H + 4);
            drawWaveRow(g, t, a, dragWave, rowX(), y, true, true, mx, my);
        }
        // Suggestion lists stay hidden while a dialog covers the editor
        if (dialog == Dialog.NONE && detailView == DetailView.ADD_MOB) addMobScreen.renderDropdown(g, font);
        if (dialog == Dialog.NONE && (detailView == DetailView.REWARD_ARENA
                || detailView == DetailView.REWARD_ARENA_PARTICIPATION || detailView == DetailView.REWARD_WAVE)) {
            rewardScreen.renderDropdown(g, font);
        }
        if (chipTooltip != null && dialog == Dialog.NONE && dragWave < 0) {
            // One tooltip line per "\n" (the "+N" tooltip lists one hidden mob per line)
            List<Component> lines = new ArrayList<>();
            for (String line : chipTooltip.split("\n")) lines.add(Component.literal(line));
            g.setComponentTooltipForNextFrame(font, lines, mx, my);
        } else if (dragWave < 0 && !sideDragging && !overWidget(mx, my)) {
            // Hovering text that was shortened with "…" shows all of it (buttons and text boxes have their own)
            String full = ArenaUi.cutAt(mx, my);
            if (full != null) g.setTooltipForNextFrame(font, Component.literal(full), mx, my);
        }

        g.outline(gl, gt, gw, gh, t.border.getRGB());

        if (contextMenu != null) contextMenu.render(g, font, menuMx, menuMy);
    }

    /** True if the mouse is over a visible button or text box (they show their own tooltips). */
    private boolean overWidget(int mx, int my) {
        for (var child : children()) {
            if (child instanceof AbstractWidget w && w.visible && w.isMouseOver(mx, my)) return true;
        }
        return false;
    }

    private void renderStyledFields(GuiGraphicsExtractor g, Theme t) {
        for (StyledField f : styledFields) {
            boolean focused = f.box().isFocused();
            ArenaUi.box(g, f.x(), f.y(), f.w(), f.h(), ArenaUi.field(t), focused ? t.accent.getRGB() : t.border.getRGB());
            if (f.box() == searchBox) Icon.SEARCH.draw(g, f.x() + 4, f.y() + 4, t.subtext.getRGB());
        }
    }

    private void renderSidebar(GuiGraphicsExtractor g, Theme t, int mx, int my) {
        int sx = sidebarX();
        int sw = sidebarW();
        int gt = guiTop();

        g.text(font, Component.literal("Mob Arenas").withStyle(ChatFormatting.BOLD), sx + 7, gt + 9, t.header.getRGB(), false);
        String count = String.valueOf(arenas.size());
        g.text(font, count, sx + sw - 7 - font.width(count), gt + 9, t.subtext.getRGB(), false);

        if (dialog != Dialog.NONE) {
            // The search field isn't added as a widget while a dialog is open; draw its box anyway
            ArenaUi.box(g, sx + 6, gt + 22, sw - 12, 14, ArenaUi.field(t), t.border.getRGB());
            Icon.SEARCH.draw(g, sx + 10, gt + 26, t.subtext.getRGB());
            if (!search.isEmpty()) ArenaUi.text(g, font, search, sw - 32, sx + 20, gt + 25, t.text.getRGB());
        }

        List<SideRow> rows = sidebarRows();
        int top = sideListTop();
        int visible = sideVisibleRows();
        arenaScroll = Math.clamp(arenaScroll, 0, Math.max(0, rows.size() - visible));

        if (rows.isEmpty()) {
            String msg = arenas.isEmpty() ? "No arenas yet" : "No matches";
            g.text(font, msg, sx + 10, top + 4, t.subtext.getRGB(), false);
        }

        int rx = sx + 4, rw = sw - 8 - 3;
        SideDrop drop = sideDragging ? sideDrop(rows) : null;
        for (int i = arenaScroll; i < Math.min(rows.size(), arenaScroll + visible); i++) {
            SideRow row = rows.get(i);
            int ry = top + (i - arenaScroll) * SIDE_ROW_H;
            boolean hot = dialog == Dialog.NONE && !sideDragging && mx >= rx && mx < rx + rw && my >= ry && my < ry + SIDE_ROW_H - 1;
            // The row being dragged stays tinted where it was, so you can see what you picked up
            boolean dragged = sideDragging && (row.header()
                    ? row.group().equals(sideDragGroup)
                    : arenas.get(row.arenaIdx()).name().equals(sideDragArena));
            if (dragged) g.fill(rx, ry, rx + rw, ry + SIDE_ROW_H - 1, ArenaUi.tint(t, t.accent.getRGB()));
            // Dragging an arena: light up the header of the group it would land in
            if (drop != null && sideDragArena != null && row.header()
                    && row.group().equals(drop.group())) {
                g.fill(rx, ry, rx + rw, ry + SIDE_ROW_H - 1, ArenaUi.hover(t, t.sidebar.getRGB()));
            }

            if (row.header()) {
                boolean collapsed = search.isBlank() && collapsedGroups.contains(row.group());
                int col = hot ? t.text.getRGB() : t.subtext.getRGB();
                (collapsed ? Icon.CHEVRON_RIGHT : Icon.CHEVRON_DOWN)
                        .drawCentered(g, rx + 2, ry, 7, SIDE_ROW_H - 1, col);
                String label = ArenaUi.truncate(font, row.group().toUpperCase(Locale.ROOT), rw - 30);
                g.text(font, label, rx + 12, ry + 3, col, false);
                // Shown in capitals, so only a shortened label counts; the tooltip gives the name as typed
                if (!label.equals(row.group().toUpperCase(Locale.ROOT))) ArenaUi.noteCut(font, row.group(), label, rx + 12, ry + 3);
                String n = String.valueOf(row.count());
                g.text(font, n, rx + rw - 3 - font.width(n), ry + 3, t.subtext.getRGB(), false);
            } else {
                ArenaDataPayload.ArenaEntry a = arenas.get(row.arenaIdx());
                boolean selected = row.arenaIdx() == selectedArena
                        && detailView != DetailView.ADD_ARENA;
                if (selected) g.fill(rx, ry, rx + rw, ry + SIDE_ROW_H - 1, ArenaUi.tint(t, t.accent.getRGB()));
                else if (hot) g.fill(rx, ry, rx + rw, ry + SIDE_ROW_H - 1, ArenaUi.hover(t, t.sidebar.getRGB()));

                int dot = a.running() ? t.success.getRGB() : ArenaUi.mix(t.subtext.getRGB(), t.sidebar.getRGB(), 0.4f);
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
            int lineY = Math.clamp(drop.lineY(), top, top + visible * SIDE_ROW_H);
            g.fill(rx, lineY - 1, rx + rw, lineY + 1, t.accent.getRGB());
        }
        ArenaUi.scrollbar(g, t, sx + sw - 4, top, visible * SIDE_ROW_H, rows.size(), visible, arenaScroll);
        g.fill(sx + 1, sideListBottom() + 1, sx + sw, sideListBottom() + 2, ArenaUi.divider(t));
    }

    /** Draws the overview. Returns the tooltip text for a hovered mob chip, if any. */
    private @Nullable String renderOverview(GuiGraphicsExtractor g, Theme t, int mx, int my) {
        ArenaDataPayload.ArenaEntry a = arena();
        int dx = detailX(), dw = detailW(), gt = guiTop();

        if (a == null) {
            String l1 = arenas.isEmpty() ? "No arenas yet" : "No arena selected";
            String l2 = arenas.isEmpty() ? "Create one with New Arena at the bottom left." : "Pick an arena on the left, or create a new one.";
            int cy = gt + guiHeight() / 2 - 10;
            g.centeredText(font, Component.literal(l1).withStyle(ChatFormatting.BOLD), dx + dw / 2, cy, t.header.getRGB());
            g.centeredText(font, l2, dx + dw / 2, cy + 14, t.subtext.getRGB());
            return null;
        }

        // ── Header: name, status, info chips ──
        Component name = Component.literal(a.name()).withStyle(ChatFormatting.BOLD);
        String status = a.running() ? "Running" : "Stopped";
        int pillW = font.width(status) + 14;
        int buttonsLeft = dx + dw - PAD - headerButtonsWidth(a);
        int nameMax = buttonsLeft - (dx + 10) - pillW - 14;
        String shown = ArenaUi.truncate(font, a.name(), Math.max(20, nameMax));
        Component nameShown = shown.equals(a.name()) ? name : Component.literal(shown).withStyle(ChatFormatting.BOLD);
        g.text(font, nameShown, dx + 10, gt + 10, t.header.getRGB(), false);
        ArenaUi.noteCut(font, a.name(), shown, dx + 10, gt + 10);
        int pillX = dx + 10 + font.width(nameShown) + 8;
        if (a.running()) {
            ArenaUi.statusPill(g, font, pillX, gt + 9, status, t.success.getRGB(), ArenaUi.tint(t, t.success.getRGB()), t.success.getRGB());
        } else {
            ArenaUi.statusPill(g, font, pillX, gt + 9, status, t.subtext.getRGB(),
                    ArenaUi.mix(t.panel.getRGB(), t.border.getRGB(), 0.4f), t.subtext.getRGB());
        }

        int cx = dx + 10, cy = gt + 30, lines = 1;
        int maxX = dx + dw - PAD - 2;
        for (String c : infoChips(a)) {
            int w = font.width(c) + 8;
            if (cx + w > maxX && cx > dx + 10) {
                if (lines == 2) break;
                lines++;
                cx = dx + 10;
                cy += 15;
            }
            String chipShown = ArenaUi.truncate(font, c, maxX - cx - 8);
            ArenaUi.noteCut(font, c, chipShown, cx + 4, cy + 2);
            cx += ArenaUi.chip(g, font, t, cx, cy, chipShown) + 4;
        }
        g.fill(dx, headerBottom(a), dx + dw, headerBottom(a) + 1, ArenaUi.divider(t));

        // ── Live progress ──
        if (a.session() != null) renderProgressStrip(g, t, a, a.session());

        // ── Tab underline and content ──
        int lineY = tabsY(a) + 16;
        g.fill(rowX(), lineY, dx + dw - PAD, lineY + 1, t.border.getRGB());

        String tooltip = null;
        if (tab == Tab.WAVES) tooltip = renderWaveList(g, t, a, mx, my);
        else tooltip = renderRewardList(g, t, tab == Tab.PARTICIPATION ? a.participationRewards() : a.rewards(), tab == Tab.PARTICIPATION, a, mx, my);

        // ── Footer hints ──
        int fy = footerY();
        g.fill(dx, fy - 3, dx + dw, fy - 2, ArenaUi.divider(t));
        String hint = tab == Tab.WAVES
                ? "Click a wave to edit it · Drag the grip to reorder · Right-click for more"
                : "Click a reward or Edit Rewards to change them · Right-click to copy or paste";
        String esc = "Esc to close";
        ArenaUi.text(g, font, hint, dw - 30 - font.width(esc), dx + 10, fy + 1, t.subtext.getRGB());
        g.text(font, esc, dx + dw - 10 - font.width(esc), fy + 1, t.subtext.getRGB(), false);
        return tooltip;
    }

    /** Width taken by the header's buttons, so the arena name can be shortened to fit beside them. */
    private int headerButtonsWidth(ArenaDataPayload.ArenaEntry a) {
        boolean compact = detailW() < 430;
        String areaLabel = ArenaRadiusRenderer.isEnabled(a.name()) ? "Hide Area" : "Show Area";
        int w = FlatButton.fitWidth(font, a.running() ? "Stop Arena" : "Start Arena", Icon.PLAY) + 4 + 16 + 4;
        w += (compact ? 16 : FlatButton.fitWidth(font, "Settings", Icon.PENCIL)) + 4;
        w += compact ? 16 : FlatButton.fitWidth(font, areaLabel, Icon.EYE);
        return w;
    }

    private void renderProgressStrip(GuiGraphicsExtractor g, Theme t, ArenaDataPayload.ArenaEntry a, ArenaDataPayload.SessionInfo s) {
        int x = rowX(), y = stripY(a), w = detailW() - PAD * 2, h = 18;
        int ok = t.success.getRGB();
        ArenaUi.box(g, x, y, w, h, ArenaUi.tint(t, ok), ArenaUi.mix(ok, t.panel.getRGB(), 0.55f));

        int total = Math.max(1, a.waves().size());
        boolean waiting = s.nextWaveInSeconds() >= 0;
        String left = waiting
                ? "Wave " + s.currentWave() + " in " + s.nextWaveInSeconds() + "s"
                : "Wave " + s.currentWave() + " of " + total;
        String right = (waiting ? "" : s.mobsLeft() + " of " + s.mobsTotal() + " left · ")
                + ArenaUi.plural(s.players(), "player") + " · " + ArenaUi.clock(s.elapsedSeconds());

        // Whole-arena progress: finished waves plus the share of the current wave already killed
        float waveDone = waiting || s.mobsTotal() <= 0 ? 0f : 1f - (float) s.mobsLeft() / s.mobsTotal();
        float progress = ((s.currentWave() - 1) + waveDone) / total;

        int leftW = font.width(left);
        int rightW = font.width(right);
        int barX = x + 10 + leftW + 10;
        int barW = w - (barX - x) - 10 - rightW - 10;
        if (barW < 40) { // narrow window: drop the details on the right
            right = "";
            barW = w - (barX - x) - 10;
        }
        g.text(font, left, x + 10, y + 5, ok, false);
        ArenaUi.progressBar(g, barX, y + 7, Math.max(10, barW), 4, progress, ArenaUi.field(t), ok);
        if (!right.isEmpty()) g.text(font, right, x + w - 10 - font.width(right), y + 5, t.text.getRGB(), false);
    }

    /** Draws every visible wave row. Returns the hovered mob chip's tooltip, if any. */
    private @Nullable String renderWaveList(GuiGraphicsExtractor g, Theme t, ArenaDataPayload.ArenaEntry a, int mx, int my) {
        int top = listTop(a);
        int visible = visibleWaveRows();
        List<ArenaDataPayload.WaveEntry> waves = a.waves();

        if (waves.isEmpty()) {
            int cy = top + (listBottom() - top) / 2 - 10;
            g.centeredText(font, Component.literal("No waves yet").withStyle(ChatFormatting.BOLD), detailX() + detailW() / 2, cy, t.header.getRGB());
            g.centeredText(font, "Add one with Add Wave, or paste a copied wave.", detailX() + detailW() / 2, cy + 14, t.subtext.getRGB());
            return null;
        }

        // While dragging, the other rows close up around a gap where the wave will land
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < waves.size(); i++) order.add(i);
        int gap;
        if (dragWave >= 0 && dragWave < waves.size()) {
            gap = dropIndex(a);
            order.remove(Integer.valueOf(dragWave));
            order.add(gap, -1);
        }

        if (contextMenu != null) hoveredWave = menuWave; // keep the right-clicked wave lit
        else if (dialog == Dialog.NONE && dragWave < 0 && !showPlayerPicker) hoveredWave = waveAt(a, mx, my);

        String tooltip = null;
        int end = Math.min(order.size(), waveScroll + visible);
        for (int slot = waveScroll; slot < end; slot++) {
            int y = top + (slot - waveScroll) * WAVE_PITCH;
            int idx = order.get(slot);
            if (idx < 0) {
                ArenaUi.dashedOutline(g, rowX(), y, rowW(), WAVE_ROW_H, t.accent.getRGB());
                continue;
            }
            String tip = drawWaveRow(g, t, a, idx, rowX(), y, idx == hoveredWave, false, mx, my);
            if (tip != null) tooltip = tip;
        }
        ArenaUi.scrollbar(g, t, rowX() + rowW() + 2, top, visible * WAVE_PITCH - WAVE_ROW_GAP, waves.size(), visible, waveScroll);
        return tooltip;
    }

    /**
     * Draws one wave card. The copy / edit / delete buttons on its right are separate widgets.
     * Returns the hovered mob chip's tooltip, if any.
     */
    private @Nullable String drawWaveRow(GuiGraphicsExtractor g, Theme t, ArenaDataPayload.ArenaEntry a, int idx,
                                         int x, int y, boolean hot, boolean floating, int mx, int my) {
        ArenaDataPayload.WaveEntry wave = a.waves().get(idx);
        ArenaDataPayload.SessionInfo s = a.session();
        boolean current = s != null && wave.waveNumber() == s.currentWave();
        boolean done = s != null && wave.waveNumber() < s.currentWave();
        boolean copied = copiedWave != null && a.name().equals(copiedFromArena)
                && copiedWave.waveNumber() == wave.waveNumber();
        int w = rowW();

        int base = ArenaUi.mix(t.panel.getRGB(), t.bg.getRGB(), 0.5f);
        int fill = current ? ArenaUi.tint(t, t.success.getRGB()) : (hot || floating ? ArenaUi.hover(t, base) : base);
        int border = current ? t.success.getRGB()
                : floating ? t.accent.getRGB()
                : copied ? ArenaUi.mix(t.accent.getRGB(), t.panel.getRGB(), 0.3f)
                : hot ? t.border.getRGB() : ArenaUi.divider(t);
        ArenaUi.box(g, x, y, w, WAVE_ROW_H, fill, border);

        // Grip, number badge, name and summary
        boolean gripHot = !floating && hot && mx < x + GRIP_W;
        Icon.GRIP.draw(g, x + 5, y + (WAVE_ROW_H - Icon.GRIP.height) / 2, gripHot ? t.text.getRGB() : t.border.getRGB());
        int badgeX = x + GRIP_W + 2, badgeY = y + 5;
        int badgeFill = current ? t.success.getRGB() : ArenaUi.mix(t.panel.getRGB(), t.border.getRGB(), 0.6f);
        g.fill(badgeX, badgeY, badgeX + 14, badgeY + 14, badgeFill);
        g.centeredText(font, String.valueOf(wave.waveNumber()), badgeX + 7, badgeY + 3,
                current ? ArenaUi.onColor(badgeFill) : t.text.getRGB());

        int textX = badgeX + 20;
        int nameColW = Math.clamp(w / 3, 70, 150);
        int totalMobs = wave.mobs().stream().mapToInt(ArenaDataPayload.MobEntry::count).sum();
        int delay = wave.delaySeconds() != null ? wave.delaySeconds() : a.delaySeconds();
        String summary = ArenaUi.plural(totalMobs, "mob") + " · " + delay + "s"
                + (wave.rewards().isEmpty() ? "" : " · " + ArenaUi.plural(wave.rewards().size(), "reward"));
        ArenaUi.text(g, font, waveLabel(wave), nameColW, textX, y + 3, t.header.getRGB());
        ArenaUi.text(g, font, summary, nameColW, textX, y + 13, t.subtext.getRGB());

        // Mob chips: spawn egg + count, one per mob type
        Map<String, Integer> byType = new LinkedHashMap<>();
        for (ArenaDataPayload.MobEntry m : wave.mobs()) byType.merge(m.mobType(), m.count(), Integer::sum);

        int chipX = textX + nameColW + 8;
        int chipEnd = x + w - 5 - ROW_ACTIONS_W - 6;
        String tooltip = null;
        int shown = 0;
        for (Map.Entry<String, Integer> e : byType.entrySet()) {
            String countText = "×" + e.getValue();
            int cw = 18 + font.width(countText) + 4;
            int remaining = byType.size() - shown;
            int reserve = remaining > 1 ? font.width("+" + (remaining - 1)) + 6 : 0;
            if (chipX + cw + reserve > chipEnd) {
                String more = "+" + remaining;
                g.text(font, more, chipX + 2, y + 8, t.subtext.getRGB(), false);
                // Hovering "+N" lists the mobs that didn't fit, one per line
                if (!floating && mx >= chipX && mx < chipX + 4 + font.width(more) && my >= y + 3 && my < y + 21) {
                    StringBuilder hidden = new StringBuilder(remaining + " more mob " + (remaining == 1 ? "type" : "types") + ":");
                    int i = 0;
                    for (Map.Entry<String, Integer> h : byType.entrySet()) {
                        if (i++ >= shown) hidden.append('\n').append(mobName(h.getKey())).append(" ×").append(h.getValue());
                    }
                    tooltip = hidden.toString();
                }
                break;
            }
            int chipY = y + 3;
            ArenaUi.box(g, chipX, chipY, cw, 18, ArenaUi.field(t), ArenaUi.divider(t));
            ItemStack egg = spawnEggFor(e.getKey());
            if (!egg.isEmpty()) g.item(egg, chipX + 1, chipY + 1);
            else g.centeredText(font, "?", chipX + 9, chipY + 5, t.subtext.getRGB());
            g.text(font, countText, chipX + 18, chipY + 5, t.text.getRGB(), false);
            if (!floating && mx >= chipX && mx < chipX + cw && my >= chipY && my < chipY + 18) {
                tooltip = mobName(e.getKey()) + " ×" + e.getValue();
            }
            chipX += cw + 3;
            shown++;
        }
        if (byType.isEmpty()) g.text(font, "No mobs yet", chipX, y + 8, t.subtext.getRGB(), false);

        // Finished waves (while running) are faded out
        if (done && !floating) g.fill(x, y, x + w, y + WAVE_ROW_H, ArenaUi.alpha(t.panel.getRGB(), 0x90));
        return tooltip;
    }

    /** Draws a reward tab's list. Returns the tooltip for the hovered "+N more" line, if any. */
    private @Nullable String renderRewardList(GuiGraphicsExtractor g, Theme t, List<ArenaDataPayload.RewardEntry> rewards,
                                  boolean participation, ArenaDataPayload.ArenaEntry a, int mx, int my) {
        // The row under the mouse lights up: clicking it opens the reward editor
        int hot = dialog == Dialog.NONE && !showPlayerPicker ? rewardAt(a, rewards, mx, my) : -1;
        int x = rowX() + 2, y = listTop(a) + 2;
        String about = participation
                ? "Given to players who died, when the rest of the team wins the arena."
                : "Given to every surviving player when the last wave is cleared.";
        ArenaUi.text(g, font, about, rowW(), x, y, t.subtext.getRGB());
        y += 16;

        if (rewards.isEmpty()) {
            g.text(font, participation ? "No participation reward yet." : "No rewards yet.", x, y + 4, t.text.getRGB(), false);
            return null;
        }
        int fit = visibleRewardRows(a);
        for (int i = 0; i < rewards.size(); i++) {
            if (i >= fit) {
                String more = "+" + (rewards.size() - i) + " more";
                g.text(font, more, x, y + 4, t.subtext.getRGB(), false);
                // Hovering "+N more" lists the rewards that didn't fit, one per line
                if (mx >= x && mx < x + font.width(more) && my >= y + 2 && my < y + 14) {
                    StringBuilder hidden = new StringBuilder(ArenaUi.plural(rewards.size() - i, "more reward") + ":");
                    for (int j = i; j < rewards.size(); j++) hidden.append('\n').append(rewardTitle(rewards.get(j)));
                    return hidden.toString();
                }
                break;
            }
            ArenaDataPayload.RewardEntry r = rewards.get(i);
            ItemStack icon;
            String title, sub;
            if (r.isAdvancement()) {
                icon = new ItemStack(Items.KNOWLEDGE_BOOK);
                title = rewardTitle(r);
                sub = r.advancementId();
            } else if (r.xp()) {
                icon = new ItemStack(Items.EXPERIENCE_BOTTLE);
                title = rewardTitle(r);
                sub = "Experience";
            } else {
                icon = itemFor(r.itemId());
                title = rewardTitle(r);
                sub = r.itemId();
            }
            if (i == menuReward && contextMenu != null) {
                // Keep the right-clicked reward lit while its menu is open
                g.fill(rowX(), y, rowX() + rowW(), y + REWARD_ROW_H, ArenaUi.tint(t, t.accent.getRGB()));
            } else if (i == hot) {
                g.fill(rowX(), y, rowX() + rowW(), y + REWARD_ROW_H, ArenaUi.hover(t, ArenaUi.mix(t.panel.getRGB(), t.bg.getRGB(), 0.5f)));
            } else if (i % 2 == 0) {
                g.fill(rowX(), y, rowX() + rowW(), y + REWARD_ROW_H, ArenaUi.mix(t.panel.getRGB(), t.bg.getRGB(), 0.5f));
            }
            if (!icon.isEmpty()) g.item(icon, x + 2, y + 2);
            ArenaUi.text(g, font, title, rowW() - 30, x + 24, y + 2, t.text.getRGB());
            ArenaUi.text(g, font, sub, rowW() - 30, x + 24, y + 11, t.subtext.getRGB());
            y += REWARD_ROW_H;
        }
        return null;
    }

    /** A reward's one-line name, as shown in bold on its row: "Diamond ×3", "5 XP levels", "Advancement: …". */
    private static String rewardTitle(ArenaDataPayload.RewardEntry r) {
        if (r.isAdvancement()) return "Advancement: " + ArenaUi.prettyId(r.advancementId());
        if (r.xp()) return r.count() + (r.levels() ? (r.count() == 1 ? " XP level" : " XP levels") : " XP points");
        return ArenaUi.prettyId(r.itemId()) + " ×" + r.count();
    }

    private void renderDialog(GuiGraphicsExtractor g, Theme t) {
        // Before the arena check: the New Arena form's reward editor has no arena yet
        if (dialog == Dialog.DISCARD_CHANGES) {
            int x = dialogX(DELETE_W), y = dialogY(DELETE_H);
            ArenaUi.dialog(g, font, t, guiLeft(), guiTop(), guiWidth(), guiHeight(), x, y, DELETE_W, DELETE_H, "Discard changes?");
            g.textWithWordWrap(font, Component.literal("You have unsaved changes. Leave and lose them?"),
                    x + 10, y + 32, DELETE_W - 20, t.text.getRGB(), false);
            enterHint(g, t, x, y);
            return;
        }

        ArenaDataPayload.ArenaEntry a = arena();
        if (a == null) return;

        if (dialog == Dialog.NEW_WAVE) {
            int x = dialogX(NEW_WAVE_W), y = dialogY(NEW_WAVE_H);
            ArenaUi.dialog(g, font, t, guiLeft(), guiTop(), guiWidth(), guiHeight(), x, y, NEW_WAVE_W, NEW_WAVE_H,
                    "New wave in " + ArenaUi.truncate(font, a.name(), 120));
            g.text(font, "Name", x + 10, y + 32, t.subtext.getRGB(), false);
            g.text(font, "Delay before this wave (seconds)", x + 10, y + 64, t.subtext.getRGB(), false);
            if (!newWaveError.isEmpty()) g.text(font, newWaveError, x + 10, y + NEW_WAVE_H - 36, t.danger.getRGB(), false);
            return;
        }

        int x = dialogX(DELETE_W), y = dialogY(DELETE_H);
        String title, message;
        if (dialog == Dialog.DELETE_WAVE) {
            ArenaDataPayload.WaveEntry wave = a.waves().stream()
                    .filter(w -> w.waveNumber() == pendingDeleteWave).findFirst().orElse(null);
            int mobs = wave == null ? 0 : wave.mobs().stream().mapToInt(ArenaDataPayload.MobEntry::count).sum();
            title = "Delete wave?";
            message = "\"" + (wave == null ? "Wave " + pendingDeleteWave : waveLabel(wave)) + "\" and its "
                    + ArenaUi.plural(mobs, "mob") + " will be removed. This can't be undone.";
        } else {
            title = "Delete arena?";
            message = "\"" + a.name() + "\" and its " + ArenaUi.plural(a.waves().size(), "wave")
                    + " will be deleted. This can't be undone.";
        }
        ArenaUi.dialog(g, font, t, guiLeft(), guiTop(), guiWidth(), guiHeight(), x, y, DELETE_W, DELETE_H, title);
        g.textWithWordWrap(font, Component.literal(message), x + 10, y + 32, DELETE_W - 20, t.text.getRGB(), false);
        enterHint(g, t, x, y);
    }

    /** Gray "Enter confirms" left of a Delete / Discard dialog's buttons (see keyPressed). */
    private void enterHint(GuiGraphicsExtractor g, Theme t, int x, int y) {
        g.text(font, "Enter confirms", x + 10, y + DELETE_H - 24 + 4, t.subtext.getRGB(), false);
    }

    private void renderEditor(GuiGraphicsExtractor g, Theme t, int mx, int my) {
        int dx = detailX(), dt = guiTop(), dw = detailW();
        ArenaDataPayload.ArenaEntry a = arena();
        switch (detailView) {
            case ADD_ARENA -> arenaFormScreen.render(g, font, t, dx, dw, dt, guiHeight(), "", "New Arena");
            case EDIT_ARENA -> {
                if (a != null) arenaFormScreen.render(g, font, t, dx, dw, dt, guiHeight(), a.name(), "Settings");
            }
            case REWARD_ARENA, REWARD_ARENA_PARTICIPATION -> {
                boolean participation = detailView == DetailView.REWARD_ARENA_PARTICIPATION;
                String who = rewardsForExistingArena() && a != null ? a.name() : "New Arena";
                rewardScreen.render(g, font, t, dx, dw, dt, guiHeight(), who,
                        participation ? "Participation reward" : "Rewards",
                        participation ? "Given to players who died, when the rest of the team wins the arena."
                                : "Given to every surviving player when the last wave is cleared.");
            }
            case REWARD_WAVE -> {
                ArenaDataPayload.WaveEntry wave = selectedWaveEntry();
                String waveName = wave != null ? waveLabel(wave) : "Wave " + selectedWave;
                rewardScreen.render(g, font, t, dx, dw, dt, guiHeight(),
                        (a != null ? a.name() + " › " : "") + waveName, "Wave rewards",
                        "Given to every player still alive when this wave is cleared.");
            }
            case EDIT_WAVE -> {
                ArenaDataPayload.WaveEntry wave = selectedWaveEntry();
                // The mob card to light up: the right-clicked one while its menu is open, else the one under the mouse
                int hotMob = contextMenu != null ? menuMob
                        : dialog == Dialog.NONE ? waveFormScreen.mobAt(mx, my, dx, dw, guiTop(), guiHeight()) : -1;
                if (a != null && wave != null) waveFormScreen.render(g, font, t, dx, dw, guiTop(), guiHeight(), a, wave, hotMob);
            }
            case ADD_MOB -> {
                ArenaDataPayload.WaveEntry wave = selectedWaveEntry();
                // Count the wave editor draft's mobs (what the wave will have once saved)
                int waveMobs = waveFormScreen.totalMobs();
                addMobScreen.render(g, font, t, dx, dw, guiTop(), guiHeight(),
                        a != null ? a.name() : "", wave != null ? waveLabel(wave) : "Wave " + selectedWave,
                        selectedWave, waveMobs);
            }
            default -> {}
        }
    }

    // ── Input ────────────────────────────────────────────────────────────────

    @Override
    public boolean keyReleased(@NonNull KeyEvent event) {
        if (event.isConfirmation()) enterHeld = false;
        return super.keyReleased(event);
    }

    @Override
    public boolean keyPressed(@NonNull KeyEvent event) {
        // A fresh Enter press, not a repeat from holding it down (see enterHeld)
        boolean freshEnter = event.isConfirmation() && !enterHeld;
        if (event.isConfirmation()) enterHeld = true;

        // An open right-click menu gets every key first: arrows move, Enter picks, Escape closes it
        if (contextMenu != null) {
            ContextMenu menu = contextMenu;
            if (menu.keyPressed(event) && contextMenu == menu) closeContextMenu();
            return true;
        }

        boolean typing = getFocused() instanceof EditBox box && box.isFocused();

        if (event.isEscape()) {
            // A focused search box gives up focus first, then Escape steps back one level
            if (typing && getFocused() == searchBox) { setFocused(null); return true; }
            if (goBack()) return true;
            return super.keyPressed(event);
        }

        // Enter accepts a confirmation dialog (Delete, Discard), like clicking its red button
        if (dialog == Dialog.DELETE_ARENA || dialog == Dialog.DELETE_WAVE) {
            if (freshEnter) { confirmDelete(); return true; }
        } else if (dialog == Dialog.DISCARD_CHANGES) {
            if (freshEnter) { confirmDiscard(); return true; }
        }
        if (dialog != Dialog.NONE && dialog != Dialog.NEW_WAVE && event.isConfirmation()) return true; // held Enter: ignore

        // Tab in the sidebar search completes an arena or group name (the gray ghost text);
        // with nothing to complete it falls through and moves focus as usual
        if (typing && getFocused() == searchBox && event.key() == GLFW.GLFW_KEY_TAB && !event.hasShiftDown()) {
            String done = searchCompletion(searchBox.getValue());
            if (done != null) { searchBox.setValue(done); return true; }
        }

        if (dialog == Dialog.NEW_WAVE && event.isConfirmation()) {
            submitNewWave();
            return true;
        }

        if (!typing && ModKeyBindings.OPEN_MOB_ARENA_GUI.matches(event)) {
            onClose();
            return true;
        }

        // Ctrl+C on a hovered wave / Ctrl+V anywhere on the Waves tab
        ArenaDataPayload.ArenaEntry a = arena();
        if (!typing && a != null && dialog == Dialog.NONE && !showPlayerPicker
                && detailView == DetailView.OVERVIEW && tab == Tab.WAVES) {
            if (event.isCopy() && hoveredWave >= 0 && hoveredWave < a.waves().size()) {
                copyWave(a, a.waves().get(hoveredWave));
                return true;
            }
            if (event.isPaste() && copiedWave != null) {
                pasteWave(a);
                return true;
            }
        }

        if (detailView == DetailView.ADD_MOB && addMobScreen.keyPressed(event, getFocused())) return true;
        if ((detailView == DetailView.REWARD_ARENA || detailView == DetailView.REWARD_ARENA_PARTICIPATION
                || detailView == DetailView.REWARD_WAVE) && rewardScreen.keyPressed(event, getFocused())) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();

        // An open menu takes the click: on an item it runs it, anywhere else it just closes the menu
        if (contextMenu != null) {
            ContextMenu menu = contextMenu;
            boolean outside = !menu.isMouseOver(mx, my);
            if (menu.mouseClicked(mx, my) && contextMenu == menu) closeContextMenu();
            // Right-clicking somewhere else moves the menu there, as on a desktop
            if (!(outside && event.button() == 1)) return true;
        }
        // Right-click opens the menu for whatever is under the mouse
        if (event.button() == 1 && dragWave < 0 && openContextMenu(mx, my)) return true;

        if (dialog == Dialog.NONE && detailView == DetailView.ADD_MOB && addMobScreen.mouseClicked(event)) return true;
        if (dialog == Dialog.NONE && isRewardView() && rewardScreen.mouseClicked(event)) return true;

        // Clicking the padding around a themed text field focuses it too
        for (StyledField f : styledFields) {
            if (mx >= f.x() && mx < f.x() + f.w() && my >= f.y() && my < f.y() + f.h() && !f.box().isMouseOver(mx, my)) {
                setFocused(f.box());
                return true;
            }
        }

        if (super.mouseClicked(event, doubleClick)) return true;
        if (dialog != Dialog.NONE || event.button() != 0) return false;

        // Nothing took the click: let go of the search box so keyboard shortcuts work again
        if (getFocused() == searchBox) setFocused(null);

        // A sidebar row only reacts on release: a click there selects or collapses, a drag reorders
        SideRow pressed = sideRowAt(mx, my);
        if (pressed != null) {
            sidePress = pressed;
            sidePressY = my;
            sideDragY = my;
            sideDragging = false;
            // By name, since the arena list can refresh (and its indexes change) before the release
            sideDragArena = pressed.header() ? null : arenas.get(pressed.arenaIdx()).name();
            sideDragGroup = pressed.header() ? pressed.group() : null;
            return true;
        }

        ArenaDataPayload.ArenaEntry a = arena();
        if (a != null && !showPlayerPicker && detailView == DetailView.OVERVIEW && tab == Tab.WAVES) {
            int idx = waveAt(a, mx, my);
            if (idx >= 0) {
                if (mx < rowX() + GRIP_W) {
                    // Start dragging by the grip
                    dragWave = idx;
                    dragMouseY = my;
                    dragGrabOffset = (int) (my - (listTop(a) + (idx - waveScroll) * WAVE_PITCH));
                    rebuildWidgets(); // hides the row buttons while rows move around
                } else {
                    AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                    openWaveEditor(a.waves().get(idx).waveNumber());
                }
                return true;
            }
        }

        // Clicking a reward row on the Rewards / Participation tab opens that tab's reward editor
        if (a != null && !showPlayerPicker && detailView == DetailView.OVERVIEW && tab != Tab.WAVES) {
            boolean participation = tab == Tab.PARTICIPATION;
            if (rewardAt(a, participation ? a.participationRewards() : a.rewards(), mx, my) >= 0) {
                AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                openArenaRewardEditor(a, participation);
                return true;
            }
        }

        // Clicking a mob card in the wave editor opens Edit Mob, like its pencil button.
        // The card's own buttons are widgets, so super.mouseClicked above already took those clicks.
        ArenaDataPayload.WaveEntry editing = selectedWaveEntry();
        if (a != null && editing != null && !showPlayerPicker && detailView == DetailView.EDIT_WAVE) {
            int idx = waveFormScreen.mobAt(mx, my, detailX(), detailW(), guiTop(), guiHeight());
            if (idx >= 0) {
                AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                waveEditorActions(a, editing).editMob(waveFormScreen.mobs().get(idx));
                return true;
            }
        }
        return false;
    }

    /** The sidebar row (group header or arena) under the mouse, or null. */
    private @Nullable SideRow sideRowAt(double mx, double my) {
        int rx = sidebarX() + 4, rw = sidebarW() - 11;
        int top = sideListTop();
        if (mx < rx || mx >= rx + rw || my < top || my >= top + sideVisibleRows() * SIDE_ROW_H) return null;
        List<SideRow> rows = sidebarRows();
        int i = arenaScroll + (int) ((my - top) / SIDE_ROW_H);
        return i < rows.size() ? rows.get(i) : null;
    }

    /** A sidebar row was clicked (pressed and released without dragging). */
    private void clickSideRow(SideRow row, @Nullable String arenaName) {
        AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
        if (row.header()) {
            if (!collapsedGroups.remove(row.group())) collapsedGroups.add(row.group());
            rebuildWidgets();
        } else if (arenaName != null) {
            // By name: if the arena list refreshes while the Discard dialog is open, the index could change
            confirmLeave(() -> selectArenaNamed(arenaName));
        }
    }

    /**
     * Whether the pressed sidebar row can be dragged: not while searching (the list is filtered),
     * and only if there's something to swap with or another group to move into.
     */
    private boolean canDragSideRow() {
        if (!search.isBlank() || dialog != Dialog.NONE) return false;
        if (sideDragGroup != null) return groupOrder().size() > 1;
        if (sideDragArena == null) return false;
        ArenaDataPayload.ArenaEntry a = arenas.stream().filter(e -> e.name().equals(sideDragArena)).findFirst().orElse(null);
        // Alone in its group, it can still go into another group (or out of every group)
        return a != null && (membersOf(groupKey(a)).size() > 1 || !groupOrder().isEmpty());
    }

    @Override
    public boolean mouseDragged(@NonNull MouseButtonEvent event, double dx, double dy) {
        if (dragWave >= 0) {
            dragMouseY = event.y();
            return true;
        }
        if (sidePress != null) {
            sideDragY = event.y();
            // A few pixels of movement turns the press into a drag, so a slightly shaky click still clicks
            if (!sideDragging && Math.abs(event.y() - sidePressY) >= 4 && canDragSideRow()) sideDragging = true;
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(@NonNull MouseButtonEvent event) {
        if (sidePress != null) {
            SideRow row = sidePress;
            String arenaName = sideDragArena;
            if (sideDragging) dropSideRow();
            else clickSideRow(row, arenaName);
            sidePress = null;
            sideDragging = false;
            sideDragArena = null;
            sideDragGroup = null;
            rebuildWidgets();
            return true;
        }
        if (dragWave >= 0) {
            ArenaDataPayload.ArenaEntry a = arena();
            if (a != null && dragWave < a.waves().size()) moveWave(a, dragWave, dropIndex(a));
            dragWave = -1;
            rebuildAfterDrag = false;
            rebuildWidgets();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        // Scrolling would move the rows out from under an open menu, so it closes the menu instead
        if (contextMenu != null) { closeContextMenu(); return true; }
        if (dialog != Dialog.NONE) return true;

        if (showPlayerPicker
                && playerPickerScreen.mouseScrolled(mx, my, vertical, detailX(), detailW(), guiTop(), guiHeight(), this::rebuildWidgets)) {
            return true;
        }
        if (isRewardView()
                && rewardScreen.mouseScrolled(mx, my, vertical, detailX(), detailW(), guiTop(), guiHeight(), this::rebuildWidgets)) {
            return true;
        }
        if (detailView == DetailView.ADD_MOB && addMobScreen.mouseScrolled(mx, my, vertical, this::rebuildWidgets)) {
            return true;
        }
        if ((detailView == DetailView.ADD_ARENA || detailView == DetailView.EDIT_ARENA)
                && arenaFormScreen.mouseScrolled(mx, my, vertical, detailX(), detailW(), guiTop(), guiHeight(),
                this::rebuildWidgets)) {
            return true;
        }
        if (detailView == DetailView.EDIT_WAVE
                && waveFormScreen.mouseScrolled(mx, my, vertical, detailX(), detailW(), guiTop(), guiHeight(),
                this::rebuildWidgets)) {
            return true;
        }

        if (mx >= sidebarX() && mx < sidebarX() + sidebarW() && my >= guiTop() && my < guiTop() + guiHeight()) {
            int max = Math.max(0, sidebarRows().size() - sideVisibleRows());
            arenaScroll = (int) Math.clamp(arenaScroll - vertical, 0, max);
            rebuildWidgets();
            return true;
        }

        ArenaDataPayload.ArenaEntry a = arena();
        if (a != null && detailView == DetailView.OVERVIEW && !showPlayerPicker && tab == Tab.WAVES && dragWave < 0
                && mx >= detailX() && mx < detailX() + detailW()) {
            int max = Math.max(0, a.waves().size() - visibleWaveRows());
            waveScroll = (int) Math.clamp(waveScroll - vertical, 0, max);
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    // ── Right-click menus ────────────────────────────────────────────────────
    //
    // Each menu is built fresh when it opens, from what's under the mouse at that moment, so it
    // only offers actions that make sense there. Every item calls the same code as the matching
    // button or shortcut; the menu is a second way in, not a second implementation.

    private void closeContextMenu() {
        contextMenu = null;
        menuWave = -1;
        menuReward = -1;
        menuMob = -1;
        rewardScreen.clearMenuRow();
    }

    /** Opens the right menu for the spot that was right-clicked. Returns false if there's none. */
    private boolean openContextMenu(double mx, double my) {
        closeContextMenu();
        ContextMenu.Builder b;
        EditBox field = textFieldAt(mx, my);
        if (field != null) {
            b = textFieldMenu(field);                       // works inside dialogs and editors too
        } else if (dialog != Dialog.NONE) {
            return false;
        } else if (mx >= sidebarX() && mx < sidebarX() + sidebarW()) {
            b = sidebarMenu(mx, my);
        } else if (mx >= detailX() && mx < detailX() + detailW() && my >= guiTop() && my < guiTop() + guiHeight()) {
            b = detailMenu(mx, my);
        } else {
            return false;
        }
        if (b == null || b.isEmpty()) { menuWave = -1; menuReward = -1; return false; }
        contextMenu = b.openAt(font, mx, my, guiLeft(), guiTop(), guiLeft() + guiWidth(), guiTop() + guiHeight());
        return true;
    }

    /** The text box under the mouse, counting the themed padding around it, or null. */
    private @Nullable EditBox textFieldAt(double mx, double my) {
        for (var child : children()) {
            if (child instanceof EditBox box && box.isVisible() && box.isMouseOver(mx, my)) return box;
        }
        for (StyledField f : styledFields) {
            if (mx >= f.x() && mx < f.x() + f.w() && my >= f.y() && my < f.y() + f.h()) return f.box();
        }
        return null;
    }

    /** Shortcut text for a menu hint: "Ctrl+C" on Windows / Linux, "Cmd+C" on a Mac. */
    private static String shortcut(String key) {
        return (Util.getPlatform() == Util.OS.OSX ? "Cmd+" : "Ctrl+") + key;
    }

    /** Empty text becomes null, the way mob fields come back from the server. */
    private static @Nullable String blankToNull(@Nullable String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static String clipboard() {
        return Minecraft.getInstance().keyboardHandler.getClipboard();
    }

    private static void setClipboard(String text) {
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
    }

    /** Cut / Copy / Paste for any text box. Uses the real system clipboard, like Ctrl+C / Ctrl+V do. */
    private ContextMenu.Builder textFieldMenu(EditBox box) {
        setFocused(box); // so the text cursor shows where Paste will go
        String selected = box.getHighlighted();
        String clip = clipboard();
        boolean hasText = !box.getValue().isEmpty();
        return ContextMenu.builder()
                .item("Cut", Icon.CUT, shortcut("X"), !selected.isEmpty(), () -> { setClipboard(selected); box.insertText(""); })
                .item("Copy", Icon.COPY, shortcut("C"), !selected.isEmpty(), () -> setClipboard(selected))
                .item("Paste", Icon.PASTE, shortcut("V"), !clip.isEmpty(), () -> box.insertText(clip))
                .separator()
                .item("Select all", null, shortcut("A"), hasText, () -> { box.moveCursorToEnd(false); box.setHighlightPos(0); })
                .item("Clear", Icon.CROSS, "", hasText, () -> box.setValue(""));
    }

    private ContextMenu.@Nullable Builder sidebarMenu(double mx, double my) {
        SideRow row = sideRowAt(mx, my);
        if (row != null && !row.header()) return arenaMenu(arenas.get(row.arenaIdx()));

        ContextMenu.Builder b = ContextMenu.builder();
        if (row != null) {
            boolean collapsed = collapsedGroups.contains(row.group());
            b.item(collapsed ? "Expand group" : "Collapse group", collapsed ? Icon.CHEVRON_DOWN : Icon.CHEVRON_RIGHT, () -> {
                if (!collapsedGroups.remove(row.group())) collapsedGroups.add(row.group());
                rebuildWidgets();
            });
            List<String> order = groupOrder();
            int pos = order.indexOf(row.group());
            b.item("Move group up", Icon.ARROW_UP, "", pos > 0, () -> moveGroup(row.group(), pos - 1));
            b.item("Move group down", Icon.ARROW_DOWN, "", pos >= 0 && pos < order.size() - 1,
                    () -> moveGroup(row.group(), pos + 1));
        }
        // Expand / collapse every group at once, only offered when there are groups
        List<String> groups = sidebarRows().stream().filter(SideRow::header).map(SideRow::group).toList();
        if (!groups.isEmpty()) {
            b.item("Expand all groups", Icon.CHEVRON_DOWN, "", !collapsedGroups.isEmpty(),
                    () -> { collapsedGroups.clear(); rebuildWidgets(); });
            b.item("Collapse all groups", Icon.CHEVRON_RIGHT, () -> { collapsedGroups.addAll(groups); rebuildWidgets(); });
        }
        return b.separator().item("New Arena", Icon.PLUS, () -> confirmLeave(this::openNewArena));
    }

    /**
     * Everything you can do to one arena; used by its sidebar row and the overview header.
     * Actions that switch to another view go through confirmLeave(), so an editor with unsaved
     * changes (open next to the sidebar) asks before it's left.
     */
    private ContextMenu.Builder arenaMenu(ArenaDataPayload.ArenaEntry a) {
        String name = a.name();
        ArenaDataPayload.ArenaEntry current = arena();
        boolean selected = current != null && current.name().equals(name) && detailView == DetailView.OVERVIEW && !showPlayerPicker;
        ContextMenu.Builder b = ContextMenu.builder();
        if (!selected) b.item("Open", Icon.CHEVRON_RIGHT, () -> confirmLeave(() -> selectArenaNamed(name))).separator();

        if (a.running()) {
            b.item("Stop Arena", Icon.STOP, () -> ClientPlayNetworking.send(ArenaActionPayload.stopArena(name)));
        } else {
            b.item("Start Arena…", Icon.PLAY, a.waves().isEmpty() ? "no waves" : "", !a.waves().isEmpty(), () -> confirmLeave(() -> {
                if (selectArenaNamed(name)) { showPlayerPicker = true; rebuildWidgets(); }
            }));
        }
        b.item("Settings", Icon.PENCIL, () -> confirmLeave(() -> {
            if (selectArenaNamed(name)) { arenaFormScreen.reset(); detailView = DetailView.EDIT_ARENA; rebuildWidgets(); }
        }));
        b.item(ArenaRadiusRenderer.isEnabled(name) ? "Hide Area" : "Show Area", Icon.EYE,
                () -> { ArenaRadiusRenderer.toggle(a); rebuildWidgets(); });
        b.separator();

        b.item("Add Wave…", Icon.PLUS, () -> confirmLeave(() -> { if (selectArenaNamed(name)) { tab = Tab.WAVES; openNewWaveDialog(); } }));
        b.item(copiedWave == null ? "Paste wave" : "Paste \"" + ArenaUi.truncate(font, waveLabel(copiedWave), 90) + "\"",
                Icon.PASTE, "", copiedWave != null, () -> pasteWave(a));
        b.item("Duplicate arena", Icon.COPY, () -> confirmLeave(() -> duplicateArena(a)));
        b.item("Copy name", Icon.COPY, () -> setClipboard(name));
        // Move within its group in the sidebar (dragging the row does the same)
        List<String> members = membersOf(groupKey(a));
        int pos = members.indexOf(name);
        b.item("Move up", Icon.ARROW_UP, "", pos > 0, () -> moveArena(name, pos - 1));
        b.item("Move down", Icon.ARROW_DOWN, "", pos >= 0 && pos < members.size() - 1, () -> moveArena(name, pos + 1));
        b.separator();

        b.danger("Delete arena…", Icon.TRASH, () -> confirmLeave(() -> {
            if (selectArenaNamed(name)) { dialog = Dialog.DELETE_ARENA; rebuildWidgets(); }
        }));
        return b;
    }

    private ContextMenu.@Nullable Builder detailMenu(double mx, double my) {
        if (showPlayerPicker) return null;
        ArenaDataPayload.ArenaEntry a = arena();

        if (detailView == DetailView.EDIT_WAVE) return waveEditorMenu(a, mx, my);
        if (isRewardView()) {
            // The reward editor (arena, participation and wave rewards): only its list of rewards has a menu
            if (!rewardScreen.isOverList(mx, my, detailX(), detailW(), guiTop(), guiHeight())) return null;
            return rewardScreen.contextMenu(mx, my, detailX(), detailW(), guiTop(), guiHeight(),
                    copiedRewards, rewards -> copiedRewards = List.copyOf(rewards), MobArenaScreen::setClipboard);
        }
        if (detailView != DetailView.OVERVIEW) return null;
        if (a == null) return ContextMenu.builder().item("New Arena", Icon.PLUS, this::openNewArena);

        if (my < tabsY(a)) return arenaMenu(a);                     // the header: name, chips, live progress
        if (tab != Tab.WAVES) {
            boolean participation = tab == Tab.PARTICIPATION;
            int idx = rewardAt(a, participation ? a.participationRewards() : a.rewards(), mx, my);
            return idx >= 0 ? rewardMenu(a, participation, idx) : rewardsMenu(a, participation);
        }

        int idx = waveAt(a, mx, my);
        if (idx >= 0) return waveMenu(a, idx);
        // Empty space in the waves list
        return ContextMenu.builder()
                .item("Add Wave…", Icon.PLUS, this::openNewWaveDialog)
                .item(copiedWave == null ? "Paste wave" : "Paste \"" + ArenaUi.truncate(font, waveLabel(copiedWave), 90) + "\"",
                        Icon.PASTE, shortcut("V"), copiedWave != null, () -> pasteWave(a));
    }

    /** One wave row in the overview. */
    private ContextMenu.Builder waveMenu(ArenaDataPayload.ArenaEntry a, int idx) {
        ArenaDataPayload.WaveEntry wave = a.waves().get(idx);
        int last = a.waves().size() - 1;
        int number = wave.waveNumber();
        menuWave = idx;
        return ContextMenu.builder()
                .item("Edit wave", Icon.PENCIL, "Click", () -> openWaveEditor(number))
                .item("Wave rewards", Icon.GIFT, () -> openWaveRewards(number))
                .separator()
                .item("Copy", Icon.COPY, shortcut("C"), () -> copyWave(a, wave))
                .item("Paste below", Icon.PASTE, "", copiedWave != null, () -> pasteWaveAt(a, copiedWave, number + 1))
                .item("Duplicate", Icon.COPY, () -> pasteWaveAt(a, wave, number + 1))
                .separator()
                .item("Move up", Icon.ARROW_UP, "", idx > 0, () -> moveWave(a, idx, idx - 1))
                .item("Move down", Icon.ARROW_DOWN, "", idx < last, () -> moveWave(a, idx, idx + 1))
                .item("Move to top", Icon.ARROW_UP, "", idx > 0, () -> moveWave(a, idx, 0))
                .item("Move to bottom", Icon.ARROW_DOWN, "", idx < last, () -> moveWave(a, idx, last))
                .separator()
                .danger("Delete wave…", Icon.TRASH, () -> {
                    pendingDeleteWave = number;
                    dialog = Dialog.DELETE_WAVE;
                    rebuildWidgets();
                });
    }

    /** The Rewards / Participation tabs, empty space: copy a reward list from one arena and paste it into another. */
    private ContextMenu.Builder rewardsMenu(ArenaDataPayload.ArenaEntry a, boolean participation) {
        List<ArenaDataPayload.RewardEntry> rewards = participation ? a.participationRewards() : a.rewards();
        List<ArenaDataPayload.RewardEntry> clip = copiedRewards;
        return ContextMenu.builder()
                .item("Edit Rewards", Icon.PENCIL, () -> openArenaRewardEditor(a, participation))
                .separator()
                .item("Copy all rewards", Icon.COPY, "", !rewards.isEmpty(), () -> copiedRewards = List.copyOf(rewards))
                .item("Paste at end", Icon.PASTE, clip == null ? "" : "adds " + clip.size(), clip != null,
                        () -> pasteRewardsAt(a, participation, clip, rewards.size()))
                .item("Paste, replacing all", Icon.PASTE, clip == null || rewards.isEmpty() ? "" : "replaces " + rewards.size(),
                        clip != null, () -> saveArenaRewards(a, participation, clip));
    }

    /** One reward row on the Rewards / Participation tabs. Every action saves straight away. */
    private ContextMenu.Builder rewardMenu(ArenaDataPayload.ArenaEntry a, boolean participation, int idx) {
        List<ArenaDataPayload.RewardEntry> rewards = participation ? a.participationRewards() : a.rewards();
        ArenaDataPayload.RewardEntry r = rewards.get(idx);
        List<ArenaDataPayload.RewardEntry> clip = copiedRewards;
        int last = rewards.size() - 1;
        menuReward = idx;

        ContextMenu.Builder b = ContextMenu.builder()
                .item("Edit Rewards", Icon.PENCIL, () -> openArenaRewardEditor(a, participation))
                .separator()
                .item("Copy reward", Icon.COPY, () -> copiedRewards = List.of(r))
                .item("Paste below", Icon.PASTE, clip == null ? "" : "adds " + clip.size(), clip != null,
                        () -> pasteRewardsAt(a, participation, clip, idx + 1))
                .item("Duplicate", Icon.COPY, () -> pasteRewardsAt(a, participation, List.of(r), idx + 1))
                .separator();

        // Amounts only make sense for items and XP; an advancement is either granted or not
        if (!r.isAdvancement()) {
            b.item("Add 1", Icon.PLUS, () -> changeRewardCount(a, participation, idx, 1))
                    .item("Add 5", Icon.PLUS, () -> changeRewardCount(a, participation, idx, 5))
                    .item("Add 10", Icon.PLUS, () -> changeRewardCount(a, participation, idx, 10))
                    .item("Remove 1", Icon.MINUS, "", r.count() > 1, () -> changeRewardCount(a, participation, idx, -1))
                    .item("Remove 5", Icon.MINUS, "", r.count() > 5, () -> changeRewardCount(a, participation, idx, -5))
                    .item("Remove 10", Icon.MINUS, "", r.count() > 10, () -> changeRewardCount(a, participation, idx, -10))
                    .separator();
        }

        if (last > 0) {
            b.item("Move up", Icon.ARROW_UP, "", idx > 0, () -> moveReward(a, participation, idx, idx - 1))
                    .item("Move down", Icon.ARROW_DOWN, "", idx < last, () -> moveReward(a, participation, idx, idx + 1))
                    .separator();
        }

        String id = r.isAdvancement() ? r.advancementId() : r.xp() ? null : r.itemId();
        if (id != null && !id.isEmpty()) {
            b.item(r.isAdvancement() ? "Copy advancement ID" : "Copy item ID", Icon.COPY, () -> setClipboard(id)).separator();
        }

        return b.danger("Remove reward", Icon.TRASH, () -> {
            List<ArenaDataPayload.RewardEntry> next = new ArrayList<>(rewards);
            next.remove(idx);
            saveArenaRewards(a, participation, next);
        });
    }

    private void openArenaRewardEditor(ArenaDataPayload.ArenaEntry a, boolean participation) {
        rewardScreen.prefill(participation ? a.participationRewards() : a.rewards());
        rewardReturnView = DetailView.OVERVIEW;
        detailView = participation ? DetailView.REWARD_ARENA_PARTICIPATION : DetailView.REWARD_ARENA;
        rebuildWidgets();
    }

    /** Sends the arena's whole new reward list; the server saves it and sends the arena list back. */
    private void saveArenaRewards(ArenaDataPayload.ArenaEntry a, boolean participation,
                                  List<ArenaDataPayload.RewardEntry> rewards) {
        ClientPlayNetworking.send(new ArenaSetRewardsPayload(a.name(), 0, participation, List.copyOf(rewards)));
    }

    private void pasteRewardsAt(ArenaDataPayload.ArenaEntry a, boolean participation,
                                List<ArenaDataPayload.RewardEntry> pasted, int at) {
        List<ArenaDataPayload.RewardEntry> next = new ArrayList<>(participation ? a.participationRewards() : a.rewards());
        next.addAll(Math.clamp(at, 0, next.size()), pasted);
        saveArenaRewards(a, participation, next);
    }

    private void changeRewardCount(ArenaDataPayload.ArenaEntry a, boolean participation, int idx, int delta) {
        List<ArenaDataPayload.RewardEntry> next = new ArrayList<>(participation ? a.participationRewards() : a.rewards());
        ArenaDataPayload.RewardEntry r = next.get(idx);
        next.set(idx, new ArenaDataPayload.RewardEntry(r.itemId(), Math.max(1, r.count() + delta), r.xp(), r.levels(), r.advancementId()));
        saveArenaRewards(a, participation, next);
    }

    private void moveReward(ArenaDataPayload.ArenaEntry a, boolean participation, int from, int to) {
        List<ArenaDataPayload.RewardEntry> next = new ArrayList<>(participation ? a.participationRewards() : a.rewards());
        next.add(to, next.remove(from));
        saveArenaRewards(a, participation, next);
    }

    /** The wave editor: a mob card, or the empty space in the mob list. */
    private ContextMenu.@Nullable Builder waveEditorMenu(ArenaDataPayload.@Nullable ArenaEntry a, double mx, double my) {
        ArenaDataPayload.WaveEntry wave = selectedWaveEntry();
        if (a == null || wave == null) return null;
        if (!waveFormScreen.isOverMobList(mx, my, detailX(), detailW(), guiTop(), guiHeight())) return null;
        WaveFormScreen.Actions actions = waveEditorActions(a, wave);
        String pasteLabel = copiedMob == null ? "Paste mob"
                : "Paste " + ArenaUi.mobName(copiedMob.mobType()) + " ×" + copiedMob.count();

        int idx = waveFormScreen.mobAt(mx, my, detailX(), detailW(), guiTop(), guiHeight());
        if (idx < 0) {
            return ContextMenu.builder()
                    .item("Add Mob…", Icon.PLUS, actions::addMob)
                    .item(pasteLabel, Icon.PASTE, "", copiedMob != null, this::pasteMob)
                    .separator()
                    .item("Wave rewards", Icon.GIFT, actions::editRewards);
        }
        menuMob = idx; // keep the right-clicked mob card lit while the menu is open
        ArenaDataPayload.MobEntry mob = waveFormScreen.mobs().get(idx);
        return ContextMenu.builder()
                .item("Edit mob", Icon.PENCIL, () -> actions.editMob(mob))
                .item("Duplicate…", Icon.COPY, () -> actions.duplicateMob(mob))
                .separator()
                .item("Copy mob", Icon.COPY, () -> copiedMob = mob)
                .item(pasteLabel, Icon.PASTE, "", copiedMob != null, this::pasteMob)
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

    // ── Icons ────────────────────────────────────────────────────────────────

    // Shared with the editors, so they live in ArenaUi
    private static ItemStack spawnEggFor(String mobId) { return ArenaUi.spawnEggFor(mobId); }
    private static ItemStack itemFor(String itemId)    { return ArenaUi.itemFor(itemId); }
    private static String mobName(String mobId)        { return ArenaUi.mobName(mobId); }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
