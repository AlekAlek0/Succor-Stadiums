package net.alek.succorstadiums.screen.mobarenagui.editor;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.ChatFormatting;

import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton.Style;
import net.alek.succorstadiums.screen.mobarenagui.ui.ThemedField;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.alek.succorstadiums.config.Theme;

/**
 * The New Arena form, also used for an arena's Settings: name and group, center position,
 * size and wave delay, and buttons to its two reward lists.
 */
public class ArenaForm {

    private static final int PAD = 8;                     // gap between the panel edge and the contents
    private static final int SECTION = 12 + 10 + 16 + 12; // height of one section: heading, labels, fields, gap

    /*
     * Backing fields: survive rebuildWidgets() (e.g. going to the Rewards editor and back),
     * so what was typed isn't lost. Each text box writes into its field as you type (setResponder).
     */
    private String savedName = "";
    private String savedGroup = "";
    private String savedX = "";
    private String savedY = "";
    private String savedZ = "";
    private String savedWidth = "";
    private String savedLength = "";
    private String savedDelay = "";
    /** Red message in the footer when Create / Save found a bad value, "" for none. */
    private String validationError = "";

    /**
     * The arena's values when Settings opened, in the same order as fields(), to tell if there are
     * unsaved changes. Empty for a New Arena form, where everything is unsaved anyway.
     */
    private String[] original = new String[0];

    /** The position boxes, kept so "Use my position" can fill them in. */
    private @Nullable ThemedField xField, yField, zField;

    /** Every field's current text, in a fixed order (compared with original). */
    private String[] fields() {
        return new String[]{savedName, savedGroup, savedX, savedY, savedZ, savedWidth, savedLength, savedDelay};
    }

    /** True in Settings when a field differs from the arena's saved value (spaces around it don't count). */
    public boolean hasUnsavedChanges() {
        if (original.length == 0) return false; // New Arena form: nothing to compare against
        // Compare field by field; the first difference is enough
        String[] now = fields();
        for (int i = 0; i < now.length; i++) {
            if (!now[i].trim().equals(original[i])) return true;
        }
        return false;
    }

    /**
     * What Create / Save does with the checked values. An interface with one method, so the caller
     * can pass a lambda: {@code (name, x, y, z, width, length, delay, group) -> ...}.
     */
    public interface Submit {
        void submit(String name, double x, double y, double z, int width, int length, int delay, String group);
    }

    /*
     * Everything between the header and the footer scrolls when the GUI is too short to show it all
     * (small windows or big GUI scales), so the last row can never land on the Cancel / Create buttons.
     */
    private static final int CONTENT_H = 6 + SECTION * 3 + 12 + 16 + 6; // top gap, 3 sections, rewards row, bottom gap
    /** Pixels scrolled down. */
    private int scroll = 0;

    /*
     * Layout: the scrolling area (clipTop to clipBottom), how far it can scroll, where each section
     * starts, and where the footer buttons go.
     */
    private static int clipTop(int guiTop) { return guiTop + 30; }
    private static int clipBottom(int guiTop, int guiHeight) { return footerY(guiTop, guiHeight) - 6; }
    private static int maxScroll(int guiTop, int guiHeight) {
        return Math.max(0, CONTENT_H - (clipBottom(guiTop, guiHeight) - clipTop(guiTop)));
    }
    // Section i starts i sections down from the top, moved up by however far the form is scrolled
    private int sectionY(int guiTop, int i) { return clipTop(guiTop) + 6 - scroll + SECTION * i; }
    private static int footerY(int guiTop, int guiHeight) { return guiTop + guiHeight - 22; }

    /** Adds the widget only if it is fully inside the scrolling area (widgets can't be clipped). */
    private static <T extends AbstractWidget> T place(Consumer<AbstractWidget> add, T widget, int guiTop, int guiHeight) {
        if (widget.getY() >= clipTop(guiTop) && widget.getY() + widget.getHeight() <= clipBottom(guiTop, guiHeight)) {
            add.accept(widget);
        }
        return widget;
    }

