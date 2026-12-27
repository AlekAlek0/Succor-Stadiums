package net.alek.succorstadiums.client.particle;

import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.Particle;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;

import org.jspecify.annotations.NonNull;

// Small spark shown around anything with the Paralysis or Mana Sickness effect
public class EffectSparkParticle extends SingleQuadParticle {

    // Animated: ticks until the last texture shows (0.4 seconds)
    private static final int LAST_TEXTURE_TICK = 8;

    private final SpriteSet sprites;
    private final boolean animated;

    protected EffectSparkParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, boolean animated, RandomSource random) {
        // Animated: start on the first texture. Otherwise: pick one at random and keep it for the particle's whole life
        super(level, x, y, z, animated ? sprites.first() : sprites.get(random));
        this.sprites = sprites;
        this.animated = animated;

        // Stay in place instead of drifting like the default effect swirls
        this.gravity = 0.0F;
        this.hasPhysics = false;

        // Animated: 0.6-0.7 seconds, so the last texture stays visible. Otherwise: 0.3-0.6 seconds, so the sparks flicker
        this.lifetime = animated ? 12 + random.nextInt(3) : 6 + random.nextInt(7);
    }

    // Play the textures in order, then hold the last one until the particle disappears
    @Override
    public void tick() {
        super.tick();
        if (this.animated) {
            this.setSprite(this.sprites.get(Math.min(this.age, LAST_TEXTURE_TICK), LAST_TEXTURE_TICK));
        }
    }

    // Always draw at full brightness, so the sparks glow in the dark
    @Override
    protected int getLightCoords(float partialTick) {
        return LightCoordsUtil.FULL_BRIGHT;
    }

    @Override
    protected @NonNull Layer getLayer() {
        return Layer.OPAQUE;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {

        private final SpriteSet sprites;
        private final boolean animated;

        public Provider(SpriteSet sprites, boolean animated) {
            this.sprites = sprites;
            this.animated = animated;
        }

        @Override
        public Particle createParticle(@NonNull SimpleParticleType type, @NonNull ClientLevel level, double x, double y, double z,
                                       double dx, double dy, double dz, @NonNull RandomSource random) {
            return new EffectSparkParticle(level, x, y, z, sprites, animated, random);
        }
    }
}
