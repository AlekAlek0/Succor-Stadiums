package net.alek.succorstadiums.screen.mobarenagui;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.Minecraft;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import net.alek.succorstadiums.screen.mobarenagui.MobArenaScreen.DetailView;
import net.alek.succorstadiums.screen.mobarenagui.editor.PlayerPicker;
import net.alek.succorstadiums.screen.mobarenagui.editor.RewardEditor;
import net.alek.succorstadiums.network.arena.ArenaSetRewardsPayload;
import net.alek.succorstadiums.screen.mobarenagui.editor.WaveEditor;
import net.alek.succorstadiums.screen.mobarenagui.editor.ArenaForm;
import net.alek.succorstadiums.screen.mobarenagui.editor.MobEditor;
import net.alek.succorstadiums.network.arena.ArenaSaveWavePayload;
import net.alek.succorstadiums.network.arena.ArenaActionPayload;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.config.Theme;

/**
 * Connects the editors in the {@code editor} folder to the Mob Arena screen. Each editor is shown in
 * the detail panel in place of the overview; {@link MobArenaScreen#detailView} says which one.
 * <p>
 * The editors only draw and collect input. This class decides what happens around them: which
 * editor opens, what their Save and Back buttons do, and which packet goes to the server.
 * <p>
 * Every editor with Save / Back is a draft: nothing is sent until Save. Leaving one with
 * unsaved changes asks "Discard changes?" first (see {@link MobArenaScreen#goBack()}).
 */
final class ArenaEditors {

    private final MobArenaScreen screen;

    /*
     * One of each editor, made once and reused. They keep what was typed in their own fields,
     * so it survives the screen rebuilding its widgets.
     */
    final ArenaForm arenaForm = new ArenaForm();
    final WaveEditor waveEditor = new WaveEditor();
    final PlayerPicker playerPicker = new PlayerPicker();
    final RewardEditor rewardEditor = new RewardEditor();
    final MobEditor mobEditor = new MobEditor();

    /** The mob being edited in the mob editor, or null when it's adding a new one. */
    private ArenaDataPayload.@Nullable MobEntry editingMobOriginal = null;

    /** Rewards picked in the New Arena form, sent once the arena is created. */
    private List<ArenaDataPayload.RewardEntry> pendingArenaRewards = new ArrayList<>();
    /** Same for the participation rewards. */
    private List<ArenaDataPayload.RewardEntry> pendingParticipationRewards = new ArrayList<>();
    /** Where the reward editor's Save / Back return to. */
    private DetailView rewardReturnView = DetailView.OVERVIEW;

    ArenaEditors(MobArenaScreen screen) {
        this.screen = screen;
    }

    // Short names for the panel's position, which every editor needs
    private int dx() { return screen.detailX(); }
    private int dw() { return screen.detailW(); }
    private int gt() { return screen.guiTop(); }
    private int gh() { return screen.guiHeight(); }

    /** Adds a widget to the screen; passed to the editors as {@code this::add}. */
    private void add(AbstractWidget widget) {
        screen.add(widget);
    }

