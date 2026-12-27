package net.alek.succorstadiums.creativemodetab;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Registry;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;

import net.alek.succorstadiums.block.ModBlocks;
import net.alek.succorstadiums.SuccorStadiums;
import net.alek.succorstadiums.item.ModItems;


// Mod creative mode tabs class
public class ModCreativeModeTabs {


    // Create a new creative mode tab for succor stadium blocks with the given namespace identifier
    public static final CreativeModeTab SUCCOR_STADIUM_BLOCK_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "succor_stadium_blocks"),

            // Set the icon, title, and items for the creative tab menu
            FabricCreativeModeTab.builder().icon(() -> new ItemStack(ModBlocks.ENHANCEMENT_ANVIL))
                    .title(Component.translatable("creativemodetab.succorstadiums.succor_stadium_blocks"))
                    .displayItems((parameters, output) -> {
                        output.accept(ModBlocks.ENHANCEMENT_ANVIL);


                    }).build());

    // Create a new creative mode tab for succor stadium items with the given namespace identifier
    public static final CreativeModeTab SUCCOR_STADIUM_ITEM_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "succor_stadium_items"),

            // Set the icon, title, and items for the creative tab menu
            FabricCreativeModeTab.builder().icon(() -> new ItemStack(ModItems.BRENNON_ORE))
                    .title(Component.translatable("creativemodetab.succorstadiums.succor_stadium_items"))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.BRENNON_ORE);
                        output.accept(ModItems.SILVER_INGOT);
                        output.accept(ModItems.EMERALD_COIN);
                        output.accept(ModItems.SILK_WEAVE);
                        output.accept(ModItems.SILK_SPOOL);
                        output.accept(ModItems.BONE_BROTH);
                        output.accept(ModItems.SPIDER_CARAPACE);
                        output.accept(ModItems.SPIDER_LEG);
                        output.accept(ModItems.BANANA_SLIME_BALL);
                        output.accept(ModItems.BANANA_BRANCH);
                        output.accept(ModItems.GRAY_SPIDER_EYE);
                        output.accept(ModItems.GRAY_SPIDER_LEG);
                        output.accept(ModItems.PLANT_FIBER);
                        output.accept(ModItems.SUNBURNT_FLESH);
                        output.accept(ModItems.BLUE_CLOTH_SCRAP);
                        output.accept(ModItems.RED_CLOTH_SCRAP);
                        output.accept(ModItems.PURPLE_CLOTH_SCRAP);
                        output.accept(ModItems.SKELCROW_BONE);


                    }).build());

    // Create a new creative mode tab for succor stadium armor with the given namespace identifier
    public static final CreativeModeTab SUCCOR_STADIUM_ARMOR_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "succor_stadium_armor"),

            // Set the icon, title, and items for the creative tab menu
            FabricCreativeModeTab.builder().icon(() -> new ItemStack(ModItems.BALE_CHESTPLATE))
                    .title(Component.translatable("creativemodetab.succorstadiums.succor_stadium_armor"))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.BALE_HELMET);
                        output.accept(ModItems.BALE_CHESTPLATE);
                        output.accept(ModItems.BALE_LEGGINGS);
                        output.accept(ModItems.BALE_BOOTS);
                        output.accept(ModItems.ARACHNO_CARAPACE_HELMET);
                        output.accept(ModItems.ARACHNO_CARAPACE_CHESTPLATE);
                        output.accept(ModItems.ARACHNO_CARAPACE_LEGGINGS);
                        output.accept(ModItems.ARACHNO_CARAPACE_BOOTS);
                        output.accept(ModItems.NANNER_WATER_WADERS);
                        output.accept(ModItems.HELM_OF_THE_FOREST);
                        output.accept(ModItems.CHESTPLATE_OF_THE_FOREST);
                        output.accept(ModItems.LEGGINGS_OF_THE_FOREST);
                        output.accept(ModItems.BOOTS_OF_THE_FOREST);
                        output.accept(ModItems.RED_CLOTH_HOOD);
                        output.accept(ModItems.RED_CLOTH_ROBE);
                        output.accept(ModItems.RED_CLOTH_PANTS);
                        output.accept(ModItems.RED_CLOTH_SHOES);



                    }).build());

    // Create a new creative mode tab for succor stadium melee weapons with the given namespace identifier
    public static final CreativeModeTab SUCCOR_STADIUM_MELEE_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "succor_stadium_melee"),

            // Set the icon, title, and items for the creative tab menu
            FabricCreativeModeTab.builder().icon(() -> new ItemStack(ModItems.BEAN_POLE))
                    .title(Component.translatable("creativemodetab.succorstadiums.succor_stadium_melee"))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.BEAN_POLE);
                        output.accept(ModItems.BONE_DAGGER);
                        output.accept(ModItems.BANANNER_BLADE);
                        output.accept(ModItems.FUMBLEBRINGER_FORK);
                        output.accept(ModItems.GREAT_SWORD_OF_THE_FOREST);
                        output.accept(ModItems.SWORD_OF_THE_FOREST);
                        output.accept(ModItems.SPROUT_SICKLE);
                        output.accept(ModItems.OAK_SWORD);



                    }).build());

    // Create a new creative mode tab for succor stadium ranged weapons with the given namespace identifier
    public static final CreativeModeTab SUCCOR_STADIUM_RANGED_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "succor_stadium_ranged"),

            // Set the icon, title, and items for the creative tab menu
            FabricCreativeModeTab.builder().icon(() -> new ItemStack(ModItems.BOWNANA))
                    .title(Component.translatable("creativemodetab.succorstadiums.succor_stadium_ranged"))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.OAK_BOW);
                        output.accept(ModItems.BOWNANA);
                        output.accept(ModItems.ARACHNO_CROSSBOW);
                        output.accept(ModItems.CREEPBOW);
                        output.accept(ModItems.RAZOR_THORN);
                        output.accept(ModItems.BALE_ARROW);
                        output.accept(ModItems.HAY_CLUMP);
                        output.accept(ModItems.ARACHNO_ARCANA_CROSSBOW);


                    }).build());

    // Create a new creative mode tab for succor stadium magic weapons with the given namespace identifier
    public static final CreativeModeTab SUCCOR_STADIUM_MAGIC_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "succor_stadium_magic"),

            // Set the icon, title, and items for the creative tab menu
            FabricCreativeModeTab.builder().icon(() -> new ItemStack(ModItems.AQUAONDUIT))
                    .title(Component.translatable("creativemodetab.succorstadiums.succor_stadium_magic"))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.FIRECHARGED_CANE);
                        output.accept(ModItems.AQUAONDUIT);
                        output.accept(ModItems.MAGIC_THISTLE);
                        output.accept(ModItems.ROSEBOUND_TOME);



                    }).build());

    // Create a new creative mode tab for succor stadium foods with the given namespace identifier
    public static final CreativeModeTab SUCCOR_STADIUM_FOOD_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "succor_stadium_foods"),

            // Set the icon, title, and items for the creative tab menu
            FabricCreativeModeTab.builder().icon(() -> new ItemStack(ModItems.GHRAMBLE_BAPPLE))
                    .title(Component.translatable("creativemodetab.succorstadiums.succor_stadium_foods"))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.GHRAMBLE_BAPPLE);
                        output.accept(ModItems.CREEPER_SALVE);
                        output.accept(ModItems.MANA_PASTE);
                        output.accept(ModItems.MAGIC_FLESH);
                        output.accept(ModItems.PLANT_POWDER);
                        output.accept(ModItems.BEEF_STEW);
                        output.accept(ModItems.CHICKEN_STEW);
                        output.accept(ModItems.PORK_STEW);
                        output.accept(ModItems.MUTTON_STEW);
                        output.accept(ModItems.RABBIT_STEW);
                        output.accept(ModItems.ROTTEN_STEW);
                        output.accept(ModItems.ROASTED_GRAY_SPIDER_LEG);
                        output.accept(ModItems.PLAINS_BANDAGE);
                        output.accept(ModItems.MAGIC_STEW);



                    }).build());

    // Create a new creative mode tab for succor stadium trinkets with the given namespace identifier
    public static final CreativeModeTab SUCCOR_STADIUM_TRINKET_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "succor_stadium_trinkets"),

            // Set the icon, title, and items for the creative tab menu
            FabricCreativeModeTab.builder().icon(() -> new ItemStack(ModItems.FLINT_CHARM))
                    .title(Component.translatable("creativemodetab.succorstadiums.succor_stadium_trinkets"))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.FLINT_CHARM);
                        output.accept(ModItems.RESURRECTION_AMULET);
                        output.accept(ModItems.HAYSTACK);
                        output.accept(ModItems.LUCKY_NEEDLE);



                    }).build());

    // Create a new creative mode tab for succor stadium summons with the given namespace identifier
    public static final CreativeModeTab SUCCOR_STADIUM_SUMMONS_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "succor_stadium_summons"),

            // Set the icon, title, and items for the creative tab menu
            FabricCreativeModeTab.builder().icon(() -> new ItemStack(ModItems.SUMMONERS_CANE))
                    .title(Component.translatable("creativemodetab.succorstadiums.succor_stadium_summons"))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.SUMMONERS_CANE);
                        output.accept(ModItems.DOG_WHISTLE);

                    }).build());

    // Create a new creative mode tab for succor stadium spawn eggs with the given namespace identifier
    public static final CreativeModeTab SUCCOR_STADIUM_SPAWN_EGG_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "succor_stadium_spawn_eggs"),

            // Set the icon, title, and items for the creative tab menu
            FabricCreativeModeTab.builder().icon(() -> new ItemStack(ModItems.FARMBIE_RED_SPAWN_EGG))
                    .title(Component.translatable("creativemodetab.succorstadiums.succor_stadium_spawn_eggs"))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.FARMBIE_RED_SPAWN_EGG);
                        output.accept(ModItems.FARMBIE_BLUE_SPAWN_EGG);
                        output.accept(ModItems.GRASS_CREEPER_SPAWN_EGG);
                        output.accept(ModItems.SKELCROW_SPAWN_EGG);
                        output.accept(ModItems.GRAY_SPIDER_SPAWN_EGG);


                    }).build());

    // Create a new creative mode tab for succor stadium equipment with the given namespace identifier
    public static final CreativeModeTab SUCCOR_STADIUM_EQUIPMENT_TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "succor_stadium_equipment"),

            // Set the icon, title, and items for the creative tab menu
            FabricCreativeModeTab.builder().icon(() -> new ItemStack(ModItems.PLAINS_COIN_POUCH))
                    .title(Component.translatable("creativemodetab.succorstadiums.succor_stadium_equipment"))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.PLAINS_COIN_POUCH);
                        output.accept(ModItems.CARDBOARD_SHIELD);


                    }).build());

    // Register method for the mod creative mode tabs
    public static void registerModCreativeModeTabs()
    {
        SuccorStadiums.LOGGER.info("Registering Mod Creative Mode Tabs for " + SuccorStadiums.MOD_ID);
    }
}