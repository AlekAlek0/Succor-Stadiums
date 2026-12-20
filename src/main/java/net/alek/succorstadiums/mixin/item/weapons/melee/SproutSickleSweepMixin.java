package net.alek.succorstadiums.mixin.item.weapons.melee;

import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.Holder;

import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;

import net.alek.succorstadiums.item.weapons.melee.SproutSickleItem;
import net.alek.succorstadiums.item.ModItems;

// SproutSickleSweepMixin class
@Mixin(Player.class)
public abstract class SproutSickleSweepMixin {

    @Unique
    private static final double LUCKY_NEEDLE_SWEEP_BONUS = 0.75;

    // Vanilla reads the sweeping damage ratio when a sweep attack happens.
    // With a Lucky Needle in the offhand, a Sprout Sickle in the main hand gets +0.75 on top of its own ratio.
    @Redirect(method = "doSweepAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private double succorstadiums$luckyNeedleSweepRatio(Player self, Holder<Attribute> attribute) {
        double ratio = self.getAttributeValue(attribute);

        if (self.getMainHandItem().getItem() instanceof SproutSickleItem
                && self.getOffhandItem().is(ModItems.LUCKY_NEEDLE)) {
            ratio += LUCKY_NEEDLE_SWEEP_BONUS;
        }

        return ratio;
    }
}