    /**
     * Adds the form's widgets: Back, the text boxes, Use my position, the two reward buttons and
     * Cancel / Create (or Save).
     *
     * @param existing arena to pre-fill from, or null for a fresh New Arena form
     * @param onSubmit called with parsed field values when Create / Save is pressed
     * @param onCancel called when Cancel or Back is pressed
     */
    public void buildWidgets(Consumer<AbstractWidget> add, Font font,
                             int dx, int dw, int guiTop, int guiHeight,
                             ArenaDataPayload.@Nullable ArenaEntry existing, int rewardCount, int participationRewardCount,
                             Submit onSubmit, Runnable onCancel,
                             Runnable onEditRewards, Runnable onEditParticipationRewards) {
        int left = dx + PAD;
        scroll = Math.clamp(scroll, 0, maxScroll(guiTop, guiHeight)); // the GUI may have grown since
        int right = dx + dw - PAD - (maxScroll(guiTop, guiHeight) > 0 ? 6 : 0); // room for the scrollbar
        int avail = right - left;

        /*
         * Pull values from the arena only the first time (nothing saved yet), so typing survives
         * trips to the reward editor and back.
         */
        if (existing != null && savedName.isEmpty() && savedX.isEmpty()) {
            savedName = existing.name();
            savedGroup = existing.group() != null ? existing.group() : "";
            savedX = ArenaUi.coord(existing.x());
            savedY = ArenaUi.coord(existing.y());
            savedZ = ArenaUi.coord(existing.z());
            savedWidth = String.valueOf(existing.width());
            savedLength = String.valueOf(existing.length());
            savedDelay = String.valueOf(existing.delaySeconds());
            original = fields(); // snapshot, to tell later whether anything was changed
        }

        // Back sits in the header, outside the scrolling area, so it's added directly
        add.accept(FlatButton.of(left, guiTop + 6, FlatButton.fitWidth(font, "Back", Icon.CHEVRON_LEFT), 16,
                "Back", Icon.CHEVRON_LEFT, Style.NORMAL, onCancel).tooltip("Back without saving (Esc)"));

        // The sections scroll: only widgets fully in view are added (the rest come back when scrolled to)
        Consumer<AbstractWidget> body = w -> place(add, w, guiTop, guiHeight);

        // ── Name and group ──
        // + 22 skips the heading (12) and the label line (10); the boxes go under them
        int y = sectionY(guiTop, 0) + 22;
        int nameW = (avail - 8) * 2 / 3; // name gets two thirds of the row, group the rest
        // Each responder copies the text into its saved field on every keystroke
        ThemedField name = field(body, font, "arena.name", left, y, nameW, "Arena name", savedName, 32);
        name.setResponder(text -> savedName = text);
        ThemedField group = field(body, font, "arena.group", left + nameW + 8, y, avail - nameW - 8, "None", savedGroup, 32);
        group.setResponder(text -> savedGroup = text);

        // ── Position ──
        y = sectionY(guiTop, 1) + 22;
        String hereLabel = "Use my position";
        int hereW = FlatButton.fitWidth(font, hereLabel, Icon.PLUS);
        // X, Y and Z share what's left after the button and three 8 px gaps (two between boxes, one before the button)
        int coordW = (avail - hereW - 8 - 16) / 3;
        // Kept in fields (not just local variables) so useMyPosition can fill them in
        xField = field(body, font, "arena.x", left, y, coordW, "X", savedX, 12);
        xField.setResponder(text -> savedX = text);
        yField = field(body, font, "arena.y", left + coordW + 8, y, coordW, "Y", savedY, 12);
        yField.setResponder(text -> savedY = text);
        zField = field(body, font, "arena.z", left + (coordW + 8) * 2, y, coordW, "Z", savedZ, 12);
        zField.setResponder(text -> savedZ = text);
        body.accept(FlatButton.of(right - hereW, y, hereW, 16, hereLabel, Icon.PLUS, Style.NORMAL, this::useMyPosition)
                .tooltip("Center the arena on the block you're standing on"));

        // ── Size and timing ──
        y = sectionY(guiTop, 2) + 22;
        int thirdW = (avail - 16) / 3;
        // suffix() puts grey unit text at the right end of the box; it returns the box, so setResponder chains on
        field(body, font, "arena.width", left, y, thirdW, "Width", savedWidth, 5).suffix("blocks")
                .setResponder(text -> savedWidth = text);
        field(body, font, "arena.length", left + thirdW + 8, y, thirdW, "Length", savedLength, 5).suffix("blocks")
                .setResponder(text -> savedLength = text);
        field(body, font, "arena.delay", left + (thirdW + 8) * 2, y, thirdW, "Seconds", savedDelay, 5).suffix("sec")
                .setResponder(text -> savedDelay = text);

        // ── Rewards ──
        // Two buttons side by side under the heading (no label line here, so only + 12)
        y = sectionY(guiTop, 3) + 12;
        int halfW = (avail - 8) / 2;
        body.accept(FlatButton.of(left, y, halfW, 16, "Rewards", Icon.GIFT, Style.ROW, onEditRewards)
                .rightText(() -> rewardCount == 0 ? "None" : String.valueOf(rewardCount))
                .tooltip("Given to every surviving player when the last wave is cleared"));
        body.accept(FlatButton.of(left + halfW + 8, y, avail - halfW - 8, 16, "Participation reward", Icon.GIFT, Style.ROW,
                        onEditParticipationRewards)
                .rightText(() -> participationRewardCount == 0 ? "None" : String.valueOf(participationRewardCount))
                .tooltip("Given to players who died, when the rest of the team wins"));

        // ── Footer ──
        int by = footerY(guiTop, guiHeight);
        right = dx + dw - PAD; // the footer sits outside the scrolling area, so no scrollbar room
        String confirm = existing != null ? "Save Settings" : "Create Arena";
        int cw = FlatButton.fitWidth(font, confirm, Icon.CHECK);
        add.accept(FlatButton.of(right - cw, by, cw, 16, confirm, Icon.CHECK, Style.PRIMARY, () -> trySubmit(onSubmit)));
        add.accept(FlatButton.of(right - cw - 4 - 50, by, 50, 16, "Cancel", null, Style.NORMAL, onCancel));
    }

