package net.alek.succorstadiums.screen.mobarenagui;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Items;
import net.minecraft.client.gui.Font;
import net.minecraft.ChatFormatting;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.alek.succorstadiums.screen.mobarenagui.MobArenaScreen.DetailView;
import net.alek.succorstadiums.client.render.arena.ArenaRadiusRenderer;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton.Style;
import net.alek.succorstadiums.network.arena.ArenaSetRewardsPayload;
import net.alek.succorstadiums.network.arena.ArenaPasteWavePayload;
import net.alek.succorstadiums.network.arena.ArenaActionPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.alek.succorstadiums.config.Theme;

/**
 * The detail panel's overview of the selected arena: the header (name, status, info chips and
 * buttons), the live progress bar while it runs, and the Waves / Rewards / Participation tabs.
 * <p>
 * Changes made here are sent to the server straight away (there is no Save button). The editors
 * this opens live in {@link ArenaEditors}.
 */
final class ArenaOverview {

    /** The overview's tabs. */
    enum Tab { WAVES, REWARDS, PARTICIPATION }

    // Sizes in GUI pixels
    private static final int PAD = MobArenaScreen.PAD;
    private static final int WAVE_ROW_H = 24;                                  // height of a wave row
    private static final int WAVE_ROW_GAP = 3;                                 // space between wave rows
    private static final int WAVE_PITCH = WAVE_ROW_H + WAVE_ROW_GAP;           // one wave row's top to the next
    private static final int REWARD_ROW_H = 20;                                // height of a reward row
    private static final int GRIP_W = 12;                                      // the drag handle at a wave row's left
    private static final int ROW_ICON_BTN = 14;                                // a wave row's copy / edit / delete buttons
    private static final int ROW_ACTIONS_W = ROW_ICON_BTN * 3 + 2 * 2;         // all three, with 2 px gaps

    private final MobArenaScreen screen;

    /** The tab that's showing. */
    Tab tab = Tab.WAVES;
    /** How many wave rows are scrolled past at the top. */
    int waveScroll = 0;
    /** Index of the wave being dragged, -1 when not dragging. */
    int dragWave = -1;
    /** Mouse y while dragging a wave. */
    private double dragMouseY = 0;
    /** Where inside the row the mouse grabbed it, so the row doesn't jump to the mouse. */
    private int dragGrabOffset = 0;
    /** The wave row under the mouse; updated every frame, used by Ctrl+C. */
    int hoveredWave = -1;

    ArenaOverview(MobArenaScreen screen) {
        this.screen = screen;
    }

    private Font font() {
        return screen.font();
    }

