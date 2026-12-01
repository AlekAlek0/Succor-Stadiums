package net.alek.succorstadiums.menu;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.resources.Identifier;
import net.minecraft.core.Registry;

import net.alek.succorstadiums.SuccorStadiums;

// ModMenus class
public class ModMenus {

    public static final MenuType<EnhancementMenu> ENHANCEMENT = Registry.register(
            BuiltInRegistries.MENU,
            Identifier.fromNamespaceAndPath("succorstadiums", "enhancement_anvil"),
            new MenuType<>(EnhancementMenu::new, FeatureFlags.VANILLA_SET));

    public static void registerModMenus() {
        SuccorStadiums.LOGGER.info("Registering Mod Menus for " + SuccorStadiums.MOD_ID);
    }
}