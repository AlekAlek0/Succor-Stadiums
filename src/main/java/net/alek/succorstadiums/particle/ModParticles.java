package net.alek.succorstadiums.particle;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.core.Registry;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;

import net.alek.succorstadiums.SuccorStadiums;

public class ModParticles {

    public static final SimpleParticleType FOREST_ANGRY = FabricParticleTypes.simple();
    public static final SimpleParticleType FOREST_ANGRY_SMALL = FabricParticleTypes.simple();
    public static final SimpleParticleType PARALYSIS = FabricParticleTypes.simple();
    public static final SimpleParticleType MANA_SICKNESS = FabricParticleTypes.simple();

    private static void registerParticle(String path, SimpleParticleType particle) {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, path),
                particle);
    }

    public static void registerModParticles() {
        registerParticle("forest_angry", FOREST_ANGRY);
        registerParticle("forest_angry_small", FOREST_ANGRY_SMALL);
        registerParticle("paralysis", PARALYSIS);
        registerParticle("mana_sickness", MANA_SICKNESS);
    }
}