package net.alek.succorstadiums.screen.mobarenagui.ui;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import net.alek.succorstadiums.config.Theme;

/**
 * A right-click menu: a small floating list of actions, like the one in a file explorer.
 * <p>
 * It is not a widget. Minecraft widgets live in the screen's widget list, which the arena screen
 * throws away and rebuilds all the time; a menu has to survive that. So ArenaContextMenus keeps
 * the open ContextMenu in a field, draws it last (on top of everything) and, while it is open,
 * sends it every click and key first. Any click closes it: on an item it runs that item, anywhere
 * else it just closes, the way desktop menus behave.
 * <p>
 * Build one with {@link #builder()}, then place it with {@link Builder#openAt}.
 */
public final class ContextMenu {

    // Sizes in GUI pixels
    private static final int ROW_H = 13;     // height of one action row
    private static final int SEP_H = 5;      // height of a separator line's row
    private static final int PAD_Y = 3;      // space above the first row and below the last
    private static final int ICON_COL = 16;  // width of the icon column on the left

    /** One line of the menu. A separator has a null label. */
    private record Item(@Nullable String label, @Nullable Icon icon, String hint,
                        boolean enabled, boolean danger, @Nullable Runnable action) {
        boolean separator() { return label == null; }
        boolean clickable() { return !separator() && enabled; }
    }

    /** The rows, top to bottom. */
    private final List<Item> items;
    /** Where the menu sits on screen and its size, set by openAt. */
    private int x, y, w, h;
    /** Row picked with the arrow keys, -1 = follow the mouse. */
    private int selected = -1;

    /** Private: menus are made with builder().openAt(...). */
    private ContextMenu(List<Item> items) {
        this.items = items;
    }

    // ── Building ─────────────────────────────────────────────────────────────

    /** Starts an empty menu; add rows with item, danger and separator. */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Collects the menu's rows. Each method returns the builder itself, so calls can be chained:
     * {@code builder().item(...).separator().danger(...)}.
     */
    public static final class Builder {
        private final List<Item> items = new ArrayList<>();

        /** A normal action. hint is grey text on the right, e.g. a shortcut ("Ctrl+C"); may be empty. */
        public Builder item(String label, @Nullable Icon icon, String hint, Runnable action) {
            items.add(new Item(label, icon, hint, true, false, action));
            return this;
        }

        /** A normal action with no hint text. */
        public Builder item(String label, @Nullable Icon icon, Runnable action) {
            return item(label, icon, "", action);
        }

        /** An action that is shown but greyed out when enabled is false (so players learn it exists). */
        public Builder item(String label, @Nullable Icon icon, String hint, boolean enabled, Runnable action) {
            items.add(new Item(label, icon, hint, enabled, false, action));
            return this;
        }

        /** A destructive action, drawn in red. */
        public Builder danger(String label, @Nullable Icon icon, Runnable action) {
            items.add(new Item(label, icon, "", true, true, action));
            return this;
        }

        /** A thin line between groups of actions. Doubled or leading/trailing lines are skipped. */
        public Builder separator() {
            if (!items.isEmpty() && !items.getLast().separator()) items.add(new Item(null, null, "", false, false, null));
            return this;
        }

        /** True when there's no action yet (separators don't count), so there's no menu to show. */
        public boolean isEmpty() {
            return items.stream().noneMatch(i -> !i.separator());
        }

        /**
         * Places the menu at the mouse, flipped left / up when it would run off the given area,
         * so it never leaves the GUI.
         */
        public ContextMenu openAt(Font font, double mx, double my, int areaLeft, int areaTop, int areaRight, int areaBottom) {
            // A line at the very bottom would be pointless, so drop any trailing separators
            while (!items.isEmpty() && items.getLast().separator()) items.removeLast();
            ContextMenu m = new ContextMenu(List.copyOf(items)); // copyOf: a fixed list the menu can't change

            // Width: wide enough for the longest label and the longest hint, side by side
            int textW = 0, hintW = 0;
            for (Item i : m.items) {
                if (i.separator()) continue;
                textW = Math.max(textW, font.width(i.label()));
                hintW = Math.max(hintW, font.width(i.hint()));
            }
            m.w = ICON_COL + textW + (hintW > 0 ? 14 + hintW : 0) + 8;
            // Height: padding top and bottom, plus each row (separators are shorter)
            m.h = PAD_Y * 2;
            for (Item i : m.items) m.h += i.separator() ? SEP_H : ROW_H;

            // Normally the menu opens down and right of the mouse, 1 px away so the cursor isn't on it
            int px = (int) mx + 1, py = (int) my + 1;
            if (px + m.w > areaRight) px = (int) mx - m.w - 1;   // flip to the left of the mouse
            if (py + m.h > areaBottom) py = (int) my - m.h - 1;  // flip above the mouse
            // If it still doesn't fit (a tiny window), push it back inside the area
            m.x = Math.clamp(px, areaLeft, Math.max(areaLeft, areaRight - m.w));
            m.y = Math.clamp(py, areaTop, Math.max(areaTop, areaBottom - m.h));
            return m;
        }
    }

