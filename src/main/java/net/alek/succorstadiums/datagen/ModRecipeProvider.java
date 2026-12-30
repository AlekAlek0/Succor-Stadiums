package net.alek.succorstadiums.datagen;

import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmokingRecipe;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.Items;

import net.fabricmc.fabric.api.datagen.v1.provider.FabricRecipeProvider;
import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;

import org.jspecify.annotations.NonNull;

import java.util.concurrent.CompletableFuture;

import net.alek.succorstadiums.item.ModItems;

// ModRecipeProvider class
public class ModRecipeProvider extends FabricRecipeProvider {
    public ModRecipeProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registriesFuture) {
        super(output, registriesFuture);
    }

    @Override
    protected @NonNull RecipeProvider createRecipeProvider(HolderLookup.@NonNull Provider registries, @NonNull BootstrapContext<Recipe<?>> recipes, @NonNull BootstrapContext<Advancement> advancements) {
        return new RecipeProvider(recipes, advancements) {
            @Override
            public void buildRecipes() {

                // Item recipe data gens

                // Silk Spool Recipe
                shapeless(RecipeCategory.MISC, ModItems.SILK_SPOOL)
                        .requires(Items.STRING, 8)
                        .unlockedBy(getHasName(Items.STRING), has(Items.STRING))
                        .save(output);

                // Silk Weave Recipe
                shapeless(RecipeCategory.MISC, ModItems.SILK_WEAVE, 2)
                        .requires(ModItems.SILK_SPOOL)
                        .unlockedBy(getHasName(ModItems.SILK_SPOOL), has(ModItems.SILK_SPOOL))
                        .save(output);

                // Bone Broth Recipe
                shaped(RecipeCategory.FOOD, ModItems.BONE_BROTH, 2)
                        .pattern("xxx")
                        .pattern("xxx")
                        .pattern(" p ")
                        .define('x', Items.BONE)
                        .define('p', Items.BOWL)
                        .unlockedBy(getHasName(Items.BONE), has(Items.BONE))
                        .unlockedBy(getHasName(Items.BOWL), has(Items.BOWL))
                        .save(output);

                // Purple Cloth Scrap Recipe
                shapeless(RecipeCategory.MISC, ModItems.PURPLE_CLOTH_SCRAP, 4)
                        .requires(ModItems.RED_CLOTH_SCRAP, 2)
                        .requires(ModItems.BLUE_CLOTH_SCRAP, 2)
                        .requires(ModItems.MAGIC_FLESH)
                        .unlockedBy(getHasName(ModItems.RED_CLOTH_SCRAP), has(ModItems.RED_CLOTH_SCRAP))
                        .unlockedBy(getHasName(ModItems.BLUE_CLOTH_SCRAP), has(ModItems.BLUE_CLOTH_SCRAP))
                        .unlockedBy(getHasName(ModItems.MAGIC_FLESH), has(ModItems.MAGIC_FLESH))
                        .save(output);

                // ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------
                // ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------
                // ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------

                // Armor data gens

                // Arachno Helmet Recipe
                shaped(RecipeCategory.COMBAT, ModItems.ARACHNO_CARAPACE_HELMET, 1)
                        .pattern("aaa")
                        .pattern("a a")
                        .pattern("b b")
                        .define('a', ModItems.SPIDER_CARAPACE)
                        .define('b', ModItems.GRAY_SPIDER_EYE)
                        .unlockedBy(getHasName(ModItems.SPIDER_CARAPACE), has(ModItems.SPIDER_CARAPACE))
                        .unlockedBy(getHasName(ModItems.GRAY_SPIDER_EYE), has(ModItems.GRAY_SPIDER_EYE))
                        .save(output);

                // Arachno Chestplate Recipe
                shaped(RecipeCategory.COMBAT, ModItems.ARACHNO_CARAPACE_CHESTPLATE, 1)
                        .pattern("aca")
                        .pattern("bab")
                        .pattern("aaa")
                        .define('a', ModItems.SPIDER_CARAPACE)
                        .define('b', ModItems.GRAY_SPIDER_LEG)
                        .define('c', ModItems.GRAY_SPIDER_EYE)
                        .unlockedBy(getHasName(ModItems.SPIDER_CARAPACE), has(ModItems.SPIDER_CARAPACE))
                        .unlockedBy(getHasName(ModItems.GRAY_SPIDER_LEG), has(ModItems.GRAY_SPIDER_LEG))
                        .unlockedBy(getHasName(ModItems.GRAY_SPIDER_EYE), has(ModItems.GRAY_SPIDER_EYE))
                        .save(output);

                // Arachno Leggings Recipe
                shaped(RecipeCategory.COMBAT, ModItems.ARACHNO_CARAPACE_LEGGINGS, 1)
                        .pattern("aaa")
                        .pattern("bcb")
                        .pattern("b b")
                        .define('a', ModItems.SPIDER_CARAPACE)
                        .define('b', ModItems.GRAY_SPIDER_LEG)
                        .define('c', ModItems.GRAY_SPIDER_EYE)
                        .unlockedBy(getHasName(ModItems.SPIDER_CARAPACE), has(ModItems.SPIDER_CARAPACE))
                        .unlockedBy(getHasName(ModItems.GRAY_SPIDER_LEG), has(ModItems.GRAY_SPIDER_LEG))
                        .unlockedBy(getHasName(ModItems.GRAY_SPIDER_EYE), has(ModItems.GRAY_SPIDER_EYE))
                        .save(output);

                // Arachno Boots Recipe
                shaped(RecipeCategory.COMBAT, ModItems.ARACHNO_CARAPACE_BOOTS, 1)
                        .pattern("a a")
                        .pattern("b b")
                        .pattern("c c")
                        .define('a', ModItems.GRAY_SPIDER_EYE)
                        .define('b', ModItems.SPIDER_CARAPACE)
                        .define('c', ModItems.GRAY_SPIDER_LEG)
                        .unlockedBy(getHasName(ModItems.GRAY_SPIDER_EYE), has(ModItems.GRAY_SPIDER_EYE))
                        .unlockedBy(getHasName(ModItems.SPIDER_CARAPACE), has(ModItems.SPIDER_CARAPACE))
                        .unlockedBy(getHasName(ModItems.SPIDER_LEG), has(ModItems.SPIDER_LEG))
                        .save(output);

                // Red Cloth Hood Recipe
                shaped(RecipeCategory.COMBAT, ModItems.RED_CLOTH_HOOD, 1)
                        .pattern("aba")
                        .pattern("a a")
                        .define('a', ModItems.RED_CLOTH_SCRAP)
                        .define('b', ModItems.PLAINS_BANDAGE)
                        .unlockedBy(getHasName(ModItems.RED_CLOTH_SCRAP), has(ModItems.RED_CLOTH_SCRAP))
                        .unlockedBy(getHasName(ModItems.PLAINS_BANDAGE), has(ModItems.PLAINS_BANDAGE))
                        .save(output);

                // Red Cloth Robe Recipe
                shaped(RecipeCategory.COMBAT, ModItems.RED_CLOTH_ROBE, 1)
                        .pattern("b b")
                        .pattern("aaa")
                        .pattern("aaa")
                        .define('a', ModItems.RED_CLOTH_SCRAP)
                        .define('b', ModItems.PLAINS_BANDAGE)
                        .unlockedBy(getHasName(ModItems.RED_CLOTH_SCRAP), has(ModItems.RED_CLOTH_SCRAP))
                        .unlockedBy(getHasName(ModItems.PLAINS_BANDAGE), has(ModItems.PLAINS_BANDAGE))
                        .save(output);

                // Red Cloth Pants Recipe
                shaped(RecipeCategory.COMBAT, ModItems.RED_CLOTH_PANTS, 1)
                        .pattern("bab")
                        .pattern("a a")
                        .pattern("a a")
                        .define('a', ModItems.RED_CLOTH_SCRAP)
                        .define('b', ModItems.PLAINS_BANDAGE)
                        .unlockedBy(getHasName(ModItems.RED_CLOTH_SCRAP), has(ModItems.RED_CLOTH_SCRAP))
                        .unlockedBy(getHasName(ModItems.PLAINS_BANDAGE), has(ModItems.PLAINS_BANDAGE))
                        .save(output);

                // Red Cloth Shoes Recipe
                shaped(RecipeCategory.COMBAT, ModItems.RED_CLOTH_SHOES, 1)
                        .pattern("b b")
                        .pattern("a a")
                        .define('a', ModItems.RED_CLOTH_SCRAP)
                        .define('b', ModItems.PLAINS_BANDAGE)
                        .unlockedBy(getHasName(ModItems.RED_CLOTH_SCRAP), has(ModItems.RED_CLOTH_SCRAP))
                        .unlockedBy(getHasName(ModItems.PLAINS_BANDAGE), has(ModItems.PLAINS_BANDAGE))
                        .save(output);

                // ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------
                // ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------
                // ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------

                // Ranged weapon data gens

                // Bownana Recipe
                shaped(RecipeCategory.COMBAT, ModItems.BOWNANA, 1)
                        .pattern("cba")
                        .pattern("bca")
                        .pattern("cba")
                        .define('a', ModItems.SILK_SPOOL)
                        .define('b', ModItems.BANANA_BRANCH)
                        .define('c', ModItems.BANANA_SLIME_BALL)
                        .unlockedBy(getHasName(ModItems.SILK_SPOOL), has(ModItems.SILK_SPOOL))
                        .unlockedBy(getHasName(ModItems.BANANA_BRANCH), has(ModItems.BANANA_BRANCH))
                        .unlockedBy(getHasName(ModItems.BANANA_SLIME_BALL), has(ModItems.BANANA_SLIME_BALL))
                        .save(output);

                // Arachno Crossbow Recipe
                shaped(RecipeCategory.COMBAT, ModItems.ARACHNO_CROSSBOW, 1)
                        .pattern("aba")
                        .pattern("cdc")
                        .pattern(" a ")
                        .define('a', ModItems.GRAY_SPIDER_LEG)
                        .define('b', ModItems.GRAY_SPIDER_EYE)
                        .define('c', ModItems.PLANT_FIBER)
                        .define('d', ModItems.SPIDER_CARAPACE)
                        .unlockedBy(getHasName(ModItems.GRAY_SPIDER_LEG), has(ModItems.GRAY_SPIDER_LEG))
                        .unlockedBy(getHasName(ModItems.GRAY_SPIDER_EYE), has(ModItems.GRAY_SPIDER_EYE))
                        .unlockedBy(getHasName(ModItems.PLANT_FIBER), has(ModItems.PLANT_FIBER))
                        .unlockedBy(getHasName(ModItems.SPIDER_CARAPACE), has(ModItems.SPIDER_CARAPACE))
                        .save(output);

                // Arachno Arcana Crossbow Recipe
                shaped(RecipeCategory.COMBAT, ModItems.ARACHNO_ARCANA_CROSSBOW, 1)
                        .pattern("aba")
                        .pattern("bcb")
                        .pattern(" b ")
                        .define('a', ModItems.SKELCROW_BONE)
                        .define('b', ModItems.PURPLE_CLOTH_SCRAP)
                        .define('c', ModItems.ARACHNO_CROSSBOW)
                        .unlockedBy(getHasName(ModItems.SKELCROW_BONE), has(ModItems.SKELCROW_BONE))
                        .unlockedBy(getHasName(ModItems.PURPLE_CLOTH_SCRAP), has(ModItems.PURPLE_CLOTH_SCRAP))
                        .unlockedBy(getHasName(ModItems.ARACHNO_CROSSBOW), has(ModItems.ARACHNO_CROSSBOW))
                        .save(output);

                // Magic Thistle Recipe
                shaped(RecipeCategory.COMBAT, ModItems.MAGIC_THISTLE, 1)
                        .pattern(" ac")
                        .pattern("daa")
                        .pattern("bd ")
                        .define('a', ModItems.PLANT_FIBER)
                        .define('b', ModItems.SKELCROW_BONE)
                        .define('c', ModItems.PLANT_POWDER)
                        .define('d', ModItems.MANA_PASTE)
                        .unlockedBy(getHasName(ModItems.PLANT_FIBER), has(ModItems.PLANT_FIBER))
                        .unlockedBy(getHasName(ModItems.SKELCROW_BONE), has(ModItems.SKELCROW_BONE))
                        .unlockedBy(getHasName(ModItems.PLANT_POWDER), has(ModItems.PLANT_POWDER))
                        .unlockedBy(getHasName(ModItems.MANA_PASTE), has(ModItems.MANA_PASTE))
                        .save(output);

                // ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------
                // ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------
                // ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------

                // Food data gens

                // Rotten Stew Recipe
                shaped(RecipeCategory.FOOD, ModItems.ROTTEN_STEW)
                        .pattern("xxx")
                        .pattern(" p ")
                        .define('x', ModItems.SUNBURNT_FLESH)
                        .define('p', ModItems.BONE_BROTH)
                        .unlockedBy(getHasName(ModItems.SUNBURNT_FLESH), has(ModItems.SUNBURNT_FLESH))
                        .unlockedBy(getHasName(ModItems.BONE_BROTH), has(ModItems.BONE_BROTH))
                        .save(output);

                // Cooked Gray Spider Leg Recipes (furnace, smoker, campfire)
                simpleCookingRecipe("smelting", SmeltingRecipe::new, 180, ModItems.GRAY_SPIDER_LEG, ModItems.ROASTED_GRAY_SPIDER_LEG, 0F);
                simpleCookingRecipe("smoking", SmokingRecipe::new, 90, ModItems.GRAY_SPIDER_LEG, ModItems.ROASTED_GRAY_SPIDER_LEG, 0F);
                simpleCookingRecipe("campfire_cooking", CampfireCookingRecipe::new, 540, ModItems.GRAY_SPIDER_LEG, ModItems.ROASTED_GRAY_SPIDER_LEG, 0F);

                // Plains Bandage Recipe
                shapeless(RecipeCategory.FOOD, ModItems.PLAINS_BANDAGE, 3)
                        .requires(ModItems.RED_CLOTH_SCRAP, 3)
                        .requires(ModItems.PLANT_FIBER, 4)
                        .unlockedBy(getHasName(ModItems.RED_CLOTH_SCRAP), has(ModItems.RED_CLOTH_SCRAP))
                        .unlockedBy(getHasName(ModItems.PLANT_FIBER), has(ModItems.PLANT_FIBER))
                        .save(output);

            }
        };
    }

    @Override
    public @NonNull String getName() {
        return "ModRecipeProvider";
    }
}