    /** The wave the wave editor (or its reward and mob editors) is working on. */
    ArenaDataPayload.@Nullable WaveEntry selectedWave() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null) return null;
        // Looked up by number each time, so it's always the newest copy the server sent
        return a.waves().stream().filter(w -> w.waveNumber() == screen.selectedWave).findFirst().orElse(null);
    }

    /** The selected wave's name for headers ("Wave 3" if it has gone). */
    private String selectedWaveLabel() {
        ArenaDataPayload.WaveEntry wave = selectedWave();
        return wave != null ? ArenaOverview.waveLabel(wave) : "Wave " + screen.selectedWave;
    }

    /** True while the reward editor is showing (arena, participation or wave rewards). */
    private boolean isRewardView() {
        return screen.detailView == DetailView.REWARD_ARENA
                || screen.detailView == DetailView.REWARD_ARENA_PARTICIPATION
                || screen.detailView == DetailView.REWARD_WAVE;
    }

    /** True when the reward editor is editing an existing arena (not the New Arena form). */
    private boolean rewardsForExistingArena() {
        return rewardReturnView != DetailView.ADD_ARENA && screen.arena() != null;
    }

    // ── Opening an editor ────────────────────────────────────────────────────

    /** The New Arena form, empty. */
    void openNewArena() {
        screen.detailView = DetailView.ADD_ARENA;
        screen.showPlayerPicker = false;
        // Start clean: no rewards or typing left over from a New Arena form that was cancelled
        pendingArenaRewards = new ArrayList<>();
        pendingParticipationRewards = new ArrayList<>();
        arenaForm.reset();
        screen.rebuildWidgets();
    }

    /** The selected arena's Settings (name, group, position, size, delay). */
    void openSettings() {
        arenaForm.reset(); // emptied, so buildWidgets fills it from the arena
        screen.detailView = DetailView.EDIT_ARENA;
        screen.rebuildWidgets();
    }

    /** The wave editor for one wave of the selected arena, starting a fresh draft of it. */
    void openWave(int waveNumber) {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null) return;
        screen.selectedWave = waveNumber;
        ArenaDataPayload.WaveEntry wave = selectedWave();
        if (wave == null) return;
        // open() copies the wave into the editor's draft; edits change the copy until Save Wave
        waveEditor.open(wave, a.delaySeconds());
        screen.detailView = DetailView.EDIT_WAVE;
        screen.setFocused(null); // drop focus from whatever box was focused before
        screen.rebuildWidgets();
    }

    /** Opens a wave's rewards, with the wave editor behind it (Back returns there). */
    void openWaveRewards(int waveNumber) {
        // Open the wave first, so Back from the rewards lands in its editor
        openWave(waveNumber);
        ArenaDataPayload.WaveEntry wave = selectedWave();
        if (wave == null) return;
        rewardEditor.prefill(wave.rewards());
        rewardReturnView = DetailView.EDIT_WAVE;
        screen.detailView = DetailView.REWARD_WAVE;
        screen.rebuildWidgets();
    }

    /** The Rewards or Participation tab's reward editor, opened from the overview. */
    void openArenaRewards(ArenaDataPayload.ArenaEntry a, boolean participation) {
        rewardEditor.prefill(participation ? a.participationRewards() : a.rewards());
        rewardReturnView = DetailView.OVERVIEW;
        screen.detailView = participation ? DetailView.REWARD_ARENA_PARTICIPATION : DetailView.REWARD_ARENA;
        screen.rebuildWidgets();
    }

    /** The reward editor, opened from the New Arena or Settings form's reward buttons. */
    private void openRewardsFromForm(DetailView from, boolean participation) {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        // A new arena has no rewards on the server yet, so the editor starts from the ones picked in the form
        if (from == DetailView.ADD_ARENA) {
            rewardEditor.prefill(participation ? pendingParticipationRewards : pendingArenaRewards);
        } else if (a != null) {
            rewardEditor.prefill(participation ? a.participationRewards() : a.rewards());
        }
        rewardReturnView = from;
        screen.detailView = participation ? DetailView.REWARD_ARENA_PARTICIPATION : DetailView.REWARD_ARENA;
        screen.rebuildWidgets();
    }

    /** Switches to the mob editor (the caller has already filled it in for adding or editing). */
    private void openMobEditor() {
        screen.detailView = DetailView.ADD_MOB;
        screen.setFocused(null);
        screen.rebuildWidgets();
    }

    /** Adds the copied mob to the wave editor's draft (merged into an identical mob if there is one). */
    void pasteMob() {
        ArenaDataPayload.MobEntry m = ArenaClipboard.mob;
        if (m == null) return;
        waveEditor.addMob(m);
        screen.rebuildWidgets();
    }

    // ── Widgets ──────────────────────────────────────────────────────────────

    /** Adds the widgets of the player picker or the editor that {@code detailView} names. */
    void build() {
        if (screen.showPlayerPicker) { buildPlayerPicker(); return; }
        switch (screen.detailView) {
            case ADD_ARENA -> buildAddArena();
            case EDIT_ARENA -> buildEditArena();
            case EDIT_WAVE -> buildEditWave();
            case ADD_MOB -> buildMobEditor();
            case REWARD_ARENA -> buildRewardEditor(false);
            case REWARD_ARENA_PARTICIPATION -> buildRewardEditor(true);
            case REWARD_WAVE -> buildWaveRewardEditor();
            case OVERVIEW -> {}
        }
    }

    /**
     * The New Arena form. Create sends the new arena, then its group and any rewards picked in the
     * form, each as its own packet.
     */
    private void buildAddArena() {
        arenaForm.buildWidgets(this::add, screen.font(), dx(), dw(), gt(), gh(), null,
                pendingArenaRewards.size(), pendingParticipationRewards.size(),
                (name, x, y, z, width, length, delay, group) -> {
                    // Packets arrive in the order they're sent, so the arena exists before its group and rewards
                    ClientPlayNetworking.send(ArenaActionPayload.createArena(name, x, y, z, width, length, delay));
                    if (!group.isEmpty()) ClientPlayNetworking.send(ArenaActionPayload.setArenaGroup(name, group));
                    if (!pendingArenaRewards.isEmpty())
                        ClientPlayNetworking.send(new ArenaSetRewardsPayload(name, 0, false, pendingArenaRewards));
                    if (!pendingParticipationRewards.isEmpty())
                        ClientPlayNetworking.send(new ArenaSetRewardsPayload(name, 0, true, pendingParticipationRewards));
                    pendingArenaRewards = new ArrayList<>();
                    pendingParticipationRewards = new ArrayList<>();
                    arenaForm.reset();
                    // Select the new arena as soon as the server sends it back
                    screen.selectedArenaName = name;
                    screen.detailView = DetailView.OVERVIEW;
                    screen.rebuildWidgets();
                },
                screen::goBack,
                () -> openRewardsFromForm(DetailView.ADD_ARENA, false),
                () -> openRewardsFromForm(DetailView.ADD_ARENA, true));
    }

    /** Settings: the same form, filled from the selected arena. Save sends the changes and the group. */
    private void buildEditArena() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null) return;
        arenaForm.buildWidgets(this::add, screen.font(), dx(), dw(), gt(), gh(), a,
                a.rewards().size(), a.participationRewards().size(),
                (newName, x, y, z, width, length, delay, group) -> {
                    ClientPlayNetworking.send(ArenaActionPayload.editArena(a.name(), newName, x, y, z, width, length, delay));
                    // The group is set on the arena's new name, since the rename above happens first
                    String targetName = newName.isEmpty() ? a.name() : newName;
                    ClientPlayNetworking.send(ArenaActionPayload.setArenaGroup(targetName, group));
                    screen.selectedArenaName = targetName; // keep it selected after a rename
                    arenaForm.reset();
                    screen.detailView = DetailView.OVERVIEW;
                    screen.rebuildWidgets();
                },
                screen::goBack,
                () -> openRewardsFromForm(DetailView.EDIT_ARENA, false),
                () -> openRewardsFromForm(DetailView.EDIT_ARENA, true));
    }

    /**
     * An arena's Rewards or Participation reward list. Save sends it straight away for an existing
     * arena; for the New Arena form it's kept until Create.
     */
    private void buildRewardEditor(boolean participation) {
        boolean existing = rewardsForExistingArena();
        ArenaDataPayload.ArenaEntry a = screen.arena();
        rewardEditor.buildWidgets(this::add, screen.font(), dx(), dw(), gt(), gh(),
                rewards -> {
                    // Wave number 0 means "the arena's own list", not a wave's
                    if (existing && a != null) {
                        ClientPlayNetworking.send(new ArenaSetRewardsPayload(a.name(), 0, participation, rewards));
                    } else if (participation) {
                        pendingParticipationRewards = rewards;
                    } else {
                        pendingArenaRewards = rewards;
                    }
                    screen.detailView = rewardReturnView; // back to wherever it was opened from
                    screen.rebuildWidgets();
                },
                screen::goBack, // asks first if there are unsaved changes
                screen::rebuildWidgets);
    }

    /** A wave's rewards, opened from the wave editor. */
    private void buildWaveRewardEditor() {
        if (screen.arena() == null) { screen.detailView = DetailView.OVERVIEW; screen.rebuildWidgets(); return; }
        rewardEditor.buildWidgets(this::add, screen.font(), dx(), dw(), gt(), gh(),
                rewards -> {
                    // Into the wave editor's draft; saved with the rest of the wave by Save Wave
                    waveEditor.setRewards(rewards);
                    screen.detailView = DetailView.EDIT_WAVE;
                    screen.rebuildWidgets();
                },
                screen::goBack, // asks first if there are unsaved changes
                screen::rebuildWidgets);
    }

    /** The wave editor; goes back to the overview if the wave or arena has gone. */
    private void buildEditWave() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        ArenaDataPayload.WaveEntry wave = selectedWave();
        if (a == null || wave == null) { screen.detailView = DetailView.OVERVIEW; screen.rebuildWidgets(); return; }

        waveEditor.buildWidgets(this::add, screen.font(), dx(), dw(), gt(), gh(), a, wave, waveEditorActions(a));
    }

    /**
     * What the wave editor's buttons (and its right-click menu) do. "new WaveEditor.Actions() { ... }"
     * is an anonymous class: an unnamed class made on the spot that fills in each method of the interface.
     */
    WaveEditor.Actions waveEditorActions(ArenaDataPayload.ArenaEntry a) {
        return new WaveEditor.Actions() {
            @Override public void save(String name, @Nullable Integer delay,
                                       List<ArenaDataPayload.MobEntry> mobs, List<ArenaDataPayload.RewardEntry> rewards) {
                // The whole draft in one packet; the server replaces the wave with it
                ClientPlayNetworking.send(new ArenaSaveWavePayload(a.name(), screen.selectedWave, name,
                        delay != null ? delay : -1, mobs, rewards));
                screen.detailView = DetailView.OVERVIEW;
                screen.rebuildWidgets();
            }
            @Override public void back() { screen.goBack(); }
            @Override public void openWave(int waveNumber) { ArenaEditors.this.openWave(waveNumber); }
            // Mob changes only touch the editor's draft; nothing is sent until Save Wave
            @Override public void changeCount(ArenaDataPayload.MobEntry mob, int delta) {
                waveEditor.changeCount(mob, delta);
                screen.rebuildWidgets();
            }
            @Override public void removeMob(ArenaDataPayload.MobEntry mob) {
                waveEditor.removeMob(mob);
                screen.rebuildWidgets();
            }
            // The three ways into the mob editor differ only in how it's filled and whether a mob gets replaced
            @Override public void editMob(ArenaDataPayload.MobEntry mob) {
                editingMobOriginal = mob; // remembered, so Save replaces this mob instead of adding another
                mobEditor.prefill(mob);
                openMobEditor();
            }
            @Override public void duplicateMob(ArenaDataPayload.MobEntry mob) {
                editingMobOriginal = null;
                mobEditor.prefillAsNew(mob);
                openMobEditor();
            }
            @Override public void addMob() {
                editingMobOriginal = null;
                mobEditor.reset();
                openMobEditor();
            }
            @Override public void editRewards() {
                rewardEditor.prefill(waveEditor.rewards());
                rewardReturnView = DetailView.EDIT_WAVE;
                screen.detailView = DetailView.REWARD_WAVE;
                screen.rebuildWidgets();
            }
        };
    }

    /** Start Arena's player picker. Start Arena sends the picked players to the server. */
    private void buildPlayerPicker() {
        playerPicker.buildWidgets(this::add, dx(), dw(), gt(), gh(),
                screen::rebuildWidgets,
                () -> { screen.showPlayerPicker = false; playerPicker.clearSelection(); screen.rebuildWidgets(); }, // Back / Cancel
                () -> { // Start Arena
                    List<String> selected = playerPicker.getSelectedPlayers();
                    ArenaDataPayload.ArenaEntry a = screen.arena();
                    if (!selected.isEmpty() && a != null) {
                        ClientPlayNetworking.send(ArenaActionPayload.startArena(a.name(), selected));
                    }
                    screen.showPlayerPicker = false;
                    screen.rebuildWidgets();
                });
    }

    /** The mob editor. Save puts the mob into the wave editor's draft (replacing the one being edited). */
    private void buildMobEditor() {
        if (screen.arena() == null) return;
        mobEditor.buildWidgets(this::add, screen.font(), dx(), dw(), gt(), gh(), screen.selectedWave,
                (mobType, count, size, ridingMob, mainHandItem, offHandItem, armorItems, potionEffects, enchantments) -> {
                    // The mob editor is always opened from the wave editor: the mob goes into its draft, saved with Save Wave
                    ArenaDataPayload.MobEntry mob = new ArenaDataPayload.MobEntry(mobType, count, size,
                            blankToNull(ridingMob), blankToNull(mainHandItem), blankToNull(offHandItem),
                            armorItems == null ? List.of() : armorItems,
                            blankToNull(potionEffects), blankToNull(enchantments));
                    // Editing: swap the old mob for the new one in place; adding: put it in the list
                    if (editingMobOriginal != null) waveEditor.replaceMob(editingMobOriginal, mob);
                    else waveEditor.addMob(mob);
                    editingMobOriginal = null;
                    screen.detailView = DetailView.EDIT_WAVE;
                    screen.rebuildWidgets();
                },
                screen::goBack,
                screen::rebuildWidgets);
    }

    /** Empty text becomes null, the way mob fields come back from the server. */
    private static @Nullable String blankToNull(@Nullable String s) {
        return s == null || s.isBlank() ? null : s;
    }

    // ── Leaving an editor ────────────────────────────────────────────────────

    /** True when the editor on screen shows "Unsaved changes". */
    boolean hasUnsavedChanges() {
        if (screen.showPlayerPicker) return false;
        // Ask whichever editor is showing; the New Arena form isn't listed, since it has nothing saved to differ from
        return switch (screen.detailView) {
            case EDIT_WAVE -> waveEditor.hasUnsavedChanges();
            case EDIT_ARENA -> arenaForm.hasUnsavedChanges();
            case ADD_MOB -> mobEditor.hasUnsavedChanges();
            case REWARD_ARENA, REWARD_ARENA_PARTICIPATION, REWARD_WAVE -> rewardEditor.hasUnsavedChanges();
            default -> false;
        };
    }

    /**
     * Back without asking: closes the player picker or the current editor, dropping its changes.
     * Returns false when already on the overview.
     */
    boolean leave() {
        if (screen.showPlayerPicker) {
            screen.showPlayerPicker = false;
            playerPicker.clearSelection();
            screen.rebuildWidgets();
            return true;
        }
        // Each editor goes back one level: a mob or wave's rewards to the wave editor, everything else to the overview
        switch (screen.detailView) {
            case OVERVIEW -> { return false; }
            case ADD_ARENA, EDIT_ARENA -> {
                // A cancelled New Arena also forgets the rewards picked for it
                if (screen.detailView == DetailView.ADD_ARENA) {
                    pendingArenaRewards = new ArrayList<>();
                    pendingParticipationRewards = new ArrayList<>();
                }
                arenaForm.reset();
                screen.detailView = DetailView.OVERVIEW;
            }
            case REWARD_ARENA, REWARD_ARENA_PARTICIPATION -> screen.detailView = rewardReturnView;
            case REWARD_WAVE -> screen.detailView = DetailView.EDIT_WAVE;
            case ADD_MOB -> {
                editingMobOriginal = null;
                mobEditor.reset();
                screen.detailView = DetailView.EDIT_WAVE;
            }
            default -> screen.detailView = DetailView.OVERVIEW;
        }
        screen.rebuildWidgets();
        return true;
    }

    // ── Drawing ──────────────────────────────────────────────────────────────

    /** Draws the player picker or the open editor (everything except their widgets). */
    void render(GuiGraphicsExtractor g, Theme t, int mx, int my) {
        var font = screen.font();
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (screen.showPlayerPicker) {
            playerPicker.render(g, font, t, dx(), dw(), gt(), gh(), a != null ? a.name() : "");
            return;
        }
        switch (screen.detailView) {
            case ADD_ARENA -> arenaForm.render(g, font, t, dx(), dw(), gt(), gh(), "", "New Arena");
            case EDIT_ARENA -> {
                if (a != null) arenaForm.render(g, font, t, dx(), dw(), gt(), gh(), a.name(), "Settings");
            }
            case REWARD_ARENA, REWARD_ARENA_PARTICIPATION -> {
                // One editor for both lists: the title and the explanation under it say which
                boolean participation = screen.detailView == DetailView.REWARD_ARENA_PARTICIPATION;
                String who = rewardsForExistingArena() && a != null ? a.name() : "New Arena";
                rewardEditor.render(g, font, t, dx(), dw(), gt(), gh(), who,
                        participation ? "Participation reward" : "Rewards",
                        participation ? "Given to players who died, when the rest of the team wins the arena."
                                : "Given to every surviving player when the last wave is cleared.");
            }
            case REWARD_WAVE -> rewardEditor.render(g, font, t, dx(), dw(), gt(), gh(),
                    (a != null ? a.name() + " › " : "") + selectedWaveLabel(), "Wave rewards",
                    "Given to every player still alive when this wave is cleared.");
            case EDIT_WAVE -> {
                ArenaDataPayload.WaveEntry wave = selectedWave();
                // The mob card to light up: the right-clicked one while its menu is open, else the one under the mouse
                int hotMob = screen.menus.isOpen() ? screen.menus.menuMob
                        : !screen.dialogs.isOpen() ? waveEditor.mobAt(mx, my, dx(), dw(), gt(), gh()) : -1;
                if (a != null && wave != null) waveEditor.render(g, font, t, dx(), dw(), gt(), gh(), a, wave, hotMob);
            }
            case ADD_MOB -> {
                // Count the wave editor draft's mobs (what the wave will have once saved)
                int waveMobs = waveEditor.totalMobs();
                mobEditor.render(g, font, t, dx(), dw(), gt(), gh(),
                        a != null ? a.name() : "", selectedWaveLabel(), screen.selectedWave, waveMobs);
            }
            case OVERVIEW -> {}
        }
    }

    /** The ID suggestion lists, drawn over everything else. Hidden while a dialog covers the editor. */
    void renderDropdowns(GuiGraphicsExtractor g) {
        if (screen.dialogs.isOpen()) return;
        if (screen.detailView == DetailView.ADD_MOB) mobEditor.renderDropdown(g, screen.font());
        if (isRewardView()) rewardEditor.renderDropdown(g, screen.font());
    }

    // ── Keys and mouse ───────────────────────────────────────────────────────

    /** Keys for the suggestion lists and Enter in the mob and reward editors. */
    boolean keyPressed(KeyEvent event) {
        if (screen.detailView == DetailView.ADD_MOB && mobEditor.keyPressed(event, screen.getFocused())) return true;
        return isRewardView() && rewardEditor.keyPressed(event, screen.getFocused());
    }

    /** A click on an open suggestion list. Checked before anything else, since the list covers other things. */
    boolean dropdownClicked(MouseButtonEvent event) {
        if (screen.dialogs.isOpen()) return false;
        if (screen.detailView == DetailView.ADD_MOB && mobEditor.mouseClicked(event)) return true;
        return !screen.showPlayerPicker && isRewardView() && rewardEditor.mouseClicked(event);
    }

    /**
     * Clicking a mob card in the wave editor opens Edit Mob, like its pencil button.
     * The card's own buttons are widgets, so they already took their clicks before this.
     */
    boolean mousePressed(double mx, double my) {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null || selectedWave() == null || screen.showPlayerPicker || screen.detailView != DetailView.EDIT_WAVE) {
            return false;
        }
        int idx = waveEditor.mobAt(mx, my, dx(), dw(), gt(), gh());
        if (idx < 0) return false;
        // The card isn't a button, so play the click sound ourselves to make it feel like one
        AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
        waveEditorActions(a).editMob(waveEditor.mobs().get(idx));
        return true;
    }

    /** Scrolls the player picker or the open editor's list, if the mouse is over it. */
    boolean mouseScrolled(double mx, double my, double vertical) {
        // The picker and reward editor sit on top of another view, so they get the wheel first
        if (screen.showPlayerPicker) {
            if (playerPicker.mouseScrolled(mx, my, vertical, dx(), dw(), gt(), gh(), screen::rebuildWidgets)) return true;
        } else if (isRewardView()) {
            if (rewardEditor.mouseScrolled(mx, my, vertical, dx(), dw(), gt(), gh(), screen::rebuildWidgets)) return true;
        }
        return switch (screen.detailView) {
            case ADD_MOB -> mobEditor.mouseScrolled(mx, my, vertical, screen::rebuildWidgets);
            case ADD_ARENA, EDIT_ARENA -> arenaForm.mouseScrolled(mx, my, vertical, dx(), dw(), gt(), gh(), screen::rebuildWidgets);
            case EDIT_WAVE -> waveEditor.mouseScrolled(mx, my, vertical, dx(), dw(), gt(), gh(), screen::rebuildWidgets);
            default -> false;
        };
    }
}
