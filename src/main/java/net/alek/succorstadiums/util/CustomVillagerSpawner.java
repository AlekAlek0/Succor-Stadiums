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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Holder;

import java.util.Optional;
import java.util.List;

import net.alek.succorstadiums.villager.CustomVillagerTrades.VillagerDef;
import net.alek.succorstadiums.villager.CustomVillagerTrades.TradeOffer;
import net.alek.succorstadiums.villager.CustomVillagerTrades;

// CustomVillagerSpawner class
// The trades themselves live in CustomVillagerTrades; this class only spawns them.
public class CustomVillagerSpawner {

    // Every custom trade has unlimited uses, no xp, and no price change
    private static final int MAX_USES = 9999999;
    private static final int XP = 0;
    private static final float PRICE_MULTIPLIER = 0.0F;

    // Helper method to create a base villager from a villager definition
    private static Villager createVillager(ServerLevel level, Vec3 pos, float yaw, VillagerDef def) {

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
                        .getOrThrow(def.profession());

        // Resolve villagerType
        Holder<VillagerType> typeHolder =
                level.registryAccess()
                        .lookupOrThrow(Registries.VILLAGER_TYPE)
                        .getOrThrow(VillagerType.PLAINS);

        // Set villager data to given villagerProfession, villagerLevel, and villagerType
        villager.setVillagerData(
                villager.getVillagerData()
                        .withProfession(professionHolder)
                        .withLevel(def.level())
                        .withType(typeHolder)
        );

        // NBT-equivalent flags
        villager.setPermanentlyInvulnerable(true);
        villager.setPersistenceRequired();
        villager.setSilent(true);
        villager.setNoAi(true);
        villager.setCustomName(Component.literal(def.name()));

        return villager;
    }

    // Helper method to add every trade in a list to a villager
    private static void addOffers(MerchantOffers existingOffers, List<TradeOffer> trades) {
        for (TradeOffer trade : trades) {
            ItemCost buyCost = new ItemCost(trade.buy(), trade.buyCount());
            ItemStack sellStack = new ItemStack(trade.sell(), trade.sellCount());

            if (trade.secondBuy() == null) {
                existingOffers.add(new MerchantOffer(buyCost, sellStack, MAX_USES, XP, PRICE_MULTIPLIER));
            } else {
                ItemCost secondCost = new ItemCost(trade.secondBuy(), trade.secondBuyCount());
                existingOffers.add(new MerchantOffer(buyCost, Optional.of(secondCost), sellStack,
                        MAX_USES, XP, PRICE_MULTIPLIER));
            }
        }
    }

    // Spawn a custom villager with its trades into the level
    private static void spawn(ServerLevel level, Vec3 pos, float yaw, VillagerDef def) {

        // Create a new villager object
        Villager villager = createVillager(level, pos, yaw, def);

        // Get default vanilla offers and clear them
        MerchantOffers offers = villager.getOffers();
        offers.clear();

        // Add the villager's trades
        addOffers(offers, def.trades());

        // Add villager to the level
        level.addFreshEntity(villager);
    }

    public static void spawnYeBuy(ServerLevel level, Vec3 pos, float yaw) {
        spawn(level, pos, yaw, CustomVillagerTrades.yeBuy());
    }

    public static void spawnOlSell(ServerLevel level, Vec3 pos, float yaw) {
        spawn(level, pos, yaw, CustomVillagerTrades.olSell());
    }

    public static void spawnMarvin(ServerLevel level, Vec3 pos, float yaw) {
        spawn(level, pos, yaw, CustomVillagerTrades.marvin());
    }

    public static void spawnBimbleton(ServerLevel level, Vec3 pos, float yaw) {
        spawn(level, pos, yaw, CustomVillagerTrades.bimbleton());
    }

    public static void spawnBartholomew(ServerLevel level, Vec3 pos, float yaw) {
        spawn(level, pos, yaw, CustomVillagerTrades.bartholomew());
    }

    public static void spawnPropung(ServerLevel level, Vec3 pos, float yaw) {
        spawn(level, pos, yaw, CustomVillagerTrades.propung());
    }

    public static void spawnBoe(ServerLevel level, Vec3 pos, float yaw) {
        spawn(level, pos, yaw, CustomVillagerTrades.boe());
    }

}
