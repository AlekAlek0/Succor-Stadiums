package net.alek.succorstadiums.datagen;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.data.models.model.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;

import net.fabricmc.fabric.api.client.datagen.v1.provider.FabricModelProvider;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;

import org.jspecify.annotations.NonNull;

import java.util.Optional;

import net.alek.succorstadiums.client.render.item.CardboardShieldSpecialRenderer;
import net.alek.succorstadiums.item.ModItems;

// ModModelProvider class
public class ModModelProvider extends FabricModelProvider {
    public ModModelProvider(FabricPackOutput output) {
        super(output);
    }

    @Override
    public void generateBlockStateModels(@NonNull BlockModelGenerators blockModelGenerators) {

    }

    @Override
    public void generateItemModels(ItemModelGenerators itemModelGenerators) {

        // Item datagen
        itemModelGenerators.generateFlatItem(ModItems.BRENNON_ORE, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.SILVER_INGOT, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.EMERALD_COIN, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.SILK_SPOOL, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.SILK_WEAVE, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.BONE_BROTH, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.SPIDER_CARAPACE, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.SPIDER_LEG, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.BANANA_SLIME_BALL, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.BANANA_BRANCH, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.GRAY_SPIDER_EYE, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.GRAY_SPIDER_LEG, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.PLANT_FIBER, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.SUNBURNT_FLESH, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.BLUE_CLOTH_SCRAP, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.RED_CLOTH_SCRAP, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.PURPLE_CLOTH_SCRAP, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.SKELCROW_BONE, ModelTemplates.FLAT_ITEM);


        // Armor datagen
        itemModelGenerators.generateFlatItem(ModItems.BALE_HELMET, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.BALE_CHESTPLATE, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.BALE_LEGGINGS, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.BALE_BOOTS, ModelTemplates.FLAT_ITEM);

        itemModelGenerators.generateFlatItem(ModItems.ARACHNO_CARAPACE_HELMET, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.ARACHNO_CARAPACE_CHESTPLATE, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.ARACHNO_CARAPACE_LEGGINGS, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.ARACHNO_CARAPACE_BOOTS, ModelTemplates.FLAT_ITEM);

        itemModelGenerators.generateFlatItem(ModItems.NANNER_WATER_WADERS, ModelTemplates.FLAT_ITEM);

        itemModelGenerators.generateFlatItem(ModItems.HELM_OF_THE_FOREST, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.CHESTPLATE_OF_THE_FOREST, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.LEGGINGS_OF_THE_FOREST, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.BOOTS_OF_THE_FOREST, ModelTemplates.FLAT_ITEM);

        itemModelGenerators.generateFlatItem(ModItems.RED_CLOTH_HOOD, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.RED_CLOTH_ROBE, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.RED_CLOTH_PANTS, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.RED_CLOTH_SHOES, ModelTemplates.FLAT_ITEM);

        // Melee weapon datagen
        itemModelGenerators.generateFlatItem(ModItems.BEAN_POLE, ModelTemplates.FLAT_HANDHELD_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.BONE_DAGGER, ModelTemplates.FLAT_HANDHELD_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.BANANNER_BLADE, ModelTemplates.FLAT_HANDHELD_ITEM);
        itemModelGenerators.generateSpear(ModItems.FUMBLEBRINGER_FORK);
        itemModelGenerators.generateFlatItem(ModItems.GREAT_SWORD_OF_THE_FOREST, ModelTemplates.FLAT_HANDHELD_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.SWORD_OF_THE_FOREST, ModelTemplates.FLAT_HANDHELD_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.SPROUT_SICKLE, ModelTemplates.FLAT_HANDHELD_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.OAK_SWORD, ModelTemplates.FLAT_HANDHELD_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.RAZOR_THORN, ModelTemplates.FLAT_HANDHELD_ITEM);

        // Ranged weapon datagen
        itemModelGenerators.createFlatItemModel(ModItems.OAK_BOW, ModelTemplates.BOW);
        itemModelGenerators.generateBow(ModItems.OAK_BOW);

        itemModelGenerators.createFlatItemModel(ModItems.BOWNANA, ModelTemplates.BOW);
        itemModelGenerators.generateBow(ModItems.BOWNANA);

        itemModelGenerators.createFlatItemModel(ModItems.ARACHNO_CROSSBOW, ModelTemplates.CROSSBOW);
        itemModelGenerators.generateCrossbow(ModItems.ARACHNO_CROSSBOW);

        itemModelGenerators.createFlatItemModel(ModItems.CREEPBOW, ModelTemplates.BOW);
        itemModelGenerators.generateBow(ModItems.CREEPBOW);

        itemModelGenerators.generateFlatItem(ModItems.BALE_ARROW, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.HAY_CLUMP, ModelTemplates.FLAT_ITEM);

        itemModelGenerators.createFlatItemModel(ModItems.ARACHNO_ARCANA_CROSSBOW, ModelTemplates.CROSSBOW);
        itemModelGenerators.generateCrossbow(ModItems.ARACHNO_ARCANA_CROSSBOW);

        // Magic weapon datagen
        itemModelGenerators.generateFlatItem(ModItems.FIRECHARGED_CANE, ModelTemplates.FLAT_HANDHELD_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.AQUAONDUIT, ModelTemplates.FLAT_HANDHELD_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.MAGIC_THISTLE, ModelTemplates.FLAT_HANDHELD_ITEM);

        // Food datagen
        itemModelGenerators.generateFlatItem(ModItems.GHRAMBLE_BAPPLE, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.CREEPER_SALVE, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.MANA_PASTE, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.MAGIC_FLESH, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.PLANT_POWDER, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.BEEF_STEW, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.CHICKEN_STEW, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.PORK_STEW, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.MUTTON_STEW, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.RABBIT_STEW, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.ROTTEN_STEW, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.ROASTED_GRAY_SPIDER_LEG, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.PLAINS_BANDAGE, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.MAGIC_STEW, ModelTemplates.FLAT_ITEM);

        // Trinket datagen
        itemModelGenerators.generateFlatItem(ModItems.RESURRECTION_AMULET, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.FLINT_CHARM, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.ROSEBOUND_TOME, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.HAYSTACK, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.LUCKY_NEEDLE, ModelTemplates.FLAT_ITEM);

        // Summons datagen
        itemModelGenerators.generateFlatItem(ModItems.SUMMONERS_CANE, ModelTemplates.FLAT_HANDHELD_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.DOG_WHISTLE, ModelTemplates.FLAT_ITEM);

        // Spawn Egg datagen
        itemModelGenerators.generateFlatItem(ModItems.FARMBIE_RED_SPAWN_EGG, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.FARMBIE_BLUE_SPAWN_EGG, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.GRASS_CREEPER_SPAWN_EGG, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.SKELCROW_SPAWN_EGG, ModelTemplates.FLAT_ITEM);
        itemModelGenerators.generateFlatItem(ModItems.GRAY_SPIDER_SPAWN_EGG, ModelTemplates.FLAT_ITEM);


        // Equipment datagen
        itemModelGenerators.generateFlatItem(ModItems.PLAINS_COIN_POUCH, ModelTemplates.FLAT_ITEM);

        // Shield datagen
        // Get the model locations for vanilla shield and cardboard shield
        Identifier vanillaShieldModelLocation = ModelLocationUtils.getModelLocation(Items.SHIELD);
        Identifier cardboardShieldModelLocation = ModelLocationUtils.getModelLocation(ModItems.CARDBOARD_SHIELD);

        // Item models inherit vanilla's transforms only the particle texture is custom
        ModelTemplate shieldTemplate = new ModelTemplate(Optional.of(vanillaShieldModelLocation), Optional.empty(), TextureSlot.PARTICLE);

        // Create the model file with wood plank particles
        shieldTemplate.create(cardboardShieldModelLocation,
                TextureMapping.singleSlot(TextureSlot.PARTICLE, new Material(ModelLocationUtils.getModelLocation(Blocks.OAK_PLANKS))),
                itemModelGenerators.modelOutput);

        ModelTemplate blockingShieldTemplate = new ModelTemplate(Optional.of(vanillaShieldModelLocation.withSuffix("_blocking")), Optional.empty(), TextureSlot.PARTICLE);

        // Create the blocking pose model file with wood plank particles
        blockingShieldTemplate.create(cardboardShieldModelLocation.withSuffix("_blocking"),
                TextureMapping.singleSlot(TextureSlot.PARTICLE, new Material(ModelLocationUtils.getModelLocation(Blocks.OAK_PLANKS))),
                itemModelGenerators.modelOutput);

        // Switch to the blocking model when shield is in use
        CardboardShieldSpecialRenderer.Unbaked cardboardShieldRenderer = new CardboardShieldSpecialRenderer.Unbaked(
                Identifier.fromNamespaceAndPath("succorstadiums", "cardboard_shield_base"),
                Identifier.fromNamespaceAndPath("succorstadiums", "cardboard_shield_base_nopattern"));

        // Write client item file
        itemModelGenerators.itemModelOutput.accept(ModItems.CARDBOARD_SHIELD,
                ItemModelUtils.conditional(
                        CardboardShieldSpecialRenderer.DEFAULT_TRANSFORMATION,
                        ItemModelUtils.isUsingItem(),
                        ItemModelUtils.specialModel(cardboardShieldModelLocation.withSuffix("_blocking"), cardboardShieldRenderer),
                        ItemModelUtils.specialModel(cardboardShieldModelLocation, cardboardShieldRenderer)));

    }
}