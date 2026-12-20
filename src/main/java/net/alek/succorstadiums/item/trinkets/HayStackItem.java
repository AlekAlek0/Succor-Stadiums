package net.alek.succorstadiums.item.trinkets;

import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

// HayStackItem class
public class HayStackItem extends Item {
    public HayStackItem(Properties properties) {
        super(properties
                .component(
                        DataComponents.ATTRIBUTE_MODIFIERS,
                        ItemAttributeModifiers.builder()
                                .add(
                                        Attributes.SAFE_FALL_DISTANCE,
                                        new AttributeModifier(
                                                Identifier.withDefaultNamespace("haystack_safe_fall_distance"),
                                                2,
                                                AttributeModifier.Operation.ADD_VALUE
                                        ),
                                        EquipmentSlotGroup.OFFHAND
                                ).build()
                )
        );
    }
}
