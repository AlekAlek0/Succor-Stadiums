package net.alek.succorstadiums.screen.mobarenagui.editor;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.client.gui.Font;
import net.minecraft.ChatFormatting;

import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;

import net.alek.succorstadiums.screen.mobarenagui.ui.SuggestionDropdown;
import net.alek.succorstadiums.screen.mobarenagui.ui.SuggestionManager;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton.Style;
import net.alek.succorstadiums.screen.mobarenagui.ui.ContextMenu;
import net.alek.succorstadiums.screen.mobarenagui.ui.ThemedField;
import net.alek.succorstadiums.network.arena.AdvancementIdCache;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.alek.succorstadiums.config.Theme;

/**
 * The reward editor, used for arena rewards, participation rewards and wave rewards.
 * <p>
 * The top lists the rewards already set, each with a remove button. The bottom is an "Add a reward"
 * row: pick Item, XP or Advancement, fill in the fields and press Add (or Enter). Nothing is sent
 * to the server until Save Rewards, so Cancel throws away every change.
 */
public class RewardEditor {

    // Sizes in GUI pixels
    private static final int PAD = 8;                          // gap between the panel edge and the contents
    private static final int ROW_H = 22;                       // height of a reward row
    private static final int ROW_GAP = 2;                      // space between rows
    private static final int PITCH = ROW_H + ROW_GAP;          // one row's top to the next
    private static final int ADD_H = 12 + 16 + 6 + 10 + 18;   // the "Add a reward" area: heading, type buttons, gap, labels, fields
    private static final int MAX_VISIBLE_SUGGESTIONS = 8;      // rows in an ID suggestion list

    /** What Save Rewards does with the finished list. */
    public interface Submit {
        void submit(List<ArenaDataPayload.RewardEntry> rewards);
    }

    /** The kind of reward the "Add a reward" row makes. */
    private enum Kind { ITEM, XP, ADVANCEMENT }

    /**
     * The rewards being edited, as text. Each entry: {itemId (empty if xp/advancement), count,
     * "true"/"false" for xp, "true"/"false" for levels, advancementId (empty if not an advancement)}.
     */
    private final List<String[]> entries = new ArrayList<>();
    /** The list as it was when the editor opened, to tell if there are unsaved changes. */
    private List<String> originalRows = List.of();

    // What's filled in on the "Add a reward" row, kept here so it survives rebuilds
    private Kind pendingKind = Kind.ITEM;
    private String pendingItemId = "";
    private String pendingAdvancementId = "";
    private String pendingCount = "1";
    private boolean pendingIsLevels = false;
    /** Red message in the footer when Add found a bad value, "" for none. */
    private String validationError = "";

    /** How many reward rows are scrolled past at the top. */
    private int listScroll = 0;
    /** Reward the right-click menu was opened on, kept lit while it's open. */
    private int menuRow = -1;
    /** Autocomplete for the ID boxes, remade with the widgets. */
    private final List<SuggestionManager> managers = new ArrayList<>();
    /** Bottom of the GUI: a suggestion list that would go past it opens upward. */
    private int guiBottom;
    /** Rebuilds the screen's widgets after the list changes (set by buildWidgets). */
    private @Nullable Runnable rebuild;

    /** Loads a reward list into the editor and clears the "Add a reward" row (call when opening). */
    public void prefill(List<ArenaDataPayload.RewardEntry> current) {
        entries.clear();
        if (current != null) {
            for (ArenaDataPayload.RewardEntry r : current) entries.add(toRow(r));
        }
        originalRows = snapshot(); // remembered, to tell later if anything changed
        // Empty "Add a reward" row, set to Item
        menuRow = -1;
        pendingKind = Kind.ITEM;
        pendingItemId = "";
        pendingAdvancementId = "";
        pendingCount = "1";
        pendingIsLevels = false;
        validationError = "";
        listScroll = 0;
    }

    // ── Layout ───────────────────────────────────────────────────────────────

