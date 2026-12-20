package net.alek.succorstadiums.datagen;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.core.HolderLookup;
import net.minecraft.tags.BlockTags;

import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagsProvider;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;

import org.jspecify.annotations.NonNull;

import java.util.concurrent.CompletableFuture;

// ModBlockTagsProvider class
public class ModBlockTagsProvider extends FabricTagsProvider.BlockTagsProvider {
    public ModBlockTagsProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registryLookupFuture) {
        super(output, registryLookupFuture);
    }

    @Override
    protected void addTags(HolderLookup.@NonNull Provider registries) {
        builder(BlockTags.MINEABLE_WITH_PICKAXE)
                .add(ResourceKey.create(Registries.BLOCK,
                        Identifier.fromNamespaceAndPath("succorstadiums", "enhancement_anvil")));
    }
}
