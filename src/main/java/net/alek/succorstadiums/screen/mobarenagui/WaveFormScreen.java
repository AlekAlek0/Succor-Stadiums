package net.alek.succorstadiums.screen.mobarenagui;

import net.alek.succorstadiums.config.Theme;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton.Style;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.alek.succorstadiums.screen.mobarenagui.ui.ThemedField;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The wave editor (board 2 of the mockup): the wave's name, delay and rewards, and a card for
 * each mob in it with a count stepper and edit / duplicate / remove buttons.
 * <p>
 * The editor works on a draft: its own copy of the wave's name, delay, mobs and rewards. Every
 * change (the stepper, remove, Add / Edit Mob, paste, wave rewards) only changes the draft.
 * Save Wave sends the whole draft to the server at once; Back / Cancel throws it away.
 */
public class WaveFormScreen {

    private static final int PAD = 8;
    private static final int ROW_H = 30;
    private static final int ROW_GAP = 3;
    private static final int PITCH = ROW_H + ROW_GAP;
    private static final int BTN = 14;
    // − count + | edit duplicate remove
    private static final int COUNT_W = 24;
    private static final int CONTROLS_W = BTN + COUNT_W + BTN + 6 + BTN * 3 + 4;

    /** What the wave editor asks its owner (MobArenaScreen) to do. */
    public interface Actions {
        /** delaySeconds is null if the field was left blank: "use the arena's default delay". */
        void save(String name, @Nullable Integer delaySeconds,
                  List<ArenaDataPayload.MobEntry> mobs, List<ArenaDataPayload.RewardEntry> rewards);
        void back();
        void openWave(int waveNumber);
        void changeCount(ArenaDataPayload.MobEntry mob, int delta);
        void removeMob(ArenaDataPayload.MobEntry mob);
        void editMob(ArenaDataPayload.MobEntry mob);
        void duplicateMob(ArenaDataPayload.MobEntry mob);
        void addMob();
        void editRewards();
    }

    // What the fields held when the wave was opened, to tell if there are unsaved changes.
    // Kept here (not in the EditBoxes) so typing survives the screen rebuilding its widgets.
    private String originalName = "";
    private String originalDelay = "";
    private List<ArenaDataPayload.MobEntry> originalMobs = List.of();
    private List<ArenaDataPayload.RewardEntry> originalRewards = List.of();
    private String name = "";
    private String delay = "";
    private final List<ArenaDataPayload.MobEntry> mobs = new ArrayList<>();
    private List<ArenaDataPayload.RewardEntry> rewards = List.of();
    private int mobScroll = 0;
    private String message = "";   // a short warning shown in the footer

    private @Nullable ThemedField nameField;
    private @Nullable ThemedField delayField;

    /** Call when a wave is opened in the editor: copies it into the draft. */
    public void open(ArenaDataPayload.WaveEntry wave, int arenaDefaultDelay) {
        originalName = waveLabel(wave);
        originalDelay = String.valueOf(wave.delaySeconds() != null ? wave.delaySeconds() : arenaDefaultDelay);
        originalMobs = List.copyOf(wave.mobs());
        originalRewards = List.copyOf(wave.rewards());
        name = originalName;
        delay = originalDelay;
        mobs.clear();
        mobs.addAll(originalMobs);
        rewards = originalRewards;
        mobScroll = 0;
        message = "";
    }

    /**
     * True when the draft differs from the wave as it was opened. Mobs and rewards are records, and
     * a record's equals() compares every field, so two lists are equal when they hold the same
     * mobs in the same order. Undoing a change (+1 then −1) counts as no change.
     */
    public boolean hasUnsavedChanges() {
        return !name.trim().equals(originalName) || !delay.trim().equals(originalDelay)
                || !mobs.equals(originalMobs) || !rewards.equals(originalRewards);
    }

    // ── The draft ────────────────────────────────────────────────────────────

    /** The draft's mobs, read-only. Change them through the methods below. */
    public List<ArenaDataPayload.MobEntry> mobs() {
        return Collections.unmodifiableList(mobs);
    }