    /** Makes a 16 px tall text box with the given value and hands it to add. */
    private static ThemedField field(Consumer<AbstractWidget> add, Font font, String key,
                                     int x, int y, int w, String hint, String value, int maxLength) {
        ThemedField f = new ThemedField(font, key, x, y, w, 16, hint);
        f.setMaxLength(maxLength);
        f.setValue(value);
        add.accept(f);
        return f;
    }

    /** "Use my position": fills X, Y and Z with the block you're standing on. */
    private void useMyPosition() {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        /*
         * Middle of the block you're standing in. A plain (int) cast would snap to the block's
         * corner (and round toward zero for negatives), which put the arena center off-block.
         */
        savedX = ArenaUi.coord(Math.floor(player.getX()) + 0.5);
        savedY = ArenaUi.coord(Math.floor(player.getY()));
        savedZ = ArenaUi.coord(Math.floor(player.getZ()) + 0.5);
        // Show them in the boxes too (null only before the form was first built)
        if (xField != null) xField.setValue(savedX);
        if (yField != null) yField.setValue(savedY);
        if (zField != null) zField.setValue(savedZ);
    }

    /**
     * Create / Save: checks every field. The first bad one shows a red message in the footer and
     * stops; if all are fine, onSubmit gets the values as numbers.
     */
    private void trySubmit(Submit onSubmit) {
        String name = savedName.trim();
        if (name.isEmpty()) { validationError = "Give the arena a name."; return; }
        // Position can have decimals (83.5 is a block's middle), so it's read as a double
        double x, y, z;
        try {
            x = Double.parseDouble(savedX.trim());
            y = Double.parseDouble(savedY.trim());
            z = Double.parseDouble(savedZ.trim());
        } catch (NumberFormatException e) {
            validationError = "Position needs a number in X, Y and Z (or use my position).";
            return;
        }
        int width, length, delay;
        try {
            width = Integer.parseInt(savedWidth.trim());
            length = Integer.parseInt(savedLength.trim());
        } catch (NumberFormatException e) {
            validationError = "Width and length must be whole numbers of blocks.";
            return;
        }
        // An arena needs at least 1 block in each direction
        if (width < 1 || length < 1) { validationError = "Width and length must be at least 1 block."; return; }
        try {
            delay = Integer.parseInt(savedDelay.trim());
        } catch (NumberFormatException e) {
            validationError = "Delay must be a whole number of seconds.";
            return;
        }
        if (delay < 0) { validationError = "Delay can't be negative."; return; }
        // All good: clear any old message and hand the numbers to the caller (ArenaEditors sends them to the server)
        validationError = "";
        onSubmit.submit(name, x, y, z, width, length, delay, savedGroup.trim());
    }

    /** Clears the form. Call after Create / Save, on Cancel, and before opening it for another arena. */
    public void reset() {
        savedName = "";
        savedGroup = "";
        savedX = "";
        savedY = "";
        savedZ = "";
        savedWidth = "";
        savedLength = "";
        savedDelay = "";
        validationError = "";
        original = new String[0];
        scroll = 0;
    }

