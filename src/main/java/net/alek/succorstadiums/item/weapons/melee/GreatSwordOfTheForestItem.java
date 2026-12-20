package net.alek.succorstadiums.item.weapons.melee;

import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;

import org.jspecify.annotations.NonNull;

import net.alek.succorstadiums.sound.ModSounds;
import net.alek.succorstadiums.SuccorStadiums;

public class GreatSwordOfTheForestItem extends Item {
    public GreatSwordOfTheForestItem(Properties properties) {
        super(properties.component(
                DataComponents.ATTRIBUTE_MODIFIERS,
                ItemAttributeModifiers.builder()
                        .add(
                                Attributes.ATTACK_DAMAGE,
                                new AttributeModifier(
                                        Item.BASE_ATTACK_DAMAGE_ID,
                                        11,
                                        AttributeModifier.Operation.ADD_VALUE
                                ),
                                EquipmentSlotGroup.MAINHAND
                        )
                        .add(
                                Attributes.ATTACK_SPEED,
                                new AttributeModifier(
                                        Item.BASE_ATTACK_SPEED_ID,
                                        -3.3,
                                        AttributeModifier.Operation.ADD_VALUE
                                ),
                                EquipmentSlotGroup.MAINHAND
                        )
                        .add(
                                Attributes.FRICTION_MODIFIER,
                                new AttributeModifier(
                                        Identifier.fromNamespaceAndPath(
                                                SuccorStadiums.MOD_ID, "great_sword_of_the_forest_friction"),
                                        -0.1,
                                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                                ),
                                EquipmentSlotGroup.MAINHAND).build())
        );
    }

    @Override
    public void hurtEnemy(@NonNull ItemStack itemStack, @NonNull LivingEntity mob, @NonNull LivingEntity attacker) {
        Level level = attacker.level();

        // Play a sound effect when player hurts an enemy
        level.playSound(null, attacker.getX(), attacker.getY(),  attacker.getZ(), ModSounds.GREAT_SWORD_OF_THE_FOREST_USE, SoundSource.PLAYERS, 1.0F, 1.0F);

        super.hurtEnemy(itemStack, mob, attacker);
    }
}
