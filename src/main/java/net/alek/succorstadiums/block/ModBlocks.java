package net.alek.succorstadiums.block;

import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.core.Registry;

import java.util.function.Function;

import net.alek.succorstadiums.block.custom.EnhancementAnvilBlock;
import net.alek.succorstadiums.SuccorStadiums;

// ModBlocks class
public class ModBlocks {

    public static final Block ENHANCEMENT_ANVIL = registerBlock("enhancement_anvil",
            properties -> new EnhancementAnvilBlock(properties
                    .requiresCorrectToolForDrops()
                    .strength(5.0F, 1200.0F)
                    .sound(BlockSoundSets.ANVIL)));


    private static Block registerBlock(String name, Function<BlockBehaviour.Properties, Block> function) {
        Block toRegister = function.apply(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, name))));
        registerBlockItem(name, toRegister);
        return Registry.register(BuiltInRegistries.BLOCK, Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, name), toRegister);
    }

    private static void registerBlockItem(String name, Block block) {
        Registry.register(BuiltInRegistries.ITEM, Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, name),
                new BlockItem(block, new Item.Properties().useBlockDescriptionPrefix()
                        .setId(ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, name)))));
    }

    public static void registerModBlocks() {
        SuccorStadiums.LOGGER.info("Registering Mod Blocks for " + SuccorStadiums.MOD_ID);
    }
}
