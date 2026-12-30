package net.alek.succorstadiums.datagen;

import net.minecraft.world.level.storage.loot.predicates.LootItemEntityPropertyCondition;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.advancements.predicates.entity.EntityEquipmentPredicate;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.advancements.predicates.entity.EntityPredicate;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.advancements.predicates.ItemPredicate;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Items;

import net.fabricmc.fabric.api.datagen.v1.provider.SimpleFabricLootTableSubProvider;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;

import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

import net.alek.succorstadiums.loottable.ModLootTables;
import net.alek.succorstadiums.item.ModItems;

// ModEntityLootTableProvider class
public class ModEntityLootTableProvider extends SimpleFabricLootTableSubProvider {
    public ModEntityLootTableProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, LootContextParamSets.ENTITY);
    }

    @Override
    public void generate(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> exporter) {

        // 33% chance to drop 2-4 lapis lazuli
        exporter.accept(ModLootTables.BANANA_SLIME_LOOT,
                LootTable.lootTable()
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.33f))
                                        .add(
                                                LootItem.lootTableItem(Items.LAPIS_LAZULI)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(2, 4)))
                                        )
                        )
        );

        exporter.accept(ModLootTables.FARMBIE_RED_LOOT,
                LootTable.lootTable()
                        // 75% chance to drop 0-4 sunburnt flesh
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.75f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.SUNBURNT_FLESH)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(0, 4)))
                                        )
                        )
                        // 8% chance to drop 1-2 poisonous potatoes
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.08f))
                                        .add(
                                                LootItem.lootTableItem(Items.POISONOUS_POTATO)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(1, 2)))
                                        )
                        )
                        // 2% chance to drop 0-2 rotten stew
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.02f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.ROTTEN_STEW)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(0, 2)))
                                        )
                        )
                        // 15% chance to drop 0-3 red cloth
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.15f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.RED_CLOTH_SCRAP)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(0, 3)))
                                        )
                        )
        );

        exporter.accept(ModLootTables.FARMBIE_BLUE_LOOT,
                LootTable.lootTable()
                        // 75% chance to drop 0-5 sun burnt flesh
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.75f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.SUNBURNT_FLESH)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(0, 5)))
                                        )
                        )
                        // 10% chance to drop 1-3 poisonous potatoes
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.1f))
                                        .add(
                                                LootItem.lootTableItem(Items.POISONOUS_POTATO)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(1, 3)))
                                        )
                        )
                        // 15% chance to drop 0-4 magic flesh
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.15f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.MAGIC_FLESH)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(0, 4)))
                                        )
                        )
                        // 3% chance to drop 0-2 rotten stew
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.03f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.ROTTEN_STEW)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(0, 2)))
                                        )
                        )
                        // 15% chance to drop 0-3 blue cloth
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.15f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.BLUE_CLOTH_SCRAP)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(0, 3)))
                                        )
                        )
        );

        exporter.accept(ModLootTables.GRASS_CREEPER_LOOT,
                LootTable.lootTable()
                        // 100% chance to drop 0-3 plant powder
                        .withPool(
                                LootPool.lootPool()
                                        .add(
                                                LootItem.lootTableItem(ModItems.PLANT_POWDER)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(0, 3)
                                                                )
                                                        )
                                        )
                        )
                        // 66% chance to drop 0-4 plant fiber
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.66f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.PLANT_FIBER)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(0, 4)
                                                                )
                                                        )
                                        )
                        )
        );

        exporter.accept(ModLootTables.SKELCROW_LOOT,
                LootTable.lootTable()
                        // 100% chance to drop 0-4 skelcrow bone
                        .withPool(
                                LootPool.lootPool()
                                        .add(
                                                LootItem.lootTableItem(ModItems.SKELCROW_BONE)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(0, 4)
                                                                )
                                                        )
                                        )
                        )
                        // 50% chance to drop 0-4 bale arrows
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.5f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.BALE_ARROW)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(0, 4)))
                                        )
                        )
                        // 77% chance to drop 0-3 hay clump
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.77f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.HAY_CLUMP)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(0, 3)))
                                        )
                        )
                        // 1% chance to drop 1 lucky needle while a haystack is in the offhand
                        .withPool(
                                LootPool.lootPool()
                                        .when(holdingHaystack())
                                        .when(LootItemRandomChanceCondition.randomChance(0.01f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.LUCKY_NEEDLE)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.exactly(1)))
                                        )
                        )
                        // 0.5% chance to drop 1 lucky needle otherwise
                        .withPool(
                                LootPool.lootPool()
                                        .when(holdingHaystack().invert())
                                        .when(LootItemRandomChanceCondition.randomChance(0.005f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.LUCKY_NEEDLE)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.exactly(1)))
                                        )
                        )
        );

        exporter.accept(ModLootTables.GRAY_SPIDER_LOOT,
                LootTable.lootTable()
                        // 100% chance to drop 0-2 gray spider eyes
                        .withPool(
                                LootPool.lootPool()
                                        .add(
                                                LootItem.lootTableItem(ModItems.GRAY_SPIDER_EYE)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(0, 2)
                                                                )
                                                        )
                                        )
                        )
                        // 35% chance to drop 1-3 gray spider legs
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.35f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.GRAY_SPIDER_LEG)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(1, 3)))
                                        )
                        )
                        // 15% chance to drop 0-4 spider carapace
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.15f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.SPIDER_CARAPACE)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ContextIntProviders.between(0, 4)))
                                        )
                        )
        );
    }

    // Checks that the player who killed the mob has a Haystack in their offhand
    private static LootItemCondition.Builder holdingHaystack() {
        return LootItemEntityPropertyCondition.hasProperties(
                LootContext.EntityTarget.ATTACKING_PLAYER,
                EntityPredicate.Builder.entity().equipment(
                        EntityEquipmentPredicate.Builder.equipment()
                                .offhand(ItemPredicate.Builder.item()
                                        .of(BuiltInRegistries.ITEM, ModItems.HAYSTACK))
                )
        );
    }
}