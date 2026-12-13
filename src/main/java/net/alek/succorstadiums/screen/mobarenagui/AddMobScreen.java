package net.alek.succorstadiums.screen.mobarenagui;

import net.alek.succorstadiums.config.Theme;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton.Style;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.alek.succorstadiums.screen.mobarenagui.ui.SuggestionDropdown;
import net.alek.succorstadiums.screen.mobarenagui.ui.ThemedField;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static net.alek.succorstadiums.SuccorStadiums.MOD_ID;

/**
 * The Add / Edit Mob form (board 3 of the mockup): Basics, Equipment, collapsible Potion effects,
 * Enchantments and Riding sections on the left, and a live preview on the right.
 * <p>
 * The owning MobArenaScreen calls {@link #buildWidgets} from rebuildWidgets(), {@link #render}
 * before the widgets are drawn, {@link #renderDropdown} after them (so the suggestion list sits on
 * top), and forwards key, click and scroll events while this form is open.
 * <p>
 * Everything typed is kept in plain String fields (savedMobType, savedMainHand, ...), not only in
 * the text boxes, because the screen throws its widgets away and makes new ones on every rebuild.
 */
public class AddMobScreen {

    private static final int PAD = 8;
    private static final int MAX_VISIBLE_SUGGESTIONS = 8;

    public static final String[] ENCHANT_TARGETS     = {"Main Hand", "Off Hand", "Helmet", "Chestplate", "Leggings", "Boots"};
    public static final String[] ENCHANT_TARGET_KEYS = {"mainhand",  "offhand",  "helmet", "chestplate", "leggings", "boots"};

    private static final String[] EQUIP_SLOTS = {"Main hand", "Off hand", "Helmet", "Chestplate", "Leggings", "Boots"};

    /** Fired when the user presses Add / Save with valid input. */
    public interface SubmitListener {
        void onSubmit(String mobType, int count, Integer size, String ridingMob,
                      String mainHandItem, String offHandItem, List<String> armorItems,
                      String potionEffects, String enchantments);
    }

    // ── Form state ───────────────────────────────────────────────────────────

    private boolean editMode = false;
    private int originalCount = 0;   // count of the mob being edited, for the "wave will have" line
    private String originalForm = ""; // the form as Edit Mob opened it (see formState()), to tell if there are unsaved changes

    private boolean showEffects = false;
    private boolean showEnchants = false;
    private boolean showRiding = false;

    /** Each entry: {effectId, durationSeconds, amplifier} */
    private final List<String[]> potionEffectEntries = new ArrayList<>();
    /** Each entry: {enchantId, level, targetKey} */
    private final List<String[]> enchantmentEntries  = new ArrayList<>();
    private int pendingEnchantTargetIndex = 0;

    private String savedMobType = "";
    private String savedMobCount = "";
    private String savedMobVariant = "";
    private String validationError = "";

    /** Main hand, offhand, helmet, chestplate, leggings, boots. */
    private final String[] savedEquip = {"", "", "", "", "", ""};
    private String savedRidingMob = "";

    private String pendingPotionId = "";
    private String pendingPotionDuration = "";
    private String pendingPotionAmplifier = "";
    private String pendingEnchantId = "";
    private String pendingEnchantLevel = "";

    // ── Built every rebuild ──────────────────────────────────────────────────

    /** Labels and headings, drawn clipped to the scrolling area. Positions already include the scroll. */
    private interface Draw { void draw(GuiGraphicsExtractor g, Font font, Theme t); }
    private final List<Draw> draws = new ArrayList<>();
    private final List<SuggestionManager> managers = new ArrayList<>();

    private int scroll = 0;
    private int contentHeight = 0;
    private int clipTop, clipBottom, formLeft, formRight, guiBottom;
    private @Nullable SubmitListener onSubmit;
    private @Nullable Runnable rebuild;

    // ── Mob kinds with a variant choice ──────────────────────────────────────

    private static boolean isSlime(String type) {
        return type.equals("minecraft:slime") || type.equals(MOD_ID + ":banana_slime");
    }

    private static boolean isZombieLike(String type) {
        return type.equals("minecraft:zombie") || type.equals("minecraft:zombie_villager")
                || type.equals(MOD_ID + ":farmbie") || type.equals(MOD_ID + ":farmbie_blue");
    }

    /** Variant buttons for a mob type: {label, key} pairs, or none. */
    private static String[][] variantOptions(String type) {
        if (isSlime(type)) return new String[][]{{"Small", "small"}, {"Medium", "medium"}, {"Large", "large"}};
        if (isZombieLike(type)) return new String[][]{{"Baby", "baby"}, {"Adult", "adult"}};
        return new String[0][];
    }

    // ── Layout ───────────────────────────────────────────────────────────────

    private static int previewWidth(int dw) {
        return dw >= 380 ? Math.clamp(dw / 3, 110, 150) : 0;
    }

