package net.alek.succorstadiums.datagen;

import net.minecraft.core.HolderLookup;

import net.fabricmc.fabric.api.datagen.v1.provider.FabricBlockLootSubProvider;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;

import java.util.concurrent.CompletableFuture;

import net.alek.succorstadiums.block.ModBlocks;

// ModBlockLootTableProvider class
public class ModBlockLootTableProvider extends FabricBlockLootSubProvider {
    public ModBlockLootTableProvider(FabricPackOutput packOutput, CompletableFuture<HolderLookup.Provider> registriesFuture) {
        super(packOutput, registriesFuture);
    }

    @Override
    public void generate() {

        dropSelf(ModBlocks.ENHANCEMENT_ANVIL);


    }


}