    /**
     * Draws what isn't a widget: the header, section headings, labels, scrollbar and the footer
     * line (error, Unsaved changes, or a hint).
     *
     * @param crumb the arena's name when editing, empty for a new arena
     * @param title "New Arena" or "Settings"
     */
    public void render(GuiGraphicsExtractor g, Font font, Theme t,
                       int dx, int dw, int guiTop, int guiHeight, String crumb, String title) {
        int left = dx + PAD;
        int avail = dw - PAD * 2;
        ArenaUi.editorHeader(g, font, t, dx, dw, guiTop, left + FlatButton.fitWidth(font, "Back", Icon.CHEVRON_LEFT) + 10, crumb, title);
        int clipTop = clipTop(guiTop), clipBottom = clipBottom(guiTop, guiHeight);
        boolean scrolls = maxScroll(guiTop, guiHeight) > 0;
        if (scrolls) avail -= 6; // room for the scrollbar, as in buildWidgets

        // Section headings and labels, clipped to the scrolling area (the scissor hides anything drawn outside it)
        g.enableScissor(dx, clipTop, dx + dw, clipBottom);
        ArenaUi.setHoverClip(clipTop, clipBottom);
        // Same widths and positions as buildWidgets, so each label sits right above its box
        heading(g, font, t, "Name and group", left, sectionY(guiTop, 0));
        int nameW = (avail - 8) * 2 / 3;
        label(g, font, t, "Name", left, sectionY(guiTop, 0) + 12);
        label(g, font, t, "Group (optional, sorts the list)", left + nameW + 8, sectionY(guiTop, 0) + 12, avail - nameW - 8);

        heading(g, font, t, "Center position", left, sectionY(guiTop, 1));
        int hereW = FlatButton.fitWidth(font, "Use my position", Icon.PLUS);
        int coordW = (avail - hereW - 8 - 16) / 3;
        label(g, font, t, "X", left, sectionY(guiTop, 1) + 12);
        label(g, font, t, "Y", left + coordW + 8, sectionY(guiTop, 1) + 12);
        label(g, font, t, "Z", left + (coordW + 8) * 2, sectionY(guiTop, 1) + 12);

        heading(g, font, t, "Size and timing", left, sectionY(guiTop, 2));
        int thirdW = (avail - 16) / 3;
        label(g, font, t, "Width (X)", left, sectionY(guiTop, 2) + 12);
        label(g, font, t, "Length (Z)", left + thirdW + 8, sectionY(guiTop, 2) + 12);
        label(g, font, t, "Delay between waves", left + (thirdW + 8) * 2, sectionY(guiTop, 2) + 12, thirdW);

        heading(g, font, t, "Rewards", left, sectionY(guiTop, 3));
        ArenaUi.clearHoverClip();
        g.disableScissor();
        if (scrolls) {
            int visible = clipBottom - clipTop;
            ArenaUi.scrollbar(g, t, dx + dw - PAD - 2, clipTop, visible, CONTENT_H, visible, scroll);
        }

        // Footer: a divider line, then one message on the left (an error wins over Unsaved changes, which wins over the hint)
        int fy = footerY(guiTop, guiHeight);
        g.fill(dx, fy - 5, dx + dw, fy - 4, ArenaUi.divider(t));
        int textMax = dw - PAD * 2 - 150; // leave room for the buttons on the right
        if (!validationError.isEmpty()) {
            ArenaUi.text(g, font, validationError, textMax, left, fy + 4, t.danger.getRGB());
        } else if (hasUnsavedChanges()) {
            ArenaUi.unsavedNote(g, font, t, left, fy + 4);
        } else {
            ArenaUi.text(g, font, "Tab moves between fields · Esc goes back", textMax, left, fy + 4, t.subtext.getRGB());
        }
    }

    /** A bold section heading. */
    private static void heading(GuiGraphicsExtractor g, Font font, Theme t, String text, int x, int y) {
        g.text(font, Component.literal(text).withStyle(ChatFormatting.BOLD), x, y, t.header.getRGB(), false);
    }

    /** A gray label above a text box. */
    private static void label(GuiGraphicsExtractor g, Font font, Theme t, String text, int x, int y) {
        g.text(font, text, x, y, t.subtext.getRGB(), false);
    }

    /** A gray label shortened with "…" to fit maxW (hover shows all of it). */
    private static void label(GuiGraphicsExtractor g, Font font, Theme t, String text, int x, int y, int maxW) {
        ArenaUi.text(g, font, text, maxW, x, y, t.subtext.getRGB());
    }

    /** Scrolls the form when the wheel turns over it. Returns true if it used the scroll. */
    public boolean mouseScrolled(double mx, double my, double vertical, int dx, int dw, int guiTop, int guiHeight,
                                 Runnable onScrollChanged) {
        if (mx < dx || mx >= dx + dw || my < clipTop(guiTop) || my >= clipBottom(guiTop, guiHeight)) return false;
        // 12 px per wheel notch (vertical is +1 up, -1 down), kept between the top and the end
        int next = (int) Math.clamp(scroll - vertical * 12, 0, maxScroll(guiTop, guiHeight));
        if (next != scroll) {
            scroll = next;
            onScrollChanged.run(); // widgets are placed by scroll position, so lay them out again
        }
        return true;
    }
}
