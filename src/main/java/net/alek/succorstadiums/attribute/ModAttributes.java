package net.alek.succorstadiums.attribute;

import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.core.Registry;
import net.minecraft.core.Holder;

import net.alek.succorstadiums.SuccorStadiums;

// ModAttributes class
public final class ModAttributes {

    public static final Holder<Attribute> MAX_MANA = register(
            "max_mana",
            new RangedAttribute("attribute.name.succorstadiums.max_mana", 10.0, 0.0, 1024.0).setSyncable(true)
    );

    private static Holder<Attribute> register(String name, Attribute attribute) {
        return Registry.registerForHolder(
                BuiltInRegistries.ATTRIBUTE,
                Identifier.fromNamespaceAndPath("succorstadiums", name),
                attribute
        );
    }

    public static void registerModAttributes() {

        SuccorStadiums.LOGGER.info("Registering Mod Attributes for " + SuccorStadiums.MOD_ID);

    }
}