    // Top to bottom: the reward list, the "Add a reward" area, the footer; and how many rows fit
    private static int listTop(int guiTop)                    { return guiTop + 48; }
    private static int footerY(int guiTop, int guiHeight)     { return guiTop + guiHeight - 22; }
    private static int addTop(int guiTop, int guiHeight)      { return footerY(guiTop, guiHeight) - 10 - ADD_H; }
    private static int listBottom(int guiTop, int guiHeight)  { return addTop(guiTop, guiHeight) - 10; }
    private static int visibleRows(int guiTop, int guiHeight) {
        // + ROW_GAP because the last row needs no gap under it; at least 1 row on tiny screens
        return Math.max(1, (listBottom(guiTop, guiHeight) - listTop(guiTop) + ROW_GAP) / PITCH);
    }

    // ── Widgets ──────────────────────────────────────────────────────────────

    /**
     * Adds the editor's widgets: Back, a remove button per visible reward, the "Add a reward" type
     * buttons and fields, and Cancel / Save Rewards.
     *
     * @param onSubmit      Save Rewards, given the finished list
     * @param onCancel      Back / Cancel
     * @param rebuildScreen rebuilds the screen's widgets after the list changes
     */
    public void buildWidgets(Consumer<AbstractWidget> add, Font font,
                             int dx, int dw, int guiTop, int guiHeight,
                             Submit onSubmit, Runnable onCancel, Runnable rebuildScreen) {
        // Remember these for code that runs later (menu actions, the dropdown), and start fresh autocompletes
        this.rebuild = rebuildScreen;
        this.guiBottom = guiTop + guiHeight;
        managers.clear();
        int left = dx + PAD;
        int right = dx + dw - PAD;
        int avail = right - left - 4; // room for the scrollbar

        add.accept(FlatButton.of(left, guiTop + 6, FlatButton.fitWidth(font, "Back", Icon.CHEVRON_LEFT), 16,
                "Back", Icon.CHEVRON_LEFT, Style.NORMAL, onCancel).tooltip("Back without saving (Esc)"));

        // ── Remove buttons on the visible reward rows ──
        int visible = visibleRows(guiTop, guiHeight);
        /* Keep the scroll in range. addPending sets it to Integer.MAX_VALUE on purpose, which
           this turns into "scrolled to the very end", so a new reward is always in view. */
        listScroll = Math.clamp(listScroll, 0, Math.max(0, entries.size() - visible));
        // Only the rows in view get a trash button, so loop from the first scrolled-to row
        for (int i = listScroll; i < Math.min(entries.size(), listScroll + visible); i++) {
            final int idx = i; // a fixed copy of i for the button's lambda
            // (i - listScroll) is the row's place on screen; the 14 px button is centered in the row
            int y = listTop(guiTop) + (i - listScroll) * PITCH + (ROW_H - 14) / 2;
            add.accept(FlatButton.of(left + avail - 5 - 14, y, 14, 14, "", Icon.TRASH, Style.GHOST,
                    () -> { entries.remove(idx); rebuildScreen.run(); }).tooltip("Remove reward"));
        }

        // ── Add a reward: type buttons ──
        // A row of buttons that touch each other (x moves right by each width); the picked kind is filled
        int y = addTop(guiTop, guiHeight) + 12;
        int x = left;
        for (Kind k : Kind.values()) {
            String label = switch (k) {
                case ITEM -> "Item";
                case XP -> "XP";
                case ADVANCEMENT -> "Advancement";
            };
            int w = font.width(label) + 16;
            add.accept(FlatButton.of(x, y, w, 16, label, null, pendingKind == k ? Style.PRIMARY : Style.NORMAL,
                    () -> { pendingKind = k; validationError = ""; rebuildScreen.run(); }));
            x += w;
        }
        // XP gets a second pair after a gap: Points or Levels (looping over false then true)
        if (pendingKind == Kind.XP) {
            x += 12;
            for (boolean levels : new boolean[]{false, true}) {
                String label = levels ? "Levels" : "Points";
                int w = font.width(label) + 16;
                add.accept(FlatButton.of(x, y, w, 16, label, null, pendingIsLevels == levels ? Style.PRIMARY : Style.NORMAL,
                        () -> { pendingIsLevels = levels; rebuildScreen.run(); })
                        .tooltip(levels ? "Whole XP levels, like the level number above the hotbar" : "XP points, like from orbs"));
                x += w;
            }
        }

        // ── Add a reward: fields ──
        // Below the type buttons (16), a gap (6) and the label line (10)
        y += 16 + 6 + 10;
        int addW = 50;
        int addX = left + avail - addW; // Add is always at the right end
        // The boxes depend on the kind: item + count, an XP amount, or an advancement ID
        switch (pendingKind) {
            case ITEM -> {
                int countW = 50;
                int itemW = avail - addW - 8 - countW - 8; // the item box takes whatever Count and Add leave
                ThemedField item = new ThemedField(font, "reward.item", left, y, itemW, 18, "e.g. minecraft:diamond", 17);
                item.setMaxLength(128);
                item.setValue(pendingItemId);
                updateItemField(item, pendingItemId);
                // Every item ID in the game, as text, for autocomplete
                SuggestionManager s = suggestions(item, BuiltInRegistries.ITEM.keySet().stream().map(Identifier::toString).toList());
                // Typing saves the text, narrows the suggestions and updates the icon / red border
                item.setResponder(text -> { pendingItemId = text; s.filterSuggestions(text); updateItemField(item, text); });
                add.accept(item);

                ThemedField count = new ThemedField(font, "reward.count", left + itemW + 8, y, countW, 18, "1");
                count.setMaxLength(5);
                count.setValue(pendingCount);
                count.setResponder(text -> pendingCount = text);
                add.accept(count);
            }
            case XP -> {
                // Same key as the item Count box, since both write pendingCount
                ThemedField amount = new ThemedField(font, "reward.count", left, y, 80, 18, "1")
                        .suffix(pendingIsLevels ? "lvl" : "xp");
                amount.setMaxLength(6);
                amount.setValue(pendingCount);
                amount.setResponder(text -> pendingCount = text);
                add.accept(amount);
            }
            case ADVANCEMENT -> {
                ThemedField adv = new ThemedField(font, "reward.advancement", left, y, avail - addW - 8, 18,
                        "e.g. succorstadiums:vincible");
                adv.setMaxLength(128);
                adv.setValue(pendingAdvancementId);
                // Advancements live on the server, which sends their IDs to the client (AdvancementIdCache)
                SuggestionManager s = suggestions(adv, AdvancementIdCache.get());
                adv.setResponder(text -> { pendingAdvancementId = text; s.filterSuggestions(text); });
                add.accept(adv);
            }
        }
        add.accept(FlatButton.of(addX, y, addW, 18, "Add", Icon.PLUS, Style.NORMAL, this::addPending)
                .tooltip("Add to the list above (Enter)"));

        // ── Footer ──
        int by = footerY(guiTop, guiHeight);
        int saveW = FlatButton.fitWidth(font, "Save Rewards", Icon.CHECK);
        add.accept(FlatButton.of(right - saveW, by, saveW, 16, "Save Rewards", Icon.CHECK, Style.PRIMARY,
                () -> onSubmit.submit(result())));
        add.accept(FlatButton.of(right - saveW - 4 - 50, by, 50, 16, "Cancel", null, Style.NORMAL, onCancel));
    }

