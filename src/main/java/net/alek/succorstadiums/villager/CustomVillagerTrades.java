package net.alek.succorstadiums.villager;

import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.item.Items;

import org.jspecify.annotations.Nullable;

import java.util.List;

import net.alek.succorstadiums.item.ModItems;

// CustomVillagerTrades class
// The one place the custom villagers' trades are written down. Used by the
// villager spawner (in-game) and the JEI villager trades page.
public final class CustomVillagerTrades {

    private CustomVillagerTrades() {}

    // One trade. secondBuy is null for trades with only one buy item.
    public record TradeOffer(ItemLike buy, int buyCount,
                             @Nullable ItemLike secondBuy, int secondBuyCount,
                             ItemLike sell, int sellCount) {}

    // One custom villager: its name, profession, level and trades.
    public record VillagerDef(String name, ResourceKey<VillagerProfession> profession,
                              int level, List<TradeOffer> trades) {}

    // Helper for a trade with one buy item
    private static TradeOffer trade(ItemLike buy, int buyCount, ItemLike sell, int sellCount) {
        return new TradeOffer(buy, buyCount, null, 0, sell, sellCount);
    }

    // Helper for a trade with a second buy item
    private static TradeOffer trade(ItemLike buy, int buyCount,
                                    ItemLike secondBuy, int secondBuyCount,
                                    ItemLike sell, int sellCount) {
        return new TradeOffer(buy, buyCount, secondBuy, secondBuyCount, sell, sellCount);
    }

    // Every custom villager, in the same order as the commands
    public static List<VillagerDef> all() {
        return List.of(yeBuy(), olSell(), marvin(), bimbleton(), bartholomew(), propung(), boe());
    }

    public static VillagerDef yeBuy() {
        return new VillagerDef("Ye Buy", VillagerProfession.NITWIT, 2, List.of(
                trade(ModItems.SKELCROW_BONE, 2, ModItems.EMERALD_COIN, 3),
                trade(ModItems.SUNBURNT_FLESH, 10, ModItems.EMERALD_COIN, 3),
                trade(ModItems.PLANT_POWDER, 2, ModItems.EMERALD_COIN, 3),
                trade(ModItems.SUNBURNT_FLESH, 15, ModItems.SKELCROW_BONE, 4, ModItems.EMERALD_COIN, 9),
                trade(ModItems.GRAY_SPIDER_EYE, 8, ModItems.EMERALD_COIN, 3)
        ));
    }

    public static VillagerDef olSell() {
        return new VillagerDef("Ol' Sell", VillagerProfession.WEAPONSMITH, 2, List.of(
                trade(ModItems.EMERALD_COIN, 12, ModItems.BONE_DAGGER, 1),
                trade(ModItems.EMERALD_COIN, 12, ModItems.BEAN_POLE, 1),
                trade(ModItems.EMERALD_COIN, 24, ModItems.SPROUT_SICKLE, 1),
                trade(ModItems.EMERALD_COIN, 32, ModItems.SWORD_OF_THE_FOREST, 1),
                trade(ModItems.EMERALD_COIN, 32, ModItems.FLINT_CHARM, 1),
                trade(ModItems.EMERALD_COIN, 64, ModItems.GREAT_SWORD_OF_THE_FOREST, 1),
                trade(ModItems.EMERALD_COIN, 24, ModItems.HELM_OF_THE_FOREST, 1),
                trade(ModItems.EMERALD_COIN, 32, ModItems.CHESTPLATE_OF_THE_FOREST, 1),
                trade(ModItems.EMERALD_COIN, 28, ModItems.LEGGINGS_OF_THE_FOREST, 1),
                trade(ModItems.EMERALD_COIN, 20, ModItems.BOOTS_OF_THE_FOREST, 1)
        ));
    }

    public static VillagerDef marvin() {
        return new VillagerDef("Marvin Malarkey", VillagerProfession.BUTCHER, 2, List.of(
                trade(ModItems.EMERALD_COIN, 2, ModItems.ROTTEN_STEW, 1),
                trade(ModItems.PLANT_POWDER, 6, ModItems.CREEPER_SALVE, 3),
                trade(ModItems.MAGIC_FLESH, 3, ModItems.MANA_PASTE, 6)
        ));
    }

    public static VillagerDef bimbleton() {
        return new VillagerDef("Ghimple Bimbleton", VillagerProfession.SHEPHERD, 2, List.of(
                trade(ModItems.EMERALD_COIN, 12, ModItems.DOG_WHISTLE, 1),
                trade(ModItems.EMERALD_COIN, 12, ModItems.SUMMONERS_CANE, 1)
        ));
    }

    public static VillagerDef bartholomew() {
        return new VillagerDef("Bartholomew Bale", VillagerProfession.FARMER, 2, List.of(
                trade(ModItems.EMERALD_COIN, 12, ModItems.BALE_HELMET, 1),
                trade(ModItems.EMERALD_COIN, 16, ModItems.BALE_CHESTPLATE, 1),
                trade(ModItems.EMERALD_COIN, 14, ModItems.BALE_LEGGINGS, 1),
                trade(ModItems.EMERALD_COIN, 10, ModItems.BALE_BOOTS, 1),
                trade(ModItems.EMERALD_COIN, 20, ModItems.FUMBLEBRINGER_FORK, 1),
                trade(ModItems.EMERALD_COIN, 2, ModItems.HAY_CLUMP, 8),
                trade(ModItems.EMERALD_COIN, 32, ModItems.HAY_CLUMP, 16, ModItems.HAYSTACK, 1)
        ));
    }

    public static VillagerDef propung() {
        return new VillagerDef("Propung Giewish", VillagerProfession.CLERIC, 2, List.of(
                trade(Items.POISONOUS_POTATO, 2, ModItems.EMERALD_COIN, 3),
                trade(Items.POISONOUS_POTATO, 4, ModItems.PLANT_POWDER, 4, ModItems.GHRAMBLE_BAPPLE, 3),
                trade(ModItems.SPIDER_CARAPACE, 5, ModItems.PLANT_POWDER, 3, ModItems.GHRAMBLE_BAPPLE, 3),
                trade(ModItems.PLANT_POWDER, 4, Items.POISONOUS_POTATO, 2),
                trade(Items.POISONOUS_POTATO, 10, ModItems.PLANT_POWDER, 4, ModItems.ROSEBOUND_TOME, 1)
        ));
    }

    public static VillagerDef boe() {
        return new VillagerDef("Boe Narrow", VillagerProfession.FLETCHER, 2, List.of(
                trade(ModItems.EMERALD_COIN, 1, Items.ARROW, 8),
                trade(ModItems.EMERALD_COIN, 2, ModItems.BALE_ARROW, 8),
                trade(ModItems.EMERALD_COIN, 3, ModItems.RAZOR_THORN, 6),
                trade(ModItems.EMERALD_COIN, 6, ModItems.PLANT_FIBER, 3, ModItems.OAK_BOW, 1),
                trade(ModItems.OAK_BOW, 1, ModItems.PLANT_POWDER, 8, ModItems.CREEPBOW, 1),
                trade(ModItems.EMERALD_COIN, 12, ModItems.CARDBOARD_SHIELD, 1),
                trade(ModItems.HAY_CLUMP, 2, Items.ARROW, 4, ModItems.BALE_ARROW, 4)
        ));
    }
}