    public List<ArenaDataPayload.RewardEntry> rewards() {
        return rewards;
    }

    public int totalMobs() {
        return mobs.stream().mapToInt(ArenaDataPayload.MobEntry::count).sum();
    }

    public void setRewards(List<ArenaDataPayload.RewardEntry> newRewards) {
        rewards = List.copyOf(newRewards);
    }

    /** Adds a mob. If an identical mob (same everything but count) is already in the wave, adds to its count instead, like the server does. */
    public void addMob(ArenaDataPayload.MobEntry mob) {
        addMobAt(mob, mobs.size());
        message = "";
    }

    /** Swaps a mob for its edited version, in the same place in the list (or merged into an identical mob). */
    public void replaceMob(ArenaDataPayload.MobEntry original, ArenaDataPayload.MobEntry edited) {
        int idx = mobs.indexOf(original);
        if (idx < 0) { addMob(edited); return; }
        mobs.remove(idx);
        addMobAt(edited, idx);
        message = "";
    }

    /** Changes a mob's count; at 0 the mob is taken out of the wave. */
    public void changeCount(ArenaDataPayload.MobEntry mob, int delta) {
        int idx = mobs.indexOf(mob);
        if (idx < 0) return;
        int count = mob.count() + delta;
        if (count <= 0) mobs.remove(idx);
        else mobs.set(idx, withCount(mob, count));
        message = "";
    }

    public void removeMob(ArenaDataPayload.MobEntry mob) {
        mobs.remove(mob);
        message = "";
    }

    private void addMobAt(ArenaDataPayload.MobEntry mob, int at) {
        if (mob.count() <= 0) return;
        for (int i = 0; i < mobs.size(); i++) {
            ArenaDataPayload.MobEntry m = mobs.get(i);
            if (sameMob(m, mob)) {
                mobs.set(i, withCount(m, m.count() + mob.count()));
                return;
            }
        }
        mobs.add(Math.clamp(at, 0, mobs.size()), mob);
    }

    /** The same test the server uses (WaveMob.matches) to merge mobs: everything but the count. */
    private static boolean sameMob(ArenaDataPayload.MobEntry a, ArenaDataPayload.MobEntry b) {
        return a.mobType().equalsIgnoreCase(b.mobType())
                && Objects.equals(a.size(), b.size())
                && Objects.equals(a.ridingMob(), b.ridingMob())
                && Objects.equals(a.mainHandItem(), b.mainHandItem())
                && Objects.equals(a.offHandItem(), b.offHandItem())
                && Objects.equals(a.armorItems(), b.armorItems())
                && Objects.equals(a.potionEffects(), b.potionEffects())
                && Objects.equals(a.enchantments(), b.enchantments());
    }

    private static ArenaDataPayload.MobEntry withCount(ArenaDataPayload.MobEntry m, int count) {
        return new ArenaDataPayload.MobEntry(m.mobType(), count, m.size(), m.ridingMob(),
                m.mainHandItem(), m.offHandItem(), m.armorItems(), m.potionEffects(), m.enchantments());
    }

    static String waveLabel(ArenaDataPayload.WaveEntry w) {
        return w.name() != null && !w.name().isEmpty() ? w.name() : "Wave " + w.waveNumber();
    }

    // ── Layout ───────────────────────────────────────────────────────────────

    private static int fieldsY(int guiTop)    { return guiTop + 44; }
    private static int mobsHeadY(int guiTop)  { return guiTop + 72; }
    private static int listTop(int guiTop)    { return guiTop + 90; }
    private static int footerY(int guiTop, int guiHeight) { return guiTop + guiHeight - 22; }
    private static int listBottom(int guiTop, int guiHeight) { return footerY(guiTop, guiHeight) - 8; }
    private static int visibleRows(int guiTop, int guiHeight) {
        return Math.max(1, (listBottom(guiTop, guiHeight) - listTop(guiTop) + ROW_GAP) / PITCH);
    }

    // ── Widgets ──────────────────────────────────────────────────────────────

