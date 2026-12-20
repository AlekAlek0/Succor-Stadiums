package net.alek.succorstadiums.screen.mobarenagui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.Font;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import org.jspecify.annotations.Nullable;

import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton.Style;
import net.alek.succorstadiums.network.arena.ArenaActionPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.alek.succorstadiums.config.Theme;

/**
 * The pop-up dialogs drawn over the whole Mob Arena GUI: New wave, Delete arena / wave, and
 * Discard changes?
 * <p>
 * While a dialog is open, {@link MobArenaScreen#rebuildWidgets()} adds only the dialog's own buttons
 * and text boxes, so nothing behind it can be clicked.
 */
final class ArenaDialogs {

    /** Which dialog is open; NONE when none is. */
    enum Dialog { NONE, NEW_WAVE, DELETE_ARENA, DELETE_WAVE, DISCARD_CHANGES }

    // Dialog box sizes in GUI pixels (Discard changes? uses the Delete size)
    private static final int NEW_WAVE_W = 220, NEW_WAVE_H = 118;
    private static final int DELETE_W = 250, DELETE_H = 92;

    private final MobArenaScreen screen;

    Dialog dialog = Dialog.NONE;
    /** The wave number the Delete wave? dialog is about. */
    private int pendingDeleteWave = -1;
    /** What "Discard" does in the Discard changes? dialog. */
    private @Nullable Runnable afterDiscard;
    /** The New wave dialog's text boxes; null when it's not open (or should start with fresh values). */
    private @Nullable EditBox newWaveNameBox;
    private @Nullable EditBox newWaveDelayBox;
    /** Red message under the New wave fields, "" for none. */
    private String newWaveError = "";

    ArenaDialogs(MobArenaScreen screen) {
        this.screen = screen;
    }

    /** True while a dialog is open (it then takes every click and key). */
    boolean isOpen() {
        return dialog != Dialog.NONE;
    }

    private Font font() {
        return screen.font();
    }

    // Top-left corner that centers a dialog of the given size in the GUI
    private int dialogX(int w) { return screen.guiLeft() + (screen.guiWidth() - w) / 2; }
    private int dialogY(int h) { return screen.guiTop() + (screen.guiHeight() - h) / 2; }

    // ── Opening and closing ──────────────────────────────────────────────────

