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

// Small spark shown around anything with the Paralysis effect
public class ParalysisParticle extends SingleQuadParticle {

    protected ParalysisParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites, RandomSource random) {
        // Pick one of the spark textures at random and keep it for the particle's whole life
        super(level, x, y, z, sprites.get(random));

        // Stay in place, since the paralyzed target can't move either
        this.gravity = 0.0F;
        this.hasPhysics = false;

        // Short life (0.3-0.6 seconds) so the sparks flicker
        this.lifetime = 6 + random.nextInt(7);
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

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(@NonNull SimpleParticleType type, @NonNull ClientLevel level, double x, double y, double z,
                                       double dx, double dy, double dz, @NonNull RandomSource random) {
            return new ParalysisParticle(level, x, y, z, sprites, random);
        }
    }
}
