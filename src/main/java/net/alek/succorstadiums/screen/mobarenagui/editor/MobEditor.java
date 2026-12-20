package net.alek.succorstadiums.screen.mobarenagui.editor;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.alek.succorstadiums.screen.mobarenagui.ui.SuggestionDropdown;
import net.alek.succorstadiums.screen.mobarenagui.ui.SuggestionManager;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton.Style;
import net.alek.succorstadiums.network.arena.MobPresetActionPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ThemedField;
import net.alek.succorstadiums.screen.mobarenagui.ui.FlatButton;
import net.alek.succorstadiums.network.arena.MobPresetsPayload;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.screen.mobarenagui.ui.ArenaUi;
import net.alek.succorstadiums.network.arena.MobPresetCache;
import static net.alek.succorstadiums.SuccorStadiums.MOD_ID;
import net.alek.succorstadiums.screen.mobarenagui.ui.Icon;
import net.alek.succorstadiums.config.Theme;

/**
 * The Add / Edit Mob form (board 3 of the mockup): Basics, Equipment, collapsible Potion effects,
 * Enchantments and Riding sections on the left, and a live preview on the right.
 * <p>
 * ArenaEditors calls {@link #buildWidgets} when the screen rebuilds its widgets, {@link #render}
 * before the widgets are drawn, {@link #renderDropdown} after them (so the suggestion list sits on
 * top), and forwards key, click and scroll events while this form is open.
 * <p>
 * Everything typed is kept in plain String fields (savedMobType, savedMainHand, ...), not only in
 * the text boxes, because the screen throws its widgets away and makes new ones on every rebuild.
 */
public class MobEditor {

    private static final int PAD = 8;                      // gap between the panel edge and the contents
    private static final int MAX_VISIBLE_SUGGESTIONS = 8;  // rows in an ID suggestion list

    /** The slots an enchantment can go on: names shown in the GUI, and the keys saved for each (same order). */
    public static final String[] ENCHANT_TARGETS     = {"Main Hand", "Off Hand", "Helmet", "Chestplate", "Leggings", "Boots"};
    public static final String[] ENCHANT_TARGET_KEYS = {"mainhand",  "offhand",  "helmet", "chestplate", "leggings", "boots"};

    /** Labels of the six equipment boxes, in the same order as savedEquip. */
    private static final String[] EQUIP_SLOTS = {"Main hand", "Off hand", "Helmet", "Chestplate", "Leggings", "Boots"};

    /** Fired when the user presses Add / Save with valid input. */
    public interface SubmitListener {
        void onSubmit(String mobType, int count, Integer size, String ridingMob,
                      String mainHandItem, String offHandItem, List<String> armorItems,
                      String potionEffects, String enchantments);
    }

    // ── Form state ───────────────────────────────────────────────────────────

    /** True for Edit Mob, false for Add Mob (changes the title and the Save button). */
    private boolean editMode = false;
    /** Count of the mob being edited, for the "wave will have" line. */
    private int originalCount = 0;
    /** The form as Edit Mob opened it (see formState()), to tell if there are unsaved changes. */
    private String originalForm = "";

    // Which collapsible sections are open
    private boolean showEffects = false;
    private boolean showEnchants = false;
    private boolean showRiding = false;

    /** Each entry: {effectId, durationSeconds, amplifier} */
    private final List<String[]> potionEffectEntries = new ArrayList<>();
    /** Each entry: {enchantId, level, targetKey} */
    private final List<String[]> enchantmentEntries  = new ArrayList<>();
    /** Which slot the next enchantment goes on: an index into ENCHANT_TARGETS. */
    private int pendingEnchantTargetIndex = 0;

    // What's typed in the Basics boxes
    private String savedMobType = "";
    private String savedMobCount = "";
    private String savedMobVariant = "";
    /** Red message under the form when Add / Save found a problem, "" for none. */
    private String validationError = "";

    /** Main hand, offhand, helmet, chestplate, leggings, boots. */
    private final String[] savedEquip = {"", "", "", "", "", ""};
    private String savedRidingMob = "";

    // The half-typed "add an effect / enchantment" rows (not part of the mob until added)
    private String pendingPotionId = "";
    private String pendingPotionDuration = "";
    private String pendingPotionAmplifier = "";
    private String pendingEnchantId = "";
    private String pendingEnchantLevel = "";

    // ── Loadout presets ──
    /** True while the Loadout presets section is open. */
    private boolean showPresets = false;
    /** The "Save this loadout as" box. */
    private String pendingPresetName = "";
    /** "Saved "Iron Knight"." or what's stopping a save. */
    private String presetNotice = "";
    /** True shows presetNotice in red. */
    private boolean presetNoticeError = false;
    /** Preset whose trash was clicked once: shows Delete / keep. */
    private String confirmDeletePreset = "";

    // ── Built every rebuild ──────────────────────────────────────────────────

    /** Labels and headings, drawn clipped to the scrolling area. Positions already include the scroll. */
    private interface Draw { void draw(GuiGraphicsExtractor g, Font font, Theme t); }
    /** This build's labels and headings, drawn by render(). */
    private final List<Draw> draws = new ArrayList<>();
    /** Autocomplete for this build's ID boxes. */
    private final List<SuggestionManager> managers = new ArrayList<>();

    /** Pixels scrolled down. */
    private int scroll = 0;
    /** How tall the whole form is, so scrolling stops at the end. */
    private int contentHeight = 0;
    /** Where the scrolling form is on screen, and the GUI's bottom (for the suggestion list). */
    private int clipTop, clipBottom, formLeft, formRight, guiBottom;
    /** Set by buildWidgets: what Add / Save calls, and how to rebuild the screen. */
    private @Nullable SubmitListener onSubmit;
    private @Nullable Runnable rebuild;

    // ── Mob kinds with a variant choice ──────────────────────────────────────

    /** Slimes come in sizes (Small / Medium / Large). */
    private static boolean isSlime(String type) {
        return type.equals("minecraft:slime") || type.equals(MOD_ID + ":banana_slime");
    }

    /** Zombie-like mobs can be a baby or an adult. */
    private static boolean isZombieLike(String type) {
        return type.equals("minecraft:zombie") || type.equals("minecraft:zombie_villager")
                || type.equals(MOD_ID + ":farmbie_red") || type.equals(MOD_ID + ":farmbie_blue");
    }

    /** Variant buttons for a mob type: {label, key} pairs, or none. */
    private static String[][] variantOptions(String type) {
        if (isSlime(type)) return new String[][]{{"Small", "small"}, {"Medium", "medium"}, {"Large", "large"}};
        if (isZombieLike(type)) return new String[][]{{"Baby", "baby"}, {"Adult", "adult"}};
        return new String[0][];
    }