    public void buildWidgets(Consumer<AbstractWidget> add, Font font,
                             int dx, int dw, int guiTop, int guiHeight,
                             ArenaDataPayload.ArenaEntry arena, ArenaDataPayload.WaveEntry wave,
                             Actions actions) {
        int left = dx + PAD;
        int right = dx + dw - PAD;

        // ── Header: back, and previous / next wave ──
        int backW = FlatButton.fitWidth(font, "Waves", Icon.CHEVRON_LEFT);
        add.accept(FlatButton.of(left, guiTop + 6, backW, 16, "Waves", Icon.CHEVRON_LEFT, Style.NORMAL, actions::back)
                .tooltip("Back to the wave list (Esc). Asks first if you have unsaved changes."));

        int total = arena.waves().size();
        String pos = wave.waveNumber() + " / " + total;
        int posW = font.width(pos) + 8;
        FlatButton next = FlatButton.of(right - 16, guiTop + 6, 16, 16, "", Icon.CHEVRON_RIGHT, Style.NORMAL,
                () -> switchWave(wave.waveNumber() + 1, actions));
        next.active = wave.waveNumber() < total;
        add.accept(next.tooltip("Next wave"));
        FlatButton prev = FlatButton.of(right - 16 - posW - 16, guiTop + 6, 16, 16, "", Icon.CHEVRON_LEFT, Style.NORMAL,
                () -> switchWave(wave.waveNumber() - 1, actions));
        prev.active = wave.waveNumber() > 1;
        add.accept(prev.tooltip("Previous wave"));

        // ── Name, delay, rewards ──
        int fy = fieldsY(guiTop);
        int colW = (right - left - 16) / 4;
        nameField = new ThemedField(font, "wave.name", left, fy, colW * 2, 16, "Wave name");
        nameField.setMaxLength(24);
        nameField.setValue(name);
        nameField.setResponder(text -> name = text);
        add.accept(nameField);

        delayField = new ThemedField(font, "wave.delay", left + colW * 2 + 8, fy, colW, 16, "Default").suffix("sec");
        delayField.setMaxLength(6);
        delayField.setValue(delay);
        delayField.setResponder(text -> delay = text);
        add.accept(delayField);

        int rx = left + colW * 3 + 16;
        String rewardsLabel = "Wave rewards (" + rewards.size() + ")";
        add.accept(FlatButton.of(rx, fy, right - rx, 16, rewardsLabel, Icon.GIFT, Style.NORMAL, actions::editRewards)
                .tooltip("Items, XP or advancements given when this wave is cleared"));

        // ── Mobs header: Add Mob ──
        int addW = FlatButton.fitWidth(font, "Add Mob", Icon.PLUS);
        add.accept(FlatButton.of(right - addW, mobsHeadY(guiTop), addW, 14, "Add Mob", Icon.PLUS, Style.PRIMARY, actions::addMob));

        // ── One row of buttons per visible mob card ──
        int visible = visibleRows(guiTop, guiHeight);
        mobScroll = Math.clamp(mobScroll, 0, Math.max(0, mobs.size() - visible));
        int rowW = right - left - 4;
        for (int i = mobScroll; i < Math.min(mobs.size(), mobScroll + visible); i++) {
            ArenaDataPayload.MobEntry mob = mobs.get(i);
            int y = listTop(guiTop) + (i - mobScroll) * PITCH + (ROW_H - BTN) / 2;
            int bx = left + rowW - 5 - CONTROLS_W;

            add.accept(new FlatButton(bx, y, BTN, BTN, "", Icon.MINUS, Style.NORMAL,
                    input -> actions.changeCount(mob, -step(input)))
                    .tooltip("Remove one (Shift: 5, Ctrl: 10). At 0 the mob is removed."));
            bx += BTN + COUNT_W;
            add.accept(new FlatButton(bx, y, BTN, BTN, "", Icon.PLUS, Style.NORMAL,
                    input -> actions.changeCount(mob, step(input)))
                    .tooltip("Add one (Shift: 5, Ctrl: 10)"));
            bx += BTN + 6;
            add.accept(FlatButton.of(bx, y, BTN, BTN, "", Icon.PENCIL, Style.GHOST, () -> actions.editMob(mob))
                    .tooltip("Edit mob"));
            bx += BTN + 2;
            add.accept(FlatButton.of(bx, y, BTN, BTN, "", Icon.COPY, Style.GHOST, () -> actions.duplicateMob(mob))
                    .tooltip("Duplicate: opens Add Mob filled in with this mob, to make a variation"));
            bx += BTN + 2;
            add.accept(FlatButton.of(bx, y, BTN, BTN, "", Icon.TRASH, Style.GHOST, () -> actions.removeMob(mob))
                    .tooltip("Remove this mob from the wave"));
        }

        // ── Footer: Cancel / Save Wave ──
        int by = footerY(guiTop, guiHeight);
        int saveW = FlatButton.fitWidth(font, "Save Wave", Icon.CHECK);
        add.accept(FlatButton.of(right - saveW, by, saveW, 16, "Save Wave", Icon.CHECK, Style.PRIMARY, () -> trySave(actions)));
        add.accept(FlatButton.of(right - saveW - 4 - 50, by, 50, 16, "Cancel", null, Style.NORMAL, actions::back));
    }

