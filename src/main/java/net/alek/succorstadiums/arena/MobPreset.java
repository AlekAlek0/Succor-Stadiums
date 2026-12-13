package net.alek.succorstadiums.arena;

import java.util.ArrayList;
import java.util.List;

/**
 * A saved mob loadout ("Iron Knight"): the gear, potion effects and enchantments a mob spawns with,
 * without the mob itself, so one preset can be put on a zombie, a skeleton or a piglin.
 * Saved in presets.json by MobPresetManager. Strings use the same formats as WaveMob, and an empty
 * string means "nothing".
 */
public class MobPreset {

    private String name;
    private String mainHandItem;
    private String offHandItem;
    private List<String> armorItems; // always 4: helmet, chestplate, leggings, boots ("" = empty slot)
    private String potionEffects;    // "effect:seconds:amplifier,..." like WaveMob
    private String enchantments;     // "slot:enchantment:level,..." like WaveMob

    public MobPreset(String name, String mainHandItem, String offHandItem, List<String> armorItems,
                     String potionEffects, String enchantments) {
        this.name = name;
        this.mainHandItem = mainHandItem;
        this.offHandItem = offHandItem;
        this.armorItems = new ArrayList<>(armorItems);
        this.potionEffects = potionEffects;
        this.enchantments = enchantments;
    }

    // Gson fills fields straight from the file, so a hand-edited file could leave any of them null
    public String getName() { return name == null ? "" : name; }
    public String getMainHandItem() { return mainHandItem == null ? "" : mainHandItem; }
    public String getOffHandItem() { return offHandItem == null ? "" : offHandItem; }
    public String getPotionEffects() { return potionEffects == null ? "" : potionEffects; }
    public String getEnchantments() { return enchantments == null ? "" : enchantments; }

    /** Always exactly 4 entries (helmet, chestplate, leggings, boots), "" for an empty slot. */
    public List<String> getArmorItems() {
        List<String> armor = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            String item = armorItems != null && i < armorItems.size() ? armorItems.get(i) : null;
            armor.add(item == null ? "" : item);
        }
        return armor;
    }
}