    private static int footerY(int guiTop, int guiHeight) {
        return guiTop + guiHeight - 22;
    }

    /** Adds the widget only if it is fully inside the scrolling area (widgets can't be clipped). */
    private <T extends AbstractWidget> T place(Consumer<AbstractWidget> add, T widget) {
        if (widget.getY() >= clipTop && widget.getY() + widget.getHeight() <= clipBottom) add.accept(widget);
        return widget;
    }

    private void label(String text, int x, int y) {
        draws.add((g, font, t) -> g.text(font, text, x, y, t.subtext.getRGB(), false));
    }

    private void heading(String text, int x, int y) {
        draws.add((g, font, t) -> g.text(font, Component.literal(text).withStyle(ChatFormatting.BOLD), x, y, t.header.getRGB(), false));
    }

    // ── Widgets ──────────────────────────────────────────────────────────────

    public void buildWidgets(Consumer<AbstractWidget> add, Font font,
                             int dx, int dw, int guiTop, int guiHeight,
                             int waveNumber, SubmitListener onSubmit,
                             Runnable onCancel, Runnable rebuildScreen) {
        this.onSubmit = onSubmit;
        this.rebuild = rebuildScreen;
        draws.clear();
        managers.clear();

        int previewW = previewWidth(dw);
        formLeft = dx + PAD;
        formRight = dx + dw - previewW - PAD;
        clipTop = guiTop + 30;
        clipBottom = footerY(guiTop, guiHeight) - 6;
        guiBottom = guiTop + guiHeight;
        int avail = formRight - formLeft - 4; // room for the scrollbar

        // ── Header: back to the wave ──
        String backLabel = "Wave " + waveNumber;
        add.accept(FlatButton.of(formLeft, guiTop + 6, FlatButton.fitWidth(font, backLabel, Icon.CHEVRON_LEFT), 16,
                backLabel, Icon.CHEVRON_LEFT, Style.NORMAL, onCancel).tooltip("Back to the wave (Esc)"));

        int y = clipTop + 6 - scroll;

        // ── Basics: mob type, count, variant ──
        heading("Basics", formLeft, y);
        y += 13;
        String[][] variants = variantOptions(savedMobType.trim());
        int countW = 40;
        int variantW = variants.length == 0 ? 0 : Math.min(150, avail / 3);
        int typeW = avail - countW - 8 - (variantW > 0 ? variantW + 8 : 0);
        int countX = formLeft + typeW + 8;
        int variantX = countX + countW + 8;
        label("Mob type", formLeft, y);
        label("Count", countX, y);
        if (variantW > 0) label("Variant", variantX, y);
        y += 10;

        ThemedField typeField = place(add, new ThemedField(font, "mob.type", formLeft, y, typeW, 18, "e.g. minecraft:zombie", 17));
        typeField.setValue(savedMobType);
        typeField.setIcon(ArenaUi.spawnEggFor(savedMobType.trim()));
        typeField.setError(!savedMobType.isBlank() && !ArenaUi.isKnownMob(savedMobType));
        SuggestionManager typeSuggestions = suggestions(typeField, BuiltInRegistries.ENTITY_TYPE);
        typeField.setResponder(text -> {
            boolean hadVariants = variantOptions(savedMobType.trim()).length > 0;
            String oldKind = kindOf(savedMobType.trim());
            savedMobType = text;
            typeSuggestions.filterSuggestions(text);
            typeField.setIcon(ArenaUi.spawnEggFor(text.trim()));
            typeField.setError(!text.isBlank() && !ArenaUi.isKnownMob(text));
            // A different kind of mob has different variant buttons: rebuild to show them
            if (!oldKind.equals(kindOf(text.trim()))) {
                savedMobVariant = "";
                if (hadVariants || variantOptions(text.trim()).length > 0) rebuildScreen.run();
            }
        });

        ThemedField countField = place(add, new ThemedField(font, "mob.count", countX, y, countW, 18, "1"));
        countField.setMaxLength(5);
        countField.setValue(savedMobCount);
        countField.setResponder(text -> savedMobCount = text);

        if (variantW > 0) {
            int bw = variantW / variants.length;
            for (int i = 0; i < variants.length; i++) {
                String key = variants[i][1];
                int w = i == variants.length - 1 ? variantW - bw * i : bw;
                place(add, FlatButton.of(variantX + bw * i, y, w, 18, variants[i][0], null,
                        savedMobVariant.equals(key) ? Style.PRIMARY : Style.NORMAL,
                        () -> { savedMobVariant = key; rebuildScreen.run(); }));
            }
        }
        y += 18 + 12;

        // ── Equipment: 3 × 2 grid ──
        heading("Equipment", formLeft, y);
        y += 13;
        int colW = (avail - 16) / 3;
        for (int i = 0; i < EQUIP_SLOTS.length; i++) {
            final int slot = i;
            int fx = formLeft + (i % 3) * (colW + 8);
            int fy = y + (i / 3) * 32;
            label(EQUIP_SLOTS[i], fx, fy);
            ThemedField f = place(add, new ThemedField(font, "equip." + i, fx, fy + 10, colW, 18, "Empty", 17));
            f.setValue(savedEquip[i]);
            updateItemField(f, savedEquip[i]);
            SuggestionManager s = suggestions(f, BuiltInRegistries.ITEM);
            f.setResponder(text -> {
                savedEquip[slot] = text;
                s.filterSuggestions(text);
                updateItemField(f, text);
            });
        }
        y += 64 + 8;

        // ── Potion effects ──
        place(add, FlatButton.of(formLeft, y, avail, 16, "Potion effects",
                showEffects ? Icon.CHEVRON_DOWN : Icon.CHEVRON_RIGHT, Style.ROW,
                () -> { showEffects = !showEffects; rebuildScreen.run(); })
                .rightText(() -> potionEffectEntries.isEmpty() ? "None" : String.valueOf(potionEffectEntries.size())));
        y += 16 + 4;
        if (showEffects) y = buildEffects(add, font, y, avail, rebuildScreen);

        // ── Enchantments ──
        place(add, FlatButton.of(formLeft, y, avail, 16, "Enchantments",
                showEnchants ? Icon.CHEVRON_DOWN : Icon.CHEVRON_RIGHT, Style.ROW,
                () -> { showEnchants = !showEnchants; rebuildScreen.run(); })
                .rightText(() -> enchantmentEntries.isEmpty() ? "None" : String.valueOf(enchantmentEntries.size())));
        y += 16 + 4;
        if (showEnchants) y = buildEnchants(add, font, y, avail, rebuildScreen);

        // ── Riding ──
        place(add, FlatButton.of(formLeft, y, avail, 16, "Riding",
                showRiding ? Icon.CHEVRON_DOWN : Icon.CHEVRON_RIGHT, Style.ROW,
                () -> { showRiding = !showRiding; rebuildScreen.run(); })
                .rightText(() -> savedRidingMob.isBlank() ? "None" : ArenaUi.mobName(savedRidingMob.trim())));
        y += 16 + 4;
        if (showRiding) {
            label("Mob it rides", formLeft + 2, y);
            y += 10;
            ThemedField ride = place(add, new ThemedField(font, "riding", formLeft, y, Math.min(avail, 220), 18, "e.g. minecraft:chicken", 17));
            ride.setValue(savedRidingMob);
            ride.setIcon(ArenaUi.spawnEggFor(savedRidingMob.trim()));
            ride.setError(!savedRidingMob.isBlank() && !ArenaUi.isKnownMob(savedRidingMob));
            SuggestionManager s = suggestions(ride, BuiltInRegistries.ENTITY_TYPE);
            ride.setResponder(text -> {
                savedRidingMob = text;
                s.filterSuggestions(text);
                ride.setIcon(ArenaUi.spawnEggFor(text.trim()));
                ride.setError(!text.isBlank() && !ArenaUi.isKnownMob(text));
            });
            y += 18 + 6;
        }

        // How tall everything is, so scrolling stops at the end
        contentHeight = y + scroll - (clipTop + 6) + 4;
        int maxScroll = Math.max(0, contentHeight - (clipBottom - clipTop));
        if (scroll > maxScroll) {
            scroll = maxScroll;
            rebuildScreen.run(); // lay out again with the corrected scroll
            return;
        }

        // ── Footer: Cancel / Add to Wave ──
        int by = footerY(guiTop, guiHeight);
        int right = dx + dw - PAD;
        String submitLabel = editMode ? "Save Mob" : "Add to Wave";
        int sw = FlatButton.fitWidth(font, submitLabel, Icon.CHECK);
        add.accept(FlatButton.of(right - sw, by, sw, 16, submitLabel, Icon.CHECK, Style.PRIMARY, this::trySubmit));
        add.accept(FlatButton.of(right - sw - 4 - 50, by, 50, 16, "Cancel", null, Style.NORMAL, onCancel));
    }

