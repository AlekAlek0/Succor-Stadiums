package net.alek.succorstadiums.mixin;

import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

import net.alek.succorstadiums.SuccorStadiumsConstants; // Import the new constants class

@Mixin(Mob.class)
public class MobDamageMixin {

    @Inject(method = "<init>", at = @At("TAIL"))
    private void setBaseDamage(CallbackInfo ci) {
        Mob self = (Mob) (Object) this;

        Double damage = SuccorStadiumsConstants.MOB_DAMAGE_OVERRIDES.get(self.getType());

        if (damage == null) return;

        AttributeInstance atk = self.getAttribute(Attributes.ATTACK_DAMAGE);
        if (atk != null) atk.setBaseValue(damage);
    }
}
