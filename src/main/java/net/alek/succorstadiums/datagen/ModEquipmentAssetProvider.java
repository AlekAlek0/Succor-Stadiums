package net.alek.succorstadiums.datagen;

import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;

import org.jspecify.annotations.NonNull;

import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.HashMap;
import java.util.Map;

import net.alek.succorstadiums.item.ModArmorMaterials;
import net.alek.succorstadiums.SuccorStadiums;

public class ModEquipmentAssetProvider implements DataProvider {
    private final PackOutput.PathProvider pathProvider;

    public ModEquipmentAssetProvider(PackOutput packOutput, CompletableFuture<HolderLookup.Provider> completableFuture) {
        this.pathProvider = packOutput.createPathProvider(PackOutput.Target.RESOURCE_PACK, "equipment");
    }

    private static void bootstrap(BiConsumer<ResourceKey<EquipmentAsset>, EquipmentClientInfo> consumer) {
        consumer.accept(ModArmorMaterials.BALE_ARMOR_KEY,
                EquipmentClientInfo.builder()
                        .addHumanoidLayers(Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "bale_armor"))
                        .build());

        consumer.accept(ModArmorMaterials.ARACHNO_CARAPACE_ARMOR_KEY,
                EquipmentClientInfo.builder()
                        .addHumanoidLayers(Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "arachno_carapace_armor"))
                        .build());

        consumer.accept(ModArmorMaterials.NANNER_WADERS_KEY,
                EquipmentClientInfo.builder()
                        .addHumanoidLayers(Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "nanner_water_waders"))
                        .build());

        consumer.accept(ModArmorMaterials.ARMOR_OF_THE_FOREST_KEY,
                EquipmentClientInfo.builder()
                        .addHumanoidLayers(Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "armor_of_the_forest"))
                        .build());

        consumer.accept(ModArmorMaterials.RED_CLOTH_ARMOR_KEY,
                EquipmentClientInfo.builder()
                        .addHumanoidLayers(Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "red_cloth_armor"))
                        .build());
    }

    @Override
    public @NonNull CompletableFuture<?> run(final @NonNull CachedOutput cache) {
        Map<ResourceKey<EquipmentAsset>, EquipmentClientInfo> equipmentAssets = new HashMap<>();
        bootstrap((id, asset) -> {
            if (equipmentAssets.putIfAbsent(id, asset) != null) {
                throw new IllegalStateException("Tried to register equipment asset twice for id: " + id);
            }
        });
        return DataProvider.saveAll(cache, EquipmentClientInfo.CODEC, this.pathProvider::json, equipmentAssets);
    }

    @Override
    public @NonNull String getName() {
        return "Succor Stadiums Mod Equipment Asset Definitions";
    }
}