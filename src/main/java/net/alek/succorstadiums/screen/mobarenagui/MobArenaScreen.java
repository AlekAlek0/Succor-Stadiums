package net.alek.succorstadiums.screen.mobarenagui;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.Font;
import net.minecraft.ChatFormatting;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import org.jspecify.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;

import net.alek.succorstadiums.client.render.arena.ArenaRadiusRenderer;
import net.alek.succorstadiums.screen.mobarenagui.ui.ThemedField;
import net.alek.succorstadiums.network.arena.ArenaActionPayload;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.alek.succorstadiums.client.ModKeyBindings;
import net.alek.succorstadiums.config.Theme;

/**
 * The Mob Arena manager: a sidebar listing every arena, and a detail panel for the selected one.
 * <p>
 * This class is the hub. It holds the state every part shares (the arena list, which arena is
 * selected, what the detail panel shows) and hands each event to the part it belongs to:
 * <ul>
 *   <li>{@link ArenaSidebar}: the arena list on the left</li>
 *   <li>{@link ArenaOverview}: the selected arena's header and its Waves / Rewards / Participation tabs</li>
 *   <li>{@link ArenaEditors}: the editors shown in the detail panel instead of the overview</li>
 *   <li>{@link ArenaDialogs}: pop-ups such as Delete arena? and Discard changes?</li>
 *   <li>{@link ArenaContextMenus}: the right-click menus</li>
 * </ul>
 * How Minecraft screens work, in short: {@link #rebuildWidgets()} creates the clickable widgets
 * (buttons, text boxes) for the current state, and {@link #extractRenderState} runs every frame to
 * draw everything else. Whenever the state changes we rebuild the widgets.
 */
public class MobArenaScreen extends Screen {

    // ── Layout constants (GUI pixels) ────────────────────────────────────────

    static final int PAD = 8;     // gap between a panel's edge and its contents
    static final int BTN_H = 16;  // height of a normal button

    // ── The parts of the GUI ─────────────────────────────────────────────────

    /*
     * Each part gets "this" so it can reach the shared state and helpers below. The fields have no
     * public / private keyword, so only classes in this package (folder) can use them.
     */

    final ArenaSidebar sidebar = new ArenaSidebar(this);
    final ArenaOverview overview = new ArenaOverview(this);
    final ArenaEditors editors = new ArenaEditors(this);
    final ArenaDialogs dialogs = new ArenaDialogs(this);
    final ArenaContextMenus menus = new ArenaContextMenus(this);

    // ── Shared state ─────────────────────────────────────────────────────────

    /** The arenas as the server last sent them (see receiveData). */
    List<ArenaDataPayload.ArenaEntry> arenas = new ArrayList<>();
    int selectedArena = -1;
    /** Remembered by name too, so the selection follows the arena when the list order changes. */
    @Nullable String selectedArenaName = null;
    /** Wave number open in the wave editor. */
    int selectedWave = -1;

    /** What the detail panel (right of the sidebar) shows. */
    enum DetailView { OVERVIEW, ADD_ARENA, ADD_MOB, EDIT_ARENA, EDIT_WAVE, REWARD_ARENA, REWARD_ARENA_PARTICIPATION, REWARD_WAVE }
    DetailView detailView = DetailView.OVERVIEW;

    /** The Start Arena player picker, shown over whatever detailView says. */
    boolean showPlayerPicker = false;

    /**
     * True while Enter is held down. A held key repeats, so without this, holding Enter on
     * "Delete arena…" in a right-click menu would open the dialog and then confirm it too.
     */
    private boolean enterHeld = false;

    /** Counts ticks up to 20 (1 second) between arena list refreshes, see tick(). */
    private int tickCounter = 0;

    /** Text boxes drawn with our own field background: the EditBox draws only the text. */
    record StyledField(EditBox box, int x, int y, int w, int h) {}
    /** This build's styled text boxes, whose backgrounds renderStyledFields() draws. */
    final List<StyledField> styledFields = new ArrayList<>();

    /**
     * Made when the server sends OpenMobArenaPayload (see SuccorStadiumsClient). The title isn't
     * drawn; it's what the narrator (screen reader) announces.
     */
    public MobArenaScreen(Component title) {
        super(title);
    }

    // ── Helpers for the parts ────────────────────────────────────────────────

    /*
     * A few of Screen's members are "protected": only Screen and its subclasses may use them.
     * The parts aren't subclasses, so they go through these.
     */

    /** The game's text font, for measuring and drawing text. */
    Font font() {
        return font;
    }

