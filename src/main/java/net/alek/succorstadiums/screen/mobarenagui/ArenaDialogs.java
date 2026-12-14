package net.alek.succorstadiums.screen.mobarenagui;

import net.alek.succorstadiums.config.Theme;
import net.alek.succorstadiums.network.arena.ArenaActionPayload;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton.Style;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The pop-up dialogs drawn over the whole Mob Arena GUI: New wave, Delete arena / wave, and
 * Discard changes?
 * <p>
 * While a dialog is open, {@link MobArenaScreen#rebuildWidgets()} adds only the dialog's own buttons
 * and text boxes, so nothing behind it can be clicked.
 */
final class ArenaDialogs {

    enum Dialog { NONE, NEW_WAVE, DELETE_ARENA, DELETE_WAVE, DISCARD_CHANGES }

    private static final int NEW_WAVE_W = 220, NEW_WAVE_H = 118;
    private static final int DELETE_W = 250, DELETE_H = 92;

    private final MobArenaScreen screen;

    Dialog dialog = Dialog.NONE;
    private int pendingDeleteWave = -1;
    private @Nullable Runnable afterDiscard; // what "Discard" does in the Discard changes? dialog
    private @Nullable EditBox newWaveNameBox;
    private @Nullable EditBox newWaveDelayBox;
    private String newWaveError = "";

    ArenaDialogs(MobArenaScreen screen) {
        this.screen = screen;
    }

    boolean isOpen() {
        return dialog != Dialog.NONE;
    }

    private Font font() {
        return screen.font();
    }

    private int dialogX(int w) { return screen.guiLeft() + (screen.guiWidth() - w) / 2; }
    private int dialogY(int h) { return screen.guiTop() + (screen.guiHeight() - h) / 2; }

    // ── Opening and closing ──────────────────────────────────────────────────

    void openNewWave() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null) return;
        newWaveError = "";
        dialog = Dialog.NEW_WAVE;
        newWaveNameBox = null; // fresh fields with default values
        screen.rebuildWidgets();
    }

    void openDeleteArena() {
        dialog = Dialog.DELETE_ARENA;
        screen.rebuildWidgets();
    }

    void openDeleteWave(int waveNumber) {
        pendingDeleteWave = waveNumber;
        dialog = Dialog.DELETE_WAVE;
        screen.rebuildWidgets();
    }

    /** "Discard changes?": {@code leave} runs if Discard is picked. */
    void openDiscard(Runnable leave) {
        afterDiscard = leave;
        dialog = Dialog.DISCARD_CHANGES;
        screen.setFocused(null);
        screen.rebuildWidgets();
    }

    /** Closes whatever dialog is open (Cancel, Keep editing, Escape). */
    void close() {
        dialog = Dialog.NONE;
        pendingDeleteWave = -1;
        afterDiscard = null;
        newWaveNameBox = null;
        newWaveDelayBox = null;
        newWaveError = "";
        screen.setFocused(null);
        screen.rebuildWidgets();
    }

    /**
     * Closes the dialog without rebuilding. Used when the data the dialog was about is gone
     * (the arena was deleted), and the screen is about to rebuild anyway.
     */
    void dismiss() {
        dialog = Dialog.NONE;
    }

    // ── Widgets ──────────────────────────────────────────────────────────────

    /** Adds the open dialog's buttons and text boxes. Returns false when no dialog is open. */
    boolean build() {
        switch (dialog) {
            case NEW_WAVE -> buildNewWave();
            case DELETE_ARENA, DELETE_WAVE -> buildDelete();
            case DISCARD_CHANGES -> buildDiscard();
            case NONE -> { return false; }
        }
        return true;
    }

    private void buildNewWave() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null) { dialog = Dialog.NONE; screen.rebuildWidgets(); return; }
        int x = dialogX(NEW_WAVE_W), y = dialogY(NEW_WAVE_H);
        int fw = NEW_WAVE_W - 20;

        String oldName = newWaveNameBox != null ? newWaveNameBox.getValue() : "Wave " + (a.waves().size() + 1);
        String oldDelay = newWaveDelayBox != null ? newWaveDelayBox.getValue() : String.valueOf(a.delaySeconds());

        newWaveNameBox = screen.addStyledField(x + 10, y + 42, fw, 16, "Wave name");
        newWaveNameBox.setMaxLength(24);
        newWaveNameBox.setValue(oldName);

        newWaveDelayBox = screen.addStyledField(x + 10, y + 74, fw, 16, "Seconds");
        newWaveDelayBox.setMaxLength(6);
        newWaveDelayBox.setValue(oldDelay);

        screen.setFocused(newWaveNameBox);

        int by = y + NEW_WAVE_H - 24;
        screen.add(FlatButton.of(x + NEW_WAVE_W - 10 - 60, by, 60, MobArenaScreen.BTN_H, "Create", Icon.CHECK, Style.PRIMARY,
                this::submitNewWave));
        screen.add(FlatButton.of(x + NEW_WAVE_W - 10 - 60 - 4 - 56, by, 56, MobArenaScreen.BTN_H, "Cancel", null, Style.NORMAL,
                this::close));
    }

    private void submitNewWave() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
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
        close();
    }

    private void buildDelete() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null) { dialog = Dialog.NONE; screen.rebuildWidgets(); return; }
        int x = dialogX(DELETE_W), y = dialogY(DELETE_H);
        int by = y + DELETE_H - 24;

        screen.add(FlatButton.of(x + DELETE_W - 10 - 60, by, 60, MobArenaScreen.BTN_H, "Delete", Icon.TRASH, Style.DANGER,
                this::confirmDelete));
        screen.add(FlatButton.of(x + DELETE_W - 10 - 60 - 4 - 56, by, 56, MobArenaScreen.BTN_H, "Cancel", null, Style.NORMAL,
                this::close));
    }

    /** The Delete button of the Delete arena / Delete wave dialog (also Enter). */
    private void confirmDelete() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a != null) {
            if (dialog == Dialog.DELETE_WAVE) {
                ClientPlayNetworking.send(ArenaActionPayload.removeWave(a.name(), pendingDeleteWave));
            } else {
                ClientPlayNetworking.send(ArenaActionPayload.removeArena(a.name()));
                screen.selectedArena = -1;
                screen.selectedArenaName = null;
            }
        }
        close();
    }

    /** "Discard changes?": shown by goBack() when the editor being left has unsaved changes. */
    private void buildDiscard() {
        int x = dialogX(DELETE_W), y = dialogY(DELETE_H);
        int by = y + DELETE_H - 24;
        int discardW = FlatButton.fitWidth(font(), "Discard", Icon.TRASH);
        int keepW = FlatButton.fitWidth(font(), "Keep editing", null);
        screen.add(FlatButton.of(x + DELETE_W - 10 - discardW, by, discardW, MobArenaScreen.BTN_H, "Discard", Icon.TRASH, Style.DANGER,
                this::confirmDiscard));
        screen.add(FlatButton.of(x + DELETE_W - 10 - discardW - 4 - keepW, by, keepW, MobArenaScreen.BTN_H, "Keep editing", null,
                Style.NORMAL, this::close));
    }

    /** The Discard button of the Discard changes? dialog (also Enter). */
    private void confirmDiscard() {
        Runnable leave = afterDiscard;
        afterDiscard = null;
        dialog = Dialog.NONE;
        screen.setFocused(null);
        if (leave != null) leave.run();
        else screen.editors.leave();
    }

    // ── Keys ─────────────────────────────────────────────────────────────────

    /**
     * Enter on a dialog: confirms Delete / Discard (like clicking the red button) and creates the
     * new wave. Returns true when the key was used up.
     *
     * @param freshEnter Enter was just pressed, not repeating from being held down
     */
    boolean keyPressed(KeyEvent event, boolean freshEnter) {
        if (dialog == Dialog.DELETE_ARENA || dialog == Dialog.DELETE_WAVE) {
            if (freshEnter) { confirmDelete(); return true; }
        } else if (dialog == Dialog.DISCARD_CHANGES) {
            if (freshEnter) { confirmDiscard(); return true; }
        }
        if (dialog != Dialog.NONE && dialog != Dialog.NEW_WAVE && event.isConfirmation()) return true; // held Enter: ignore

        if (dialog == Dialog.NEW_WAVE && event.isConfirmation()) {
            submitNewWave();
            return true;
        }
        return false;
    }

    // ── Drawing ──────────────────────────────────────────────────────────────

    void render(GuiGraphicsExtractor g, Theme t) {
        Font font = font();
        int gl = screen.guiLeft(), gt = screen.guiTop(), gw = screen.guiWidth(), gh = screen.guiHeight();

        // Before the arena check: the New Arena form's reward editor has no arena yet
        if (dialog == Dialog.DISCARD_CHANGES) {
            int x = dialogX(DELETE_W), y = dialogY(DELETE_H);
            ArenaUi.dialog(g, font, t, gl, gt, gw, gh, x, y, DELETE_W, DELETE_H, "Discard changes?");
            g.textWithWordWrap(font, Component.literal("You have unsaved changes. Leave and lose them?"),
                    x + 10, y + 32, DELETE_W - 20, t.text.getRGB(), false);
            enterHint(g, t, x, y);
            return;
        }

        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null) return;

        if (dialog == Dialog.NEW_WAVE) {
            int x = dialogX(NEW_WAVE_W), y = dialogY(NEW_WAVE_H);
            ArenaUi.dialog(g, font, t, gl, gt, gw, gh, x, y, NEW_WAVE_W, NEW_WAVE_H,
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
            message = "\"" + (wave == null ? "Wave " + pendingDeleteWave : ArenaOverview.waveLabel(wave)) + "\" and its "
                    + ArenaUi.plural(mobs, "mob") + " will be removed. This can't be undone.";
        } else {
            title = "Delete arena?";
            message = "\"" + a.name() + "\" and its " + ArenaUi.plural(a.waves().size(), "wave")
                    + " will be deleted. This can't be undone.";
        }
        ArenaUi.dialog(g, font, t, gl, gt, gw, gh, x, y, DELETE_W, DELETE_H, title);
        g.textWithWordWrap(font, Component.literal(message), x + 10, y + 32, DELETE_W - 20, t.text.getRGB(), false);
        enterHint(g, t, x, y);
    }

    /** Gray "Enter confirms" left of a Delete / Discard dialog's buttons (see keyPressed). */
    private void enterHint(GuiGraphicsExtractor g, Theme t, int x, int y) {
        g.text(font(), "Enter confirms", x + 10, y + DELETE_H - 24 + 4, t.subtext.getRGB(), false);
    }
}
