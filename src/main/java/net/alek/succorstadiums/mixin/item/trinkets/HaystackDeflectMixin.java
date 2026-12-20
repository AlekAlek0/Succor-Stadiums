package net.alek.succorstadiums.mixin.item.trinkets;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;

import net.alek.succorstadiums.item.ModItems;

// HaystackDeflectMixin class
@Mixin(Player.class)
public abstract class HaystackDeflectMixin {

    @Unique
    private static final float HAYSTACK_DEFLECT_CHANCE = 0.05F;

    // Runs when the player takes damage on the server. Returning false
    // from hurtServer means the hit did no damage.
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void succorstadiums$haystackDeflectArrow(ServerLevel level, DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        Player player = (Player) (Object) this;

        if (!(source.getDirectEntity() instanceof AbstractArrow)) {
            return;
        }
        if (!player.getOffhandItem().is(ModItems.HAYSTACK)) {
            return;
        }
        if (player.getRandom().nextFloat() >= HAYSTACK_DEFLECT_CHANCE) {
            return;
        }

        // Cancel the hit
        cir.setReturnValue(false);
    }
}
