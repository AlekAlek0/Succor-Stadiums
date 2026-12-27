package net.alek.succorstadiums.effect;

import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffect;

// ManaRegenerationEffect class
// Only marks the player: ManaHelper.tick checks for it and regenerates mana with the hypermana timing
public class ManaRegenerationEffect extends MobEffect {
    public ManaRegenerationEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x0A24FF);
    }
}