    /** How much a stepper click changes the count: Shift = 5, Ctrl = 10, otherwise 1. */
    private static int step(InputWithModifiers input) {
        if (input.hasControlDown()) return 10;
        if (input.hasShiftDown()) return 5;
        return 1;
    }

    private void switchWave(int waveNumber, Actions actions) {
        if (hasUnsavedChanges()) {
            message = "Save or cancel your changes first.";
            return;
        }
        actions.openWave(waveNumber);
    }

    private void trySave(Actions actions) {
        String n = name.trim();
        String d = delay.trim();
        Integer seconds = null;
        if (!d.isEmpty()) {
            try {
                seconds = Integer.parseInt(d);
            } catch (NumberFormatException e) {
                message = "Delay must be a whole number of seconds.";
                return;
            }
            if (seconds < 0) {
                message = "Delay can't be negative.";
                return;
            }
        }
        message = "";
        actions.save(n, seconds, List.copyOf(mobs), rewards);
    }

    /** True if the point is inside the mob list area (cards or the empty space below them). */
    public boolean isOverMobList(double mx, double my, int dx, int dw, int guiTop, int guiHeight) {
        return mx >= dx + PAD && mx < dx + dw - PAD && my >= listTop(guiTop) && my < listBottom(guiTop, guiHeight);
    }

    /** Index in mobs() of the mob card under the mouse, or -1 (used by the right-click menu). */
    public int mobAt(double mx, double my, int dx, int dw, int guiTop, int guiHeight) {
        if (!isOverMobList(mx, my, dx, dw, guiTop, guiHeight)) return -1;
        int rel = (int) (my - listTop(guiTop));
        if (rel % PITCH >= ROW_H) return -1; // the gap between cards
        int idx = mobScroll + rel / PITCH;
        return idx < mobs.size() && idx < mobScroll + visibleRows(guiTop, guiHeight) ? idx : -1;
    }

    public boolean mouseScrolled(double mx, double my, double vertical,
                                 int dx, int dw, int guiTop, int guiHeight, Runnable rebuild) {
        if (mx < dx || mx >= dx + dw || my < listTop(guiTop) || my >= listBottom(guiTop, guiHeight)) {
            return false;
        }
        int max = Math.max(0, mobs.size() - visibleRows(guiTop, guiHeight));
        int next = (int) Math.clamp(mobScroll - vertical, 0, max);
        if (next != mobScroll) {
            mobScroll = next;
            rebuild.run();
        }
        return true;
    }

    // ── Rendering ────────────────────────────────────────────────────────────