    /** Gives a text box autocomplete from a list of IDs. */
    private SuggestionManager suggestions(ThemedField field, Collection<String> options) {
        SuggestionManager m = new SuggestionManager(field, options, MAX_VISIBLE_SUGGESTIONS);
        managers.add(m);
        return m;
    }

    /** Shows the typed item's icon in the box, and a red border when it isn't a real item. */
    private static void updateItemField(ThemedField f, String text) {
        f.setIcon(ArenaUi.itemFor(text.trim()));
        f.setError(!text.isBlank() && !ArenaUi.isKnownItem(text));
    }

    /** The edited list as reward records, ready to send. */
    private List<ArenaDataPayload.RewardEntry> result() {
        return entries.stream().map(RewardEditor::toEntry).collect(Collectors.toList());
    }

    /** True when the list differs from what it was when the editor opened (added, removed, changed or moved). */
    public boolean hasUnsavedChanges() {
        return !snapshot().equals(originalRows);
    }

    /** The list as plain strings, one per reward. Arrays can't be compared with equals(), strings can. */
    private List<String> snapshot() {
        return entries.stream().map(e -> String.join("|", e)).toList();
    }

    /** A reward record as an entries row (see entries). */
    private static String[] toRow(ArenaDataPayload.RewardEntry r) {
        // {item ID, count, is XP, is levels, advancement ID}; nulls become "" so every slot is text
        return new String[]{
                r.itemId() == null ? "" : r.itemId(),
                String.valueOf(r.count()),
                String.valueOf(r.xp()),
                String.valueOf(r.levels()),
                r.advancementId() == null ? "" : r.advancementId()
        };
    }