    // ── Layout ───────────────────────────────────────────────────────────────

    /** Width of the preview column on the right; 0 (no preview) when the panel is too narrow. */
    private static int previewWidth(int dw) {
        return dw >= 380 ? Math.clamp(dw / 3, 110, 150) : 0;
    }

    /** Top of the footer buttons. */
    private static int footerY(int guiTop, int guiHeight) {
        return guiTop + guiHeight - 22;
    }

    /** Adds the widget only if it is fully inside the scrolling area (widgets can't be clipped). */
    private <T extends AbstractWidget> T place(Consumer<AbstractWidget> add, T widget) {
        if (widget.getY() >= clipTop && widget.getY() + widget.getHeight() <= clipBottom) add.accept(widget);
        return widget;
    }

    /** Queues a gray label for render() to draw (see draws). */
    private void label(String text, int x, int y) {
        draws.add((g, font, t) -> g.text(font, text, x, y, t.subtext.getRGB(), false));
    }

    /** Queues a bold section heading for render() to draw. */
    private void heading(String text, int x, int y) {
        draws.add((g, font, t) -> g.text(font, Component.literal(text).withStyle(ChatFormatting.BOLD), x, y, t.header.getRGB(), false));
    }

    // ── Widgets ──────────────────────────────────────────────────────────────

