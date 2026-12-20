package net.alek.succorstadiums.mixin;

import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

import java.util.function.Consumer;

/**
 * Hides all vanilla recipes from the recipe book. They can still be crafted by hand.
 * The server uses this method to look up what to show in a player's recipe book, so skipping
 * the "minecraft" namespace means vanilla recipes are never sent to the client.
 */
@Mixin(RecipeManager.class)
public class HideVanillaRecipesMixin {

    @Inject(method = "listDisplaysForRecipe", at = @At("HEAD"), cancellable = true)
    private void hideVanillaRecipes(ResourceKey<Recipe<?>> id, Consumer<RecipeDisplayEntry> output, CallbackInfo ci) {
        if (id.identifier().getNamespace().equals(Identifier.DEFAULT_NAMESPACE)) {
            ci.cancel();
        }
    }
}
