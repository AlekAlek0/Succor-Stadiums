package net.alek.succorstadiums.screen.mobarenagui;

import net.alek.succorstadiums.client.ModKeyBindings;
import net.alek.succorstadiums.client.render.arena.ArenaRadiusRenderer;
import net.alek.succorstadiums.config.Theme;
import net.alek.succorstadiums.network.arena.ArenaActionPayload;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.alek.succorstadiums.screen.mobarenagui.ui.ThemedField;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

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

    static final int PAD = 8;
    static final int BTN_H = 16;

    // ── The parts of the GUI ─────────────────────────────────────────────────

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

    private int tickCounter = 0;

    /** Text boxes drawn with our own field background: the EditBox draws only the text. */
    record StyledField(EditBox box, int x, int y, int w, int h) {}
    final List<StyledField> styledFields = new ArrayList<>();

    public MobArenaScreen(Component title) {
        super(title);
    }

    // ── Helpers for the parts ────────────────────────────────────────────────

    /*
     * A few of Screen's members are "protected": only Screen and its subclasses may use them.
     * The parts aren't subclasses, so they go through these.
     */

    Font font() {
        return font;
    }

    Theme theme() {
        return ArenaUi.theme();
    }

    /** Adds a button or text box to the screen (clickable and drawn every frame until the next rebuild). */
    <T extends AbstractWidget> T add(T widget) {
        return addRenderableWidget(widget);
    }

    /** Adds an EditBox that we draw a themed background for, instead of vanilla's black box. */
    EditBox addStyledField(int x, int y, int w, int h, String hint) {
        EditBox box = new EditBox(font, x + 4, y + (h - 8) / 2, w - 8, h - (h - 8) / 2, Component.literal(hint));
        box.setBordered(false);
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

    @Override
    protected void init() {
        enterHeld = false; // an Enter released while the screen was closed never reached keyReleased
        ClientPlayNetworking.send(ArenaActionPayload.requestData());
        rebuildWidgets();
    }

    @Override
    public void tick() {
        super.tick();
        /*
         * Refresh once a second while the overview is showing, so the live progress bar moves.
         * Editors aren't refreshed: a rebuild there would overwrite what you're typing.
         */
        if (detailView != DetailView.OVERVIEW) return;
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
                dialogs.dismiss();
                menus.dismiss(); // its actions were for the arena that's gone
            }
        }
        if (selectedArena >= 0) overview.clampScroll(arenas.get(selectedArena));

        // Don't rebuild under the user's hands: it would reset the New Wave fields or cancel a drag
        if (dialogs.dialog == ArenaDialogs.Dialog.NEW_WAVE) return;
        if (overview.dragWave >= 0) return;
        rebuildWidgets();
    }

    /** The selected arena, or null when none is. */
    ArenaDataPayload.@Nullable ArenaEntry arena() {
        return selectedArena >= 0 && selectedArena < arenas.size() ? arenas.get(selectedArena) : null;
    }

    ArenaDataPayload.@Nullable ArenaEntry arenaNamed(String name) {
        for (ArenaDataPayload.ArenaEntry a : arenas) if (a.name().equals(name)) return a;
        return null;
    }

    private void selectArena(int idx) {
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
                if (i != selectedArena || detailView != DetailView.OVERVIEW || showPlayerPicker) selectArena(i);
                return true;
            }
        }
        return false;
    }

    // ── Layout ───────────────────────────────────────────────────────────────

    /*
     * Worked out from the window size each time, so the GUI fits small windows and big GUI scales.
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
        return editors.leave();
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

    @Override
    protected void rebuildWidgets() {
        // Rebuilding makes new text boxes; remember which one had focus so typing isn't interrupted
        String focusedKey = getFocused() instanceof ThemedField f && f.isFocused() ? f.key : null;

        clearWidgets();
        styledFields.clear();

        // A dialog takes over: only its own buttons are clickable while it's open
        if (dialogs.build()) return;

        sidebar.build();
        if (showPlayerPicker || detailView != DetailView.OVERVIEW) editors.build();
        else overview.build();

        if (focusedKey != null) {
            for (var child : children()) {
                if (child instanceof ThemedField f && f.key.equals(focusedKey)) { setFocused(f); break; }
            }
        }
    }

    // ── Drawing ──────────────────────────────────────────────────────────────

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor g, int mx, int my, float delta) {
        /*
         * While a right-click menu is open, everything under it acts as if the mouse were away:
         * no hover highlights or tooltips peeking out from behind the menu.
         */
        int menuMx = mx, menuMy = my;
        if (menus.isOpen()) { mx = -10000; my = -10000; }
        ArenaUi.beginFrame(); // forget last frame's shortened text (see the tooltip at the end)

        Theme t = theme();
        int gl = guiLeft(), gt = guiTop(), gw = guiWidth(), gh = guiHeight();

        // Frame: sidebar, divider, detail panel
        g.fill(gl, gt, gl + gw, gt + gh, t.bg.getRGB());
        g.fill(sidebarX(), gt, sidebarX() + sidebarW(), gt + gh, t.sidebar.getRGB());
        g.fill(sidebarX() + sidebarW(), gt, sidebarX() + sidebarW() + 1, gt + gh, t.border.getRGB());
        g.fill(detailX(), gt, detailX() + detailW(), gt + gh, t.panel.getRGB());

        overview.hoveredWave = -1;
        String chipTooltip = null;

        sidebar.render(g, t, mx, my);

        if (showPlayerPicker || detailView != DetailView.OVERVIEW) editors.render(g, t, mx, my);
        else chipTooltip = overview.render(g, t, mx, my);

        if (dialogs.isOpen()) {
            ArenaUi.clearCuts(); // the dialog covers the panel: text under it shouldn't show tooltips
            dialogs.render(g, t);
        }
        renderStyledFields(g, t);

        super.extractRenderState(g, mx, my, delta); // draws the widgets

        // Drawn last so they sit on top of the widgets
        overview.renderDraggedWave(g, t, mx, my);
        editors.renderDropdowns(g);
        if (chipTooltip != null && !dialogs.isOpen() && overview.dragWave < 0) {
            // One tooltip line per "\n" (the "+N" tooltip lists one hidden mob per line)
            List<Component> lines = new ArrayList<>();
            for (String line : chipTooltip.split("\n")) lines.add(Component.literal(line));
            g.setComponentTooltipForNextFrame(font, lines, mx, my);
        } else if (overview.dragWave < 0 && !sidebar.dragging && !overWidget(mx, my)) {
            // Hovering text that was shortened with "…" shows all of it (buttons and text boxes have their own)
            String full = ArenaUi.cutAt(mx, my);
            if (full != null) g.setTooltipForNextFrame(font, Component.literal(full), mx, my);
        }

        g.outline(gl, gt, gw, gh, t.border.getRGB());

        menus.render(g, menuMx, menuMy);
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
            if (f.box() == sidebar.searchBox) Icon.SEARCH.draw(g, f.x() + 4, f.y() + 4, t.subtext.getRGB());
        }
    }

    // ── Keys ─────────────────────────────────────────────────────────────────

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

        if (menus.keyPressed(event)) return true;

        boolean typing = getFocused() instanceof EditBox box && box.isFocused();
        EditBox search = sidebar.searchBox;

        if (event.isEscape()) {
            // A focused search box gives up focus first, then Escape steps back one level
            if (typing && getFocused() == search) { setFocused(null); return true; }
            if (goBack()) return true;
            return super.keyPressed(event);
        }

        if (dialogs.keyPressed(event, freshEnter)) return true;

        /*
         * Tab in the sidebar search completes an arena or group name (the gray ghost text);
         * with nothing to complete it falls through and moves focus as usual.
         */
        if (typing && search != null && getFocused() == search && event.key() == GLFW.GLFW_KEY_TAB && !event.hasShiftDown()) {
            String done = sidebar.searchCompletion(search.getValue());
            if (done != null) { search.setValue(done); return true; }
        }

        // The key that opens the GUI also closes it
        if (!typing && ModKeyBindings.OPEN_MOB_ARENA_GUI.matches(event)) {
            onClose();
            return true;
        }

        if (!typing && overview.keyPressed(event)) return true;
        if (editors.keyPressed(event)) return true;
        return super.keyPressed(event);
    }

    // ── Mouse ────────────────────────────────────────────────────────────────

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
        if (dialogs.isOpen() || event.button() != 0) return false;

        // Nothing took the click: let go of the search box so keyboard shortcuts work again
        if (getFocused() == sidebar.searchBox) setFocused(null);

        return sidebar.mousePressed(mx, my)
                || overview.mousePressed(mx, my)
                || editors.mousePressed(mx, my);
    }

    @Override
    public boolean mouseDragged(@NonNull MouseButtonEvent event, double dx, double dy) {
        if (overview.mouseDragged(event.y())) return true;
        if (sidebar.mouseDragged(event.y())) return true;
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(@NonNull MouseButtonEvent event) {
        if (sidebar.mouseReleased()) return true;
        if (overview.mouseReleased()) return true;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        // Scrolling would move the rows out from under an open menu, so it closes the menu instead
        if (menus.isOpen()) { menus.close(); return true; }
        if (dialogs.isOpen()) return true;

        if (editors.mouseScrolled(mx, my, vertical)) return true;
        if (sidebar.mouseScrolled(mx, my, vertical)) return true;
        if (overview.mouseScrolled(mx, vertical)) return true;
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