    /** An entries row back as a reward record. */
    private static ArenaDataPayload.RewardEntry toEntry(String[] e) {
        return new ArenaDataPayload.RewardEntry(
                e[0].isEmpty() ? null : e[0],
                Integer.parseInt(e[1]),
                Boolean.parseBoolean(e[2]),
                Boolean.parseBoolean(e[3]),
                e[4].isEmpty() ? null : e[4]);
    }

    // ── Right-click menu ─────────────────────────────────────────────────────

    /** Index of the reward row under the mouse, or -1. */
    private int rowAt(double mx, double my, int dx, int dw, int guiTop, int guiHeight) {
        int left = dx + PAD;
        int avail = dw - PAD * 2 - 4;
        int top = listTop(guiTop);
        if (mx < left || mx >= left + avail || my < top) return -1;
        /* Pixels down from the list's top. Dividing by PITCH (row + gap) gives the row; the
           remainder is how far into that row, and past ROW_H means it's in the gap. */
        int rel = (int) (my - top);
        if (rel % PITCH >= ROW_H) return -1; // in the gap between rows
        int row = rel / PITCH;
        if (row >= visibleRows(guiTop, guiHeight)) return -1;
        int idx = listScroll + row; // the row on screen plus the rows scrolled past
        return idx < entries.size() ? idx : -1;
    }

    /** True when the mouse is over the list of rewards already set (not the "Add a reward" area). */
    public boolean isOverList(double mx, double my, int dx, int dw, int guiTop, int guiHeight) {
        return mx >= dx && mx < dx + dw && my >= listTop(guiTop) && my < listBottom(guiTop, guiHeight);
    }

    /** Forget the highlighted row; called when the menu closes. */
    public void clearMenuRow() {
        menuRow = -1;
    }

    /**
     * The right-click menu for the reward list: one reward's actions, or list actions in empty space.
     * Like the trash buttons, these only change the list here; nothing is sent until Save Rewards.
     *
     * @param clip     the reward clipboard shared with the overview tabs (may be null)
     * @param copy     puts rewards on that clipboard
     * @param copyText puts text on the system clipboard
     */
    public ContextMenu.Builder contextMenu(double mx, double my, int dx, int dw, int guiTop, int guiHeight,
                                           @Nullable List<ArenaDataPayload.RewardEntry> clip,
                                           Consumer<List<ArenaDataPayload.RewardEntry>> copy,
                                           Consumer<String> copyText) {
        int idx = rowAt(mx, my, dx, dw, guiTop, guiHeight);
        String pasteHint = clip == null ? "" : "adds " + clip.size();
        // Empty space under the rows: actions for the whole list
        if (idx < 0) {
            return ContextMenu.builder()
                    .item("Copy all rewards", Icon.COPY, "", !entries.isEmpty(), () -> copy.accept(result()))
                    .item("Paste at end", Icon.PASTE, pasteHint, clip != null, () -> insert(clip, entries.size()))
                    .separator()
                    .danger("Remove all rewards", Icon.TRASH, () -> { entries.clear(); changed(); });
        }

        menuRow = idx; // keep the row lit while its menu is open
        String[] e = entries.get(idx);
        ArenaDataPayload.RewardEntry r = toEntry(e); // as a record, to ask isAdvancement() and copy it
        int last = entries.size() - 1;

        ContextMenu.Builder b = ContextMenu.builder()
                .item("Copy reward", Icon.COPY, () -> copy.accept(List.of(r)))
                .item("Paste below", Icon.PASTE, pasteHint, clip != null, () -> insert(clip, idx + 1))
                .item("Duplicate", Icon.COPY, () -> insert(List.of(r), idx + 1))
                .separator();

        // Amounts only make sense for items and XP; an advancement is either granted or not
        if (!r.isAdvancement()) {
            b.item("Add 1", Icon.PLUS, () -> changeCount(idx, 1))
                    .item("Add 5", Icon.PLUS, () -> changeCount(idx, 5))
                    .item("Add 10", Icon.PLUS, () -> changeCount(idx, 10))
                    .item("Remove 1", Icon.MINUS, "", r.count() > 1, () -> changeCount(idx, -1))
                    .item("Remove 5", Icon.MINUS, "", r.count() > 5, () -> changeCount(idx, -5))
                    .item("Remove 10", Icon.MINUS, "", r.count() > 10, () -> changeCount(idx, -10))
                    .separator();
        }

        if (last > 0) {
            b.item("Move up", Icon.ARROW_UP, "", idx > 0, () -> move(idx, idx - 1))
                    .item("Move down", Icon.ARROW_DOWN, "", idx < last, () -> move(idx, idx + 1))
                    .item("Move to top", Icon.ARROW_UP, "", idx > 0, () -> move(idx, 0))
                    .item("Move to bottom", Icon.ARROW_DOWN, "", idx < last, () -> move(idx, last))
                    .separator();
        }

        String id = r.isAdvancement() ? r.advancementId() : r.xp() ? null : r.itemId();
        if (id != null && !id.isEmpty()) {
            b.item(r.isAdvancement() ? "Copy advancement ID" : "Copy item ID", Icon.COPY, () -> copyText.accept(id)).separator();
        }

        return b.danger("Remove reward", Icon.TRASH, () -> { entries.remove(idx); changed(); });
    }

