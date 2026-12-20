package net.alek.succorstadiums.util;

import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Holder;

import java.util.Optional;

import net.alek.succorstadiums.item.ModItems;

// CustomVillagerSpawner class
public class CustomVillagerSpawner {

    // Helper method to create a base villager
    private static Villager createVillager(
            ServerLevel level, Vec3 pos, float yaw,
            ResourceKey<VillagerProfession> villagerProfession, int villagerLevel,
            ResourceKey<VillagerType> villagerType, String villagerName) {

        // Create a new villager object
        Villager villager = new Villager(EntityTypes.VILLAGER, level);

        // Set villager position
        villager.setPos(pos.x, pos.y, pos.z);
        villager.setYRot(yaw);
        villager.setYHeadRot(yaw);
        villager.setYBodyRot(yaw);
        villager.setXRot(0.0F);
        villager.yRotO = yaw;

        // Resolve villagerProfession
        Holder<VillagerProfession> professionHolder =
                level.registryAccess()
                        .lookupOrThrow(Registries.VILLAGER_PROFESSION)
                        .getOrThrow(villagerProfession);

        // Resolve villagerType
        Holder<VillagerType> typeHolder =
                level.registryAccess()
                        .lookupOrThrow(Registries.VILLAGER_TYPE)
                        .getOrThrow(villagerType);

        // Set villager data to given villagerProfession, villagerLevel, and villagerType
        villager.setVillagerData(
                villager.getVillagerData()
                        .withProfession(professionHolder)
                        .withLevel(villagerLevel)
                        .withType(typeHolder)
        );

        // NBT-equivalent flags
        villager.setInvulnerable(true);
        villager.setPersistenceRequired();
        villager.setSilent(true);
        villager.setNoAi(true);
        villager.setCustomName(Component.literal(villagerName));

        return villager;
    }

    // Helper method to add an offer to a villager
    private static void addOffer(MerchantOffers existingOffers, ItemLike buyItem, int buyItemCount,
                                 ItemLike sellItem, int sellItemCount,
                                 int maxUses, int xp, float priceMultiplier) {

        existingOffers.add(new MerchantOffer(
                new ItemCost(buyItem, buyItemCount),
                new ItemStack(sellItem, sellItemCount),
                maxUses, xp, priceMultiplier
        ));
    }

    // Helper method to add an offer to a villager with a 2nd buy item
    private static void addOffer(MerchantOffers existingOffers,
                                 ItemLike buyItem, int buyItemCount,
                                 ItemLike secondBuyItem, int secondBuyItemCount,
                                 ItemLike sellItem, int sellItemCount,
                                 int maxUses, int xp, float priceMultiplier) {

        existingOffers.add(new MerchantOffer(
                new ItemCost(buyItem, buyItemCount),
                Optional.of(new ItemCost(secondBuyItem, secondBuyItemCount)),
                new ItemStack(sellItem, sellItemCount),
                maxUses, xp, priceMultiplier
        ));
    }

    public static void spawnYeBuy(ServerLevel level, Vec3 pos, float yaw) {

        // Create a new villager object
        Villager villager = createVillager(level, pos, yaw, VillagerProfession.NITWIT, 2, VillagerType.PLAINS, "Ye Buy");

        // Get default vanilla offers and clear them
        MerchantOffers offers = villager.getOffers();
        offers.clear();

        // Add new offers to villager
        addOffer(offers, ModItems.SKELCROW_BONE, 2,
                ModItems.EMERALD_COIN, 3,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.SUNBURNT_FLESH, 10,
                ModItems.EMERALD_COIN, 3,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.PLANT_POWDER, 2,
                ModItems.EMERALD_COIN, 3,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.SUNBURNT_FLESH, 15,
                ModItems.SKELCROW_BONE, 4,
                ModItems.EMERALD_COIN, 9,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.GRAY_SPIDER_EYE, 8,
                ModItems.EMERALD_COIN, 3,
                9999999, 0, 0.0F);

        // Add villager to the level
        level.addFreshEntity(villager);
    }

    public static void spawnOlSell(ServerLevel level, Vec3 pos, float yaw) {

        // Create a new villager object
        Villager villager = createVillager(level, pos, yaw, VillagerProfession.WEAPONSMITH, 2, VillagerType.PLAINS, "Ol' Sell");

        // Get default vanilla offers and clear them
        MerchantOffers offers = villager.getOffers();
        offers.clear();

        // Add new offers to villager
        addOffer(offers, ModItems.EMERALD_COIN, 12,
                ModItems.BONE_DAGGER, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 12,
                ModItems.BEAN_POLE, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 24,
                ModItems.SPROUT_SICKLE, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 32,
                ModItems.SWORD_OF_THE_FOREST, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 32,
                ModItems.FLINT_CHARM, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 64,
                ModItems.GREAT_SWORD_OF_THE_FOREST, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 24,
                ModItems.HELM_OF_THE_FOREST, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 32,
                ModItems.CHESTPLATE_OF_THE_FOREST, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 28,
                ModItems.LEGGINGS_OF_THE_FOREST, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 20,
                ModItems.BOOTS_OF_THE_FOREST, 1,
                9999999, 0, 0.0F);

        // Add villager to the level
        level.addFreshEntity(villager);
    }

