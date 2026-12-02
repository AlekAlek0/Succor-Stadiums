package net.alek.succorstadiums.mixin.mana;

import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

import net.alek.succorstadiums.attribute.ModAttributes;

@Mixin(Player.class)
public abstract class PlayerMaxManaMixin {

    @Inject(method = "createAttributes", at = @At("RETURN"))
    private static void succorstadiums$addMaxMana(CallbackInfoReturnable<AttributeSupplier.Builder> cir) {
        cir.getReturnValue().add(ModAttributes.MAX_MANA);
    }
}