    public void render(GuiGraphicsExtractor g, Font font, Theme t,
                       int dx, int dw, int guiTop, int guiHeight,
                       ArenaDataPayload.ArenaEntry arena, ArenaDataPayload.WaveEntry wave, int hoveredMob) {
        int left = dx + PAD;
        int right = dx + dw - PAD;

        // ── Header: "Arena ›  Wave 2 · Name" ──
        int backW = FlatButton.fitWidth(font, "Waves", Icon.CHEVRON_LEFT);
        int tx = left + backW + 10;
        String pos = wave.waveNumber() + " / " + arena.waves().size();
        int posW = font.width(pos) + 8;
        int titleMax = right - 16 - posW - 16 - 8 - tx;
        String crumbShown = ArenaUi.truncate(font, arena.name(), Math.max(30, titleMax / 3));
        String crumb = crumbShown + " › ";
        g.text(font, crumb, tx, guiTop + 10, t.subtext.getRGB(), false);
        ArenaUi.noteCut(font, arena.name(), crumbShown, tx, guiTop + 10);
        tx += font.width(crumb);
        String fullTitle = "Wave " + wave.waveNumber() + " · " + waveLabel(wave);
        String title = ArenaUi.truncate(font, fullTitle, right - 16 - posW - 16 - 8 - tx);
        g.text(font, Component.literal(title).withStyle(ChatFormatting.BOLD), tx, guiTop + 10, t.header.getRGB(), false);
        ArenaUi.noteCut(font, fullTitle, title, tx, guiTop + 10);
        g.centeredText(font, pos, right - 16 - posW / 2, guiTop + 10, t.subtext.getRGB());
        g.fill(dx, guiTop + 28, dx + dw, guiTop + 29, ArenaUi.divider(t));

        // ── Field labels ──
        int colW = (right - left - 16) / 4;
        int ly = fieldsY(guiTop) - 10;
        g.text(font, "Wave name", left, ly, t.subtext.getRGB(), false);
        g.text(font, "Delay before wave", left + colW * 2 + 8, ly, t.subtext.getRGB(), false);
        g.fill(dx, guiTop + 66, dx + dw, guiTop + 67, ArenaUi.divider(t));

        // ── Mobs header ──
        int totalMobs = totalMobs();
        int hy = mobsHeadY(guiTop) + 3;
        g.text(font, Component.literal("Mobs").withStyle(ChatFormatting.BOLD), left, hy, t.header.getRGB(), false);
        g.text(font, totalMobs + " total · " + mobs.size() + (mobs.size() == 1 ? " entry" : " entries"),
                left + font.width("Mobs") + 10, hy, t.subtext.getRGB(), false);

        // ── Mob cards ──
        int top = listTop(guiTop);
        int visible = visibleRows(guiTop, guiHeight);
        int rowW = right - left - 4;
        if (mobs.isEmpty()) {
            int cy = top + (listBottom(guiTop, guiHeight) - top) / 2 - 10;
            g.centeredText(font, Component.literal("No mobs yet").withStyle(ChatFormatting.BOLD), dx + dw / 2, cy, t.header.getRGB());
            g.centeredText(font, "Add one with Add Mob.", dx + dw / 2, cy + 14, t.subtext.getRGB());
        }
        for (int i = mobScroll; i < Math.min(mobs.size(), mobScroll + visible); i++) {
            drawMobCard(g, font, t, mobs.get(i), left, top + (i - mobScroll) * PITCH, rowW, i == hoveredMob);
        }
        ArenaUi.scrollbar(g, t, left + rowW + 2, top, visible * PITCH - ROW_GAP, mobs.size(), visible, mobScroll);

        // ── Footer: unsaved changes or the stepper hint ──
        int fy = footerY(guiTop, guiHeight);
        g.fill(dx, fy - 5, dx + dw, fy - 4, ArenaUi.divider(t));
        int textMax = dw - PAD * 2 - 130;
        if (!message.isEmpty()) {
            ArenaUi.text(g, font, message, textMax, left, fy + 4, t.danger.getRGB());
        } else if (hasUnsavedChanges()) {
            ArenaUi.unsavedNote(g, font, t, left, fy + 4);
        } else {
            ArenaUi.text(g, font, "Click a mob to edit it · Shift-click − / + to change by 5, Ctrl-click by 10 · Right-click a mob for more", textMax, left, fy + 4, t.subtext.getRGB());
        }
    }

