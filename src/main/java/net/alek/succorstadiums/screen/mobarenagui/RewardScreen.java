package net.alek.succorstadiums.screen.mobarenagui;

import net.alek.succorstadiums.config.Theme;
import net.alek.succorstadiums.network.arena.AdvancementIdCache;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.screen.mobarenagui.ui.ContextMenu;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton.Style;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.alek.succorstadiums.screen.mobarenagui.ui.SuggestionDropdown;
import net.alek.succorstadiums.screen.mobarenagui.ui.ThemedField;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The reward editor, used for arena rewards, participation rewards and wave rewards.
 *
 * The top lists the rewards already set, each with a remove button. The bottom is an "Add a reward"
 * row: pick Item, XP or Advancement, fill in the fields and press Add (or Enter). Nothing is sent
 * to the server until Save Rewards, so Cancel throws away every change.
 */
public class RewardScreen {

    private static final int PAD = 8;
    private static final int ROW_H = 22;
    private static final int ROW_GAP = 2;
    private static final int PITCH = ROW_H + ROW_GAP;
    private static final int ADD_H = 12 + 16 + 6 + 10 + 18;
    private static final int MAX_VISIBLE_SUGGESTIONS = 8;

    public interface Submit {
        void submit(List<ArenaDataPayload.RewardEntry> rewards);
    }

    private enum Kind { ITEM, XP, ADVANCEMENT }

    // Each entry: {itemId (empty if xp/advancement), count, "true"/"false" for xp, "true"/"false" for levels, advancementId (empty if not an advancement)}
    private final List<String[]> entries = new ArrayList<>();
    // The list as it was when the editor opened, to tell if there are unsaved changes
    private List<String> originalRows = List.of();

    private Kind pendingKind = Kind.ITEM;
    private String pendingItemId = "";
    private String pendingAdvancementId = "";
    private String pendingCount = "1";
    private boolean pendingIsLevels = false;
    private String validationError = "";

    private int listScroll = 0;
    private int menuRow = -1; // reward the right-click menu was opened on, kept lit while it's open
    private final List<SuggestionManager> managers = new ArrayList<>();
    private int guiBottom;
    private @Nullable Runnable rebuild;