    /** Inserts rewards at row at (0 = top). Does nothing when there's nothing to paste. */
    private void insert(@Nullable List<ArenaDataPayload.RewardEntry> rewards, int at) {
        if (rewards == null) return;
        int pos = Math.clamp(at, 0, entries.size());
        // pos + i keeps the pasted rewards in their copied order
        for (int i = 0; i < rewards.size(); i++) entries.add(pos + i, toRow(rewards.get(i)));
        changed();
    }

    /** Adds delta (negative removes) to a reward's amount, never below 1. */
    private void changeCount(int idx, int delta) {
        String[] e = entries.get(idx);
        e[1] = String.valueOf(Math.max(1, Integer.parseInt(e[1]) + delta));
        changed();
    }

    /** Moves a reward from one row to another. */
    private void move(int from, int to) {
        entries.add(to, entries.remove(from)); // remove() returns the row it took out, which goes straight back in at to
        changed();
    }

    /** Call after the list changes: clears the error and lays the rows out again. */
    private void changed() {
        validationError = "";
        if (rebuild != null) rebuild.run(); // re-places the trash buttons to match the new rows
    }

    /** Checks the "Add a reward" row and adds it to the list. */
    private void addPending() {
        switch (pendingKind) {
            case ADVANCEMENT -> {
                String id = pendingAdvancementId.trim();
                if (id.isEmpty()) { validationError = "Type an advancement ID."; return; }
                /* Must look like an ID, and be in the server's list. If the list hasn't arrived
                   (empty), any well-formed ID is accepted rather than refusing everything. */
                Collection<String> known = AdvancementIdCache.get();
                if (!validId(id) || (!known.isEmpty() && !known.contains(id))) {
                    validationError = "\"" + id + "\" isn't a known advancement.";
                    return;
                }
                entries.add(new String[]{"", "1", "false", "false", id}); // same order as toRow
                pendingAdvancementId = "";
            }
            case XP -> {
                int amount = parseAmount();
                if (amount < 1) { validationError = "Amount must be a whole number, 1 or more."; return; }
                entries.add(new String[]{"", String.valueOf(amount), "true", String.valueOf(pendingIsLevels), ""});
                pendingCount = "1";
            }
            case ITEM -> {
                String id = pendingItemId.trim();
                if (id.isEmpty()) { validationError = "Type an item ID."; return; }
                if (!ArenaUi.isKnownItem(id)) {
                    String closest = ArenaUi.closestItemId(id);
                    validationError = "\"" + id + "\" isn't a known item." + (closest.isEmpty() ? "" : " Did you mean " + closest + "?");
                    return;
                }
                int count = parseAmount();
                if (count < 1) { validationError = "Count must be a whole number, 1 or more."; return; }
                entries.add(new String[]{id, String.valueOf(count), "false", "false", ""});
                pendingItemId = "";
                pendingCount = "1";
            }
        }
        validationError = "";
        // Scroll so the new reward is in view
        listScroll = Integer.MAX_VALUE;
        if (rebuild != null) rebuild.run();
    }

