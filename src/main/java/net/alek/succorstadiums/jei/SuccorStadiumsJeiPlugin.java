package net.alek.succorstadiums.jei;

import net.minecraft.resources.Identifier;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;

import org.jspecify.annotations.NonNull;

// SuccorStadiumsJeiPlugin class
@JeiPlugin
public class SuccorStadiumsJeiPlugin implements IModPlugin {

    // A unique name JEI uses to tell plugins apart. Must never change once released.
    @Override
    public @NonNull Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath("succorstadiums", "jei");
    }
}
