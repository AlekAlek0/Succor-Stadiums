package net.alek.succorstadiums.screen.mobarenagui.ui;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.Font;

import org.jspecify.annotations.Nullable;

import java.util.stream.Collectors;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static net.alek.succorstadiums.SuccorStadiums.MOD_ID;
import net.alek.succorstadiums.config.Theme;

/**
 * Shared colors and drawing helpers for the Mob Arena GUI, so every screen looks the same
 * and a restyle only has to happen here.
 */
public final class ArenaUi {

    /** Private: this class is never created, it only has static helpers. */
    private ArenaUi() {}

    /*
     * Colors are ints written as 0xAARRGGBB: two hex digits each for alpha (opacity, FF = solid),
     * red, green and blue. 0 (fully transparent) is used as "don't draw" in a few places.
     */
    public static final int WHITE = 0xFFFFFFFF;
    public static final int BLACK = 0xFF000000;

    /** The GUI's colors. Always Dark for now; theme choice will come back as a config option later. */
    public static Theme theme() {
        return Theme.DARK;
    }

    // ── Color math ───────────────────────────────────────────────────────────

    /** Blends color a toward color b; t = 0 gives a, t = 1 gives b. Colors are 0xAARRGGBB. */
    public static int mix(int a, int b, float t) {
        /* Pull each color apart into its 4 channels: shift the channel down to the lowest 8 bits,
           then & 0xFF keeps only those 8 bits (0-255). >>> for alpha so the top bit isn't read as a minus sign. */
        int aa = a >>> 24, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = b >>> 24, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        // Move each channel t of the way from a to b, then shift them back into place and join them with |
        return (Math.round(aa + (ba - aa) * t) << 24)
                | (Math.round(ar + (br - ar) * t) << 16)
                | (Math.round(ag + (bg - ag) * t) << 8)
                | Math.round(ab + (bb - ab) * t);
    }

