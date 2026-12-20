package net.alek.succorstadiums.jei;

import net.alek.succorstadiums.villager.CustomVillagerTrades.TradeOffer;

// One villager trade shown on the Villager Trades page
public record VillagerTradeRecipe(String villagerName, TradeOffer offer) {}
