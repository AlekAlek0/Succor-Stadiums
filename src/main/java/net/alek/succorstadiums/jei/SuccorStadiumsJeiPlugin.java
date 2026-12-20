package net.alek.succorstadiums.jei;

import net.minecraft.resources.Identifier;

import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;

import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;

import net.alek.succorstadiums.villager.CustomVillagerTrades.VillagerDef;
import net.alek.succorstadiums.villager.CustomVillagerTrades.TradeOffer;
import net.alek.succorstadiums.villager.CustomVillagerTrades;

// SuccorStadiumsJeiPlugin class
// JEI finds this class through the "jei_mod_plugin" entry in fabric.mod.json.
// If JEI is not installed, this class is never loaded.
@JeiPlugin
public class SuccorStadiumsJeiPlugin implements IModPlugin {

    // A unique name JEI uses to tell plugins apart. Must never change once released.
    @Override
    public @NonNull Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath("succorstadiums", "jei");
    }

    // Adds the Villager Trades page
    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(
                new VillagerTradeCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    // Adds one recipe per trade of every custom villager
    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<VillagerTradeRecipe> recipes = new ArrayList<>();
        for (VillagerDef villager : CustomVillagerTrades.all()) {
            for (TradeOffer trade : villager.trades()) {
                recipes.add(new VillagerTradeRecipe(villager.name(), trade));
            }
        }
        registration.addRecipes(VillagerTradeCategory.TYPE, recipes);
    }
}