    public static void spawnMarvin(ServerLevel level, Vec3 pos, float yaw) {

        // Create a new villager object
        Villager villager = createVillager(level, pos, yaw, VillagerProfession.BUTCHER, 2, VillagerType.PLAINS, "Marvin Malarkey");

        // Get default vanilla offers and clear them
        MerchantOffers offers = villager.getOffers();
        offers.clear();

        // Add new offers to villager
        addOffer(offers, ModItems.EMERALD_COIN, 2,
                ModItems.ROTTEN_STEW, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.PLANT_POWDER, 6,
                ModItems.CREEPER_SALVE, 3,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.MAGIC_FLESH, 3,
                ModItems.MANA_PASTE, 6,
                9999999, 0, 0.0F);

        // Add villager to the level
        level.addFreshEntity(villager);
    }

    public static void spawnBimbleton(ServerLevel level, Vec3 pos, float yaw) {

        // Create a new villager object
        Villager villager = createVillager(level, pos, yaw, VillagerProfession.SHEPHERD, 2, VillagerType.PLAINS, "Ghimple Bimbleton");

        // Get default vanilla offers and clear them
        MerchantOffers offers = villager.getOffers();
        offers.clear();

        // Add new offers to villager
        addOffer(offers, ModItems.EMERALD_COIN, 12,
                ModItems.DOG_WHISTLE, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 12,
                ModItems.SUMMONERS_CANE, 1,
                9999999, 0, 0.0F);

        // Add villager to the level
        level.addFreshEntity(villager);
    }

    public static void spawnBartholomew(ServerLevel level, Vec3 pos, float yaw) {

        // Create a new villager object
        Villager villager = createVillager(level, pos, yaw, VillagerProfession.FARMER, 2, VillagerType.PLAINS, "Bartholomew Bale");

        // Get default vanilla offers and clear them
        MerchantOffers offers = villager.getOffers();
        offers.clear();

        // Add new offers to villager
        addOffer(offers, ModItems.EMERALD_COIN, 12,
                ModItems.BALE_HELMET, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 16,
                ModItems.BALE_CHESTPLATE, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 14,
                ModItems.BALE_LEGGINGS, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 10,
                ModItems.BALE_BOOTS, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 20,
                ModItems.FUMBLEBRINGER_FORK, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 6,
                ModItems.HAY_CLUMP, 4,
                9999999, 0, 0.0F);

        // Add the villager to the level
        level.addFreshEntity(villager);
    }

    public static void spawnPropung(ServerLevel level, Vec3 pos, float yaw) {

        // Create a new villager object
        Villager villager = createVillager(level, pos, yaw, VillagerProfession.CLERIC, 2, VillagerType.PLAINS, "Propung Giewish");

        // Get default vanilla offers and clear them
        MerchantOffers offers = villager.getOffers();
        offers.clear();

        // Add new offers to villager
        addOffer(offers, Items.POISONOUS_POTATO, 2,
                ModItems.EMERALD_COIN, 3,
                9999999, 0, 0.0F);

        addOffer(offers, Items.POISONOUS_POTATO, 4,
                ModItems.PLANT_POWDER, 4,
                ModItems.GHRAMBLE_BAPPLE, 3,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.SPIDER_CARAPACE, 5,
                ModItems.PLANT_POWDER, 3,
                ModItems.GHRAMBLE_BAPPLE, 3,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.PLANT_POWDER, 4,
                Items.POISONOUS_POTATO, 2,
                9999999, 0, 0.0F);

        addOffer(offers, Items.POISONOUS_POTATO, 10,
                ModItems.PLANT_POWDER, 4,
                ModItems.ROSEBOUND_TOME, 1,
                9999999, 0, 0.0F);

        // Add the villager to the level
        level.addFreshEntity(villager);
    }

    public static void spawnBoe(ServerLevel level, Vec3 pos, float yaw) {

        // Create a new villager object
        Villager villager = createVillager(level, pos, yaw, VillagerProfession.FLETCHER, 2, VillagerType.PLAINS, "Boe Narrow");

        // Get default vanilla offers and clear them
        MerchantOffers offers = villager.getOffers();
        offers.clear();

        // Add new offers to villager

        addOffer(offers, ModItems.EMERALD_COIN, 1,
                Items.ARROW, 8,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 2,
                ModItems.BALE_ARROW, 8,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 3,
                ModItems.RAZOR_THORN, 6,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 6,
                ModItems.PLANT_FIBER, 3,
                ModItems.OAK_BOW, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.OAK_BOW, 1,
                ModItems.PLANT_POWDER, 8,
                ModItems.CREEPBOW, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.EMERALD_COIN, 12,
                ModItems.CARDBOARD_SHIELD, 1,
                9999999, 0, 0.0F);

        addOffer(offers, ModItems.HAY_CLUMP, 2,
                Items.ARROW, 4,
                ModItems.BALE_ARROW, 4,
                9999999, 0, 0.0F);

        // Add the villager to the level
        level.addFreshEntity(villager);
    }

}