    private void drawMobCard(GuiGraphicsExtractor g, Font font, Theme t, ArenaDataPayload.MobEntry mob,
                             int x, int y, int w, boolean hot) {
        // Lit up under the mouse, like wave rows: clicking the card opens Edit Mob
        int base = ArenaUi.mix(t.panel.getRGB(), t.bg.getRGB(), 0.5f);
        ArenaUi.box(g, x, y, w, ROW_H, hot ? ArenaUi.hover(t, base) : base, hot ? t.border.getRGB() : ArenaUi.divider(t));

        // Spawn egg in a little square
        ArenaUi.box(g, x + 5, y + 5, 20, 20, ArenaUi.field(t), ArenaUi.divider(t));
        ItemStack egg = ArenaUi.spawnEggFor(mob.mobType());
        if (!egg.isEmpty()) g.item(egg, x + 7, y + 7);
        else g.centeredText(font, "?", x + 15, y + 11, t.subtext.getRGB());

        int textX = x + 31;
        int textEnd = x + w - 5 - CONTROLS_W - 8;

        // Name and variant
        String name = ArenaUi.truncate(font, ArenaUi.mobName(mob.mobType()), textEnd - textX - 40);
        g.text(font, Component.literal(name).withStyle(ChatFormatting.BOLD), textX, y + 5, t.header.getRGB(), false);
        ArenaUi.noteCut(font, ArenaUi.mobName(mob.mobType()), name, textX, y + 5);
        String variant = ArenaUi.variantName(mob.mobType(), mob.size());
        if (!variant.isEmpty()) {
            int vx = textX + font.width(Component.literal(name).withStyle(ChatFormatting.BOLD)) + 5;
            ArenaUi.chip(g, font, t, vx, y + 3, variant);
        }

        // Tags: equipment, effects, enchantments, riding
        List<Tag> tags = describe(mob.mainHandItem(), mob.offHandItem(), mob.armorItems(),
                mob.potionEffects(), mob.enchantments(), mob.ridingMob());
        drawTags(g, font, t, tags, textX, y + 17, textEnd);

        // Count between the − and + buttons
        int cx = x + w - 5 - CONTROLS_W + BTN;
        g.fill(cx, y + (ROW_H - BTN) / 2, cx + COUNT_W, y + (ROW_H + BTN) / 2, ArenaUi.field(t));
        g.centeredText(font, String.valueOf(mob.count()), cx + COUNT_W / 2, y + (ROW_H - 8) / 2, t.header.getRGB());
    }

    // ── Mob description tags, shared with the Add Mob preview ────────────────

    public enum TagKind { GEAR, EFFECT, ENCHANT, RIDE }

    public record Tag(String text, TagKind kind) {
        public int color(Theme t) {
            return switch (kind) {
                case GEAR -> t.text.getRGB();
                case EFFECT -> t.accent.getRGB();
                case ENCHANT -> ArenaUi.mix(t.accent.getRGB(), t.success.getRGB(), 0.5f);
                case RIDE -> t.warning.getRGB();
            };
        }
    }

    private static final String[] ARMOR_SLOTS = {"Helmet", "Chestplate", "Leggings", "Boots"};