    /** The GUI's colors. */
    Theme theme() {
        return ArenaUi.theme();
    }

    /**
     * Adds a button or text box to the screen (clickable and drawn every frame until the next rebuild).
     */
    <T extends AbstractWidget> void add(T widget) {
        addRenderableWidget(widget);
    }

    /** Adds an EditBox that we draw a themed background for, instead of vanilla's black box. */
    EditBox addStyledField(int x, int y, int w, String hint) {
        int h = BTN_H; // the painted frame is as tall as a normal button
        // The real box sits 4 px in from the painted frame's left edge, with the text centered up and down
        EditBox box = new EditBox(font, x + 4, y + (h - 8) / 2, w - 8, h - (h - 8) / 2, Component.literal(hint));
        box.setBordered(false); // no vanilla black box; renderStyledFields paints ours
        box.setHint(Component.literal(hint).withStyle(ChatFormatting.DARK_GRAY));
        box.setTextColor(theme().text.getRGB());
        addStyledField(box, x, y, w, h);
        return box;
    }

    /** Adds an existing EditBox with a themed background drawn at x, y, w, h. */
    void addStyledField(EditBox box, int x, int y, int w, int h) {
        styledFields.add(new StyledField(box, x, y, w, h));
        addRenderableWidget(box);
    }

    // ── Lifecycle ────────────────────────────────────────────────────────────

    /**
     * Minecraft calls this the first time the screen is shown. Asks the server for the arena list and
     * lays out the widgets. Resizing the window calls only {@link #rebuildWidgets()}, not this.
     */
    @Override
    protected void init() {
        enterHeld = false; // an Enter released while the screen was closed never reached keyReleased
        // Ask for fresh data; until it arrives (receiveData) the GUI shows whatever it last had
        ClientPlayNetworking.send(ArenaActionPayload.requestData());
        rebuildWidgets();
    }

    /** Called 20 times a second (once per game tick) while the screen is open. */
    @Override
    public void tick() {
        super.tick();
        /*
         * Refresh once a second while the overview is showing, so the live progress bar moves.
         * Editors aren't refreshed: a rebuild there would overwrite what you're typing.
         */
        if (detailView != DetailView.OVERVIEW) return;
        // ++ before the variable adds 1 first, then compares: every 20th tick asks again
        if (++tickCounter >= 20) {
            tickCounter = 0;
            ClientPlayNetworking.send(ArenaActionPayload.requestData());
        }
    }

    /** The server sent a new mob preset list: redraw the mob editor so its Loadout presets section shows it. */
    public void presetsChanged() {
        if (detailView == DetailView.ADD_MOB && !dialogs.isOpen()) rebuildWidgets();
    }

    /** The server sent the arena list (on opening, once a second, and after every change). */
    public void receiveData(ArenaDataPayload payload) {
        this.arenas = new ArrayList<>(payload.arenas()); // a copy we're allowed to change
        ArenaRadiusRenderer.onArenaData(payload); // keeps any "Show Area" outlines in the world up to date

        // Find the selected arena again by name (its index may have changed)
        selectedArena = -1;
        if (selectedArenaName != null) {
            for (int i = 0; i < arenas.size(); i++) {
                if (arenas.get(i).name().equals(selectedArenaName)) { selectedArena = i; break; }
            }
            // (Not in the New Arena form: there, the arena it names doesn't exist yet on purpose)
            if (selectedArena < 0 && detailView != DetailView.ADD_ARENA) {
                // The arena was deleted (or renamed by someone else): go back to the empty overview
                selectedArenaName = null;
                detailView = DetailView.OVERVIEW;
                showPlayerPicker = false;
                dialogs.dismiss();
                menus.dismiss(); // its actions were for the arena that's gone
            }
        }
        if (selectedArena >= 0) overview.clampScroll(arenas.get(selectedArena)); // it may have fewer waves now

        // Don't rebuild under the user's hands: it would reset the New Wave fields or cancel a drag
        if (dialogs.dialog == ArenaDialogs.Dialog.NEW_WAVE) return;
        if (overview.dragWave >= 0) return;
        rebuildWidgets();
    }

    /** The selected arena, or null when none is. */
    ArenaDataPayload.@Nullable ArenaEntry arena() {
        return selectedArena >= 0 && selectedArena < arenas.size() ? arenas.get(selectedArena) : null;
    }

    /** The arena with this name, or null if there's none. */
    ArenaDataPayload.@Nullable ArenaEntry arenaNamed(String name) {
        for (ArenaDataPayload.ArenaEntry a : arenas) if (a.name().equals(name)) return a;
        return null;
    }

