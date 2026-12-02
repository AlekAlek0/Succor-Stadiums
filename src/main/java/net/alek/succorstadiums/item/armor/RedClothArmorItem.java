package net.alek.succorstadiums.item.armor;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;

public class RedClothArmorItem extends Item {
    public RedClothArmorItem(ArmorMaterial material, ArmorType type, Properties properties) {
        super(properties.humanoidArmor(material, type)
                .durability(getDurability(type)));

    }

    private static int getDurability(ArmorType type) {
        return switch (type) {
            case HELMET -> 264;
            case CHESTPLATE -> 378;
            case LEGGINGS -> 346;
            case BOOTS -> 302;
            default -> 0;
        };
    }

}
