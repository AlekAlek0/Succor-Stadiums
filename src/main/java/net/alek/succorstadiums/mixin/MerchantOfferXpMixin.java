package net.alek.succorstadiums.mixin;

import net.minecraft.world.item.trading.MerchantOffer;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Stops trades with 0 xp from dropping XP orbs for the player.
 * Vanilla only uses a trade's xp for the villager's profession level, and drops orbs either way.
 */
@Mixin(MerchantOffer.class)
public class MerchantOfferXpMixin {

    @Shadow @Final private int xp;

    @Inject(method = "shouldRewardExp", at = @At("HEAD"), cancellable = true)
    private void noOrbsForZeroXpTrades(CallbackInfoReturnable<Boolean> cir) {
        if (this.xp == 0) {
            cir.setReturnValue(false);
        }
    }
}