    /** Selects the arena at index idx and shows its overview from the top. */
    private void selectArena(int idx) {
        // The name is kept too, so the selection can be found again after the list refreshes
        selectedArena = idx;
        selectedArenaName = arenas.get(idx).name();
        selectedWave = -1;
        overview.waveScroll = 0;
        detailView = DetailView.OVERVIEW;
        showPlayerPicker = false;
        rebuildWidgets();
    }

    /** Selects an arena by name (if it still exists). Returns false if it's gone. */
    boolean selectArenaNamed(String name) {
        for (int i = 0; i < arenas.size(); i++) {
            if (arenas.get(i).name().equals(name)) {
                // Only reselect (and rebuild) if this arena's overview isn't already what's showing
                if (i != selectedArena || detailView != DetailView.OVERVIEW || showPlayerPicker) selectArena(i);
                return true;
            }
        }
        return false;
    }

    // ── Layout ───────────────────────────────────────────────────────────────

    /*
     * Worked out from the window size each time, so the GUI fits small windows and big GUI scales.
     * width and height are the window's size in GUI pixels, kept up to date by Screen. The GUI is
     * centered, at most 900 × 560, with the sidebar on the left and the detail panel on the right.
     */

    int guiWidth()  { return Math.min(width - 20, 900); }
    int guiHeight() { return Math.min(height - 20, 560); }
    int guiLeft()   { return (width - guiWidth()) / 2; }
    int guiTop()    { return (height - guiHeight()) / 2; }
    int sidebarW()  { return Math.clamp(guiWidth() / 4, 120, 170); }
    int sidebarX()  { return guiLeft(); }
    int detailX()   { return guiLeft() + sidebarW() + 1; }
    int detailW()   { return guiWidth() - sidebarW() - 1; }
    int footerY()   { return guiTop() + guiHeight() - 14; }

    // ── Navigation ───────────────────────────────────────────────────────────

    /**
     * Steps back one level, like a Back button: closes a dialog, the player picker or the current
     * editor. Returns false when already on the overview (so Escape then closes the whole screen).
     * Every Back, Cancel and Escape comes through here, so this is the one place that asks
     * "Discard changes?" before an editor with unsaved changes is left.
     */
    boolean goBack() {
        if (dialogs.isOpen()) { dialogs.close(); return true; } // Escape on the dialog = Keep editing
        if (editors.hasUnsavedChanges()) {
            confirmLeave(editors::leave);
            return true;
        }
        return editors.leave(); // false when there was nothing to leave (already on the overview)
    }

    /**
     * Runs an action that leaves the editor on screen (like picking another arena in the sidebar),
     * but if the editor has unsaved changes, asks "Discard changes?" first and only runs it on Discard.
     */
    void confirmLeave(Runnable leave) {
        if (editors.hasUnsavedChanges()) dialogs.openDiscard(leave);
        else leave.run();
    }

    // ── Widgets ──────────────────────────────────────────────────────────────

    /**
     * Throws away every widget and makes them again for the current state: a dialog's buttons only,
     * or the sidebar's plus the overview's or the open editor's.
     */
    @Override
    protected void rebuildWidgets() {
        // Rebuilding makes new text boxes; remember which box had focus so typing isn't interrupted.
        // The sidebar's search box is an EditBox that is reused, so it's remembered by identity;
        // the editors' ThemedFields are new objects every time, so they're remembered by key.
        EditBox focusedBox = getFocused() instanceof EditBox b && b.isFocused() ? b : null;
        String focusedKey = focusedBox instanceof ThemedField f ? f.key : null;

        // Remove every widget from the screen (and our list of painted text box frames)
        clearWidgets();
        styledFields.clear();

        // A dialog takes over: only its own buttons are clickable while it's open
        if (dialogs.build()) return;

        // The sidebar is always there; the detail panel shows an editor or the overview
        sidebar.build();
        if (showPlayerPicker || detailView != DetailView.OVERVIEW) editors.build();
        else overview.build();

        // Give focus back to the same box (or the new box with the same key), so the cursor stays where you were typing
        if (focusedBox != null) {
            for (var child : children()) {
                boolean same = focusedBox instanceof ThemedField
                        ? child instanceof ThemedField f && f.key.equals(focusedKey)
                        : child == focusedBox;
                if (same) { setFocused(child); break; }
            }
        }
    }

    // ── Drawing ──────────────────────────────────────────────────────────────