    /** Short tags describing a mob's gear, e.g. "Main hand: Bow", "Speed I · infinite". */
    public static List<Tag> describe(@Nullable String mainHand, @Nullable String offHand, @Nullable List<String> armor,
                                     @Nullable String effects, @Nullable String enchants, @Nullable String riding) {
        List<Tag> tags = new ArrayList<>();
        if (notBlank(mainHand)) tags.add(new Tag("Main hand: " + ArenaUi.itemName(mainHand), TagKind.GEAR));
        if (notBlank(offHand)) tags.add(new Tag("Off hand: " + ArenaUi.itemName(offHand), TagKind.GEAR));

        if (armor != null && !armor.isEmpty()) {
            String material = fullSetMaterial(armor);
            if (material != null) {
                tags.add(new Tag("Full " + ArenaUi.prettyId(material) + " Armor", TagKind.GEAR));
            } else {
                for (int s = 0; s < Math.min(armor.size(), ARMOR_SLOTS.length); s++) {
                    if (notBlank(armor.get(s))) tags.add(new Tag(ARMOR_SLOTS[s] + ": " + ArenaUi.itemName(armor.get(s)), TagKind.GEAR));
                }
            }
        }

        if (notBlank(effects)) {
            for (String e : effects.split(",")) {
                String[] parts = e.trim().split(":");
                if (parts.length < 3) continue;
                String amp = parts[parts.length - 1];
                String dur = parts[parts.length - 2];
                String id = String.join(":", Arrays.copyOfRange(parts, 0, parts.length - 2));
                tags.add(new Tag(effectText(id, dur, amp), TagKind.EFFECT));
            }
        }

        if (notBlank(enchants)) {
            for (String e : enchants.split(",")) {
                String[] parts = e.trim().split(":");
                if (parts.length < 3) continue;
                String lvl = parts[parts.length - 1];
                String target = parts[0];
                String id = String.join(":", Arrays.copyOfRange(parts, 1, parts.length - 1));
                tags.add(new Tag(enchantText(id, lvl, target), TagKind.ENCHANT));
            }
        }

        if (notBlank(riding)) tags.add(new Tag("Riding: " + ArenaUi.mobName(riding), TagKind.RIDE));
        return tags;
    }

    /** "Speed I · infinite" / "Strength II · 60s". */
    public static String effectText(String id, String duration, String amplifier) {
        String level;
        try {
            level = ArenaUi.roman(Integer.parseInt(amplifier.trim()));
        } catch (NumberFormatException e) {
            level = amplifier;
        }
        boolean infinite = "-1".equals(duration) || "0".equals(duration);
        return ArenaUi.prettyId(id) + " " + level + " · " + (infinite ? "infinite" : duration + "s");
    }

    /** "Sharpness II on main hand". */
    public static String enchantText(String id, String level, String targetKey) {
        String lvl;
        try {
            lvl = ArenaUi.roman(Integer.parseInt(level.trim()));
        } catch (NumberFormatException e) {
            lvl = level;
        }
        String target = targetKey;
        for (int i = 0; i < AddMobScreen.ENCHANT_TARGET_KEYS.length; i++) {
            if (AddMobScreen.ENCHANT_TARGET_KEYS[i].equals(targetKey)) target = AddMobScreen.ENCHANT_TARGETS[i];
        }
        return ArenaUi.prettyId(id) + " " + lvl + " on " + target.toLowerCase();
    }

    /** "diamond" when all four armor pieces are diamond, otherwise null. */
    private static @Nullable String fullSetMaterial(List<String> armor) {
        if (armor.size() < 4) return null;
        String[] suffixes = {"_helmet", "_chestplate", "_leggings", "_boots"};
        String material = null;
        for (int i = 0; i < 4; i++) {
            String id = armor.get(i);
            if (id == null || !id.endsWith(suffixes[i])) return null;
            String m = id.substring(0, id.length() - suffixes[i].length());
            if (material == null) material = m;
            else if (!material.equals(m)) return null;
        }
        return material;
    }

    private static boolean notBlank(@Nullable String s) {
        return s != null && !s.isBlank();
    }

    /** Draws tags left to right on one line; what doesn't fit becomes "+N". */
    public static void drawTags(GuiGraphicsExtractor g, Font font, Theme t, List<Tag> tags, int x, int y, int maxX) {
        int shown = 0;
        for (Tag tag : tags) {
            int w = font.width(tag.text()) + 6;
            int remaining = tags.size() - shown;
            int reserve = remaining > 1 ? font.width("+" + (remaining - 1)) + 4 : 0;
            if (x + w + reserve > maxX) {
                g.text(font, "+" + remaining, x, y + 1, t.subtext.getRGB(), false);
                return;
            }
            ArenaUi.box(g, x, y, w, 10, ArenaUi.field(t), ArenaUi.divider(t));
            g.text(font, tag.text(), x + 3, y + 1, tag.color(t), false);
            x += w + 3;
            shown++;
        }
    }
}
