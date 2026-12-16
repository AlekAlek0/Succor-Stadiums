package net.alek.succorstadiums.mixin;


import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

import net.alek.succorstadiums.datagen.ModItemTagProvider;

// PlayerCritMixin class
@Mixin(Player.class)
public abstract class PlayerCritMixin {

    @Inject(method = "canCriticalAttack", at = @At("HEAD"), cancellable = true)
    private void succorstadiums$blockCrit(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        Player player = (Player) (Object) this;

        if (player.getMainHandItem().is(ModItemTagProvider.NO_CRIT_WEAPONS)) {
            cir.setReturnValue(false);
        }
    }
}