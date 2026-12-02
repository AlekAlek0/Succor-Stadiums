package net.alek.succorstadiums.datagen;

import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.LootPool;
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

        exporter.accept(ModLootTables.BANANA_SLIME_LOOT,
                LootTable.lootTable()
                        // 10% chance to drop 1 banana branch
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.10f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.BANANA_BRANCH)
                                                        .apply(SetItemCountFunction.setCount(
                                                                ConstantValue.exactly(1)))
                                        )
                        )
                        // 5% chance to drop 1-3 banana slime ball
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.05f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.BANANA_SLIME_BALL)
                                                        .apply(SetItemCountFunction.setCount(
                                                                UniformGenerator.between(1, 3)))
                                        )
                        )
        );

        exporter.accept(ModLootTables.FARMBIE_LOOT,
                LootTable.lootTable()
                        // 75% chance to drop 0-4 sunburnt flesh
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.75f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.SUNBURNT_FLESH)
                                                        .apply(SetItemCountFunction.setCount(
                                                                UniformGenerator.between(0, 4)))
                                        )
                        )
                        // 8% chance to drop 1-2 poisonous potatoes
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.08f))
                                        .add(
                                                LootItem.lootTableItem(Items.POISONOUS_POTATO)
                                                        .apply(SetItemCountFunction.setCount(
                                                                UniformGenerator.between(1, 2)))
                                        )
                        )
                        // 2% chance to drop 0-2 rotten stew
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.02f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.ROTTEN_STEW)
                                                        .apply(SetItemCountFunction.setCount(
                                                                UniformGenerator.between(0, 2)))
                                        )
                        )
                        // 12.5% chance to drop 1-5 red cloth
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.125f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.RED_CLOTH_SCRAP)
                                                        .apply(SetItemCountFunction.setCount(
                                                                UniformGenerator.between(1, 5)))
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
                                                                UniformGenerator.between(0, 5)))
                                        )
                        )
                        // 10% chance to drop 1-3 poisonous potatoes
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.1f))
                                        .add(
                                                LootItem.lootTableItem(Items.POISONOUS_POTATO)
                                                        .apply(SetItemCountFunction.setCount(
                                                                UniformGenerator.between(1, 3)))
                                        )
                        )
                        // 15% chance to drop 0-4 magic flesh
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.15f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.MAGIC_FLESH)
                                                        .apply(SetItemCountFunction.setCount(
                                                                UniformGenerator.between(0, 4)))
                                        )
                        )
                        // 3% chance to drop 0-2 rotten stew
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.03f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.ROTTEN_STEW)
                                                        .apply(SetItemCountFunction.setCount(
                                                                UniformGenerator.between(0, 2)))
                                        )
                        )
                        // 15% chance to drop 2-5 blue cloth
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.15f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.BLUE_CLOTH_SCRAP)
                                                        .apply(SetItemCountFunction.setCount(
                                                                UniformGenerator.between(2, 5)))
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
                                                                UniformGenerator.between(0, 3)
                                                        )
                                                )
                                        )
                        )
                        // 66% chance to drop 0-4 plant fiber
                        .withPool(
                                LootPool.lootPool()
                                        .add(
                                                LootItem.lootTableItem(ModItems.PLANT_FIBER)
                                                        .apply(SetItemCountFunction.setCount(
                                                                        UniformGenerator.between(0, 4)
                                                                )
                                                        )
                                        )
                        )
        );

        exporter.accept(ModLootTables.SKELCROW_LOOT,
                LootTable.lootTable()
                        // 83% chance to drop 0-3 gray spider eyes
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.83f))
                                        .add(
                                                LootItem.lootTableItem(Items.BONE)
                                                        .apply(SetItemCountFunction.setCount(
                                                                        UniformGenerator.between(0, 3)
                                                                )
                                                        )
                                        )
                        )
                        // 95% chance to drop 0-2 bale arrows
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.95f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.BALE_ARROW)
                                                        .apply(SetItemCountFunction.setCount(
                                                                UniformGenerator.between(0, 2)))
                                        )
                        )
        );

        exporter.accept(ModLootTables.GRAY_SPIDER_LOOT,
                LootTable.lootTable()
                        // 35% chance to drop 1-3 gray spider eyes
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.35f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.GRAY_SPIDER_EYE)
                                                        .apply(SetItemCountFunction.setCount(
                                                                        UniformGenerator.between(1, 3)
                                                                )
                                                        )
                                        )
                        )
                        // 20% chance to drop 1-3 gray spider legs
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.2f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.GRAY_SPIDER_LEG)
                                                        .apply(SetItemCountFunction.setCount(
                                                                UniformGenerator.between(1, 3)))
                                        )
                        )
                        // 20% chance to drop 2-4 spider carapace
                        .withPool(
                                LootPool.lootPool()
                                        .when(LootItemRandomChanceCondition.randomChance(0.2f))
                                        .add(
                                                LootItem.lootTableItem(ModItems.SPIDER_CARAPACE)
                                                        .apply(SetItemCountFunction.setCount(
                                                                UniformGenerator.between(2, 4)))
                                        )
                        )
        );
    }
}