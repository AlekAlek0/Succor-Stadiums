package net.alek.succorstadiums.jei;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;

import net.alek.succorstadiums.villager.CustomVillagerTrades.TradeOffer;
import net.alek.succorstadiums.item.ModItems;

// VillagerTradeCategory class
// The "Villager Trades" page in JEI. One page for all custom villagers.
public class VillagerTradeCategory implements IRecipeCategory<VillagerTradeRecipe> {

    // Ties the recipes in this page to this category
    public static final IRecipeType<VillagerTradeRecipe> TYPE =
            IRecipeType.create("succorstadiums", "villager_trades", VillagerTradeRecipe.class);

    // Size of the page, in pixels
    private static final int WIDTH = 116;
    private static final int HEIGHT = 36;

    private final IDrawable icon;
    private final IDrawable arrow;

    public VillagerTradeCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemLike(ModItems.EMERALD_COIN);
        this.arrow = guiHelper.getRecipeArrow();
    }

    @Override
    public IRecipeType<VillagerTradeRecipe> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.literal("Villager Trades");
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    // Puts the buy item(s) on the left and the sell item on the right
    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, VillagerTradeRecipe recipe, IFocusGroup focuses) {
        TradeOffer trade = recipe.offer();

        builder.addInputSlot(1, 12).add(new ItemStack(trade.buy(), trade.buyCount()));
        if (trade.secondBuy() != null) {
            builder.addInputSlot(19, 12).add(new ItemStack(trade.secondBuy(), trade.secondBuyCount()));
        }

        builder.addOutputSlot(92, 12).add(new ItemStack(trade.sell(), trade.sellCount()));
    }

    // Shows the villager's name across the top of the page
    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, VillagerTradeRecipe recipe, IFocusGroup focuses) {
        builder.addText(Component.literal(recipe.villagerName()), WIDTH, 9)
                .setPosition(0, 0)
                .setColor(0xFF404040)
                .setShadow(false);
    }

    // Draws the arrow between the buy and sell slots
    @Override
    public void draw(VillagerTradeRecipe recipe, IRecipeSlotsView slotsView,
                     GuiGraphicsExtractor extractor, double mouseX, double mouseY) {
        arrow.draw(extractor, 54, 12);
    }
}