    /**
     * Draws one frame, back to front: the frame, the sidebar, the overview or editor, a dialog, the
     * widgets, then whatever must be on top (a dragged wave, suggestion lists, tooltips, the menu).
     * mx and my are the mouse position.
     */
    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics) {
        /*
         * While a right-click menu is open, everything under it acts as if the mouse were away:
         * no hover highlights or tooltips peeking out from behind the menu.
         */
        int mx = graphics.mouseX();
        int my = graphics.mouseY();
        int menuMx = mx, menuMy = my;
        if (menus.isOpen()) { mx = -10000; my = -10000; }
        ArenaUi.beginFrame(); // forget last frame's shortened text (see the tooltip at the end)

        Theme t = theme();
        int gl = guiLeft(), gt = guiTop(), gw = guiWidth(), gh = guiHeight();

        // Frame: sidebar, divider, detail panel
        graphics.fill(gl, gt, gl + gw, gt + gh, t.bg.getRGB());
        graphics.fill(sidebarX(), gt, sidebarX() + sidebarW(), gt + gh, t.sidebar.getRGB());
        graphics.fill(sidebarX() + sidebarW(), gt, sidebarX() + sidebarW() + 1, gt + gh, t.border.getRGB());
        graphics.fill(detailX(), gt, detailX() + detailW(), gt + gh, t.panel.getRGB());

        // Worked out again while drawing: which wave row is hovered, and any tooltip the overview wants
        overview.hoveredWave = -1;
        String chipTooltip = null;

        sidebar.render(graphics, t, mx, my);

        if (showPlayerPicker || detailView != DetailView.OVERVIEW) editors.render(graphics, t, mx, my);
        else chipTooltip = overview.render(graphics, t, mx, my);

        if (dialogs.isOpen()) {
            ArenaUi.clearCuts(); // the dialog covers the panel: text under it shouldn't show tooltips
            dialogs.render(graphics, t);
        }
        renderStyledFields(graphics, t);

        // Draws the widgets. While a right-click menu covers them, they ignore the mouse like everything else under it
        if (menus.isOpen()) graphics.extractWithoutMouse(() -> super.extractRenderState(graphics));
        else super.extractRenderState(graphics);

        // Drawn last so they sit on top of the widgets
        overview.renderDraggedWave(graphics, t, mx, my);
        editors.renderDropdowns(graphics);
        if (chipTooltip != null && !dialogs.isOpen() && overview.dragWave < 0) {
            // One tooltip line per "\n" (the "+N" tooltip lists one hidden mob per line)
            List<Component> lines = new ArrayList<>();
            for (String line : chipTooltip.split("\n")) lines.add(Component.literal(line));
            graphics.setComponentTooltipForNextFrame(font, lines, mx, my);
        } else if (overview.dragWave < 0 && !sidebar.dragging && !overWidget(mx, my)) {
            // Hovering text that was shortened with "…" shows all of it (buttons and text boxes have their own)
            String full = ArenaUi.cutAt(mx, my);
            if (full != null) graphics.setTooltipForNextFrame(font, Component.literal(full), mx, my);
        }

        graphics.outline(gl, gt, gw, gh, t.border.getRGB()); // the GUI's outer border, over everything inside it

        // The menu gets the real mouse position (saved above), so its own rows can still light up
        menus.render(graphics, menuMx, menuMy);
    }

    /** True if the mouse is over a visible button or text box (they show their own tooltips). */
    private boolean overWidget(int mx, int my) {
        for (var child : children()) {
            if (child instanceof AbstractWidget w && w.isMouseOver(mx, my)) return true;
        }
        return false;
    }

    /** Draws the background box of each styled text box (accent border when focused). */
    private void renderStyledFields(GuiGraphicsExtractor g, Theme t) {
        for (StyledField f : styledFields) {
            boolean focused = f.box().isFocused();
            ArenaUi.box(g, f.x(), f.y(), f.w(), f.h(), ArenaUi.field(t), focused ? t.accent.getRGB() : t.border.getRGB());
            // The search box gets a magnifying glass in the room left of its text
            if (f.box() == sidebar.searchBox) Icon.SEARCH.draw(g, f.x() + 4, f.y() + 4, t.subtext.getRGB());
        }
    }

    // ── Keys ─────────────────────────────────────────────────────────────────

    /*
     * Input methods return true when they used the event ("handled"), which stops it there. Each
     * one offers the event to the parts in order, top layer first, and passes it to super (vanilla:
     * widgets, Tab focus, Escape) when none of them wanted it.
     */

    /** A key was let go. Only Enter matters here (see enterHeld). */
    @Override
    public boolean keyReleased(@NonNull KeyEvent event) {
        if (event.isConfirmation()) enterHeld = false;
        return super.keyReleased(event);
    }

    /** A key was pressed: the open menu first, then Escape, dialogs, search Tab, the GUI key, overview and editors. */
    @Override
    public boolean keyPressed(@NonNull KeyEvent event) {
        // A fresh Enter press, not a repeat from holding it down (see enterHeld)
        boolean freshEnter = event.isConfirmation() && !enterHeld;
        if (event.isConfirmation()) enterHeld = true;

        if (menus.keyPressed(event)) return true;

        // While typing in a box, letters must go into the box instead of triggering shortcuts
        boolean typing = getFocused() instanceof EditBox box && box.isFocused();
        EditBox search = sidebar.searchBox;

        if (event.isEscape()) {
            // A focused search box gives up focus first, then Escape steps back one level
            if (typing && getFocused() == search) { setFocused(null); return true; }
            if (goBack()) return true;
            return super.keyPressed(event); // nothing to go back from: vanilla closes the screen
        }

        if (dialogs.keyPressed(event, freshEnter)) return true;

        /*
         * Tab in the sidebar search completes an arena or group name (the gray ghost text);
         * with nothing to complete it falls through and moves focus as usual.
         */
        if (typing && search != null && getFocused() == search && event.key() == InputConstants.KEY_TAB && !event.hasShiftDown()) {
            String done = sidebar.searchCompletion(search.getValue());
            if (done != null) { search.setValue(done); return true; }
        }

        // The key that opens the GUI also closes it
        if (!typing && ModKeyBindings.OPEN_MOB_ARENA_GUI.matches(event)) {
            onClose();
            return true;
        }

        // Overview shortcuts (Ctrl+C on a wave, arrows, ...) only when not typing; editors check that themselves
        if (!typing && overview.keyPressed(event)) return true;
        if (editors.keyPressed(event)) return true;
        return super.keyPressed(event);
    }

    // ── Mouse ────────────────────────────────────────────────────────────────

    /**
     * A mouse button went down: the open menu first, then suggestion lists, widgets, and last the
     * rows the parts draw themselves (sidebar, waves, mob cards).
     */
    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();

        if (menus.mouseClicked(event)) return true;
        if (editors.dropdownClicked(event)) return true;

        // Clicking the padding around a themed text field focuses it too
        for (StyledField f : styledFields) {
            if (mx >= f.x() && mx < f.x() + f.w() && my >= f.y() && my < f.y() + f.h() && !f.box().isMouseOver(mx, my)) {
                setFocused(f.box());
                return true;
            }
        }

        if (super.mouseClicked(event, doubleClick)) return true; // buttons and text boxes
        // The rows below are left-click only, and covered while a dialog is open
        if (dialogs.isOpen() || !event.isLeftMouse()) return false;

        // Nothing took the click: let go of the search box so keyboard shortcuts work again
        if (getFocused() == sidebar.searchBox) setFocused(null);

        // || stops at the first part that says it used the click
        return sidebar.mousePressed(mx, my)
                || overview.mousePressed(mx, my)
                || editors.mousePressed(mx, my);
    }

    /** The mouse moved with a button held: moves a dragged wave or sidebar row. */
    @Override
    public boolean mouseDragged(@NonNull MouseButtonEvent event, double dx, double dy) {
        if (overview.mouseDragged(event.y())) return true;
        if (sidebar.mouseDragged(event.y())) return true;
        return super.mouseDragged(event, dx, dy);
    }

    /** The button was let go: drops a drag, or finishes a sidebar click. */
    @Override
    public boolean mouseReleased(@NonNull MouseButtonEvent event) {
        if (sidebar.mouseReleased()) return true;
        if (overview.mouseReleased()) return true;
        return super.mouseReleased(event);
    }

    /** The wheel turned (vertical: positive = up): scrolls whichever list is under the mouse. */
    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        // Scrolling would move the rows out from under an open menu, so it closes the menu instead
        if (menus.isOpen()) { menus.close(); return true; }
        if (dialogs.isOpen()) return true; // nothing behind a dialog scrolls

        // Each part checks whether the mouse is over its own list: the open editor, the sidebar, the overview's waves
        if (editors.mouseScrolled(mx, my, vertical)) return true;
        if (sidebar.mouseScrolled(mx, my, vertical)) return true;
        if (overview.mouseScrolled(mx, vertical)) return true;
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    /** False: in singleplayer the game keeps running while the GUI is open, so a running arena carries on. */
    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