    public void prefill(List<ArenaDataPayload.RewardEntry> current) {
        entries.clear();
        if (current != null) {
            for (ArenaDataPayload.RewardEntry r : current) entries.add(toRow(r));
        }
        originalRows = snapshot();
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

    private static int listTop(int guiTop)                    { return guiTop + 48; }
    private static int footerY(int guiTop, int guiHeight)     { return guiTop + guiHeight - 22; }
    private static int addTop(int guiTop, int guiHeight)      { return footerY(guiTop, guiHeight) - 10 - ADD_H; }
    private static int listBottom(int guiTop, int guiHeight)  { return addTop(guiTop, guiHeight) - 10; }
    private static int visibleRows(int guiTop, int guiHeight) {
        return Math.max(1, (listBottom(guiTop, guiHeight) - listTop(guiTop) + ROW_GAP) / PITCH);
    }

    // ── Widgets ──────────────────────────────────────────────────────────────

    public void buildWidgets(Consumer<AbstractWidget> add, Font font,
                             int dx, int dw, int guiTop, int guiHeight,
                             Submit onSubmit, Runnable onCancel, Runnable rebuildScreen) {
        this.rebuild = rebuildScreen;
        this.guiBottom = guiTop + guiHeight;
        managers.clear();
        int left = dx + PAD;
        int right = dx + dw - PAD;
        int avail = right - left - 4;

        add.accept(FlatButton.of(left, guiTop + 6, FlatButton.fitWidth(font, "Back", Icon.CHEVRON_LEFT), 16,
                "Back", Icon.CHEVRON_LEFT, Style.NORMAL, onCancel).tooltip("Back without saving (Esc)"));

        // ── Remove buttons on the visible reward rows ──
        int visible = visibleRows(guiTop, guiHeight);
        listScroll = Math.clamp(listScroll, 0, Math.max(0, entries.size() - visible));
        for (int i = listScroll; i < Math.min(entries.size(), listScroll + visible); i++) {
            final int idx = i;
            int y = listTop(guiTop) + (i - listScroll) * PITCH + (ROW_H - 14) / 2;
            add.accept(FlatButton.of(left + avail - 5 - 14, y, 14, 14, "", Icon.TRASH, Style.GHOST,
                    () -> { entries.remove(idx); rebuildScreen.run(); }).tooltip("Remove reward"));
        }

        // ── Add a reward: type buttons ──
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
        y += 16 + 6 + 10;
        int addW = 50;
        int addX = left + avail - addW;
        switch (pendingKind) {
            case ITEM -> {
                int countW = 50;
                int itemW = avail - addW - 8 - countW - 8;
                ThemedField item = new ThemedField(font, "reward.item", left, y, itemW, 18, "e.g. minecraft:diamond", 17);
                item.setMaxLength(128);
                item.setValue(pendingItemId);
                updateItemField(item, pendingItemId);
                SuggestionManager s = suggestions(item, BuiltInRegistries.ITEM.keySet().stream().map(Identifier::toString).toList());
                item.setResponder(text -> { pendingItemId = text; s.filterSuggestions(text); updateItemField(item, text); });
                add.accept(item);

                ThemedField count = new ThemedField(font, "reward.count", left + itemW + 8, y, countW, 18, "1");
                count.setMaxLength(5);
                count.setValue(pendingCount);
                count.setResponder(text -> pendingCount = text);
                add.accept(count);
            }
            case XP -> {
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

    private SuggestionManager suggestions(ThemedField field, Collection<String> options) {
        SuggestionManager m = new SuggestionManager(field, options, MAX_VISIBLE_SUGGESTIONS, 0, false);
        managers.add(m);
        return m;
    }

    private static void updateItemField(ThemedField f, String text) {
        f.setIcon(ArenaUi.itemFor(text.trim()));
        f.setError(!text.isBlank() && !ArenaUi.isKnownItem(text));
    }

    private List<ArenaDataPayload.RewardEntry> result() {
        return entries.stream().map(RewardScreen::toEntry).collect(Collectors.toList());
    }

    /** True when the list differs from what it was when the editor opened (added, removed, changed or moved). */
    public boolean hasUnsavedChanges() {
        return !snapshot().equals(originalRows);
    }

    /** The list as plain strings, one per reward. Arrays can't be compared with equals(), strings can. */
    private List<String> snapshot() {
        return entries.stream().map(e -> String.join("|", e)).toList();
    }

    private static String[] toRow(ArenaDataPayload.RewardEntry r) {
        return new String[]{
                r.itemId() == null ? "" : r.itemId(),
                String.valueOf(r.count()),
                String.valueOf(r.xp()),
                String.valueOf(r.levels()),
                r.advancementId() == null ? "" : r.advancementId()
        };
    }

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
        int rel = (int) (my - top);
        if (rel % PITCH >= ROW_H) return -1; // in the gap between rows
        int row = rel / PITCH;
        if (row >= visibleRows(guiTop, guiHeight)) return -1;
        int idx = listScroll + row;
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
        if (idx < 0) {
            return ContextMenu.builder()
                    .item("Copy all rewards", Icon.COPY, "", !entries.isEmpty(), () -> copy.accept(result()))
                    .item("Paste at end", Icon.PASTE, pasteHint, clip != null, () -> insert(clip, entries.size()))
                    .separator()
                    .danger("Remove all rewards", Icon.TRASH, () -> { entries.clear(); changed(); });
        }

        menuRow = idx;
        String[] e = entries.get(idx);
        ArenaDataPayload.RewardEntry r = toEntry(e);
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

    private void insert(@Nullable List<ArenaDataPayload.RewardEntry> rewards, int at) {
        if (rewards == null) return;
        int pos = Math.clamp(at, 0, entries.size());
        for (int i = 0; i < rewards.size(); i++) entries.add(pos + i, toRow(rewards.get(i)));
        changed();
    }

    private void changeCount(int idx, int delta) {
        String[] e = entries.get(idx);
        e[1] = String.valueOf(Math.max(1, Integer.parseInt(e[1]) + delta));
        changed();
    }

    private void move(int from, int to) {
        entries.add(to, entries.remove(from));
        changed();
    }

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
                Collection<String> known = AdvancementIdCache.get();
                if (!validId(id) || (!known.isEmpty() && !known.contains(id))) {
                    validationError = "\"" + id + "\" isn't a known advancement.";
                    return;
                }
                entries.add(new String[]{"", "1", "false", "false", id});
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

    private int parseAmount() {
        try {
            return pendingCount.isBlank() ? 1 : Integer.parseInt(pendingCount.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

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
     * @param crumb what the rewards belong to, e.g. "Spider Den" or "Spider Den › Wave 2"
     * @param title e.g. "Rewards" or "Participation reward"
     * @param about one line explaining who gets these rewards
     */
    public void render(GuiGraphicsExtractor g, Font font, Theme t,
                       int dx, int dw, int guiTop, int guiHeight,
                       String crumb, String title, String about) {
        int left = dx + PAD;
        int avail = dw - PAD * 2 - 4;
        int backW = FlatButton.fitWidth(font, "Back", Icon.CHEVRON_LEFT);
        ArenaUi.editorHeader(g, font, t, dx, dw, guiTop, left + backW + 10, crumb, title);
        g.text(font, ArenaUi.truncate(font, about, avail), left, guiTop + 35, t.subtext.getRGB(), false);

        // ── Rewards already set ──
        int top = listTop(guiTop);
        int visible = visibleRows(guiTop, guiHeight);
        if (entries.isEmpty()) {
            g.text(font, "No rewards yet. Add one below.", left + 2, top + 6, t.text.getRGB(), false);
        }
        for (int i = listScroll; i < Math.min(entries.size(), listScroll + visible); i++) {
            String[] e = entries.get(i);
            int y = top + (i - listScroll) * PITCH;
            int fill = i == menuRow ? ArenaUi.tint(t, t.accent.getRGB()) : ArenaUi.mix(t.panel.getRGB(), t.bg.getRGB(), 0.5f);
            ArenaUi.box(g, left, y, avail, ROW_H, fill, ArenaUi.divider(t));
            RewardView v = view(e[0], e[1], Boolean.parseBoolean(e[2]), Boolean.parseBoolean(e[3]), e[4]);
            if (!v.icon().isEmpty()) g.item(v.icon(), left + 3, y + 3);
            int textW = avail - 24 - 24;
            g.text(font, ArenaUi.truncate(font, v.title(), textW), left + 24, y + 3, t.header.getRGB(), false);
            g.text(font, ArenaUi.truncate(font, v.sub(), textW), left + 24, y + 12, t.subtext.getRGB(), false);
        }
        ArenaUi.scrollbar(g, t, left + avail + 2, top, visible * PITCH - ROW_GAP, entries.size(), visible, listScroll);

        // ── Add a reward ──
        int ay = addTop(guiTop, guiHeight);
        g.fill(dx, ay - 5, dx + dw, ay - 4, ArenaUi.divider(t));
        g.text(font, Component.literal("Add a reward").withStyle(ChatFormatting.BOLD), left, ay + 1, t.header.getRGB(), false);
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
            g.text(font, ArenaUi.truncate(font, validationError, textMax), left, fy + 4, t.danger.getRGB(), false);
        } else if (hasUnsavedChanges()) {
            int after = ArenaUi.unsavedNote(g, font, t, left, fy + 4);
            g.text(font, ArenaUi.truncate(font, " · " + ArenaUi.plural(entries.size(), "reward"), Math.max(0, left + textMax - after)),
                    after, fy + 4, t.subtext.getRGB(), false);
        } else {
            g.text(font, ArenaUi.truncate(font, ArenaUi.plural(entries.size(), "reward") + " · saved when you press Save Rewards", textMax),
                    left, fy + 4, t.subtext.getRGB(), false);
        }
    }

    /** How a reward looks in a list: icon, title and a grey second line. */
    public record RewardView(ItemStack icon, String title, String sub) {}

    public static RewardView view(@Nullable String itemId, String count, boolean xp, boolean levels, @Nullable String advancementId) {
        if (advancementId != null && !advancementId.isEmpty()) {
            return new RewardView(new ItemStack(Items.KNOWLEDGE_BOOK), "Advancement: " + ArenaUi.prettyId(advancementId), advancementId);
        }
        if (xp) {
            boolean one = "1".equals(count);
            return new RewardView(new ItemStack(Items.EXPERIENCE_BOTTLE),
                    count + (levels ? (one ? " XP level" : " XP levels") : " XP points"), "Experience");
        }
        String id = itemId == null ? "" : itemId;
        return new RewardView(ArenaUi.itemFor(id), ArenaUi.itemName(id) + " ×" + count, id);
    }

    // ── Input (forwarded by MobArenaScreen) ──────────────────────────────────

    public void renderDropdown(GuiGraphicsExtractor g, Font font) {
        SuggestionDropdown.render(g, font, managers, guiBottom);
    }

    public boolean keyPressed(KeyEvent event, @Nullable GuiEventListener focused) {
        if (SuggestionDropdown.keyPressed(managers, event)) return true;
        // Enter in one of the "Add a reward" fields adds it
        if (event.isConfirmation() && focused instanceof ThemedField f && f.key.startsWith("reward.")) {
            addPending();
            return true;
        }
        return false;
    }

    public boolean mouseClicked(MouseButtonEvent event) {
        return SuggestionDropdown.mouseClicked(managers, event.x(), event.y(), guiBottom);
    }

    public boolean mouseScrolled(double mx, double my, double vertical,
                                 int dx, int dw, int guiTop, int guiHeight, Runnable rebuildScreen) {
        if (SuggestionDropdown.mouseScrolled(managers, mx, my, vertical, guiBottom)) return true;
        if (mx < dx || mx >= dx + dw || my < listTop(guiTop) || my >= listBottom(guiTop, guiHeight)) return false;
        int max = Math.max(0, entries.size() - visibleRows(guiTop, guiHeight));
        int next = (int) Math.clamp(listScroll - vertical, 0, max);
        if (next != listScroll) {
            listScroll = next;
            rebuildScreen.run();
        }
        return true;
    }
}