    private static String kindOf(String type) {
        return isSlime(type) ? "slime" : isZombieLike(type) ? "zombie" : "";
    }

    private static void updateItemField(ThemedField f, String text) {
        f.setIcon(ArenaUi.itemFor(text.trim()));
        f.setError(!text.isBlank() && !ArenaUi.isKnownItem(text));
    }

    private SuggestionManager suggestions(ThemedField field, Registry<?> registry) {
        SuggestionManager m = new SuggestionManager(field, registry, MAX_VISIBLE_SUGGESTIONS);
        managers.add(m);
        return m;
    }

    private int buildEffects(Consumer<AbstractWidget> add, Font font, int y, int avail, Runnable rebuildScreen) {
        // Effects already added, one per line
        for (int i = 0; i < potionEffectEntries.size(); i++) {
            final int idx = i;
            String[] e = potionEffectEntries.get(i);
            String text = WaveFormScreen.effectText(e[0], e[1], e[2]);
            int ty = y;
            draws.add((g, f, t) -> g.text(f, ArenaUi.truncate(f, text, avail - 24), formLeft + 4, ty + 2, t.accent.getRGB(), false));
            place(add, FlatButton.of(formLeft + avail - 12, y, 12, 12, "", Icon.CROSS, Style.GHOST,
                    () -> { potionEffectEntries.remove(idx); rebuildScreen.run(); }).tooltip("Remove effect"));
            y += 13;
        }

        // A row for the next effect
        int addW = 40;
        int unit = (avail - addW - 12) / 4;
        int durX = formLeft + unit * 2 + 4;
        int ampX = durX + unit + 4;
        label("Effect", formLeft, y);
        label("Duration", durX, y);
        label("Level", ampX, y);
        y += 10;

        ThemedField id = place(add, new ThemedField(font, "effect.id", formLeft, y, unit * 2, 16, "e.g. minecraft:speed"));
        id.setValue(pendingPotionId);
        SuggestionManager s = suggestions(id, BuiltInRegistries.MOB_EFFECT);
        id.setResponder(text -> { pendingPotionId = text; s.filterSuggestions(text); });

        ThemedField dur = place(add, new ThemedField(font, "effect.duration", durX, y, unit, 16, "60 / inf"));
        dur.setMaxLength(8);
        dur.setValue(pendingPotionDuration);
        dur.setResponder(text -> pendingPotionDuration = text);

        ThemedField amp = place(add, new ThemedField(font, "effect.level", ampX, y, unit, 16, "1"));
        amp.setMaxLength(3);
        amp.setValue(pendingPotionAmplifier);
        amp.setResponder(text -> pendingPotionAmplifier = text);

        place(add, FlatButton.of(formLeft + avail - addW, y, addW, 16, "Add", Icon.PLUS, Style.NORMAL, this::addPendingEffect)
                .tooltip("Add this effect (Enter)"));
        return y + 16 + 8;
    }

