package net.alek.succorstadiums.effect;

import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffect;

import net.alek.succorstadiums.particle.ModParticles;

// ManaSicknessEffect class
public class ManaSicknessEffect extends MobEffect {
    public ManaSicknessEffect() {
        // The last argument replaces the default effect swirls with our own star particle
        super(MobEffectCategory.HARMFUL, 0x3355AA, ModParticles.MANA_SICKNESS);
    }
}