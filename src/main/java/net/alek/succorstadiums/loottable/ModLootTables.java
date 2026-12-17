package net.alek.succorstadiums.loottable;

import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;

import net.alek.succorstadiums.SuccorStadiums;

// ModLootTables class
public class ModLootTables {
    public static ResourceKey<LootTable> BANANA_SLIME_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "entities/banana_slime"));
    public static ResourceKey<LootTable> FARMBIE_RED_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "entities/farmbie_red"));
    public static ResourceKey<LootTable> FARMBIE_BLUE_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "entities/farmbie_blue"));
    public static ResourceKey<LootTable> GRASS_CREEPER_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "entities/grass_creeper"));
    public static ResourceKey<LootTable> SKELCROW_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "entities/skelcrow"));
    public static ResourceKey<LootTable> GRAY_SPIDER_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "entities/gray_spider"));
}