    private void addPendingEffect() {
        String id = pendingPotionId.trim();
        if (id.isEmpty()) return;
        String dur = pendingPotionDuration.trim();
        if (dur.equalsIgnoreCase("inf") || dur.equalsIgnoreCase("infinite")) dur = "-1";
        int amplifier = 1;
        try {
            amplifier = Integer.parseInt(pendingPotionAmplifier.trim());
        } catch (NumberFormatException ignored) {
            // blank or not a number: level 1
        }
        amplifier = Math.clamp(amplifier, 1, 256);
        potionEffectEntries.add(new String[]{id, dur.isEmpty() ? "60" : dur, String.valueOf(amplifier)});
        pendingPotionId = "";
        pendingPotionDuration = "";
        pendingPotionAmplifier = "";
        if (rebuild != null) rebuild.run();
    }

    private int buildEnchants(Consumer<AbstractWidget> add, Font font, int y, int avail, Runnable rebuildScreen) {
        for (int i = 0; i < enchantmentEntries.size(); i++) {
            final int idx = i;
            String[] en = enchantmentEntries.get(i);
            String text = WaveFormScreen.enchantText(en[0], en[1], en[2]);
            int ty = y;
            draws.add((g, f, t) -> g.text(f, ArenaUi.truncate(f, text, avail - 24), formLeft + 4, ty + 2,
                    new WaveFormScreen.Tag("", WaveFormScreen.TagKind.ENCHANT).color(t), false));
            place(add, FlatButton.of(formLeft + avail - 12, y, 12, 12, "", Icon.CROSS, Style.GHOST,
                    () -> { enchantmentEntries.remove(idx); rebuildScreen.run(); }).tooltip("Remove enchantment"));
            y += 13;
        }

        int maxLevel = maxEnchantLevel(pendingEnchantId);
        int addW = 40;
        int unit = (avail - addW - 12) / 4;
        int lvlX = formLeft + unit * 2 + 4;
        int targetX = lvlX + unit + 4;
        label("Enchantment", formLeft, y);
        label(maxLevel > 0 ? "Level (1-" + maxLevel + ")" : "Level", lvlX, y);
        label("Applies to", targetX, y);
        y += 10;

        ThemedField id = place(add, new ThemedField(font, "enchant.id", formLeft, y, unit * 2, 16, "e.g. minecraft:sharpness"));
        id.setValue(pendingEnchantId);
        Registry<Enchantment> registry = enchantmentRegistry();
        if (registry != null) {
            SuggestionManager s = suggestions(id, registry);
            id.setResponder(text -> { pendingEnchantId = text; s.filterSuggestions(text); });
        } else {
            id.setResponder(text -> pendingEnchantId = text);
        }

        ThemedField lvl = place(add, new ThemedField(font, "enchant.level", lvlX, y, unit, 16, maxLevel > 0 ? "1-" + maxLevel : "1"));
        lvl.setMaxLength(3);
        lvl.setValue(pendingEnchantLevel);
        lvl.setResponder(text -> pendingEnchantLevel = text);

        place(add, FlatButton.of(targetX, y, unit, 16, ENCHANT_TARGETS[pendingEnchantTargetIndex], null, Style.NORMAL,
                () -> { pendingEnchantTargetIndex = (pendingEnchantTargetIndex + 1) % ENCHANT_TARGETS.length; rebuildScreen.run(); })
                .tooltip("Click to pick which item gets the enchantment"));

        place(add, FlatButton.of(formLeft + avail - addW, y, addW, 16, "Add", Icon.PLUS, Style.NORMAL, this::addPendingEnchant)
                .tooltip("Add this enchantment (Enter)"));
        return y + 16 + 8;
    }