    /** The Amount box as a number: 1 when it's empty, -1 when it isn't a whole number. */
    private int parseAmount() {
        try {
            return pendingCount.isBlank() ? 1 : Integer.parseInt(pendingCount.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** True if the text is shaped like an ID ("namespace:path"); it doesn't check that the thing exists. */
    private static boolean validId(String id) {
        try {
            Identifier.parse(id);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ── Rendering ────────────────────────────────────────────────────────────

    /**
     * Draws what isn't a widget: the header, the reward rows, the "Add a reward" labels and the
     * footer line.
     *
     * @param crumb what the rewards belong to, e.g. "Spider Den" or "Spider Den › Wave 2"
     * @param title e.g. "Rewards" or "Participation reward"
     * @param about one line explaining who gets these rewards
     */
    public void render(GuiGraphicsExtractor g, Font font, Theme t,
                       int dx, int dw, int guiTop, int guiHeight,
                       String crumb, String title, String about) {
        int left = dx + PAD;
        int avail = dw - PAD * 2 - 4; // same width as buildWidgets uses, so rows line up with their trash buttons
        int backW = FlatButton.fitWidth(font, "Back", Icon.CHEVRON_LEFT);
        ArenaUi.editorHeader(g, font, t, dx, dw, guiTop, left + backW + 10, crumb, title);
        ArenaUi.text(g, font, about, avail, left, guiTop + 35, t.subtext.getRGB());

        // ── Rewards already set ──
        int top = listTop(guiTop);
        int visible = visibleRows(guiTop, guiHeight);
        if (entries.isEmpty()) {
            g.text(font, "No rewards yet. Add one below.", left + 2, top + 6, t.text.getRGB(), false);
        }
        for (int i = listScroll; i < Math.min(entries.size(), listScroll + visible); i++) {
            String[] e = entries.get(i);
            int y = top + (i - listScroll) * PITCH;
            // The right-clicked row is tinted while its menu is open
            int fill = i == menuRow ? ArenaUi.tint(t, t.accent.getRGB()) : ArenaUi.mix(t.panel.getRGB(), t.bg.getRGB(), 0.5f);
            ArenaUi.box(g, left, y, avail, ROW_H, fill, ArenaUi.divider(t));
            RewardView v = view(e[0], e[1], Boolean.parseBoolean(e[2]), Boolean.parseBoolean(e[3]), e[4]);
            if (!v.icon().isEmpty()) g.item(v.icon(), left + 3, y + 3);
            // Text starts after the icon (24 px) and stops before the trash button (24 px)
            int textW = avail - 24 - 24;
            ArenaUi.text(g, font, v.title(), textW, left + 24, y + 3, t.header.getRGB());
            ArenaUi.text(g, font, v.sub(), textW, left + 24, y + 12, t.subtext.getRGB());
        }
        ArenaUi.scrollbar(g, t, left + avail + 2, top, visible * PITCH - ROW_GAP, entries.size(), visible, listScroll);

        // ── Add a reward ──
        int ay = addTop(guiTop, guiHeight);
        g.fill(dx, ay - 5, dx + dw, ay - 4, ArenaUi.divider(t));
        g.text(font, Component.literal("Add a reward").withStyle(ChatFormatting.BOLD), left, ay + 1, t.header.getRGB(), false);
        // Labels sit right above the boxes: under the heading (12), type buttons (16) and gap (6)
        int ly = ay + 12 + 16 + 6;
        switch (pendingKind) {
            case ITEM -> {
                int countW = 50;
                int itemW = avail - 50 - 8 - countW - 8;
                g.text(font, "Item", left, ly, t.subtext.getRGB(), false);
                g.text(font, "Count", left + itemW + 8, ly, t.subtext.getRGB(), false);
            }
            case XP -> g.text(font, pendingIsLevels ? "XP levels" : "XP points", left, ly, t.subtext.getRGB(), false);
            case ADVANCEMENT -> g.text(font, "Advancement ID", left, ly, t.subtext.getRGB(), false);
        }

        // ── Footer ──
        int fy = footerY(guiTop, guiHeight);
        g.fill(dx, fy - 5, dx + dw, fy - 4, ArenaUi.divider(t));
        int textMax = dw - PAD * 2 - 150;
        if (!validationError.isEmpty()) {
            ArenaUi.text(g, font, validationError, textMax, left, fy + 4, t.danger.getRGB());
        } else if (hasUnsavedChanges()) {
            // "Unsaved changes · 3 rewards": the count continues right after the note
            int after = ArenaUi.unsavedNote(g, font, t, left, fy + 4);
            ArenaUi.text(g, font, " · " + ArenaUi.plural(entries.size(), "reward"), Math.max(0, left + textMax - after), after, fy + 4, t.subtext.getRGB());
        } else {
            ArenaUi.text(g, font, ArenaUi.plural(entries.size(), "reward") + " · saved when you press Save Rewards", textMax, left, fy + 4, t.subtext.getRGB());
        }
    }

    /** How a reward looks in a list: icon, title and a gray second line. */
    public record RewardView(ItemStack icon, String title, String sub) {}

    /** Works out a reward's icon and text: an advancement, XP (points or levels), or an item stack. */
    public static RewardView view(@Nullable String itemId, String count, boolean xp, boolean levels, @Nullable String advancementId) {
        if (advancementId != null && !advancementId.isEmpty()) {
            return new RewardView(new ItemStack(Items.KNOWLEDGE_BOOK), "Advancement: " + ArenaUi.prettyId(advancementId), advancementId);
        }
        if (xp) {
            boolean one = "1".equals(count); // "1".equals(...) is safe even if count were null
            return new RewardView(new ItemStack(Items.EXPERIENCE_BOTTLE),
                    count + (levels ? (one ? " XP level" : " XP levels") : " XP points"), "Experience");
        }
        String id = itemId == null ? "" : itemId;
        return new RewardView(ArenaUi.itemFor(id), ArenaUi.itemName(id) + " ×" + count, id);
    }

    // ── Input (forwarded by ArenaEditors) ────────────────────────────────────

    /** Draws the open ID suggestion list, on top of everything. */
    public void renderDropdown(GuiGraphicsExtractor g, Font font) {
        SuggestionDropdown.render(g, font, managers, guiBottom);
    }

    /** Keys for the suggestion list, and Enter to add the reward. Returns true if the key was used. */
    public boolean keyPressed(KeyEvent event, @Nullable GuiEventListener focused) {
        if (SuggestionDropdown.keyPressed(managers, event)) return true;
        // Enter in one of the "Add a reward" fields adds it
        if (event.isConfirmation() && focused instanceof ThemedField f && f.key.startsWith("reward.")) {
            addPending();
            return true;
        }
        return false;
    }

    /** A click on the open suggestion list picks that ID. Returns true if the click landed on it. */
    public boolean mouseClicked(MouseButtonEvent event) {
        return SuggestionDropdown.mouseClicked(managers, event.x(), event.y(), guiBottom);
    }

    /** Scrolls the suggestion list, or else the reward list, whichever the mouse is over. */
    public boolean mouseScrolled(double mx, double my, double vertical,
                                 int dx, int dw, int guiTop, int guiHeight, Runnable rebuildScreen) {
        if (SuggestionDropdown.mouseScrolled(managers, mx, my, vertical, guiBottom)) return true;
        if (mx < dx || mx >= dx + dw || my < listTop(guiTop) || my >= listBottom(guiTop, guiHeight)) return false;
        // One row per wheel notch, stopping when the last reward is on the bottom row
        int max = Math.max(0, entries.size() - visibleRows(guiTop, guiHeight));
        int next = (int) Math.clamp(listScroll - vertical, 0, max);
        if (next != listScroll) {
            listScroll = next;
            rebuildScreen.run();
        }
        return true;
    }
}