    // ── Layout ───────────────────────────────────────────────────────────────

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
        int dx = screen.detailX();
        int maxX = dx + screen.detailW() - PAD - 2;
        int x = dx + 10;
        int lines = 1;
        // Lay the chips out like words in a sentence: when one doesn't fit, start a new line
        for (String c : infoChips(a)) {
            int w = font().width(c) + 8;
            // x > dx + 10: a chip too wide for even an empty line still goes on that line
            if (x + w > maxX && x > dx + 10) {
                if (lines == 2) break; // the rest won't be drawn
                lines++;
                x = dx + 10;
            }
            x += w + 4;
        }
        return lines;
    }

    /*
     * Where each part of the overview starts, top to bottom: the header, the live progress strip
     * (only while the arena runs), the tabs, then the list.
     */
    private int headerBottom(ArenaDataPayload.ArenaEntry a) { return screen.guiTop() + 30 + chipLines(a) * 15 + 3; }
    private int stripY(ArenaDataPayload.ArenaEntry a)      { return headerBottom(a) + 6; }
    int tabsY(ArenaDataPayload.ArenaEntry a)               { return (a.session() != null ? stripY(a) + 18 : headerBottom(a)) + 6; }
    private int listTop(ArenaDataPayload.ArenaEntry a)     { return tabsY(a) + 16 + 5; }
    private int listBottom()                               { return screen.footerY() - 4; }
    private int rowX()                                     { return screen.detailX() + PAD; }
    private int rowW()                                     { return screen.detailW() - PAD * 2 - 4; }

    /** How many wave rows fit in the list. */
    private int visibleWaveRows() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null) return 1;
        // + one gap, because the last row doesn't need a gap below it
        return Math.max(1, (listBottom() - listTop(a) + WAVE_ROW_GAP) / WAVE_PITCH);
    }

    /** Keeps the wave list from being scrolled past its end (after waves were removed). */
    void clampScroll(ArenaDataPayload.ArenaEntry a) {
        waveScroll = Math.clamp(a.waves().size() - visibleWaveRows(), 0, waveScroll);
    }

    /** Top of the first reward row on the Rewards / Participation tabs (below the one-line "about" text). */
    private int rewardListTop(ArenaDataPayload.ArenaEntry a) { return listTop(a) + 2 + 16; }

    /** How many reward rows fit before the list runs into the footer. */
    private int visibleRewardRows(ArenaDataPayload.ArenaEntry a) {
        return Math.max(0, (listBottom() - rewardListTop(a)) / REWARD_ROW_H);
    }

    /** Index of the reward row under the mouse on the Rewards / Participation tabs, or -1. */
    int rewardAt(ArenaDataPayload.ArenaEntry a, List<ArenaDataPayload.RewardEntry> rewards, double mx, double my) {
        if (mx < rowX() || mx >= rowX() + rowW()) return -1;
        int top = rewardListTop(a);
        if (my < top) return -1;
        // Reward rows have no gaps, so pixels down ÷ row height is the row
        int idx = (int) (my - top) / REWARD_ROW_H;
        // When the list doesn't fit, the last line is "+N more", not a reward
        int shown = Math.min(rewards.size(), visibleRewardRows(a));
        return idx < shown ? idx : -1;
    }

    /** Index of the wave row under the mouse, or -1. */
    int waveAt(ArenaDataPayload.ArenaEntry a, double mx, double my) {
        if (mx < rowX() || mx >= rowX() + rowW()) return -1;
        int top = listTop(a);
        if (my < top || my >= listBottom()) return -1;
        // ÷ pitch gives the row on screen, % pitch how far into it; + waveScroll gives the wave's index
        int rel = (int) (my - top);
        if (rel % WAVE_PITCH >= WAVE_ROW_H) return -1; // in the gap between rows
        int idx = waveScroll + rel / WAVE_PITCH;
        return idx < a.waves().size() && idx < waveScroll + visibleWaveRows() ? idx : -1;
    }

    /** The rewards shown on the current tab: the arena's, or its participation rewards. */
    private static List<ArenaDataPayload.RewardEntry> rewardsOf(ArenaDataPayload.ArenaEntry a, boolean participation) {
        return participation ? a.participationRewards() : a.rewards();
    }

    // ── Widgets ──────────────────────────────────────────────────────────────

    /**
     * Adds the overview's widgets: the header buttons (Start / Stop, Delete, Settings, Show Area),
     * the tabs, and the buttons for the current tab. Rows themselves are drawn in render().
     */
    void build() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null) return;
        Font font = font();

        int right = screen.detailX() + screen.detailW() - PAD;
        int top = screen.guiTop() + 6;
        int btnH = MobArenaScreen.BTN_H;

        // ── Header buttons, right to left ──
        // On a narrow panel, Settings and Show Area become icon-only buttons
        boolean compact = screen.detailW() < 430;
        String areaLabel = ArenaRadiusRenderer.isEnabled(a.name()) ? "Hide Area" : "Show Area";
        // bx walks left: each button goes left of the one before it
        int bx = right;

        FlatButton startStop;
        // Running: a red Stop that tells the server at once. Stopped: a green Start that first opens the player picker.
        if (a.running()) {
            String label = "Stop Arena";
            int w = FlatButton.fitWidth(font, label, Icon.STOP);
            startStop = FlatButton.of(bx - w, top, w, btnH, label, Icon.STOP, Style.DANGER,
                    () -> ClientPlayNetworking.send(ArenaActionPayload.stopArena(a.name())));
        } else {
            String label = "Start Arena";
            int w = FlatButton.fitWidth(font, label, Icon.PLAY);
            startStop = FlatButton.of(bx - w, top, w, btnH, label, Icon.PLAY, Style.SUCCESS,
                    () -> { screen.showPlayerPicker = true; screen.rebuildWidgets(); });
            startStop.active = !a.waves().isEmpty();
            if (a.waves().isEmpty()) startStop.tooltip("Add a wave first");
        }
        screen.add(startStop);
        bx = startStop.getX() - 4;

        screen.add(FlatButton.of(bx - 16, top, 16, btnH, "", Icon.TRASH, Style.DANGER_OUTLINE,
                screen.dialogs::openDeleteArena).tooltip("Delete arena"));
        bx -= 20;

        int settingsW = compact ? 16 : FlatButton.fitWidth(font, "Settings", Icon.PENCIL);
        screen.add(FlatButton.of(bx - settingsW, top, settingsW, btnH, compact ? "" : "Settings", Icon.PENCIL, Style.NORMAL,
                screen.editors::openSettings)
                .tooltip("Name, group, position, size and delay"));
        bx -= settingsW + 4;

        int areaW = compact ? 16 : FlatButton.fitWidth(font, areaLabel, Icon.EYE);
        screen.add(FlatButton.of(bx - areaW, top, areaW, btnH, compact ? "" : areaLabel, Icon.EYE, Style.NORMAL,
                () -> { ArenaRadiusRenderer.toggle(a); screen.rebuildWidgets(); })
                .tooltip(areaLabel + ": outline the arena in the world"));

        // ── Tabs, and the buttons at the right end of their line ──
        /*
         * On a narrow panel (small window or big GUI scale) they wouldn't all fit, so step by step:
         * the buttons become icons (their names move to tooltips), then "Participation" is shortened,
         * and last the tabs share the room that's left (cut with "…", full name on hover).
         */
        int ty = tabsY(a);
        String[] fullTabs = {"Waves (" + a.waves().size() + ")", "Rewards (" + a.rewards().size() + ")",
                "Participation (" + a.participationRewards().size() + ")"};
        String[] shortTabs = {fullTabs[0], fullTabs[1], "Particip. (" + a.participationRewards().size() + ")"};
        // The Paste button names the copied wave (cut to 70 px) so you know what you'll get
        ArenaDataPayload.WaveEntry copied = ArenaClipboard.wave;
        String pasteLabel = copied == null ? "Paste"
                : "Paste \"" + ArenaUi.truncate(font, waveLabel(copied), 70) + "\"";
        int addW = FlatButton.fitWidth(font, "Add Wave", Icon.PLUS);
        int pasteW = FlatButton.fitWidth(font, pasteLabel, Icon.COPY);
        int editW = FlatButton.fitWidth(font, "Edit Rewards", Icon.PENCIL);
        // How wide this tab's buttons are with their names, and as 16 px icons
        int fullButtonsW = tab == Tab.WAVES ? addW + 4 + pasteW : editW;
        int iconButtonsW = tab == Tab.WAVES ? 16 + 4 + 16 : 16;

        // Step 1: room left for the tabs with full buttons; if they don't fit, switch to icons
        int tabsRoom = right - fullButtonsW - 8 - rowX();
        boolean iconButtons = tabsWidth(fullTabs) > tabsRoom;
        if (iconButtons) tabsRoom = right - iconButtonsW - 8 - rowX();
        // Step 2: still too wide → "Particip."
        String[] labels = tabsWidth(fullTabs) > tabsRoom ? shortTabs : fullTabs;
        // Step 3: still too wide → each tab gets a third of the room (at least 24 px); otherwise no limit
        int maxTabW = tabsWidth(labels) > tabsRoom ? Math.max(24, (tabsRoom - 4) / 3) : Integer.MAX_VALUE;

        // Each addTab returns where the next tab starts
        int tx = rowX();
        tx = addTab(tx, ty, Tab.WAVES, labels[0], fullTabs[0], maxTabW);
        tx = addTab(tx, ty, Tab.REWARDS, labels[1], fullTabs[1], maxTabW);
        addTab(tx, ty, Tab.PARTICIPATION, labels[2], fullTabs[2], maxTabW);

        // The tab's own buttons sit at the right end of the tab line (14 px tall, 1 px down, to look centered)
        int tbY = ty + 1;
        if (tab == Tab.WAVES) {
            if (iconButtons) { addW = 16; pasteW = 16; }
            FlatButton add = FlatButton.of(right - addW, tbY, addW, 14, iconButtons ? "" : "Add Wave", Icon.PLUS,
                    Style.PRIMARY, screen.dialogs::openNewWave);
            if (iconButtons) add.tooltip("Add Wave");
            screen.add(add);

            FlatButton paste = FlatButton.of(right - addW - 4 - pasteW, tbY, pasteW, 14, iconButtons ? "" : pasteLabel,
                    Icon.COPY, Style.DASHED, () -> pasteWave(a));
            paste.active = copied != null; // greyed out until a wave is copied
            String pasteTip = copied == null ? "Copy a wave first (the copy icon on a wave, or Ctrl+C)"
                    : "Add a copy of \"" + waveLabel(copied) + "\" to the end of this arena";
            paste.tooltip(iconButtons ? "Paste wave: " + pasteTip : pasteTip);
            screen.add(paste);

            buildWaveRowButtons(a);
        } else {
            // Rewards and Participation share one button; participation says which list it edits
            boolean participation = tab == Tab.PARTICIPATION;
            if (iconButtons) editW = 16;
            FlatButton edit = FlatButton.of(right - editW, tbY, editW, 14, iconButtons ? "" : "Edit Rewards", Icon.PENCIL,
                    Style.NORMAL, () -> screen.editors.openArenaRewards(a, participation));
            if (iconButtons) edit.tooltip("Edit Rewards");
            screen.add(edit);
        }
    }

    /** How wide the three tabs are with these labels, gaps included. */
    private int tabsWidth(String[] labels) {
        int w = 4; // two 2px gaps
        for (String l : labels) w += font().width(l) + 14;
        return w;
    }

    /**
     * Adds one tab button. Returns the x where the next tab goes.
     *
     * @param fullLabel shown as a tooltip when label is a shortened version of it
     * @param maxW      the most the tab may take; a longer label is cut with "…" (full text on hover)
     */
    private int addTab(int x, int y, Tab which, String label, String fullLabel, int maxW) {
        int w = Math.min(font().width(label) + 14, maxW); // 7 px padding each side
        // The current tab gets the selected look; clicking another one switches and rebuilds
        FlatButton b = FlatButton.of(x, y, w, 16, label, null, tab == which ? Style.TAB_SELECTED : Style.TAB,
                () -> { tab = which; screen.rebuildWidgets(); });
        if (!label.equals(fullLabel)) b.tooltip(fullLabel);
        screen.add(b);
        return x + w + 2;
    }

    /** Copy / edit / delete icons on each visible wave row (not while dragging: rows move around then). */
    private void buildWaveRowButtons(ArenaDataPayload.ArenaEntry a) {
        if (dragWave >= 0) return;
        int top = listTop(a);
        // The three icons sit at the right end of every row, so they share one x
        int bx = rowX() + rowW() - 5 - ROW_ACTIONS_W;
        int end = Math.min(a.waves().size(), waveScroll + visibleWaveRows());
        for (int i = waveScroll; i < end; i++) {
            // Each lambda keeps its own wave, so every row's buttons act on that row's wave
            ArenaDataPayload.WaveEntry wave = a.waves().get(i);
            // Row's top, then centered in its height
            int by = top + (i - waveScroll) * WAVE_PITCH + (WAVE_ROW_H - ROW_ICON_BTN) / 2;
            screen.add(FlatButton.of(bx, by, ROW_ICON_BTN, ROW_ICON_BTN, "", Icon.COPY, Style.GHOST,
                    () -> copyWave(a, wave)).tooltip("Copy wave (Ctrl+C)"));
            screen.add(FlatButton.of(bx + ROW_ICON_BTN + 2, by, ROW_ICON_BTN, ROW_ICON_BTN, "", Icon.PENCIL, Style.GHOST,
                    () -> screen.editors.openWave(wave.waveNumber())).tooltip("Edit wave"));
            screen.add(FlatButton.of(bx + (ROW_ICON_BTN + 2) * 2, by, ROW_ICON_BTN, ROW_ICON_BTN, "", Icon.TRASH, Style.GHOST,
                    () -> screen.dialogs.openDeleteWave(wave.waveNumber()))
                    .tooltip("Delete wave"));
        }
    }

    // ── Wave and arena actions ───────────────────────────────────────────────

    /** A wave's name, or "Wave 3" when it has none. */
    static String waveLabel(ArenaDataPayload.WaveEntry w) {
        return w.name() != null && !w.name().isEmpty() ? w.name() : "Wave " + w.waveNumber();
    }

    /** Copies a wave to the GUI clipboard (see ArenaClipboard), remembering which arena it's from. */
    void copyWave(ArenaDataPayload.ArenaEntry a, ArenaDataPayload.WaveEntry wave) {
        ArenaClipboard.wave = wave;
        ArenaClipboard.waveFromArena = a.name();
        screen.rebuildWidgets(); // the Paste button now names this wave
    }

    /** Pastes the copied wave at the end of the arena. */
    void pasteWave(ArenaDataPayload.ArenaEntry a) {
        if (ArenaClipboard.wave != null) pasteWaveAt(a, ArenaClipboard.wave, 0);
    }

    /**
     * Adds a copy of a wave (mobs, delay and rewards) to an arena.
     * position is the wave number the copy gets (1 = first); 0 puts it at the end.
     * The server does the inserting, so it stays right even if our copy of the list is a moment old.
     */
    void pasteWaveAt(ArenaDataPayload.ArenaEntry a, ArenaDataPayload.WaveEntry wave, int position) {
        ClientPlayNetworking.send(new ArenaPasteWavePayload(
                a.name(), wave.name(),
                wave.delaySeconds() != null ? wave.delaySeconds() : -1, // -1 = no delay of its own (the packet's delay is an int, which can't be null)
                wave.mobs(), wave.rewards(), position));
    }

    /** Moves a wave from one position to another using the existing one-step up/down actions. */
    void moveWave(ArenaDataPayload.ArenaEntry a, int from, int to) {
        if (from == to) return;
        // Indexes start at 0, wave numbers at 1
        int number = from + 1;
        /* Moving up 3 places = 3 "move up" packets: the wave at number, then number - 1, then
           number - 2, following it as it climbs. Moving down works the same way, counting up. */
        if (to < from) {
            for (int k = 0; k < from - to; k++) ClientPlayNetworking.send(ArenaActionPayload.moveWaveUp(a.name(), number - k));
        } else {
            for (int k = 0; k < to - from; k++) ClientPlayNetworking.send(ArenaActionPayload.moveWaveDown(a.name(), number + k));
        }
    }

    /**
     * Makes a copy of an arena: same place, size, delay, group and rewards, and a copy of every wave.
     * Each step is its own packet; the server handles them in the order they were sent.
     */
    void duplicateArena(ArenaDataPayload.ArenaEntry a) {
        // "Arena copy", or "Arena copy 2", "Arena copy 3"… until the name is free
        String name = a.name() + " copy";
        for (int n = 2; screen.arenaNamed(name) != null; n++) name = a.name() + " copy " + n;

        // Create the arena first, then group, rewards and participation rewards (only the ones it has)
        ClientPlayNetworking.send(ArenaActionPayload.createArena(name, a.x(), a.y(), a.z(), a.width(), a.length(), a.delaySeconds()));
        if (a.group() != null && !a.group().isBlank()) ClientPlayNetworking.send(ArenaActionPayload.setArenaGroup(name, a.group()));
        if (!a.rewards().isEmpty()) ClientPlayNetworking.send(new ArenaSetRewardsPayload(name, 0, false, a.rewards()));
        if (!a.participationRewards().isEmpty()) ClientPlayNetworking.send(new ArenaSetRewardsPayload(name, 0, true, a.participationRewards()));
        /* pasteWaveAt only needs the arena's name, so a stand-in entry for the new arena (which
           the server hasn't sent back yet) is enough to paste every wave into it, in order. */
        ArenaDataPayload.ArenaEntry target = new ArenaDataPayload.ArenaEntry(name, a.x(), a.y(), a.z(), a.width(), a.length(),
                a.delaySeconds(), false, a.group(), List.of(), List.of(), List.of(), a.dimension(), null);
        for (ArenaDataPayload.WaveEntry w : a.waves()) pasteWaveAt(target, w, 0);

        // Select the copy as soon as the server sends it back
        screen.selectedArenaName = name;
        screen.selectedWave = -1;
        waveScroll = 0;
        screen.detailView = DetailView.OVERVIEW;
        screen.showPlayerPicker = false;
        screen.rebuildWidgets();
    }

    /** Index the dragged wave would land on if dropped now. */
    private int dropIndex(ArenaDataPayload.ArenaEntry a) {
        // Where the floating row's top is, then the nearest row slot to it (rounded, so past halfway counts)
        double floatingTop = dragMouseY - dragGrabOffset;
        int slot = (int) Math.round((floatingTop - listTop(a)) / WAVE_PITCH) + waveScroll;
        return Math.clamp(slot, 0, a.waves().size() - 1);
    }

    // ── Reward actions (Rewards / Participation tabs; every one saves straight away) ──

    /** Sends the arena's whole new reward list; the server saves it and sends the arena list back. */
    void saveArenaRewards(ArenaDataPayload.ArenaEntry a, boolean participation,
                          List<ArenaDataPayload.RewardEntry> rewards) {
        ClientPlayNetworking.send(new ArenaSetRewardsPayload(a.name(), 0, participation, List.copyOf(rewards)));
    }

    /** Inserts pasted rewards at position at (0 = top) and saves. */
    void pasteRewardsAt(ArenaDataPayload.ArenaEntry a, boolean participation,
                        List<ArenaDataPayload.RewardEntry> pasted, int at) {
        // The arena's list can't be changed, so work on a copy and send that
        List<ArenaDataPayload.RewardEntry> next = new ArrayList<>(rewardsOf(a, participation));
        next.addAll(Math.clamp(at, 0, next.size()), pasted);
        saveArenaRewards(a, participation, next);
    }

    /**
     * Adds delta (negative removes) to a reward's amount, never below 1, and saves. A record can't be
     * changed, so the reward is replaced with a new one.
     */
    void changeRewardCount(ArenaDataPayload.ArenaEntry a, boolean participation, int idx, int delta) {
        List<ArenaDataPayload.RewardEntry> next = new ArrayList<>(rewardsOf(a, participation));
        ArenaDataPayload.RewardEntry r = next.get(idx);
        next.set(idx, new ArenaDataPayload.RewardEntry(r.itemId(), Math.max(1, r.count() + delta), r.xp(), r.levels(), r.advancementId()));
        saveArenaRewards(a, participation, next);
    }

    /** Moves a reward from one row to another and saves. */
    void moveReward(ArenaDataPayload.ArenaEntry a, boolean participation, int from, int to) {
        List<ArenaDataPayload.RewardEntry> next = new ArrayList<>(rewardsOf(a, participation));
        next.add(to, next.remove(from)); // remove() hands back the reward it took out, which goes in at to
        saveArenaRewards(a, participation, next);
    }

    /** Removes a reward and saves. */
    void removeReward(ArenaDataPayload.ArenaEntry a, boolean participation, int idx) {
        List<ArenaDataPayload.RewardEntry> next = new ArrayList<>(rewardsOf(a, participation));
        next.remove(idx);
        saveArenaRewards(a, participation, next);
    }

    // ── Drawing ──────────────────────────────────────────────────────────────

    /** Draws the overview. Returns the tooltip text for a hovered mob chip or "+N" line, if any. */
    @Nullable String render(GuiGraphicsExtractor g, Theme t, int mx, int my) {
        Font font = font();
        ArenaDataPayload.ArenaEntry a = screen.arena();
        int dx = screen.detailX(), dw = screen.detailW(), gt = screen.guiTop();

        // No arena chosen: a two-line message in the middle of the panel instead
        if (a == null) {
            boolean none = screen.arenas.isEmpty();
            String l1 = none ? "No arenas yet" : "No arena selected";
            String l2 = none ? "Create one with New Arena at the bottom left." : "Pick an arena on the left, or create a new one.";
            int cy = gt + screen.guiHeight() / 2 - 10;
            g.centeredText(font, Component.literal(l1).withStyle(ChatFormatting.BOLD), dx + dw / 2, cy, t.header.getRGB());
            g.centeredText(font, l2, dx + dw / 2, cy + 14, t.subtext.getRGB());
            return null;
        }

        // ── Header: name, status, info chips ──
        Component name = Component.literal(a.name()).withStyle(ChatFormatting.BOLD);
        String status = a.running() ? "Running" : "Stopped";
        int pillW = font.width(status) + 14;
        // The name gets the room between the panel's left edge and the buttons, minus the status pill
        int buttonsLeft = dx + dw - PAD - headerButtonsWidth(a);
        int nameMax = buttonsLeft - (dx + 10) - pillW - 14;
        String shown = ArenaUi.truncate(font, a.name(), Math.max(20, nameMax));
        // Truncate gives plain text, so a shortened name is made bold again
        Component nameShown = shown.equals(a.name()) ? name : Component.literal(shown).withStyle(ChatFormatting.BOLD);
        g.text(font, nameShown, dx + 10, gt + 10, t.header.getRGB(), false);
        ArenaUi.noteCut(font, a.name(), shown, dx + 10, gt + 10);
        // The pill sits just after the name: green "Running" or grey "Stopped"
        int pillX = dx + 10 + font.width(nameShown) + 8;
        if (a.running()) {
            ArenaUi.statusPill(g, font, pillX, gt + 9, status, t.success.getRGB(), ArenaUi.tint(t, t.success.getRGB()), t.success.getRGB());
        } else {
            ArenaUi.statusPill(g, font, pillX, gt + 9, status, t.subtext.getRGB(),
                    ArenaUi.mix(t.panel.getRGB(), t.border.getRGB(), 0.4f), t.subtext.getRGB());
        }

        // Info chips: the same wrapping as chipLines(), this time drawing them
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
            // A chip wider than the whole line is cut to fit (full text on hover)
            String chipShown = ArenaUi.truncate(font, c, maxX - cx - 8);
            ArenaUi.noteCut(font, c, chipShown, cx + 4, cy + 2);
            cx += ArenaUi.chip(g, font, t, cx, cy, chipShown) + 4; // chip() returns its width, so the next one goes after it
        }
        g.fill(dx, headerBottom(a), dx + dw, headerBottom(a) + 1, ArenaUi.divider(t));

        // ── Live progress ──
        if (a.session() != null) renderProgressStrip(g, t, a, a.session());

        // ── Tab underline and content ──
        int lineY = tabsY(a) + 16;
        g.fill(rowX(), lineY, dx + dw - PAD, lineY + 1, t.border.getRGB());

        String tooltip;
        if (tab == Tab.WAVES) tooltip = renderWaveList(g, t, a, mx, my);
        else tooltip = renderRewardList(g, t, rewardsOf(a, tab == Tab.PARTICIPATION), tab == Tab.PARTICIPATION, a, mx, my);

        // ── Footer hints ──
        int fy = screen.footerY();
        g.fill(dx, fy - 3, dx + dw, fy - 2, ArenaUi.divider(t));
        String hint = tab == Tab.WAVES
                ? "Click a wave to edit it · Drag the grip to reorder · Right-click for more"
                : "Click a reward or Edit Rewards to change them · Right-click to copy or paste";
        String esc = "Esc to close";
        // The hint is cut short if needed so it never runs into "Esc to close" on the right
        ArenaUi.text(g, font, hint, dw - 30 - font.width(esc), dx + 10, fy + 1, t.subtext.getRGB());
        g.text(font, esc, dx + dw - 10 - font.width(esc), fy + 1, t.subtext.getRGB(), false);
        return tooltip;
    }

    /** Width taken by the header's buttons, so the arena name can be shortened to fit beside them. */
    private int headerButtonsWidth(ArenaDataPayload.ArenaEntry a) {
        Font font = font();
        boolean compact = screen.detailW() < 430;
        String areaLabel = ArenaRadiusRenderer.isEnabled(a.name()) ? "Hide Area" : "Show Area";
        // The same sizes build() uses: Start / Stop, the 16 px trash button, Settings, Show Area, with 4 px gaps
        int w = FlatButton.fitWidth(font, a.running() ? "Stop Arena" : "Start Arena", Icon.PLAY) + 4 + 16 + 4;
        w += (compact ? 16 : FlatButton.fitWidth(font, "Settings", Icon.PENCIL)) + 4;
        w += compact ? 16 : FlatButton.fitWidth(font, areaLabel, Icon.EYE);
        return w;
    }

    /** The live strip shown while the arena runs: current wave, mobs left, time and a progress bar. */
    private void renderProgressStrip(GuiGraphicsExtractor g, Theme t, ArenaDataPayload.ArenaEntry a, ArenaDataPayload.SessionInfo s) {
        Font font = font();
        int x = rowX(), y = stripY(a), w = screen.detailW() - PAD * 2, h = 18;
        int ok = t.success.getRGB();
        ArenaUi.box(g, x, y, w, h, ArenaUi.tint(t, ok), ArenaUi.mix(ok, t.panel.getRGB(), 0.55f));

        int total = Math.max(1, a.waves().size()); // at least 1, so the progress math never divides by 0
        // The server sends -1 while a wave is being fought, or the seconds left in the break before it
        boolean waiting = s.nextWaveInSeconds() >= 0;
        String left = waiting
                ? "Wave " + s.currentWave() + " in " + s.nextWaveInSeconds() + "s"
                : "Wave " + s.currentWave() + " of " + total;
        String right = (waiting ? "" : s.mobsLeft() + " of " + s.mobsTotal() + " left · ")
                + ArenaUi.plural(s.players(), "player") + " · " + ArenaUi.clock(s.elapsedSeconds());

        // Whole-arena progress: finished waves plus the share of the current wave already killed
        // (float) so the division keeps its fraction: 3 / 4 in whole numbers would be 0
        float waveDone = waiting || s.mobsTotal() <= 0 ? 0f : 1f - (float) s.mobsLeft() / s.mobsTotal();
        float progress = ((s.currentWave() - 1) + waveDone) / total;

        // Text on the left, details on the right, and the bar stretches across whatever is between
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
            int cx = screen.detailX() + screen.detailW() / 2;
            g.centeredText(font(), Component.literal("No waves yet").withStyle(ChatFormatting.BOLD), cx, cy, t.header.getRGB());
            g.centeredText(font(), "Add one with Add Wave, or paste a copied wave.", cx, cy + 14, t.subtext.getRGB());
            return null;
        }

        // While dragging, the other rows close up around a gap where the wave will land
        /* order lists which wave goes in each slot: normally 0, 1, 2… While dragging, the dragged
           wave is taken out and -1 (meaning "the gap") goes where it would land. */
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < waves.size(); i++) order.add(i);
        if (dragWave >= 0 && dragWave < waves.size()) {
            int gap = dropIndex(a);
            // Integer.valueOf: remove the value dragWave, not the item at index dragWave
            order.remove(Integer.valueOf(dragWave));
            order.add(gap, -1);
        }

        if (screen.menus.isOpen()) hoveredWave = screen.menus.menuWave; // keep the right-clicked wave lit
        else if (!screen.dialogs.isOpen() && dragWave < 0 && !screen.showPlayerPicker) hoveredWave = waveAt(a, mx, my);

        String tooltip = null;
        int end = Math.min(order.size(), waveScroll + visible);
        for (int slot = waveScroll; slot < end; slot++) {
            int y = top + (slot - waveScroll) * WAVE_PITCH;
            int idx = order.get(slot);
            // The gap: a dashed outline showing where the dragged wave will go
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

    /** The wave being dragged, drawn last so it floats over everything else. */
    void renderDraggedWave(GuiGraphicsExtractor g, Theme t, int mx, int my) {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (dragWave < 0 || a == null || dragWave >= a.waves().size()) return;
        // Follows the mouse, keeping the spot it was grabbed under the cursor, and can't leave the list (4 px leeway)
        int y = (int) Math.round(dragMouseY) - dragGrabOffset;
        y = Math.clamp(y, listTop(a) - 4, listBottom() - WAVE_ROW_H + 4);
        drawWaveRow(g, t, a, dragWave, rowX(), y, true, true, mx, my);
    }

    /**
     * Draws one wave card. The copy / edit / delete buttons on its right are separate widgets.
     * Returns the hovered mob chip's tooltip, if any.
     */
    private @Nullable String drawWaveRow(GuiGraphicsExtractor g, Theme t, ArenaDataPayload.ArenaEntry a, int idx,
                                         int x, int y, boolean hot, boolean floating, int mx, int my) {
        Font font = font();
        ArenaDataPayload.WaveEntry wave = a.waves().get(idx);
        // While the arena runs, s says which wave it's on: that one is "current", earlier ones are "done"
        ArenaDataPayload.SessionInfo s = a.session();
        boolean current = s != null && wave.waveNumber() == s.currentWave();
        boolean done = s != null && wave.waveNumber() < s.currentWave();
        // Is this the wave sitting on the clipboard? (same arena and same number)
        boolean copied = ArenaClipboard.wave != null && a.name().equals(ArenaClipboard.waveFromArena)
                && ArenaClipboard.wave.waveNumber() == wave.waveNumber();
        int w = rowW();

        int base = ArenaUi.mix(t.panel.getRGB(), t.bg.getRGB(), 0.5f);
        int fill = current ? ArenaUi.tint(t, t.success.getRGB()) : (hot || floating ? ArenaUi.hover(t, base) : base);
        // Border color, first match wins: current (green), dragged (accent), copied (soft accent), hovered, normal
        int border = current ? t.success.getRGB()
                : floating ? t.accent.getRGB()
                : copied ? ArenaUi.mix(t.accent.getRGB(), t.panel.getRGB(), 0.3f)
                : hot ? t.border.getRGB() : ArenaUi.divider(t);
        ArenaUi.box(g, x, y, w, WAVE_ROW_H, fill, border);

        // Grip, number badge, name and summary
        boolean gripHot = !floating && hot && mx < x + GRIP_W; // brighter when the mouse is right on the grip
        Icon.GRIP.draw(g, x + 5, y + (WAVE_ROW_H - Icon.GRIP.height) / 2, gripHot ? t.text.getRGB() : t.border.getRGB());
        int badgeX = x + GRIP_W + 2, badgeY = y + 5;
        int badgeFill = current ? t.success.getRGB() : ArenaUi.mix(t.panel.getRGB(), t.border.getRGB(), 0.6f);
        g.fill(badgeX, badgeY, badgeX + 14, badgeY + 14, badgeFill);
        g.centeredText(font, String.valueOf(wave.waveNumber()), badgeX + 7, badgeY + 3,
                current ? ArenaUi.onColor(badgeFill) : t.text.getRGB());

        int textX = badgeX + 20;
        // The name column takes a third of the row, but never under 70 or over 150 px
        int nameColW = Math.clamp(w / 3, 70, 150);
        // Add up every mob's count (a stream walks the list and sums one number from each)
        int totalMobs = wave.mobs().stream().mapToInt(ArenaDataPayload.MobEntry::count).sum();
        int delay = wave.delaySeconds() != null ? wave.delaySeconds() : a.delaySeconds();
        String summary = ArenaUi.plural(totalMobs, "mob") + " · " + delay + "s"
                + (wave.rewards().isEmpty() ? "" : " · " + ArenaUi.plural(wave.rewards().size(), "reward"));
        ArenaUi.text(g, font, waveLabel(wave), nameColW, textX, y + 3, t.header.getRGB());
        ArenaUi.text(g, font, summary, nameColW, textX, y + 13, t.subtext.getRGB());

        // Mob chips: spawn egg + count, one per mob type
        Map<String, Integer> byType = new LinkedHashMap<>();
        // merge: put the count in, or add it to the count already there (two zombie entries → one chip)
        for (ArenaDataPayload.MobEntry m : wave.mobs()) byType.merge(m.mobType(), m.count(), Integer::sum);

        // Chips run from after the name column to just before the row's buttons
        int chipX = textX + nameColW + 8;
        int chipEnd = x + w - 5 - ROW_ACTIONS_W - 6;
        String tooltip = null;
        int shown = 0;
        for (Map.Entry<String, Integer> e : byType.entrySet()) {
            String countText = "×" + e.getValue();
            int cw = 18 + font.width(countText) + 4; // the 16 px egg with padding, then the count
            // Like the tags in the wave editor: always leave room for "+N" if more chips follow
            int remaining = byType.size() - shown;
            int reserve = remaining > 1 ? font.width("+" + (remaining - 1)) + 6 : 0;
            if (chipX + cw + reserve > chipEnd) {
                String more = "+" + remaining;
                g.text(font, more, chipX + 2, y + 8, t.subtext.getRGB(), false);
                // Hovering "+N" lists the mobs that didn't fit, one per line
                if (!floating && mx >= chipX && mx < chipX + 4 + font.width(more) && my >= y + 3 && my < y + 21) {
                    StringBuilder hidden = new StringBuilder(remaining + " more mob " + (remaining == 1 ? "type" : "types") + ":");
                    // Skip the chips already drawn (i++ counts every entry; only those from shown on are added)
                    int i = 0;
                    for (Map.Entry<String, Integer> h : byType.entrySet()) {
                        if (i++ >= shown) hidden.append('\n').append(ArenaUi.mobName(h.getKey())).append(" ×").append(h.getValue());
                    }
                    tooltip = hidden.toString();
                }
                break;
            }
            // The chip: box, spawn egg (or "?" for a mob with no egg), then the count
            int chipY = y + 3;
            ArenaUi.box(g, chipX, chipY, cw, 18, ArenaUi.field(t), ArenaUi.divider(t));
            ItemStack egg = ArenaUi.spawnEggFor(e.getKey());
            if (!egg.isEmpty()) g.item(egg, chipX + 1, chipY + 1);
            else g.centeredText(font, "?", chipX + 9, chipY + 5, t.subtext.getRGB());
            g.text(font, countText, chipX + 18, chipY + 5, t.text.getRGB(), false);
            if (!floating && mx >= chipX && mx < chipX + cw && my >= chipY && my < chipY + 18) {
                tooltip = ArenaUi.mobName(e.getKey()) + " ×" + e.getValue();
            }
            chipX += cw + 3;
            shown++;
        }
        if (byType.isEmpty()) g.text(font, "No mobs yet", chipX, y + 8, t.subtext.getRGB(), false);

        // Finished waves (while running) are faded out
        if (done && !floating) g.fill(x, y, x + w, y + WAVE_ROW_H, ArenaUi.alpha(t.panel.getRGB(), 0x90)); // a see-through panel-colored layer on top
        return tooltip;
    }

    /** Draws a reward tab's list. Returns the tooltip for the hovered "+N more" line, if any. */
    private @Nullable String renderRewardList(GuiGraphicsExtractor g, Theme t, List<ArenaDataPayload.RewardEntry> rewards,
                                              boolean participation, ArenaDataPayload.ArenaEntry a, int mx, int my) {
        Font font = font();
        // The row under the mouse lights up: clicking it opens the reward editor
        int hot = !screen.dialogs.isOpen() && !screen.showPlayerPicker ? rewardAt(a, rewards, mx, my) : -1;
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
            // Out of room: the rest become one "+N more" line, and the loop stops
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
            // Pick the icon and the grey second line by reward type
            ArenaDataPayload.RewardEntry r = rewards.get(i);
            ItemStack icon;
            String sub;
            if (r.isAdvancement()) {
                icon = new ItemStack(Items.KNOWLEDGE_BOOK);
                sub = r.advancementId();
            } else if (r.xp()) {
                icon = new ItemStack(Items.EXPERIENCE_BOTTLE);
                sub = "Experience";
            } else {
                icon = ArenaUi.itemFor(r.itemId());
                sub = r.itemId();
            }
            int stripe = ArenaUi.mix(t.panel.getRGB(), t.bg.getRGB(), 0.5f);
            if (i == screen.menus.menuReward && screen.menus.isOpen()) {
                // Keep the right-clicked reward lit while its menu is open
                g.fill(rowX(), y, rowX() + rowW(), y + REWARD_ROW_H, ArenaUi.tint(t, t.accent.getRGB()));
            } else if (i == hot) {
                g.fill(rowX(), y, rowX() + rowW(), y + REWARD_ROW_H, ArenaUi.hover(t, stripe));
            } else if (i % 2 == 0) { // every other row gets a stripe, so long lists are easier to follow
                g.fill(rowX(), y, rowX() + rowW(), y + REWARD_ROW_H, stripe);
            }
            if (!icon.isEmpty()) g.item(icon, x + 2, y + 2);
            ArenaUi.text(g, font, rewardTitle(r), rowW() - 30, x + 24, y + 2, t.text.getRGB());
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

    // ── Keys and mouse ───────────────────────────────────────────────────────

    /** True when the overview is what the detail panel shows (no editor, picker or dialog over it). */
    private boolean showing() {
        return screen.detailView == DetailView.OVERVIEW && !screen.showPlayerPicker;
    }

    /** Ctrl+C on a hovered wave copies it; Ctrl+V anywhere on the Waves tab pastes. */
    boolean keyPressed(KeyEvent event) {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null || screen.dialogs.isOpen() || !showing() || tab != Tab.WAVES) return false;
        // isCopy / isPaste check for Ctrl+C / Ctrl+V (Cmd on a Mac)
        if (event.isCopy() && hoveredWave >= 0 && hoveredWave < a.waves().size()) {
            copyWave(a, a.waves().get(hoveredWave));
            return true;
        }
        if (event.isPaste() && ArenaClipboard.wave != null) {
            pasteWave(a);
            return true;
        }
        return false;
    }

    /** Left click on the lists: a wave row opens it (or starts a drag by its grip), a reward row opens the editor. */
    boolean mousePressed(double mx, double my) {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null || !showing()) return false;

        if (tab == Tab.WAVES) {
            int idx = waveAt(a, mx, my);
            if (idx < 0) return false;
            if (mx < rowX() + GRIP_W) {
                // Start dragging by the grip
                dragWave = idx;
                dragMouseY = my;
                // How far below the row's top the mouse is, so the row stays in the same spot under it
                dragGrabOffset = (int) (my - (listTop(a) + (idx - waveScroll) * WAVE_PITCH));
                screen.rebuildWidgets(); // hides the row buttons while rows move around
            } else {
                AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                screen.editors.openWave(a.waves().get(idx).waveNumber());
            }
            return true;
        }

        // Clicking a reward row on the Rewards / Participation tab opens that tab's reward editor
        boolean participation = tab == Tab.PARTICIPATION;
        if (rewardAt(a, rewardsOf(a, participation), mx, my) >= 0) {
            AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
            screen.editors.openArenaRewards(a, participation);
            return true;
        }
        return false;
    }

    /** Moves the dragged wave with the mouse. Returns true while a wave is being dragged. */
    boolean mouseDragged(double my) {
        if (dragWave < 0) return false;
        dragMouseY = my;
        return true;
    }

    /** Drops a dragged wave where it was let go. */
    boolean mouseReleased() {
        if (dragWave < 0) return false;
        ArenaDataPayload.ArenaEntry a = screen.arena();
        // Checked again: the list may have changed while dragging
        if (a != null && dragWave < a.waves().size()) moveWave(a, dragWave, dropIndex(a));
        dragWave = -1;
        screen.rebuildWidgets();
        return true;
    }

    /** Scrolls the wave list (Waves tab only, not while dragging). */
    boolean mouseScrolled(double mx, double vertical) {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null || !showing() || tab != Tab.WAVES || dragWave >= 0
                || mx < screen.detailX() || mx >= screen.detailX() + screen.detailW()) {
            return false;
        }
        // One row per notch (wheel up is positive, so subtract), stopping at both ends
        int max = Math.max(0, a.waves().size() - visibleWaveRows());
        waveScroll = (int) Math.clamp(waveScroll - vertical, 0, max);
        screen.rebuildWidgets();
        return true;
    }
}
