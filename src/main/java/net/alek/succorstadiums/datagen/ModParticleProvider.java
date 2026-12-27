package net.alek.succorstadiums.datagen;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.resources.Identifier;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;

import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;

import org.jspecify.annotations.NonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;

import java.util.concurrent.CompletableFuture;
import java.util.LinkedHashMap;
import java.util.Arrays;
import java.util.Map;

import net.alek.succorstadiums.particle.ModParticles;
import net.alek.succorstadiums.SuccorStadiums;

public class ModParticleProvider implements DataProvider {

    private final PackOutput.PathProvider pathProvider;
    private final Map<ParticleType<?>, JsonArray> descriptions = new LinkedHashMap<>();

    public ModParticleProvider(FabricPackOutput output) {
        this.pathProvider = output.createPathProvider(PackOutput.Target.RESOURCE_PACK, "particles");
    }

    private void addDescriptions() {
        Identifier texture = Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "forest_angry");
        sprite(ModParticles.FOREST_ANGRY, texture);
        sprite(ModParticles.FOREST_ANGRY_SMALL, texture);

        // Six spark textures (paralysis_0 to paralysis_5), played in order as an animation
        sprite(ModParticles.PARALYSIS, numbered("paralysis", 6));

        // Five star textures, (mana_sickness_0 to mana_sickness_full), played in order as an animation that ends on the full star
        Identifier[] manaSickness = Arrays.copyOf(numbered("mana_sickness", 4), 5);
        manaSickness[4] = Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "mana_sickness_full");
        sprite(ModParticles.MANA_SICKNESS, manaSickness);
    }

    // Texture ids name_0, name_1, ... up to the given count
    private static Identifier[] numbered(String name, int count) {
        Identifier[] textures = new Identifier[count];
        for (int i = 0; i < count; i++) {
            textures[i] = Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, name + "_" + i);
        }
        return textures;
    }

    private void sprite(ParticleType<?> type, Identifier... textures) {
        JsonArray array = new JsonArray();
        for (Identifier texture : textures) {
            array.add(texture.toString());
        }
        descriptions.put(type, array);
    }

    @Override
    public @NonNull CompletableFuture<?> run(@NonNull CachedOutput writer) {
        addDescriptions();

        CompletableFuture<?>[] futures = descriptions.entrySet().stream()
                .map(entry -> {
                    Identifier id = net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE.getKey(entry.getKey());
                    JsonObject json = new JsonObject();
                    json.add("textures", entry.getValue());
                    assert id != null;
                    return DataProvider.saveStable(writer, json, pathProvider.json(id));
                })
                .toArray(CompletableFuture[]::new);

        return CompletableFuture.allOf(futures);
    }

    @Override
    public @NonNull String getName() {
        return "Particle Definitions";
    }
}