    /** Opens the New wave dialog for the selected arena (name and delay filled with defaults). */
    void openNewWave() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null) return;
        newWaveError = "";
        dialog = Dialog.NEW_WAVE;
        newWaveNameBox = null; // fresh fields with default values
        screen.rebuildWidgets();
    }

    /** Asks "Delete arena?" about the selected arena. */
    void openDeleteArena() {
        dialog = Dialog.DELETE_ARENA;
        screen.rebuildWidgets();
    }

    /** Asks "Delete wave?" about one wave of the selected arena. */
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

    /**
     * New wave: name and delay boxes, Create and Cancel. What was typed is copied into the new boxes,
     * because every rebuild replaces them.
     */
    private void buildNewWave() {
        // The arena was deleted while the dialog was open: close it and lay out the screen again
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null) { dialog = Dialog.NONE; screen.rebuildWidgets(); return; }
        int x = dialogX(NEW_WAVE_W), y = dialogY(NEW_WAVE_H);
        int fw = NEW_WAVE_W - 20; // 10 px padding each side

        /* Keep what's typed in the old boxes; on first opening (boxes are null) use the defaults:
           the next wave's number and the arena's usual delay. */
        String oldName = newWaveNameBox != null ? newWaveNameBox.getValue() : "Wave " + (a.waves().size() + 1);
        String oldDelay = newWaveDelayBox != null ? newWaveDelayBox.getValue() : String.valueOf(a.delaySeconds());

        newWaveNameBox = screen.addStyledField(x + 10, y + 42, fw, 16, "Wave name");
        newWaveNameBox.setMaxLength(24);
        newWaveNameBox.setValue(oldName);

        newWaveDelayBox = screen.addStyledField(x + 10, y + 74, fw, 16, "Seconds");
        newWaveDelayBox.setMaxLength(6);
        newWaveDelayBox.setValue(oldDelay);

        screen.setFocused(newWaveNameBox); // start typing the name straight away

        // Buttons line up from the right edge: Create, a 4 px gap, then Cancel to its left
        int by = y + NEW_WAVE_H - 24;
        screen.add(FlatButton.of(x + NEW_WAVE_W - 10 - 60, by, 60, MobArenaScreen.BTN_H, "Create", Icon.CHECK, Style.PRIMARY,
                this::submitNewWave));
        screen.add(FlatButton.of(x + NEW_WAVE_W - 10 - 60 - 4 - 56, by, 56, MobArenaScreen.BTN_H, "Cancel", null, Style.NORMAL,
                this::close));
    }

    /**
     * Create (or Enter) in the New wave dialog: checks the delay, then asks the server to add the
     * wave. A bad delay shows a red message and keeps the dialog open.
     */
    private void submitNewWave() {
        ArenaDataPayload.ArenaEntry a = screen.arena();
        if (a == null || newWaveNameBox == null || newWaveDelayBox == null) return;
        String name = newWaveNameBox.getValue().trim();
        String delayText = newWaveDelayBox.getValue().trim();
        int delay = -1; // -1 = use the arena's default delay
        // An empty box keeps -1; anything typed must be a whole number, 0 or more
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
        // The server adds the wave and sends back the updated arena list, which redraws the GUI
        ClientPlayNetworking.send(ArenaActionPayload.addWaveFull(a.name(), name, delay));
        close();
    }

    /** Delete arena? / Delete wave?: the red Delete button and Cancel. */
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
                // Nothing is selected now: the deleted arena's row is about to disappear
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
        // Sized to fit their labels ("Keep editing" is longer than the Delete dialog's "Cancel")
        int discardW = FlatButton.fitWidth(font(), "Discard", Icon.TRASH);
        int keepW = FlatButton.fitWidth(font(), "Keep editing", null);
        screen.add(FlatButton.of(x + DELETE_W - 10 - discardW, by, discardW, MobArenaScreen.BTN_H, "Discard", Icon.TRASH, Style.DANGER,
                this::confirmDiscard));
        screen.add(FlatButton.of(x + DELETE_W - 10 - discardW - 4 - keepW, by, keepW, MobArenaScreen.BTN_H, "Keep editing", null,
                Style.NORMAL, this::close));
    }

    /** The Discard button of the Discard changes? dialog (also Enter). */
    private void confirmDiscard() {
        // Take the action out and clear the dialog before running it, since it may open something new
        Runnable leave = afterDiscard;
        afterDiscard = null;
        dialog = Dialog.NONE;
        screen.setFocused(null);
        if (leave != null) leave.run();
        else screen.editors.leave(); // no special action: just leave the editor
    }

    // ── Keys ─────────────────────────────────────────────────────────────────

    /**
     * Enter on a dialog: confirms Delete / Discard (like clicking the red button) and creates the
     * new wave. Returns true when the key was used up.
     * <p>
     * Escape isn't handled here: MobArenaScreen sends it to goBack(), which closes the dialog.
     *
     * @param freshEnter Enter was just pressed, not repeating from being held down
     */
    boolean keyPressed(KeyEvent event, boolean freshEnter) {
        /* Only a fresh press confirms: the Enter that picked "Delete arena…" in a right-click menu
           may still be held down, and its repeats would otherwise delete straight away. */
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

    /**
     * Draws the open dialog: dims the GUI behind it, then the box, title and message. Its buttons and
     * text boxes are widgets, drawn by the screen afterwards.
     */
    void render(GuiGraphicsExtractor g, Theme t) {
        Font font = font();
        // The whole GUI's area, which gets dimmed behind the dialog
        int gl = screen.guiLeft(), gt = screen.guiTop(), gw = screen.guiWidth(), gh = screen.guiHeight();

        // Before the arena check: the New Arena form's reward editor has no arena yet
        if (dialog == Dialog.DISCARD_CHANGES) {
            int x = dialogX(DELETE_W), y = dialogY(DELETE_H);
            ArenaUi.dialog(g, font, t, gl, gt, gw, gh, x, y, DELETE_W, DELETE_H, "Discard changes?");
            // textWithWordWrap breaks the message onto new lines to fit the box width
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
            // Find the wave by its number, and add up its mobs' counts for the message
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
