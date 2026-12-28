package net.alek.succorstadiums.client.particle;

import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.Particle;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.util.ARGB;

import org.jspecify.annotations.NonNull;

// Small spark shown around anything with the Paralysis or Mana Sickness effect
public class EffectSparkParticle extends SingleQuadParticle {

    // How long each texture shows before the next one (0.1 seconds)
    private static final int TICKS_PER_TEXTURE = 2;

    private final SpriteSet sprites;
    private final int lastTextureTick;

    protected EffectSparkParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, int textureCount, int color, RandomSource random) {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.lastTextureTick = (textureCount - 1) * TICKS_PER_TEXTURE;

        // Tint the texture: white pixels become this color and gray pixels a darker shade of it
        this.setColor(ARGB.redFloat(color), ARGB.greenFloat(color), ARGB.blueFloat(color));

        // Stay in place instead of drifting like the default effect swirls
        this.gravity = 0.0F;
        this.hasPhysics = false;

        // Stay 0.2-0.3 seconds after the last texture appears, so it can be seen
        this.lifetime = this.lastTextureTick + 4 + random.nextInt(3);
    }

    // Play the textures in order, then hold the last one until the particle disappears
    @Override
    public void tick() {
        super.tick();
        this.setSprite(this.sprites.get(Math.min(this.age, this.lastTextureTick), this.lastTextureTick));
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
        private final int textureCount;
        private final int color;

        public Provider(SpriteSet sprites, int textureCount, int color) {
            this.sprites = sprites;
            this.textureCount = textureCount;
            this.color = color;
        }

        @Override
        public Particle createParticle(@NonNull SimpleParticleType type, @NonNull ClientLevel level, double x, double y, double z,
                                       double dx, double dy, double dz, @NonNull RandomSource random) {
            return new EffectSparkParticle(level, x, y, z, sprites, textureCount, color, random);
        }
    }
}
