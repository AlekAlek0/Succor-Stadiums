package net.alek.succorstadiums.datagen;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Item;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;

import net.fabricmc.fabric.api.datagen.v1.provider.FabricTagsProvider;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;

import org.jspecify.annotations.NonNull;

import java.util.concurrent.CompletableFuture;

import net.alek.succorstadiums.SuccorStadiums;

// ModItemTagProvider class
public class ModItemTagProvider extends FabricTagsProvider.ItemTagsProvider {
    public ModItemTagProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registriesFuture) {
        super(output, registriesFuture);
    }

    public static final TagKey<Item> COINS = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "coins"));

    public static final TagKey<Item> MODDED_BOWS = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "modded_bows"));

    public static final TagKey<Item> SUMMON_ITEMS = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "summon_items"));

    public static final TagKey<Item> BONE_DAGGERS = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "bone_daggers"));

    public static final TagKey<Item> NO_CRIT_WEAPONS = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "no_crit_weapons"));

    // Left empty on purpose: gear using it has no repair material, but two of the same item still combine in an anvil
    public static final TagKey<Item> NO_REPAIR_MATERIALS = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "no_repair_materials"));


    @Override
    protected void addTags(HolderLookup.@NonNull Provider wrapperLookup) {

        builder(COINS)
                .add(ResourceKey.create(Registries.ITEM,
                        Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "emerald_coin")));

        builder(MODDED_BOWS)
                .add(ResourceKey.create(Registries.ITEM,
                        Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "oak_bow")))
                .add(ResourceKey.create(Registries.ITEM,
                        Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "bownana")))
                .add(ResourceKey.create(Registries.ITEM,
                        Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "creepbow")));

        builder(SUMMON_ITEMS)
                .add(ResourceKey.create(Registries.ITEM,
                        Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "dog_whistle")));

        builder(ItemTags.SWORDS)
                .add(ResourceKey.create(Registries.ITEM,
                        Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "oak_sword")))
                .add(ResourceKey.create(Registries.ITEM,
                        Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "sword_of_the_forest")))
                .add(ResourceKey.create(Registries.ITEM,
                        Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "sprout_sickle")));

        builder(ItemTags.ARROWS)
                .add(ResourceKey.create(Registries.ITEM,
                        Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "bale_arrow")));

        builder(ItemTags.SPEARS)
                .add(ResourceKey.create(Registries.ITEM,
                        Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "fumblebringer_fork")));

        builder(BONE_DAGGERS)
                .add(ResourceKey.create(Registries.ITEM,
                        Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "bone_dagger")));

        // Weapons that can't critical hit
        builder(NO_CRIT_WEAPONS)
                .add(ResourceKey.create(Registries.ITEM,
                        Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "sprout_sickle")));

        // The game needs this tag's file to exist, even though nothing is in it
        builder(NO_REPAIR_MATERIALS);
    }
}