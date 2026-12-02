package net.alek.succorstadiums.item.armor;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.alek.succorstadiums.SuccorStadiums;
import net.alek.succorstadiums.attribute.ModAttributes;

public class RedClothArmorItem extends Item {

    private static final Identifier SET_BONUS_MAX_MANA_ID =
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "red_cloth_set_max_mana");

    private static final double SET_BONUS_MAX_MANA = 4.0;

    public RedClothArmorItem(ArmorMaterial material, ArmorType type, Properties properties) {
        super(properties.humanoidArmor(material, type)
                .durability(getDurability(type)));

    }

    // Call once from your mod initializer to enable the full set bonus
    public static void registerSetBonus() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                updateMaxManaBonus(player);
            }
        });
    }

    // Adds or removes the +4 max mana modifier depending on whether the full set is worn
    private static void updateMaxManaBonus(ServerPlayer player) {
        AttributeInstance maxMana = player.getAttribute(ModAttributes.MAX_MANA);
        if (maxMana == null) {
            return;
        }

        boolean hasBonus = maxMana.hasModifier(SET_BONUS_MAX_MANA_ID);

        if (isWearingFullRedClothArmorSet(player)) {
            if (!hasBonus) {
                maxMana.addTransientModifier(new AttributeModifier(
                        SET_BONUS_MAX_MANA_ID,
                        SET_BONUS_MAX_MANA,
                        AttributeModifier.Operation.ADD_VALUE
                ));
            }
        } else if (hasBonus) {
            maxMana.removeModifier(SET_BONUS_MAX_MANA_ID);
        }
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

    // Accessor method to get if player is wearing full red cloth armor set
    public static boolean isWearingFullRedClothArmorSet(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof RedClothArmorItem
                && entity.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof RedClothArmorItem
                && entity.getItemBySlot(EquipmentSlot.LEGS).getItem() instanceof RedClothArmorItem
                && entity.getItemBySlot(EquipmentSlot.FEET).getItem() instanceof RedClothArmorItem;
    }
}