    // ── Hit testing ──────────────────────────────────────────────────────────

    /** True if the mouse is inside the menu's box. */
    public boolean isMouseOver(double mx, double my) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    /** Index of the row under the mouse (separators included), or -1. */
    private int rowAt(double mx, double my) {
        if (!isMouseOver(mx, my)) return -1;
        // Rows have different heights, so walk down them adding up heights until one contains the mouse
        int ry = y + PAD_Y;
        for (int i = 0; i < items.size(); i++) {
            int rh = items.get(i).separator() ? SEP_H : ROW_H;
            if (my >= ry && my < ry + rh) return i;
            ry += rh;
        }
        return -1;
    }

    // ── Input ────────────────────────────────────────────────────────────────

    /**
     * Handles a click while the menu is open. Returns true when the menu should close
     * (always, except for clicks on a separator or a greyed-out item).
     */
    public boolean mouseClicked(double mx, double my) {
        int row = rowAt(mx, my);
        if (row < 0) return true; // clicked outside: just close
        Item item = items.get(row);
        if (!item.clickable()) return false; // stays open, like clicking a greyed-out item on a desktop
        run(item);
        return true;
    }

    /** Up / Down pick a row, Enter runs it. Returns true when the menu should close. */
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) return true;
        if (event.isDown()) { step(1); return false; }
        if (event.isUp()) { step(-1); return false; }
        if (event.isConfirmation() && selected >= 0) {
            run(items.get(selected));
            return true;
        }
        return false;
    }

    /**
     * Moves the arrow-key selection one clickable row down (dir 1) or up (dir -1), skipping
     * separators and greyed-out rows and wrapping around at the ends.
     */
    private void step(int dir) {
        int n = items.size();
        // Nothing picked yet: start just outside the list, so the first step lands on the first / last row
        int i = selected < 0 ? (dir > 0 ? -1 : n) : selected;
        // At most n tries, so a menu with nothing clickable can't loop forever
        for (int tries = 0; tries < n; tries++) {
            // floorMod wraps like %, but -1 becomes n - 1 instead of staying negative
            i = Math.floorMod(i + dir, n);
            if (items.get(i).clickable()) { selected = i; return; }
        }
    }

    /** Plays the vanilla button click sound and runs the row's action. */
    private static void run(Item item) {
        AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
        if (item.action() != null) item.action().run();
    }

    // ── Drawing ──────────────────────────────────────────────────────────────

    /**
     * Draws the menu (call last each frame so it's on top). The row under the mouse is lit; with the
     * mouse off the menu, the row picked with the arrow keys is lit instead.
     */
    public void render(GuiGraphicsExtractor g, Font font, int mx, int my) {
        Theme t = ArenaUi.theme();
        // A new layer, so the menu covers item icons (spawn eggs) drawn underneath it
        g.nextStratum();

        // Soft drop shadow, then the box
        g.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x55000000);
        ArenaUi.box(g, x, y, w, h, t.panel.getRGB(), t.border.getRGB());

        int hot = rowAt(mx, my);
        if (hot >= 0 && items.get(hot).clickable()) selected = -1; // the mouse takes over from the keys
        int active = hot >= 0 ? hot : selected;

        // ry walks down the menu, row by row
        int ry = y + PAD_Y;
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            // A separator is a 1 px line through the middle of its short row
            if (item.separator()) {
                g.fill(x + 4, ry + SEP_H / 2, x + w - 4, ry + SEP_H / 2 + 1, ArenaUi.divider(t));
                ry += SEP_H;
                continue;
            }
            // The lit row gets a tinted background (red for a danger item) and brighter text
            boolean lit = i == active && item.enabled();
            int base = item.danger() ? t.danger.getRGB() : t.text.getRGB();
            if (lit) {
                g.fill(x + 1, ry, x + w - 1, ry + ROW_H, item.danger()
                        ? ArenaUi.tint(t, t.danger.getRGB())
                        : ArenaUi.tint(t, t.accent.getRGB()));
                if (!item.danger()) base = t.header.getRGB();
            }
            // Greyed out items fade toward the panel color
            int color = item.enabled() ? base : ArenaUi.mix(t.subtext.getRGB(), t.panel.getRGB(), 0.45f);

            // Icon in its column on the left, label after it, hint right-aligned
            if (item.icon() != null) item.icon().drawCentered(g, x + 3, ry, ICON_COL - 6, ROW_H, color);
            g.text(font, item.label(), x + ICON_COL, ry + 3, color, false);
            if (!item.hint().isEmpty()) {
                int hintColor = item.enabled() ? t.subtext.getRGB() : color;
                g.text(font, item.hint(), x + w - 6 - font.width(item.hint()), ry + 3, hintColor, false);
            }
            ry += ROW_H;
        }
    }
}
