package net.alek.succorstadiums.screen.mobarenagui;

import net.alek.succorstadiums.config.Theme;
import net.alek.succorstadiums.network.arena.ArenaActionPayload;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.network.arena.ArenaSaveWavePayload;
import net.alek.succorstadiums.network.arena.ArenaSetRewardsPayload;
import net.alek.succorstadiums.screen.mobarenagui.MobArenaScreen.DetailView;
import net.alek.succorstadiums.screen.mobarenagui.editor.ArenaForm;
import net.alek.succorstadiums.screen.mobarenagui.editor.MobEditor;
import net.alek.succorstadiums.screen.mobarenagui.editor.PlayerPicker;
import net.alek.succorstadiums.screen.mobarenagui.editor.RewardEditor;
import net.alek.succorstadiums.screen.mobarenagui.editor.WaveEditor;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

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

    final ArenaForm arenaForm = new ArenaForm();
    final WaveEditor waveEditor = new WaveEditor();
    final PlayerPicker playerPicker = new PlayerPicker();
    final RewardEditor rewardEditor = new RewardEditor();
    final MobEditor mobEditor = new MobEditor();

    // The mob being edited in the mob editor, or null when it's adding a new one
    private ArenaDataPayload.@Nullable MobEntry editingMobOriginal = null;

    // Rewards picked in the New Arena form, sent once the arena is created
    private List<ArenaDataPayload.RewardEntry> pendingArenaRewards = new ArrayList<>();
    private List<ArenaDataPayload.RewardEntry> pendingParticipationRewards = new ArrayList<>();
    // Where the reward editor's Save / Back return to
    private DetailView rewardReturnView = DetailView.OVERVIEW;

    ArenaEditors(MobArenaScreen screen) {
        this.screen = screen;
    }

    // Short names for the panel's position, which every editor needs
    private int dx() { return screen.detailX(); }
    private int dw() { return screen.detailW(); }
    private int gt() { return screen.guiTop(); }
    private int gh() { return screen.guiHeight(); }

    private void add(AbstractWidget widget) {
        screen.add(widget);
    }

    /** The wave the wave editor (or its reward and mob editors) is working on. */
    ArenaDataPayload.@Nullable WaveEntry selectedWave() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null) return null;
        return a.waves().stream().filter(w -> w.waveNumber() == screen.selectedWave).findFirst().orElse(null);
    }

    private String selectedWaveLabel() {
        ArenaDataPayload.WaveEntry wave = selectedWave();
        return wave != null ? ArenaOverview.waveLabel(wave) : "Wave " + screen.selectedWave;
    }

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

    void openNewArena() {
        screen.detailView = DetailView.ADD_ARENA;
        screen.showPlayerPicker = false;
        pendingArenaRewards = new ArrayList<>();
        pendingParticipationRewards = new ArrayList<>();
        arenaForm.reset();
        screen.rebuildWidgets();
    }

    /** The selected arena's Settings (name, group, position, size, delay). */
    void openSettings() {
        arenaForm.reset();
        screen.detailView = DetailView.EDIT_ARENA;
        screen.rebuildWidgets();
    }

    void openWave(int waveNumber) {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null) return;
        screen.selectedWave = waveNumber;
        ArenaDataPayload.WaveEntry wave = selectedWave();
        if (wave == null) return;
        waveEditor.open(wave, a.delaySeconds());
        screen.detailView = DetailView.EDIT_WAVE;
        screen.setFocused(null);
        screen.rebuildWidgets();
    }

    /** Opens a wave's rewards, with the wave editor behind it (Back returns there). */
    void openWaveRewards(int waveNumber) {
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
        if (from == DetailView.ADD_ARENA) {
            rewardEditor.prefill(participation ? pendingParticipationRewards : pendingArenaRewards);
        } else if (a != null) {
            rewardEditor.prefill(participation ? a.participationRewards() : a.rewards());
        }
        rewardReturnView = from;
        screen.detailView = participation ? DetailView.REWARD_ARENA_PARTICIPATION : DetailView.REWARD_ARENA;
        screen.rebuildWidgets();
    }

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

    private void buildAddArena() {
        arenaForm.buildWidgets(this::add, screen.font(), dx(), dw(), gt(), gh(), null,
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

    private void buildEditArena() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null) return;
        arenaForm.buildWidgets(this::add, screen.font(), dx(), dw(), gt(), gh(), a,
                a.rewards().size(), a.participationRewards().size(),
                (newName, x, y, z, width, length, delay, group) -> {
                    ClientPlayNetworking.send(ArenaActionPayload.editArena(a.name(), newName, x, y, z, width, length, delay));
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

    private void buildRewardEditor(boolean participation) {
        boolean existing = rewardsForExistingArena();
        ArenaDataPayload.ArenaEntry a = screen.arena();
        rewardEditor.buildWidgets(this::add, screen.font(), dx(), dw(), gt(), gh(),
                rewards -> {
                    if (existing && a != null) {
                        ClientPlayNetworking.send(new ArenaSetRewardsPayload(a.name(), 0, participation, rewards));
                    } else if (participation) {
                        pendingParticipationRewards = rewards;
                    } else {
                        pendingArenaRewards = rewards;
                    }
                    screen.detailView = rewardReturnView;
                    screen.rebuildWidgets();
                },
                screen::goBack, // asks first if there are unsaved changes
                screen::rebuildWidgets);
    }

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

    private void buildEditWave() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        ArenaDataPayload.WaveEntry wave = selectedWave();
        if (a == null || wave == null) { screen.detailView = DetailView.OVERVIEW; screen.rebuildWidgets(); return; }

        waveEditor.buildWidgets(this::add, screen.font(), dx(), dw(), gt(), gh(), a, wave, waveEditorActions(a));
    }

    /** What the wave editor's buttons (and its right-click menu) do. */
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
            @Override public void editMob(ArenaDataPayload.MobEntry mob) {
                editingMobOriginal = mob;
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

    private void buildPlayerPicker() {
        playerPicker.buildWidgets(this::add, dx(), dw(), gt(), gh(),
                screen::rebuildWidgets,
                () -> { screen.showPlayerPicker = false; playerPicker.clearSelection(); screen.rebuildWidgets(); },
                () -> {
                    List<String> selected = playerPicker.getSelectedPlayers();
                    ArenaDataPayload.ArenaEntry a = screen.arena();
                    if (!selected.isEmpty() && a != null) {
                        ClientPlayNetworking.send(ArenaActionPayload.startArena(a.name(), selected));
                    }
                    screen.showPlayerPicker = false;
                    screen.rebuildWidgets();
                });
    }

    private void buildMobEditor() {
        if (screen.arena() == null) return;
        mobEditor.buildWidgets(this::add, screen.font(), dx(), dw(), gt(), gh(), screen.selectedWave,
                (mobType, count, size, ridingMob, mainHandItem, offHandItem, armorItems, potionEffects, enchantments) -> {
                    // The mob editor is always opened from the wave editor: the mob goes into its draft, saved with Save Wave
                    ArenaDataPayload.MobEntry mob = new ArenaDataPayload.MobEntry(mobType, count, size,
                            blankToNull(ridingMob), blankToNull(mainHandItem), blankToNull(offHandItem),
                            armorItems == null ? List.of() : armorItems,
                            blankToNull(potionEffects), blankToNull(enchantments));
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
        switch (screen.detailView) {
            case OVERVIEW -> { return false; }
            case ADD_ARENA, EDIT_ARENA -> {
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
        AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
        waveEditorActions(a).editMob(waveEditor.mobs().get(idx));
        return true;
    }

    /** Scrolls the player picker or the open editor's list, if the mouse is over it. */
    boolean mouseScrolled(double mx, double my, double vertical) {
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