    /**
     * Lays out the whole form top to bottom: adds the widgets that are in view and queues the labels.
     * Each section returns the y where the next one starts, which is how the form knows its height.
     */
    public void buildWidgets(Consumer<AbstractWidget> add, Font font,
                             int dx, int dw, int guiTop, int guiHeight,
                             int waveNumber, SubmitListener onSubmit,
                             Runnable onCancel, Runnable rebuildScreen) {
        // Remember what Add / Save and a rebuild should call, for code that runs later (clicks, typing)
        this.onSubmit = onSubmit;
        this.rebuild = rebuildScreen;
        // Start this build's labels and autocompletes fresh: last build's widgets are gone
        draws.clear();
        managers.clear();

        // Where the form sits: left of the preview column, between the header and the footer
        int previewW = previewWidth(dw);
        formLeft = dx + PAD;
        formRight = dx + dw - previewW - PAD;
        clipTop = guiTop + 30;
        clipBottom = footerY(guiTop, guiHeight) - 6;
        guiBottom = guiTop + guiHeight;
        int avail = formRight - formLeft - 4; // room for the scrollbar

        // ── Header: back to the wave ──
        // The Back button is named after the wave it returns to ("‹ Wave 2"), and is outside the scrolling area
        String backLabel = "Wave " + waveNumber;
        add.accept(FlatButton.of(formLeft, guiTop + 6, FlatButton.fitWidth(font, backLabel, Icon.CHEVRON_LEFT), 16,
                backLabel, Icon.CHEVRON_LEFT, Style.NORMAL, onCancel).tooltip("Back to the wave (Esc)"));

        // y walks down the form as each part is placed. Subtracting scroll moves everything up when
        // scrolled, so parts scrolled above the top end up with a y above clipTop and aren't added.
        int y = clipTop + 6 - scroll;

        // ── Basics: mob type, count, variant ──
        heading("Basics", formLeft, y);
        y += 13;
        // Only slimes and zombie-like mobs have a Variant column; the type box takes the room otherwise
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

        // Mob type box: 17 px of room on its left for the spawn egg icon
        ThemedField typeField = place(add, new ThemedField(font, "mob.type", formLeft, y, typeW, 18, "e.g. minecraft:zombie", 17));
        // A new box was just made, so put back what was typed and its icon / red border
        typeField.setValue(savedMobType);
        typeField.setIcon(ArenaUi.spawnEggFor(savedMobType.trim()));
        typeField.setError(!savedMobType.isBlank() && !ArenaUi.isKnownMob(savedMobType));
        SuggestionManager typeSuggestions = suggestions(typeField, BuiltInRegistries.ENTITY_TYPE);
        // The responder runs on every keystroke, with the box's new text
        typeField.setResponder(text -> {
            // Note what kind of mob it was before saving the new text, to see if the kind changed
            boolean hadVariants = variantOptions(savedMobType.trim()).length > 0;
            String oldKind = kindOf(savedMobType.trim());
            savedMobType = text;
            typeSuggestions.filterSuggestions(text);
            typeField.setIcon(ArenaUi.spawnEggFor(text.trim()));
            typeField.setError(!text.isBlank() && !ArenaUi.isKnownMob(text));
            // A different kind of mob has different variant buttons: rebuild to show them
            if (!oldKind.equals(kindOf(text.trim()))) {
                savedMobVariant = ""; // "baby" means nothing to a slime
                // Only rebuild if a Variant column appears or disappears, so typing isn't interrupted for nothing
                if (hadVariants || variantOptions(text.trim()).length > 0) rebuildScreen.run();
            }
        });

        ThemedField countField = place(add, new ThemedField(font, "mob.count", countX, y, countW, 18, "1"));
        countField.setMaxLength(5);
        countField.setValue(savedMobCount);
        countField.setResponder(text -> savedMobCount = text);

        // Variant: a row of buttons sharing variantW; the picked one is drawn filled (PRIMARY)
        if (variantW > 0) {
            int bw = variantW / variants.length;
            for (int i = 0; i < variants.length; i++) {
                String key = variants[i][1];
                // The last button takes the pixels left over from dividing, so the row ends exactly at variantW
                int w = i == variants.length - 1 ? variantW - bw * i : bw;
                place(add, FlatButton.of(variantX + bw * i, y, w, 18, variants[i][0], null,
                        savedMobVariant.equals(key) ? Style.PRIMARY : Style.NORMAL,
                        () -> { savedMobVariant = key; rebuildScreen.run(); }));
            }
        }
        y += 18 + 12;

        // ── Loadout presets: put a saved loadout on this mob, or save this one ──
        // The presets come from the server (MobPresetsPayload) and are kept in MobPresetCache
        List<MobPresetsPayload.PresetEntry> presets = MobPresetCache.get();
        // A full-width ROW button opens and closes the section; the count shows on its right
        place(add, FlatButton.of(formLeft, y, avail, 16, "Loadout presets",
                showPresets ? Icon.CHEVRON_DOWN : Icon.CHEVRON_RIGHT, Style.ROW,
                () -> { showPresets = !showPresets; presetNotice = ""; confirmDeletePreset = ""; rebuildScreen.run(); })
                .rightText(() -> presets.isEmpty() ? "None" : String.valueOf(presets.size()))
                .tooltip("Saved sets of equipment, potion effects and enchantments, shared by everyone on the server"));
        y += 16 + 4;
        if (showPresets) y = buildPresets(add, font, y, avail, presets, rebuildScreen);
        y += 8;

        // ── Equipment: 3 × 2 grid ──
        heading("Equipment", formLeft, y);
        y += 13;
        int colW = (avail - 16) / 3; // three columns with two 8 px gaps between them
        for (int i = 0; i < EQUIP_SLOTS.length; i++) {
            // The lambda below runs later, when typing; it needs its own copy of i that won't change
            final int slot = i;
            // i % 3 is the column (0, 1, 2, 0, 1, 2) and i / 3 the row (0, 0, 0, 1, 1, 1)
            int fx = formLeft + (i % 3) * (colW + 8);
            int fy = y + (i / 3) * 32;
            label(EQUIP_SLOTS[i], fx, fy);
            ThemedField f = place(add, new ThemedField(font, "equip." + i, fx, fy + 10, colW, 18, "Empty", 17));
            f.setValue(savedEquip[i]);
            updateItemField(f, savedEquip[i]);
            SuggestionManager s = suggestions(f, BuiltInRegistries.ITEM);
            // Typing saves the slot, updates the suggestion list and the icon / red border
            f.setResponder(text -> {
                savedEquip[slot] = text;
                s.filterSuggestions(text);
                updateItemField(f, text);
            });
        }
        y += 64 + 8; // two rows of 32 px, then a gap

        // ── Potion effects ──
        // Collapsible like the presets: the header always shows, the contents only when open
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
        // The header's right side names the mount ("Chicken"), so you can see it with the section closed
        place(add, FlatButton.of(formLeft, y, avail, 16, "Riding",
                showRiding ? Icon.CHEVRON_DOWN : Icon.CHEVRON_RIGHT, Style.ROW,
                () -> { showRiding = !showRiding; rebuildScreen.run(); })
                .rightText(() -> savedRidingMob.isBlank() ? "None" : ArenaUi.mobName(savedRidingMob.trim())));
        y += 16 + 4;
        if (showRiding) {
            label("Mob it rides", formLeft + 2, y);
            y += 10;
            // Works like the mob type box: spawn egg icon, red border for unknown mobs, autocomplete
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

        // How tall everything is, so scrolling stops at the end. Adding scroll back undoes the shift
        // from the top, giving the height of the whole form rather than of what's in view.
        contentHeight = y + scroll - (clipTop + 6) + 4;
        int maxScroll = Math.max(0, contentHeight - (clipBottom - clipTop));
        // Closing a section can make the form shorter than where it's scrolled to
        if (scroll > maxScroll) {
            scroll = maxScroll;
            rebuildScreen.run(); // lay out again with the corrected scroll
            return;
        }

        // ── Footer: Cancel / Add to Wave ──
        // Outside the scrolling area, so add() instead of place(): always shown, never clipped
        int by = footerY(guiTop, guiHeight);
        int right = dx + dw - PAD;
        String submitLabel = editMode ? "Save Mob" : "Add to Wave";
        int sw = FlatButton.fitWidth(font, submitLabel, Icon.CHECK);
        add.accept(FlatButton.of(right - sw, by, sw, 16, submitLabel, Icon.CHECK, Style.PRIMARY, this::trySubmit));
        add.accept(FlatButton.of(right - sw - 4 - 50, by, 50, 16, "Cancel", null, Style.NORMAL, onCancel));
    }

    // ── Loadout presets ──────────────────────────────────────────────────────

    private static final int PRESET_ROW_H = 24;

    /**
     * The open Loadout presets section: one card per preset (name, what's in it, its items, Apply
     * and delete), then a name box to save the form's current loadout as a preset.
     */
    private int buildPresets(Consumer<AbstractWidget> add, Font font, int y, int avail,
                             List<MobPresetsPayload.PresetEntry> presets, Runnable rebuildScreen) {
        // With no presets, a hint takes the place of the list. ty is a copy of y for the lambda,
        // which runs later in render(); a lambda can only use variables that never change.
        if (presets.isEmpty()) {
            int ty = y;
            draws.add((g, f, t) -> ArenaUi.text(g, f, "No presets yet. Fill in the gear below, then name and save it here.", avail - 4, formLeft + 4, ty + 2, t.subtext.getRGB()));
            y += 14;
        }

        // One card per preset: name and summary on the left, item icons, then Apply and the trash
        int applyW = FlatButton.fitWidth(font, "Apply", null);
        int deleteW = FlatButton.fitWidth(font, "Delete", Icon.TRASH);
        for (MobPresetsPayload.PresetEntry p : presets) {
            int ry = y;
            // After one click on its trash, this card shows Delete and a cross (keep) instead
            boolean confirming = p.name().equalsIgnoreCase(confirmDeletePreset);
            int buttonsW = applyW + 4 + (confirming ? deleteW + 2 + 16 : 16);

            // Item icons go between the text and the buttons, if there's room for them
            List<ItemStack> icons = presetIcons(p);
            int iconsW = Math.min(icons.size(), 6) * 17; // at most 6 icons, 16 px each plus a 1 px gap
            int textW = avail - buttonsW - 14 - iconsW;
            if (textW < 70) { iconsW = 0; textW = avail - buttonsW - 14; } // too narrow: the name matters more than icons
            int shownIcons = iconsW / 17, textMax = textW;
            String summary = presetSummary(p);
            // The card's box, text and icons aren't widgets, so they're queued for render()
            draws.add((g, f, t) -> {
                ArenaUi.box(g, formLeft, ry, avail, PRESET_ROW_H, ArenaUi.mix(t.panel.getRGB(), t.bg.getRGB(), 0.5f), ArenaUi.divider(t));
                ArenaUi.text(g, f, p.name(), textMax, formLeft + 5, ry + 3, t.header.getRGB());
                ArenaUi.text(g, f, summary, textMax, formLeft + 5, ry + 13, t.subtext.getRGB());
                for (int i = 0; i < shownIcons; i++) g.item(icons.get(i), formLeft + 9 + textMax + i * 17, ry + 4);
            });

            // The buttons line up from bx rightward, centered in the card's height
            int bx = formLeft + avail - buttonsW - 4;
            int by = ry + (PRESET_ROW_H - 16) / 2;
            place(add, FlatButton.of(bx, by, applyW, 16, "Apply", null, Style.NORMAL, () -> applyPreset(p))
                    .tooltip("Replace this mob's equipment, potion effects and enchantments with the preset's."
                            + " The mob type, count, variant and riding mob stay the same."));
            bx += applyW + 4;
            if (confirming) {
                // Second step of deleting: the trash was clicked once, now confirm or keep it
                place(add, FlatButton.of(bx, by, deleteW, 16, "Delete", Icon.TRASH, Style.DANGER, () -> {
                    ClientPlayNetworking.send(MobPresetActionPayload.delete(p.name()));
                    confirmDeletePreset = "";
                    notice("Deleted \"" + p.name() + "\".", false);
                }).tooltip("Delete this preset for everyone on the server. Mobs already wearing its gear keep it."));
                bx += deleteW + 2;
                place(add, FlatButton.of(bx, by, 16, 16, "", Icon.CROSS, Style.GHOST,
                        () -> { confirmDeletePreset = ""; rebuildScreen.run(); }).tooltip("Keep this preset"));
            } else {
                // First click on the trash only asks (deleting affects everyone on the server)
                place(add, FlatButton.of(bx, by, 16, 16, "", Icon.TRASH, Style.GHOST,
                        () -> { confirmDeletePreset = p.name(); presetNotice = ""; rebuildScreen.run(); })
                        .tooltip("Delete preset…"));
            }
            y += PRESET_ROW_H + 3;
        }

        // ── Save the form's loadout: name box + Save preset (Overwrite when the name is taken) ──
        y += 3;
        label("Save this mob's loadout as a preset", formLeft + 2, y);
        y += 10;
        // If the typed name is already used, the button says Overwrite and is outlined in red as a warning
        boolean taken = presetExists(pendingPresetName);
        String saveLabel = taken ? "Overwrite" : "Save preset";
        int saveW = FlatButton.fitWidth(font, saveLabel, Icon.CHECK);
        ThemedField nameField = place(add, new ThemedField(font, "preset.name", formLeft, y, avail - saveW - 6, 16,
                "Preset name, e.g. Iron Knight"));
        nameField.setMaxLength(MobPresetsPayload.MAX_NAME_LENGTH);
        nameField.setValue(pendingPresetName);
        nameField.setResponder(text -> {
            boolean wasTaken = presetExists(pendingPresetName);
            pendingPresetName = text;
            if (wasTaken != presetExists(text)) rebuildScreen.run(); // swap Save preset / Overwrite
        });
        place(add, FlatButton.of(formLeft + avail - saveW, y, saveW, 16, saveLabel, Icon.CHECK,
                taken ? Style.DANGER_OUTLINE : Style.NORMAL, this::savePreset)
                .tooltip(taken ? "A preset with this name exists: replace it with this mob's loadout (Enter)"
                        : "Save this mob's equipment, potion effects and enchantments as a preset (Enter)"));
        y += 16 + 4;

        // The last action's message ("Saved …" in green, a problem in red) under the name box
        if (!presetNotice.isEmpty()) {
            int ny = y;
            String text = presetNotice;
            boolean error = presetNoticeError;
            draws.add((g, f, t) -> ArenaUi.text(g, f, text, avail - 4, formLeft + 2, ny, error ? t.danger.getRGB() : t.success.getRGB()));
            y += 12;
        }
        return y;
    }

    /** Shows a message in the Loadout presets section (red when error is true). */
    private void notice(String text, boolean error) {
        presetNotice = text;
        presetNoticeError = error;
        if (rebuild != null) rebuild.run();
    }

    /** True if a preset already has this name (ignoring case), so Save would overwrite it. */
    private static boolean presetExists(String name) {
        String n = name.trim();
        return !n.isEmpty() && MobPresetCache.get().stream().anyMatch(p -> p.name().equalsIgnoreCase(n));
    }

    /** Fills the equipment, potion effects and enchantments from a preset. Everything else stays. */
    private void applyPreset(MobPresetsPayload.PresetEntry p) {
        savedEquip[0] = p.mainHandItem();
        savedEquip[1] = p.offHandItem();
        // Armor goes in slots 2-5; a preset with fewer than 4 pieces leaves the rest empty
        for (int i = 0; i < 4; i++) savedEquip[2 + i] = i < p.armorItems().size() ? p.armorItems().get(i) : "";
        // Replace, not add to: the mob ends up with exactly the preset's effects and enchantments
        potionEffectEntries.clear();
        enchantmentEntries.clear();
        parseEffects(p.potionEffects());
        parseEnchants(p.enchantments());
        // Open the sections that now have something in them, so the change is visible
        if (!potionEffectEntries.isEmpty()) showEffects = true;
        if (!enchantmentEntries.isEmpty()) showEnchants = true;
        confirmDeletePreset = "";
        validationError = "";
        notice("Applied \"" + p.name() + "\".", false);
    }

    /** Sends the form's current loadout to the server as a preset named in the name box. */
    private void savePreset() {
        // Checks first: each problem shows a red notice and stops before anything is sent
        String name = pendingPresetName.trim();
        if (name.isEmpty()) { notice("Give the preset a name first.", true); return; }
        boolean empty = Arrays.stream(savedEquip).allMatch(String::isBlank)
                && potionEffectEntries.isEmpty() && enchantmentEntries.isEmpty();
        if (empty) { notice("Nothing to save yet: add equipment, potion effects or enchantments.", true); return; }
        // Every filled slot must be a real item, or the preset would hand out nothing
        for (int i = 0; i < EQUIP_SLOTS.length; i++) {
            String item = savedEquip[i].trim();
            if (!item.isEmpty() && !ArenaUi.isKnownItem(item)) {
                notice(EQUIP_SLOTS[i] + ": \"" + item + "\" isn't a known item.", true);
                return;
            }
        }

        List<String> armor = new ArrayList<>();
        for (int i = 2; i < 6; i++) armor.add(savedEquip[i].trim()); // all 4, so each piece keeps its slot
        // Effects and enchantments are sent as text, the same way they're saved on a mob:
        // "effect:seconds:amplifier,..." and "slot:enchantment:level,..."
        String effects = potionEffectEntries.stream().map(e -> e[0] + ":" + e[1] + ":" + e[2]).collect(Collectors.joining(","));
        String enchants = enchantmentEntries.stream().map(e -> e[2] + ":" + e[0] + ":" + e[1]).collect(Collectors.joining(","));
        boolean replacing = presetExists(name); // checked before sending, for "Updated" vs "Saved"
        // The server saves it and sends us back the new preset list (MobPresetsPayload)
        ClientPlayNetworking.send(MobPresetActionPayload.save(new MobPresetsPayload.PresetEntry(
                name, savedEquip[0].trim(), savedEquip[1].trim(), armor, effects, enchants)));
        pendingPresetName = "";
        confirmDeletePreset = "";
        notice((replacing ? "Updated" : "Saved") + " \"" + name + "\".", false);
    }

    /** "4 items · 2 effects · 1 enchantment", for a preset's card. */
    private static String presetSummary(MobPresetsPayload.PresetEntry p) {
        // Count the filled slots, and the comma-separated entries in the effect / enchantment text
        long items = presetItems(p).stream().filter(s -> !s.isBlank()).count();
        long effects = p.potionEffects().isBlank() ? 0 : p.potionEffects().split(",").length;
        long enchants = p.enchantments().isBlank() ? 0 : p.enchantments().split(",").length;
        List<String> parts = new ArrayList<>();
        if (items > 0) parts.add(ArenaUi.plural((int) items, "item"));
        if (effects > 0) parts.add(ArenaUi.plural((int) effects, "effect"));
        if (enchants > 0) parts.add(ArenaUi.plural((int) enchants, "enchantment"));
        return parts.isEmpty() ? "Empty" : String.join(" · ", parts);
    }

    /** Main hand, offhand, then the 4 armor slots. */
    private static List<String> presetItems(MobPresetsPayload.PresetEntry p) {
        List<String> items = new ArrayList<>(List.of(p.mainHandItem(), p.offHandItem()));
        items.addAll(p.armorItems());
        return items;
    }

    /** The preset's items as icons, skipping empty slots and IDs that aren't items. */
    private static List<ItemStack> presetIcons(MobPresetsPayload.PresetEntry p) {
        List<ItemStack> icons = new ArrayList<>();
        for (String id : presetItems(p)) {
            if (id.isBlank()) continue;
            ItemStack stack = ArenaUi.itemFor(id.trim());
            if (!stack.isEmpty()) icons.add(stack);
        }
        return icons;
    }

    /** Which set of variant buttons a mob type gets: "slime", "zombie" or "" for none. */
    private static String kindOf(String type) {
        return isSlime(type) ? "slime" : isZombieLike(type) ? "zombie" : "";
    }

    /** Shows the typed item's icon in the box, and a red border when it isn't a real item. */
    private static void updateItemField(ThemedField f, String text) {
        f.setIcon(ArenaUi.itemFor(text.trim()));
        f.setError(!text.isBlank() && !ArenaUi.isKnownItem(text));
    }

    /** Gives a text box autocomplete from a registry (every item, mob, effect, ...). */
    private SuggestionManager suggestions(ThemedField field, Registry<?> registry) {
        SuggestionManager m = new SuggestionManager(field, registry, MAX_VISIBLE_SUGGESTIONS);
        managers.add(m);
        return m;
    }

    /** The open Potion effects section: the effects added so far, then a row to add one. Returns the y below it. */
    private int buildEffects(Consumer<AbstractWidget> add, Font font, int y, int avail, Runnable rebuildScreen) {
        // Effects already added, one per line: "Speed I · infinite" and a small × to remove it
        for (int i = 0; i < potionEffectEntries.size(); i++) {
            final int idx = i; // a fixed copy of i for the × button's lambda
            String[] e = potionEffectEntries.get(i);
            String text = WaveEditor.effectText(e[0], e[1], e[2]);
            int ty = y;
            draws.add((g, f, t) -> ArenaUi.text(g, f, text, avail - 24, formLeft + 4, ty + 2, t.accent.getRGB()));
            place(add, FlatButton.of(formLeft + avail - 12, y, 12, 12, "", Icon.CROSS, Style.GHOST,
                    () -> { potionEffectEntries.remove(idx); rebuildScreen.run(); }).tooltip("Remove effect"));
            y += 13;
        }

        // A row for the next effect. The width left after the Add button is split into 4 units:
        // the effect ID box gets 2, Duration 1 and Level 1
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

    /** The effect row's Add: checks it, adds it to the list and clears the row. */
    private void addPendingEffect() {
        String id = pendingPotionId.trim();
        if (id.isEmpty()) return; // nothing typed: Add does nothing
        // "inf" / "infinite" are stored as -1 seconds, which means the effect never runs out
        String dur = pendingPotionDuration.trim();
        if (dur.equalsIgnoreCase("inf") || dur.equalsIgnoreCase("infinite")) dur = "-1";
        // Integer.parseInt throws an exception for text that isn't a number; catching it keeps level 1
        int amplifier = 1;
        try {
            amplifier = Integer.parseInt(pendingPotionAmplifier.trim());
        } catch (NumberFormatException ignored) {
            // blank or not a number: level 1
        }
        amplifier = Math.clamp(amplifier, 1, 256); // keep the level between 1 and 256
        // A blank duration means 60 seconds
        potionEffectEntries.add(new String[]{id, dur.isEmpty() ? "60" : dur, String.valueOf(amplifier)});
        // Empty the row for the next effect, and rebuild so the new line appears above it
        pendingPotionId = "";
        pendingPotionDuration = "";
        pendingPotionAmplifier = "";
        if (rebuild != null) rebuild.run();
    }

    /** The open Enchantments section: the enchantments added so far, then a row to add one. Returns the y below it. */
    private int buildEnchants(Consumer<AbstractWidget> add, Font font, int y, int avail, Runnable rebuildScreen) {
        // Enchantments already added, one per line ("Sharpness II on main hand"), like the effects
        for (int i = 0; i < enchantmentEntries.size(); i++) {
            final int idx = i;
            String[] en = enchantmentEntries.get(i);
            String text = WaveEditor.enchantText(en[0], en[1], en[2]);
            int ty = y;
            draws.add((g, f, t) -> ArenaUi.text(g, f, text, avail - 24, formLeft + 4, ty + 2, new WaveEditor.Tag("", WaveEditor.TagKind.ENCHANT).color(t)));
            place(add, FlatButton.of(formLeft + avail - 12, y, 12, 12, "", Icon.CROSS, Style.GHOST,
                    () -> { enchantmentEntries.remove(idx); rebuildScreen.run(); }).tooltip("Remove enchantment"));
            y += 13;
        }

        // A row for the next enchantment, split like the effect row: ID (2 units), Level, Applies to.
        // The Level label shows the allowed range for the enchantment typed so far, like "Level (1-5)".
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
        // Autocomplete needs the world's enchantment list; without a world loaded, the box just takes text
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

        // "Applies to" is one button that cycles through the slots on each click. % wraps the index
        // back to 0 after the last slot (Boots → Main Hand).
        place(add, FlatButton.of(targetX, y, unit, 16, ENCHANT_TARGETS[pendingEnchantTargetIndex], null, Style.NORMAL,
                () -> { pendingEnchantTargetIndex = (pendingEnchantTargetIndex + 1) % ENCHANT_TARGETS.length; rebuildScreen.run(); })
                .tooltip("Click to pick which item gets the enchantment"));

        place(add, FlatButton.of(formLeft + avail - addW, y, addW, 16, "Add", Icon.PLUS, Style.NORMAL, this::addPendingEnchant)
                .tooltip("Add this enchantment (Enter)"));
        return y + 16 + 8;
    }

    /** The enchantment row's Add: checks it, adds it to the list and clears the row. */
    private void addPendingEnchant() {
        String id = pendingEnchantId.trim();
        if (id.isEmpty()) return;
        int level = 1;
        try {
            level = Integer.parseInt(pendingEnchantLevel.trim());
        } catch (NumberFormatException ignored) {
            // blank or not a number: level 1
        }
        // At least 1, and no higher than the enchantment allows (when it's known)
        level = Math.max(1, level);
        int max = maxEnchantLevel(id);
        if (max > 0) level = Math.min(level, max);
        // Stored as {id, level, slot key}; the key ("mainhand") is what gets saved, not the label
        enchantmentEntries.add(new String[]{id, String.valueOf(level), ENCHANT_TARGET_KEYS[pendingEnchantTargetIndex]});
        pendingEnchantId = "";
        pendingEnchantLevel = "";
        if (rebuild != null) rebuild.run();
    }

    /** Enchantments are data-driven, so they come from the world's registries rather than BuiltInRegistries. */
    private static @Nullable Registry<Enchantment> enchantmentRegistry() {
        // The client's copy of the world; null when no world is loaded
        var level = Minecraft.getInstance().level;
        return level == null ? null : level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
    }

    /**
     * The highest level an enchantment has in vanilla (Sharpness = 5), or -1 when unknown. Shown in
     * the Level label, and a higher level typed in is lowered to it.
     */
    private static int maxEnchantLevel(String enchantId) {
        try {
            Registry<Enchantment> registry = enchantmentRegistry();
            if (registry == null || enchantId.isBlank()) return -1;
            // get() gives an Optional (maybe empty); map() reads the max level if the enchantment exists
            return registry.get(Identifier.parse(enchantId.trim()))
                    .map(holder -> holder.value().getMaxLevel()).orElse(-1);
        } catch (Exception e) {
            return -1; // Identifier.parse throws on half-typed text like "minecraft:Sharp"
        }
    }

    // ── Submitting ───────────────────────────────────────────────────────────

    /** Checks the form and sends it. Shows a message instead if something is wrong. */
    public void trySubmit() {
        if (onSubmit == null) return; // buildWidgets hasn't run yet
        // Stop at the first problem and show it (render() draws validationError)
        String problem = firstProblem();
        if (problem != null) {
            validationError = problem;
            return;
        }
        String mob = savedMobType.trim();
        int count = parseCount();
        // The variant button's key becomes the size number the server uses:
        // slime size 1 / 2 / 4, or -1 for a baby and 0 for an adult; null = no variant
        Integer size = switch (savedMobVariant) {
            case "small" -> 1;
            case "medium" -> 2;
            case "large" -> 4;
            case "baby" -> -1;
            case "adult" -> 0;
            default -> null;
        };

        // Armor is slots 2-5 of savedEquip; only the filled ones are sent
        List<String> armorItems = new ArrayList<>();
        for (int i = 2; i < 6; i++) if (!savedEquip[i].isBlank()) armorItems.add(savedEquip[i].trim());

        // Each list becomes one line of text: "effect:seconds:level,..." and "slot:enchantment:level,..."
        String potionEffects = potionEffectEntries.stream()
                .map(e -> e[0] + ":" + e[1] + ":" + e[2])
                .collect(Collectors.joining(","));
        String enchantments = enchantmentEntries.stream()
                .map(e -> e[2] + ":" + e[0] + ":" + e[1])
                .collect(Collectors.joining(","));

        // Hand everything to ArenaEditors, which puts the mob in the wave editor's draft.
        // Empty settings are sent as null, meaning "not set".
        validationError = "";
        onSubmit.onSubmit(
                mob, count, size,
                blankToNull(savedRidingMob),
                blankToNull(savedEquip[0]),
                blankToNull(savedEquip[1]),
                armorItems,
                potionEffects.isEmpty() ? null : potionEffects,
                enchantments.isEmpty() ? null : enchantments);
        reset(); // empty form for the next Add Mob
    }

    /** Empty text becomes null (nothing set), anything else is trimmed. */
    private static @Nullable String blankToNull(String s) {
        return s.isBlank() ? null : s.trim();
    }

    /** The Count box as a number: 1 when it's empty, -1 when it isn't a whole number. */
    private int parseCount() {
        try {
            return savedMobCount.isBlank() ? 1 : Integer.parseInt(savedMobCount.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** The first thing stopping the form from being added, or null if it's ready. */
    private @Nullable String firstProblem() {
        // Checked top to bottom in the order the form shows them, so the message points at the first bad box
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
                // Suggest the nearest real item for a typo ("sheild" → "Did you mean shield?")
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
        showPresets = false;
        pendingPresetName = "";
        presetNotice = "";
        presetNoticeError = false;
        confirmDeletePreset = "";
    }

    /** Fills the form from an existing mob, to edit it. Call before buildWidgets(). */
    public void prefill(ArenaDataPayload.MobEntry mob) {
        prefillFrom(mob);
        editMode = true;
        originalCount = mob.count();
        originalForm = formState(); // snapshot to compare against for "Unsaved changes"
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
        // StringBuilder joins many pieces into one string; '|' separates them so "ab|c" can't match "a|bc"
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
        // A new mob: Add to Wave instead of Save Mob, and nothing counts as unsaved
        editMode = false;
        originalCount = 0;
    }

    /** Copies every setting of a mob into the form (shared by prefill and prefillAsNew). */
    private void prefillFrom(ArenaDataPayload.MobEntry mob) {
        reset(); // start from an empty form so nothing from the last mob is left over
        savedMobType = mob.mobType();
        savedMobCount = String.valueOf(mob.count());

        // The size number back to a variant button key (the reverse of trySubmit)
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

        // The server sends null for anything not set; the form uses "" (an empty box) instead
        savedRidingMob = mob.ridingMob() != null ? mob.ridingMob() : "";
        savedEquip[0] = mob.mainHandItem() != null ? mob.mainHandItem() : "";
        savedEquip[1] = mob.offHandItem() != null ? mob.offHandItem() : "";
        List<String> armor = mob.armorItems();
        for (int i = 0; i < 4; i++) {
            savedEquip[2 + i] = armor != null && armor.size() > i && armor.get(i) != null ? armor.get(i) : "";
        }

        parseEffects(mob.potionEffects());
        parseEnchants(mob.enchantments());

        // Open only the sections the mob actually uses
        showEffects = !potionEffectEntries.isEmpty();
        showEnchants = !enchantmentEntries.isEmpty();
        showRiding = !savedRidingMob.isEmpty();
    }

    /** Adds the effects from a saved "effect:seconds:amplifier,..." string to the form's effect list. */
    private void parseEffects(@Nullable String effects) {
        if (effects == null || effects.isEmpty()) return;
        for (String entry : effects.split(",")) {
            /* "minecraft:speed:60:2" splits into [minecraft, speed, 60, 2]. The ID has its own ":",
               so read from the end: the last part is the level, the one before it the duration,
               and everything in front is joined back into the ID. */
            String[] parts = entry.trim().split(":");
            if (parts.length >= 3) {
                String amp = parts[parts.length - 1];
                String dur = parts[parts.length - 2];
                String effectId = String.join(":", Arrays.copyOfRange(parts, 0, parts.length - 2));
                potionEffectEntries.add(new String[]{effectId, dur, amp});
            }
        }
    }

    /** Adds the enchantments from a saved "slot:enchantment:level,..." string to the form's list. */
    private void parseEnchants(@Nullable String enchants) {
        if (enchants == null || enchants.isEmpty()) return;
        for (String entry : enchants.split(",")) {
            // "mainhand:minecraft:sharpness:5": the slot is first, the level last, the ID in between
            String[] parts = entry.trim().split(":");
            if (parts.length >= 3) {
                String lvl = parts[parts.length - 1];
                String target = parts[0];
                String enchantId = String.join(":", Arrays.copyOfRange(parts, 1, parts.length - 1));
                enchantmentEntries.add(new String[]{enchantId, lvl, target});
            }
        }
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
        // The text starts just right of the Back button (same width math as buildWidgets uses)
        int backW = FlatButton.fitWidth(font, "Wave " + waveNumber, Icon.CHEVRON_LEFT);
        int tx = formLeft + backW + 10;
        String title = editMode ? "Edit Mob" : "Add Mob";
        int titleW = font.width(Component.literal(title).withStyle(ChatFormatting.BOLD));
        // Long arena / wave names are cut with "…" so the title always fits; noteCut lets hovering show the full text
        String fullCrumb = arenaName + " › " + waveName;
        String crumbShown = ArenaUi.truncate(font, fullCrumb, Math.max(0, right - tx - titleW - 12));
        String crumb = crumbShown + " › ";
        g.text(font, crumb, tx, guiTop + 10, t.subtext.getRGB(), false);
        ArenaUi.noteCut(font, fullCrumb, crumbShown, tx, guiTop + 10);
        g.text(font, Component.literal(title).withStyle(ChatFormatting.BOLD), tx + font.width(crumb), guiTop + 10, t.header.getRGB(), false);
        g.fill(dx, guiTop + 28, dx + dw, guiTop + 29, ArenaUi.divider(t)); // 1 px line under the header

        // ── Form labels, clipped to the scrolling area ──
        // Scissor: nothing drawn until disableScissor() shows outside this rectangle, so
        // labels scrolled past the top or bottom are cut off instead of drawing over the header/footer
        g.enableScissor(dx, clipTop, formRight + 1, clipBottom);
        ArenaUi.setHoverClip(clipTop, clipBottom); // text scrolled out of view can't be hovered
        for (Draw d : draws) d.draw(g, font, t);
        ArenaUi.clearHoverClip();
        g.disableScissor();
        // A scrollbar only when the form is taller than the area showing it
        int visible = clipBottom - clipTop;
        if (contentHeight > visible) {
            // Pixel-based scrollbar: total and visible measured in pixels instead of rows
            ArenaUi.scrollbar(g, t, formRight - 2, clipTop, visible, contentHeight, visible, scroll);
        }

        // ── Preview column ──
        /* validationError is set when Add was pressed and failed; otherwise firstProblem() is
           checked live each frame, so the warning updates as you type. */
        String problem = !validationError.isEmpty() ? validationError : firstProblem();
        boolean blockingShown = !validationError.isEmpty();
        if (previewW > 0) {
            renderPreview(g, font, t, dx + dw - previewW, guiTop + 29, previewW,
                    footerY(guiTop, guiHeight) - 5 - (guiTop + 29), waveNumber, waveTotalMobs, problem);
        }

        // ── Footer ──
        int fy = footerY(guiTop, guiHeight);
        g.fill(dx, fy - 5, dx + dw, fy - 4, ArenaUi.divider(t));
        int textMax = dw - PAD * 2 - 140; // leave room for the Cancel and Add buttons on the right
        /* One line on the left of the footer, in order of importance: the problem (only when
           there's no preview column to show it, and not on a still-empty form), else
           "Unsaved changes", else a hint about the keys. */
        if (previewW == 0 && problem != null && (blockingShown || !savedMobType.isBlank())) {
            ArenaUi.text(g, font, problem, textMax, dx + PAD, fy + 4, t.danger.getRGB());
        } else if (hasUnsavedChanges()) {
            ArenaUi.unsavedNote(g, font, t, dx + PAD, fy + 4);
        } else {
            ArenaUi.text(g, font, "Tab completes an ID or moves to the next field · Enter adds · Esc goes back", textMax, dx + PAD, fy + 4, t.subtext.getRGB());
        }
    }

    /**
     * The preview column: a card for the mob as it will spawn, a line for each piece of gear and
     * effect, a warning box when something is wrong, and the wave's new mob total.
     */
    private void renderPreview(GuiGraphicsExtractor g, Font font, Theme t, int x, int y, int w, int h,
                               int waveNumber, int waveTotalMobs, @Nullable String problem) {
        // Background, and a 1 px line on its left edge to separate it from the form
        g.fill(x, y, x + w, y + h, t.sidebar.getRGB());
        g.fill(x, y, x + 1, y + h, ArenaUi.divider(t));
        // px / pw: the inside of the column with 8 px padding; cy walks down as each part is drawn
        int px = x + 8, pw = w - 16;
        int cy = y + 7;
        g.text(font, "Preview", px, cy, t.subtext.getRGB(), false);
        cy += 13;

        // Card: spawn egg, "3 × Zombie", "Baby · riding Chicken"
        String type = savedMobType.trim();
        boolean known = ArenaUi.isKnownMob(type);
        int count = Math.max(parseCount(), 1); // a bad count previews as 1
        ArenaUi.box(g, px, cy, pw, 30, ArenaUi.mix(t.panel.getRGB(), t.bg.getRGB(), 0.5f), ArenaUi.divider(t));
        // The spawn egg, or a "?" while the mob type isn't a real mob
        ItemStack egg = known ? ArenaUi.spawnEggFor(type) : ItemStack.EMPTY;
        if (!egg.isEmpty()) g.item(egg, px + 5, cy + 7);
        else g.centeredText(font, "?", px + 13, cy + 11, t.subtext.getRGB());
        String name = known ? count + " × " + ArenaUi.mobName(type) : "No mob yet";
        String nameShown = ArenaUi.truncate(font, name, pw - 30);
        g.text(font, Component.literal(nameShown).withStyle(ChatFormatting.BOLD), px + 25, cy + 6, t.header.getRGB(), false);
        ArenaUi.noteCut(font, name, nameShown, px + 25, cy + 6);
        // Second line: the variant and the mount, joined with " · ", only if there are any
        List<String> sub = new ArrayList<>();
        if (!savedMobVariant.isEmpty()) sub.add(ArenaUi.prettyId(savedMobVariant));
        if (!savedRidingMob.isBlank() && ArenaUi.isKnownMob(savedRidingMob)) sub.add("riding " + ArenaUi.mobName(savedRidingMob.trim()));
        if (!sub.isEmpty()) {
            ArenaUi.text(g, font, String.join(" · ", sub), pw - 30, px + 25, cy + 17, t.subtext.getRGB());
        }
        cy += 30 + 8;

        /* Gear, effects, enchantments, riding: one line each. The form is turned into the same
           values a saved mob has and passed to WaveEditor.describe, so the lines match the wave
           list exactly. Unknown items are left out (null) rather than shown. */
        List<String> armor = new ArrayList<>();
        for (int i = 2; i < 6; i++) armor.add(savedEquip[i].isBlank() || !ArenaUi.isKnownItem(savedEquip[i]) ? null : savedEquip[i].trim());
        boolean anyArmor = armor.stream().anyMatch(a -> a != null);
        String effects = potionEffectEntries.stream().map(e -> e[0] + ":" + e[1] + ":" + e[2]).collect(Collectors.joining(","));
        String enchants = enchantmentEntries.stream().map(e -> e[2] + ":" + e[0] + ":" + e[1]).collect(Collectors.joining(","));
        List<WaveEditor.Tag> tags = WaveEditor.describe(
                ArenaUi.isKnownItem(savedEquip[0]) ? savedEquip[0].trim() : null,
                ArenaUi.isKnownItem(savedEquip[1]) ? savedEquip[1].trim() : null,
                anyArmor ? armor : null, effects, enchants, null);

        /* Work out the bottom parts first, so the list knows where it must stop:
           the wave total sits on the last line, and the warning box (if any) just above it. */
        int bottomLine = y + h - 14;
        int warnH = 0;
        List<net.minecraft.util.FormattedCharSequence> warnLines = List.of();
        // No warning on a still-empty form, unless Add was already pressed
        if (problem != null && (!validationError.isEmpty() || !type.isEmpty())) {
            warnLines = font.split(Component.literal(problem), pw - 10); // wrap to the column width
            warnH = warnLines.size() * 9 + 8; // 9 px per line plus 4 px padding top and bottom
        }
        int listBottom = bottomLine - 6 - (warnH > 0 ? warnH + 6 : 0);
        for (int i = 0; i < tags.size(); i++) {
            // Out of room: "+3 more" for the rest, and stop
            if (cy + 10 > listBottom) {
                g.text(font, "+" + (tags.size() - i) + " more", px, cy, t.subtext.getRGB(), false);
                cy += 11;
                break;
            }
            WaveEditor.Tag tag = tags.get(i);
            ArenaUi.text(g, font, tag.text(), pw, px, cy, tag.color(t));
            cy += 11;
        }
        if (tags.isEmpty()) {
            g.text(font, "No gear or effects", px, cy, t.subtext.getRGB(), false);
            cy += 11;
        }

        // Warning box: a red-tinted box with the wrapped problem text
        if (warnH > 0) {
            int wy = Math.max(cy + 4, listBottom + 6);
            ArenaUi.box(g, px, wy, pw, warnH, ArenaUi.tint(t, t.danger.getRGB()), ArenaUi.mix(t.danger.getRGB(), t.panel.getRGB(), 0.4f));
            int ly = wy + 4;
            for (var line : warnLines) {
                g.text(font, line, px + 5, ly, t.danger.getRGB(), false);
                ly += 9;
            }
        }

        /* "Wave 2 will have 15 mobs after this." When editing, the mob's old count is already
           in waveTotalMobs, so it's taken off before the new count is added. */
        int after = waveTotalMobs - originalCount + (known ? count : 0);
        ArenaUi.text(g, font, "Wave " + waveNumber + " will have " + ArenaUi.plural(after, "mob"), pw, px, bottomLine, t.subtext.getRGB());
    }

    // ── Suggestion dropdown and input (forwarded by ArenaEditors) ──────────

    /** Draws the open suggestion list, if any. Call after the widgets, so it sits on top. */
    public void renderDropdown(GuiGraphicsExtractor g, Font font) {
        SuggestionDropdown.render(g, font, managers, guiBottom);
    }

    /** Returns true if the key was used: suggestion navigation, or Enter to add. */
    public boolean keyPressed(KeyEvent event, @Nullable GuiEventListener focused) {
        // An open suggestion list gets the key first (arrows move, Tab / Enter pick)
        if (SuggestionDropdown.keyPressed(managers, event)) return true;
        // Enter, but not while a button is focused (Enter on a button should press that button)
        if (event.isConfirmation() && (focused == null || focused instanceof ThemedField)) {
            // Enter in an effect or enchantment row adds that row, in the preset name box saves the preset; anywhere else it adds the mob.
            // Each box's key ("effect.level", "preset.name", ...) says which part of the form it's in.
            String key = focused instanceof ThemedField f ? f.key : "";
            if (key.startsWith("effect.")) addPendingEffect();
            else if (key.startsWith("preset.")) savePreset();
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

    /** Scrolls the suggestion list, or else the form, whichever the mouse is over. */
    public boolean mouseScrolled(double mx, double my, double vertical, Runnable onScrollChanged) {
        if (SuggestionDropdown.mouseScrolled(managers, mx, my, vertical, guiBottom)) return true;
        // Over the form: scroll the form
        if (mx >= formLeft && mx < formRight && my >= clipTop && my < clipBottom) {
            int max = Math.max(0, contentHeight - (clipBottom - clipTop));
            // vertical is +1 per wheel notch up, -1 down: 12 px a notch, kept between the top and the end
            int next = (int) Math.clamp(scroll - vertical * 12, 0, max);
            // Rebuild only when it actually moved (already at the top or bottom: nothing to do)
            if (next != scroll) {
                scroll = next;
                onScrollChanged.run();
            }
            return true;
        }
        return false;
    }
}