    private void addPendingEnchant() {
        String id = pendingEnchantId.trim();
        if (id.isEmpty()) return;
        int level = 1;
        try {
            level = Integer.parseInt(pendingEnchantLevel.trim());
        } catch (NumberFormatException ignored) {
            // blank or not a number: level 1
        }
        level = Math.max(1, level);
        int max = maxEnchantLevel(id);
        if (max > 0) level = Math.min(level, max);
        enchantmentEntries.add(new String[]{id, String.valueOf(level), ENCHANT_TARGET_KEYS[pendingEnchantTargetIndex]});
        pendingEnchantId = "";
        pendingEnchantLevel = "";
        if (rebuild != null) rebuild.run();
    }

    /** Enchantments are data-driven, so they come from the world's registries rather than BuiltInRegistries. */
    private static @Nullable Registry<Enchantment> enchantmentRegistry() {
        var level = Minecraft.getInstance().level;
        return level == null ? null : level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
    }

    private static int maxEnchantLevel(String enchantId) {
        try {
            Registry<Enchantment> registry = enchantmentRegistry();
            if (registry == null || enchantId.isBlank()) return -1;
            return registry.get(Identifier.parse(enchantId.trim()))
                    .map(holder -> holder.value().getMaxLevel()).orElse(-1);
        } catch (Exception e) {
            return -1;
        }
    }

    // ── Submitting ───────────────────────────────────────────────────────────

    /** Checks the form and sends it. Shows a message instead if something is wrong. */
    public void trySubmit() {
        if (onSubmit == null) return;
        String problem = firstProblem();
        if (problem != null) {
            validationError = problem;
            return;
        }
        String mob = savedMobType.trim();
        int count = parseCount();
        Integer size = switch (savedMobVariant) {
            case "small" -> 1;
            case "medium" -> 2;
            case "large" -> 4;
            case "baby" -> -1;
            case "adult" -> 0;
            default -> null;
        };

        List<String> armorItems = new ArrayList<>();
        for (int i = 2; i < 6; i++) if (!savedEquip[i].isBlank()) armorItems.add(savedEquip[i].trim());

        String potionEffects = potionEffectEntries.stream()
                .map(e -> e[0] + ":" + e[1] + ":" + e[2])
                .collect(Collectors.joining(","));
        String enchantments = enchantmentEntries.stream()
                .map(e -> e[2] + ":" + e[0] + ":" + e[1])
                .collect(Collectors.joining(","));

        validationError = "";
        onSubmit.onSubmit(
                mob, count, size,
                blankToNull(savedRidingMob),
                blankToNull(savedEquip[0]),
                blankToNull(savedEquip[1]),
                armorItems,
                potionEffects.isEmpty() ? null : potionEffects,
                enchantments.isEmpty() ? null : enchantments);
        reset();
    }

    private static @Nullable String blankToNull(String s) {
        return s.isBlank() ? null : s.trim();
    }