    /** Same color with a new alpha (0-255). */
    public static int alpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24); // clear the old alpha byte, then put the new one in
    }

    /** Text color that stays readable on top of the given fill (dark text on bright fills). */
    public static int onColor(int fill) {
        int r = (fill >> 16) & 0xFF, gr = (fill >> 8) & 0xFF, b = fill & 0xFF;
        // How bright it looks to the eye (green counts most, blue least), from 0 to 1
        double luminance = (0.299 * r + 0.587 * gr + 0.114 * b) / 255.0;
        return luminance > 0.55 ? 0xFF11111B : WHITE;
    }

    /** Nudges a fill toward "more contrast" for hover: lighter on dark themes, darker on light ones. */
    public static int hover(Theme t, int color) {
        return mix(color, t.light ? BLACK : WHITE, 0.10f);
    }

    /** Background of text fields and recessed areas. */
    public static int field(Theme t) {
        return mix(t.bg.getRGB(), t.light ? WHITE : BLACK, 0.35f);
    }

    /** A soft divider, quieter than the theme's border color. */
    public static int divider(Theme t) {
        return mix(t.border.getRGB(), t.panel.getRGB(), 0.45f);
    }

    /** A faint wash of the given color over the panel, used for selected or status rows. */
    public static int tint(Theme t, int color) {
        return mix(t.panel.getRGB(), color, t.light ? 0.14f : 0.18f);
    }

    // ── Drawing ──────────────────────────────────────────────────────────────

    /** A filled box with a 1px outline. */
    public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int fill, int border) {
        g.fill(x, y, x + w, y + h, fill);
        g.outline(x, y, w, h, border);
    }

    /** A dashed 1px outline, for "drop something here" style buttons. */
    public static void dashedOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        // Every 4 px: 2 px drawn, 2 px gap. Top and bottom edges first, then left and right.
        for (int i = 0; i < w; i += 4) {
            int end = Math.min(x + i + 2, x + w); // the last dash stops at the corner
            g.fill(x + i, y, end, y + 1, color);
            g.fill(x + i, y + h - 1, end, y + h, color);
        }
        for (int i = 0; i < h; i += 4) {
            int end = Math.min(y + i + 2, y + h);
            g.fill(x, y + i, x + 1, end, color);
            g.fill(x + w - 1, y + i, x + w, end, color);
        }
    }

    /** A small rounded-looking label with a colored dot, e.g. "● Running". Returns its width. */
    public static int statusPill(GuiGraphicsExtractor g, Font font, int x, int y, String label, int dotColor, int fill, int textColor) {
        int w = font.width(label) + 14;
        /* Two overlapping fills, one 1 px shorter at the sides and one 1 px shorter at the top and
           bottom, leave the four corner pixels empty, which reads as rounded at this size. */
        g.fill(x + 1, y, x + w - 1, y + 11, fill);
        g.fill(x, y + 1, x + w, y + 10, fill);
        g.fill(x + 4, y + 4, x + 7, y + 7, dotColor); // a 3 × 3 "dot"
        g.text(font, label, x + 10, y + 2, textColor, false);
        return w;
    }

    /** A small boxed label (info chip). Returns its width. */
    public static int chip(GuiGraphicsExtractor g, Font font, Theme t, int x, int y, String label) {
        int w = font.width(label) + 8;
        box(g, x, y, w, 12, field(t), divider(t));
        g.text(font, label, x + 4, y + 2, t.subtext.getRGB(), false);
        return w;
    }

    /** A horizontal progress bar; progress is 0..1. */
    public static void progressBar(GuiGraphicsExtractor g, int x, int y, int w, int h, float progress, int track, int fillColor) {
        g.fill(x, y, x + w, y + h, track);
        // The filled part is that share of the width (clamped, so a bad value can't overflow the bar)
        int filled = Math.round(w * Math.clamp(progress, 0f, 1f));
        if (filled > 0) g.fill(x, y, x + filled, y + h, fillColor);
    }

    /**
     * A thin scrollbar on the right edge of a list. Only drawn when the list overflows.
     *
     * @param total   number of rows in the list
     * @param visible number of rows that fit
     * @param offset  index of the first visible row
     */
    public static void scrollbar(GuiGraphicsExtractor g, Theme t, int x, int y, int h, int total, int visible, int offset) {
        if (total <= visible || h <= 0) return;
        g.fill(x, y, x + 2, y + h, alpha(t.border.getRGB(), 0x60)); // faint track, 2 px wide
        // The thumb's height is the share of the list in view (but at least 8 px, so it stays easy to see on long lists)
        int thumbH = Math.max(8, h * visible / total);
        /* Its position: how far scrolled (offset out of maxOffset) times the room the thumb can move in.
           At the top it sits at y; scrolled to the end, its bottom touches the track's bottom. */
        int maxOffset = total - visible;
        int thumbY = y + (h - thumbH) * offset / Math.max(1, maxOffset);
        g.fill(x, thumbY, x + 2, thumbY + thumbH, t.subtext.getRGB());
    }

    /** Dims the area behind a dialog and draws the dialog box with its title. */
    public static void dialog(GuiGraphicsExtractor g, Font font, Theme t,
                              int areaX, int areaY, int areaW, int areaH,
                              int x, int y, int w, int h, String title) {
        g.fill(areaX, areaY, areaX + areaW, areaY + areaH, 0x99000000); // 60% see-through black over the GUI
        box(g, x, y, w, h, t.panel.getRGB(), t.border.getRGB());
        g.text(font, title, x + 10, y + 9, t.header.getRGB(), false);
        g.fill(x + 1, y + 23, x + w - 1, y + 24, divider(t));
    }

    /**
     * The orange "Unsaved changes" note editors show in their footer while what's on screen differs
     * from what's saved. y is the footer text line. Returns the x just after the note, for any text
     * that should follow it.
     */
    public static int unsavedNote(GuiGraphicsExtractor g, Font font, Theme t, int x, int y) {
        g.fill(x, y + 2, x + 4, y + 6, t.warning.getRGB());
        String text = "Unsaved changes";
        g.text(font, text, x + 8, y, t.warning.getRGB(), false);
        return x + 8 + font.width(text);
    }

    /**
     * The header every editor shares: a gray breadcrumb ("Spider Den › ") followed by a bold title,
     * starting at titleX (just right of the editor's back button), and a divider under it.
     */
    public static void editorHeader(GuiGraphicsExtractor g, Font font, Theme t, int dx, int dw, int top,
                                    int titleX, String crumb, String title) {
        int right = dx + dw - 8;
        net.minecraft.network.chat.Component bold = net.minecraft.network.chat.Component.literal(title)
                .withStyle(net.minecraft.ChatFormatting.BOLD);
        int titleW = font.width(bold);
        int x = titleX;
        if (!crumb.isEmpty()) {
            // The title is measured first, so only the breadcrumb gets cut when space runs out
            String shown = truncate(font, crumb, Math.max(0, right - x - titleW - 16));
            String c = shown + " › ";
            g.text(font, c, x, top + 10, t.subtext.getRGB(), false);
            noteCut(font, crumb, shown, x, top + 10);
            x += font.width(c);
        }
        g.text(font, bold, x, top + 10, t.header.getRGB(), false);
        g.fill(dx, top + 28, dx + dw, top + 29, divider(t));
    }

    // ── Text ─────────────────────────────────────────────────────────────────

    /** Shortens text with "…" so it fits in maxWidth pixels. */
    public static String truncate(Font font, String s, int maxWidth) {
        if (s == null) return "";
        if (font.width(s) <= maxWidth) return s; // fits already
        // Leave room for the "…", then keep as many characters as fit in what's left
        String ellipsis = "…";
        int budget = maxWidth - font.width(ellipsis);
        if (budget <= 0) return "";
        return font.plainSubstrByWidth(s, budget) + ellipsis;
    }

    // ── Full text on hover for shortened text ────────────────────────────────

    /*
     * Text cut short with "…" is remembered here while the screen draws, with where it was drawn.
     * At the end of the frame MobArenaScreen asks cutAt(mouse) and shows the full text as a tooltip.
     */

    /** One piece of shortened text: the box it was drawn in, and the full text. */
    private record Cut(int x, int y, int w, int h, String full) {}
    /** This frame's shortened text, in drawing order. */
    private static final List<Cut> CUTS = new ArrayList<>();
    /** The hoverable band set by setHoverClip; the defaults mean "no limit". */
    private static int clipTop = Integer.MIN_VALUE, clipBottom = Integer.MAX_VALUE;

    /** Call at the start of every frame: forgets last frame's shortened text. */
    public static void beginFrame() {
        CUTS.clear();
        clearHoverClip();
    }

    /** Something is drawn on top (a dialog, a suggestion list): text under it shouldn't show tooltips. */
    public static void clearCuts() {
        CUTS.clear();
    }

    /** Only the part of shortened text between top and bottom is hoverable (for scrolling areas). */
    public static void setHoverClip(int top, int bottom) {
        clipTop = top;
        clipBottom = bottom;
    }

    /** Undoes setHoverClip: shortened text is hoverable anywhere again. */
    public static void clearHoverClip() {
        clipTop = Integer.MIN_VALUE;
        clipBottom = Integer.MAX_VALUE;
    }

    /**
     * Draws text shortened with "…" to fit maxWidth, like g.text(font, truncate(...)), and if it was
     * shortened, remembers it so hovering it shows the full text. Returns the width drawn.
     */
    public static int text(GuiGraphicsExtractor g, Font font, String s, int maxWidth, int x, int y, int color) {
        String shown = truncate(font, s, maxWidth);
        g.text(font, shown, x, y, color, false);
        noteCut(font, s, shown, x, y);
        return font.width(shown);
    }

    /** For text drawn some other way (bold, part of a longer line): remembers it if it was shortened. */
    public static void noteCut(Font font, @Nullable String full, String shown, int x, int y) {
        if (full == null || full.equals(shown)) return; // not shortened: nothing to show on hover
        /* The text's line, trimmed to the hover band, so a half-scrolled-away line is only
           hoverable where it can be seen. Nothing left of it means it's fully out of view. */
        int top = Math.max(y - 1, clipTop), bottom = Math.min(y + 9, clipBottom);
        if (bottom <= top) return;
        // At least 6 px wide, so even text cut down to just "…" can be hovered
        CUTS.add(new Cut(x, top, Math.max(font.width(shown), 6), bottom - top, full));
    }

    /** The full text of the shortened text under the mouse, or null. */
    public static @Nullable String cutAt(double mx, double my) {
        for (int i = CUTS.size() - 1; i >= 0; i--) { // drawn last = on top
            Cut c = CUTS.get(i);
            if (mx >= c.x() && mx < c.x() + c.w() && my >= c.y() && my < c.y() + c.h()) return c.full();
        }
        return null;
    }

    /** Turns "minecraft:cave_spider" into "Cave Spider". */
    public static String prettyId(String identifier) {
        if (identifier == null || identifier.isEmpty()) return "";
        // Drop the "minecraft:" part, split on _ and /, then capitalize each word and join with spaces
        String path = identifier.contains(":") ? identifier.substring(identifier.indexOf(':') + 1) : identifier;
        return Arrays.stream(path.split("[_/]"))
                .filter(s -> !s.isEmpty())
                .map(s -> Character.toUpperCase(s.charAt(0)) + s.substring(1))
                .collect(Collectors.joining(" "));
    }

    /** 83.0 shows as "83", 83.5 stays "83.5". */
    public static String coord(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v); // rint rounds to a whole number: equal means it already was one
    }

    /** Seconds as "m:ss". */
    public static String clock(int seconds) {
        return (seconds / 60) + ":" + String.format("%02d", seconds % 60); // %02d pads to 2 digits: 5 → "05"
    }

    /** "1 mob" / "3 mobs". */
    public static String plural(int n, String word) {
        return n + " " + word + (n == 1 ? "" : "s");
    }

    /** 1 → "I", 4 → "IV"; numbers past 10 stay digits, as in vanilla's potion names. */
    public static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 1 && n <= 10 ? r[n] : String.valueOf(n);
    }

    // ── Registry look-ups (items, mobs) ──────────────────────────────────────

    /** Spawn eggs and items, looked up once and reused every frame. Keys are "egg:" or "item:" + the ID. */
    private static final Map<String, ItemStack> ICON_CACHE = new HashMap<>();
    /** Answers from closestItemId, by what was typed. */
    private static final Map<String, String> CLOSEST_CACHE = new HashMap<>();

    /** The spawn egg for a mob ID like "minecraft:zombie", or an empty stack if it has none. */
    public static ItemStack spawnEggFor(String mobId) {
        if (mobId == null || mobId.isBlank()) return ItemStack.EMPTY;
        // computeIfAbsent: return the saved answer, or work it out with the lambda and save it
        return ICON_CACHE.computeIfAbsent("egg:" + mobId, k -> {
            try {
                // ID → entity type → that type's spawn egg item (if it has one) → a stack of it to draw
                var type = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(mobId));
                if (type.isPresent()) {
                    var egg = SpawnEggItem.byId(type.get());
                    if (egg.isPresent()) return new ItemStack(egg.get().value());
                }
            } catch (Exception ignored) {
                // Not a valid ID: fall through to "no icon"
            }
            return ItemStack.EMPTY;
        });
    }

    /** The item for an ID like "minecraft:iron_sword", or an empty stack if it isn't one. */
    public static ItemStack itemFor(String itemId) {
        if (itemId == null || itemId.isBlank()) return ItemStack.EMPTY;
        return ICON_CACHE.computeIfAbsent("item:" + itemId, k -> {
            try {
                return BuiltInRegistries.ITEM.getOptional(Identifier.parse(itemId))
                        .map(ItemStack::new).orElse(ItemStack.EMPTY);
            } catch (Exception e) {
                return ItemStack.EMPTY; // Identifier.parse throws on text that can't be an ID ("Iron Sword")
            }
        });
    }

    /** True if the ID names a real item (used to turn a field's border red when it doesn't). */
    public static boolean isKnownItem(String itemId) {
        return !itemFor(itemId.trim()).isEmpty();
    }

    /** True if the ID names a real mob (entity type), including this mod's own mobs. */
    public static boolean isKnownMob(String mobId) {
        try {
            return BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(mobId.trim())).isPresent();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * The label for a mob's size setting: "Small" / "Medium" / "Large" for slimes, "Baby" / "Adult"
     * for zombie-like mobs, or empty when it has none. (size: 1, 2, 4 for slimes; -1 baby, 0 adult.)
     */
    public static String variantName(String mobType, @Nullable Integer size) {
        if (size == null) return "";
        boolean isSlime = mobType.equals("minecraft:slime") || mobType.equals(MOD_ID + ":banana_slime");
        boolean isZombieLike = mobType.equals("minecraft:zombie") || mobType.equals("minecraft:zombie_villager")
                || mobType.equals(MOD_ID + ":farmbie_red") || mobType.equals(MOD_ID + ":farmbie_blue");
        if (isSlime) {
            if (size == 1) return "Small";
            if (size == 2) return "Medium";
            if (size == 4) return "Large";
        } else if (isZombieLike) {
            if (size == -1) return "Baby";
            if (size == 0) return "Adult";
        }
        return "";
    }

    /** The mob's in-game name ("Cave Spider"), falling back to a tidied-up ID. */
    public static String mobName(String mobId) {
        try {
            // getDescription is the translated name, so it follows the player's language
            return BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(mobId))
                    .map(type -> type.getDescription().getString())
                    .orElse(prettyId(mobId));
        } catch (Exception e) {
            return prettyId(mobId);
        }
    }

    /** The item's in-game name ("Iron Sword"), falling back to a tidied-up ID. */
    public static String itemName(String itemId) {
        ItemStack stack = itemFor(itemId);
        return stack.isEmpty() ? prettyId(itemId) : stack.getHoverName().getString();
    }

    /**
     * The registered item ID closest to a mistyped one ("sheild" → "minecraft:shield"), for a
     * "did you mean" hint. Remembered per input, so it costs nothing after the first frame.
     */
    public static String closestItemId(String typed) {
        return CLOSEST_CACHE.computeIfAbsent(typed, k -> {
            // Compare only the part after the ":" so "minecraft:" doesn't count as a difference
            String path = k.contains(":") ? k.substring(k.indexOf(':') + 1) : k;
            // Try every item and keep the one needing the fewest letter changes
            String best = "";
            int bestDistance = Integer.MAX_VALUE;
            for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
                int d = editDistance(path, id.getPath());
                if (d < bestDistance) { bestDistance = d; best = id.toString(); }
            }
            // Only suggest something reasonably close: up to 2 changes, or a third of the word if longer
            return bestDistance <= Math.max(2, path.length() / 3) ? best : "";
        });
    }

    /** Number of single-letter edits to turn a into b (Levenshtein distance). */
    private static int editDistance(String a, String b) {
        /* prev[j] = edits to turn the first i-1 letters of a into the first j letters of b;
           cur is the row being worked out for i letters. Only two rows are kept, not a full grid. */
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j; // from "" to j letters: j insertions
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i; // from i letters to "": i deletions
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1; // same letter is free
                // Cheapest of: insert a letter, delete a letter, or swap / keep this letter
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev; prev = cur; cur = tmp; // this row becomes "prev" for the next letter
        }
        return prev[b.length()];
    }
}