    private int parseCount() {
        try {
            return savedMobCount.isBlank() ? 1 : Integer.parseInt(savedMobCount.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** The first thing stopping the form from being added, or null if it's ready. */
    private @Nullable String firstProblem() {
        String mob = savedMobType.trim();
        if (mob.isEmpty()) return "Pick a mob type.";
        if (!ArenaUi.isKnownMob(mob)) return "Mob type: \"" + mob + "\" isn't a known mob.";
        if (parseCount() < 1) return "Count must be a whole number, 1 or more.";
        if (variantOptions(mob).length > 0 && savedMobVariant.isEmpty()) {
            return isSlime(mob) ? "Pick a slime size: Small, Medium or Large." : "Pick Baby or Adult.";
        }
        for (int i = 0; i < EQUIP_SLOTS.length; i++) {
            String item = savedEquip[i].trim();
            if (!item.isEmpty() && !ArenaUi.isKnownItem(item)) {
                String closest = ArenaUi.closestItemId(item);
                return EQUIP_SLOTS[i] + ": \"" + item + "\" isn't a known item."
                        + (closest.isEmpty() ? "" : " Did you mean " + ArenaUi.prettyId(closest).toLowerCase() + "?");
            }
        }
        if (!savedRidingMob.isBlank() && !ArenaUi.isKnownMob(savedRidingMob)) {
            return "Riding: \"" + savedRidingMob.trim() + "\" isn't a known mob.";
        }
        return null;
    }

    /** Clears the form. Call after a successful submit or on Cancel. */
    public void reset() {
        potionEffectEntries.clear();
        enchantmentEntries.clear();
        pendingEnchantTargetIndex = 0;
        scroll = 0;
        editMode = false;
        originalCount = 0;
        originalForm = "";
        showEffects = false;
        showEnchants = false;
        showRiding = false;
        pendingPotionId = "";
        pendingPotionDuration = "";
        pendingPotionAmplifier = "";
        pendingEnchantId = "";
        pendingEnchantLevel = "";
        savedMobType = "";
        savedMobCount = "";
        savedMobVariant = "";
        validationError = "";
        Arrays.fill(savedEquip, "");
        savedRidingMob = "";
    }

    /** Fills the form from an existing mob, to edit it. Call before buildWidgets(). */
    public void prefill(ArenaDataPayload.MobEntry mob) {
        prefillFrom(mob);
        editMode = true;
        originalCount = mob.count();
        originalForm = formState();
    }

    /** True in Edit Mob when anything in the form differs from the mob as it was opened. */
    public boolean hasUnsavedChanges() {
        return editMode && !formState().equals(originalForm);
    }

    /**
     * Everything that gets saved, as one string, so two moments can be compared with equals().
     * The half-typed "add an effect / enchantment" boxes are left out: they aren't saved until added.
     */
    private String formState() {
        StringBuilder sb = new StringBuilder()
                .append(savedMobType.trim()).append('|')
                .append(savedMobCount.trim()).append('|')
                .append(savedMobVariant).append('|')
                .append(savedRidingMob.trim());
        for (String item : savedEquip) sb.append('|').append(item.trim());
        for (String[] e : potionEffectEntries) sb.append("|effect:").append(String.join(",", e));
        for (String[] e : enchantmentEntries) sb.append("|enchant:").append(String.join(",", e));
        return sb.toString();
    }

    /** Fills the form from an existing mob as a starting point for a new one (Duplicate). */
    public void prefillAsNew(ArenaDataPayload.MobEntry mob) {
        prefillFrom(mob);
        editMode = false;
        originalCount = 0;
    }

    private void prefillFrom(ArenaDataPayload.MobEntry mob) {
        reset();
        savedMobType = mob.mobType();
        savedMobCount = String.valueOf(mob.count());

        if (mob.size() != null) {
            if (isSlime(mob.mobType())) {
                savedMobVariant = switch (mob.size()) {
                    case 1 -> "small";
                    case 2 -> "medium";
                    case 4 -> "large";
                    default -> "";
                };
            } else if (isZombieLike(mob.mobType())) {
                savedMobVariant = mob.size() == -1 ? "baby" : "adult";
            }
        }

        savedRidingMob = mob.ridingMob() != null ? mob.ridingMob() : "";
        savedEquip[0] = mob.mainHandItem() != null ? mob.mainHandItem() : "";
        savedEquip[1] = mob.offHandItem() != null ? mob.offHandItem() : "";
        List<String> armor = mob.armorItems();
        for (int i = 0; i < 4; i++) {
            savedEquip[2 + i] = armor != null && armor.size() > i && armor.get(i) != null ? armor.get(i) : "";
        }

        if (mob.potionEffects() != null && !mob.potionEffects().isEmpty()) {
            for (String entry : mob.potionEffects().split(",")) {
                String[] parts = entry.trim().split(":");
                if (parts.length >= 3) {
                    String amp = parts[parts.length - 1];
                    String dur = parts[parts.length - 2];
                    String effectId = String.join(":", Arrays.copyOfRange(parts, 0, parts.length - 2));
                    potionEffectEntries.add(new String[]{effectId, dur, amp});
                }
            }
        }
        if (mob.enchantments() != null && !mob.enchantments().isEmpty()) {
            for (String entry : mob.enchantments().split(",")) {
                String[] parts = entry.trim().split(":");
                if (parts.length >= 3) {
                    String lvl = parts[parts.length - 1];
                    String target = parts[0];
                    String enchantId = String.join(":", Arrays.copyOfRange(parts, 1, parts.length - 1));
                    enchantmentEntries.add(new String[]{enchantId, lvl, target});
                }
            }
        }

        showEffects = !potionEffectEntries.isEmpty();
        showEnchants = !enchantmentEntries.isEmpty();
        showRiding = !savedRidingMob.isEmpty();
    }

    // ── Rendering ────────────────────────────────────────────────────────────

    /**
     * Draws the header, the labels in the scrolling form, the preview and the footer.
     * Call before the widgets are drawn.
     *
     * @param waveTotalMobs how many mobs the wave has now, for "Wave 2 will have 15 mobs after this"
     */
    public void render(GuiGraphicsExtractor g, Font font, Theme t,
                       int dx, int dw, int guiTop, int guiHeight,
                       String arenaName, String waveName, int waveNumber, int waveTotalMobs) {
        int previewW = previewWidth(dw);
        int right = dx + dw - PAD;

        // ── Header: "Arena › Wave ›  Add Mob" ──
        int backW = FlatButton.fitWidth(font, "Wave " + waveNumber, Icon.CHEVRON_LEFT);
        int tx = formLeft + backW + 10;
        String title = editMode ? "Edit Mob" : "Add Mob";
        int titleW = font.width(Component.literal(title).withStyle(ChatFormatting.BOLD));
        String crumb = ArenaUi.truncate(font, arenaName + " › " + waveName, Math.max(0, right - tx - titleW - 12)) + " › ";
        g.text(font, crumb, tx, guiTop + 10, t.subtext.getRGB(), false);
        g.text(font, Component.literal(title).withStyle(ChatFormatting.BOLD), tx + font.width(crumb), guiTop + 10, t.header.getRGB(), false);
        g.fill(dx, guiTop + 28, dx + dw, guiTop + 29, ArenaUi.divider(t));

        // ── Form labels, clipped to the scrolling area ──
        g.enableScissor(dx, clipTop, formRight + 1, clipBottom);
        for (Draw d : draws) d.draw(g, font, t);
        g.disableScissor();
        int visible = clipBottom - clipTop;
        if (contentHeight > visible) {
            // Pixel-based scrollbar: total and visible measured in pixels instead of rows
            ArenaUi.scrollbar(g, t, formRight - 2, clipTop, visible, contentHeight, visible, scroll);
        }

        // ── Preview column ──
        String problem = !validationError.isEmpty() ? validationError : firstProblem();
        boolean blockingShown = !validationError.isEmpty();
        if (previewW > 0) {
            renderPreview(g, font, t, dx + dw - previewW, guiTop + 29, previewW,
                    footerY(guiTop, guiHeight) - 5 - (guiTop + 29), waveNumber, waveTotalMobs, problem);
        }

        // ── Footer ──
        int fy = footerY(guiTop, guiHeight);
        g.fill(dx, fy - 5, dx + dw, fy - 4, ArenaUi.divider(t));
        int textMax = dw - PAD * 2 - 140;
        if (previewW == 0 && problem != null && (blockingShown || !savedMobType.isBlank())) {
            g.text(font, ArenaUi.truncate(font, problem, textMax), dx + PAD, fy + 4, t.danger.getRGB(), false);
        } else if (hasUnsavedChanges()) {
            ArenaUi.unsavedNote(g, font, t, dx + PAD, fy + 4);
        } else {
            g.text(font, ArenaUi.truncate(font, "Tab completes an ID or moves to the next field · Enter adds · Esc goes back", textMax),
                    dx + PAD, fy + 4, t.subtext.getRGB(), false);
        }
    }

    private void renderPreview(GuiGraphicsExtractor g, Font font, Theme t, int x, int y, int w, int h,
                               int waveNumber, int waveTotalMobs, @Nullable String problem) {
        g.fill(x, y, x + w, y + h, t.sidebar.getRGB());
        g.fill(x, y, x + 1, y + h, ArenaUi.divider(t));
        int px = x + 8, pw = w - 16;
        int cy = y + 7;
        g.text(font, "Preview", px, cy, t.subtext.getRGB(), false);
        cy += 13;

        // Card: spawn egg, "3 × Zombie", "Baby · riding Chicken"
        String type = savedMobType.trim();
        boolean known = ArenaUi.isKnownMob(type);
        int count = Math.max(parseCount(), 1);
        ArenaUi.box(g, px, cy, pw, 30, ArenaUi.mix(t.panel.getRGB(), t.bg.getRGB(), 0.5f), ArenaUi.divider(t));
        ItemStack egg = known ? ArenaUi.spawnEggFor(type) : ItemStack.EMPTY;
        if (!egg.isEmpty()) g.item(egg, px + 5, cy + 7);
        else g.centeredText(font, "?", px + 13, cy + 11, t.subtext.getRGB());
        String name = known ? count + " × " + ArenaUi.mobName(type) : "No mob yet";
        g.text(font, Component.literal(ArenaUi.truncate(font, name, pw - 30)).withStyle(ChatFormatting.BOLD),
                px + 25, cy + 6, t.header.getRGB(), false);
        List<String> sub = new ArrayList<>();
        if (!savedMobVariant.isEmpty()) sub.add(ArenaUi.prettyId(savedMobVariant));
        if (!savedRidingMob.isBlank() && ArenaUi.isKnownMob(savedRidingMob)) sub.add("riding " + ArenaUi.mobName(savedRidingMob.trim()));
        if (!sub.isEmpty()) {
            g.text(font, ArenaUi.truncate(font, String.join(" · ", sub), pw - 30), px + 25, cy + 17, t.subtext.getRGB(), false);
        }
        cy += 30 + 8;

        // Gear, effects, enchantments, riding: one line each
        List<String> armor = new ArrayList<>();
        for (int i = 2; i < 6; i++) armor.add(savedEquip[i].isBlank() || !ArenaUi.isKnownItem(savedEquip[i]) ? null : savedEquip[i].trim());
        boolean anyArmor = armor.stream().anyMatch(a -> a != null);
        String effects = potionEffectEntries.stream().map(e -> e[0] + ":" + e[1] + ":" + e[2]).collect(Collectors.joining(","));
        String enchants = enchantmentEntries.stream().map(e -> e[2] + ":" + e[0] + ":" + e[1]).collect(Collectors.joining(","));
        List<WaveFormScreen.Tag> tags = WaveFormScreen.describe(
                ArenaUi.isKnownItem(savedEquip[0]) ? savedEquip[0].trim() : null,
                ArenaUi.isKnownItem(savedEquip[1]) ? savedEquip[1].trim() : null,
                anyArmor ? armor : null, effects, enchants, null);

        int bottomLine = y + h - 14;
        int warnH = 0;
        List<net.minecraft.util.FormattedCharSequence> warnLines = List.of();
        if (problem != null && (!validationError.isEmpty() || !type.isEmpty())) {
            warnLines = font.split(Component.literal(problem), pw - 10);
            warnH = warnLines.size() * 9 + 8;
        }
        int listBottom = bottomLine - 6 - (warnH > 0 ? warnH + 6 : 0);
        for (int i = 0; i < tags.size(); i++) {
            if (cy + 10 > listBottom) {
                g.text(font, "+" + (tags.size() - i) + " more", px, cy, t.subtext.getRGB(), false);
                cy += 11;
                break;
            }
            WaveFormScreen.Tag tag = tags.get(i);
            g.text(font, ArenaUi.truncate(font, tag.text(), pw), px, cy, tag.color(t), false);
            cy += 11;
        }
        if (tags.isEmpty()) {
            g.text(font, "No gear or effects", px, cy, t.subtext.getRGB(), false);
            cy += 11;
        }

        // Warning box
        if (warnH > 0) {
            int wy = Math.max(cy + 4, listBottom + 6);
            ArenaUi.box(g, px, wy, pw, warnH, ArenaUi.tint(t, t.danger.getRGB()), ArenaUi.mix(t.danger.getRGB(), t.panel.getRGB(), 0.4f));
            int ly = wy + 4;
            for (var line : warnLines) {
                g.text(font, line, px + 5, ly, t.danger.getRGB(), false);
                ly += 9;
            }
        }

        // "Wave 2 will have 15 mobs after this."
        int after = waveTotalMobs - originalCount + (known ? count : 0);
        g.text(font, ArenaUi.truncate(font, "Wave " + waveNumber + " will have " + ArenaUi.plural(after, "mob"), pw),
                px, bottomLine, t.subtext.getRGB(), false);
    }

    // ── Suggestion dropdown and input (forwarded by MobArenaScreen) ─────────

    /** Draws the open suggestion list, if any. Call after the widgets, so it sits on top. */
    public void renderDropdown(GuiGraphicsExtractor g, Font font) {
        SuggestionDropdown.render(g, font, managers, guiBottom);
    }

    /** Returns true if the key was used: suggestion navigation, or Enter to add. */
    public boolean keyPressed(KeyEvent event, @Nullable GuiEventListener focused) {
        if (SuggestionDropdown.keyPressed(managers, event)) return true;
        if (event.isConfirmation() && (focused == null || focused instanceof ThemedField)) {
            // Enter in an effect or enchantment row adds that row; anywhere else it adds the mob
            String key = focused instanceof ThemedField f ? f.key : "";
            if (key.startsWith("effect.")) addPendingEffect();
            else if (key.startsWith("enchant.")) addPendingEnchant();
            else trySubmit();
            return true;
        }
        return false;
    }

    /** Clicking a suggestion picks it. */
    public boolean mouseClicked(MouseButtonEvent event) {
        return SuggestionDropdown.mouseClicked(managers, event.x(), event.y(), guiBottom);
    }

    public boolean mouseScrolled(double mx, double my, double vertical, Runnable onScrollChanged) {
        if (SuggestionDropdown.mouseScrolled(managers, mx, my, vertical, guiBottom)) return true;
        // Over the form: scroll the form
        if (mx >= formLeft && mx < formRight && my >= clipTop && my < clipBottom) {
            int max = Math.max(0, contentHeight - (clipBottom - clipTop));
            int next = (int) Math.clamp(scroll - vertical * 12, 0, max);
            if (next != scroll) {
                scroll = next;
                onScrollChanged.run();
            }
            return true;
        }
        return false;
    }
}
