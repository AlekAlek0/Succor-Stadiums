package net.alek.succorstadiums;

import net.minecraft.core.registries.Registries;
import net.minecraft.core.RegistrySetBuilder;

import net.fabricmc.fabric.api.datagen.v1.DataGeneratorEntrypoint;
import net.fabricmc.fabric.api.datagen.v1.FabricDataGenerator;

import net.alek.succorstadiums.datagen.*;

// SuccorStadiumsDataGenerator class
public class SuccorStadiumsDataGenerator implements DataGeneratorEntrypoint {
	@Override
	public void onInitializeDataGenerator(FabricDataGenerator fabricDataGenerator) {

		var pack = fabricDataGenerator.createPack();

		pack.addProvider(ModModelProvider::new);
		pack.addProvider(ModEquipmentAssetProvider::new);
		pack.addProvider(ModRecipeProvider::new);
		pack.addProvider(ModBlockLootTableProvider::new);
		pack.addProvider(ModEntityLootTableProvider::new);
		pack.addProvider(ModEnglishLangProvider::new);
		pack.addProvider(ModBlockTagsProvider::new);
		pack.addProvider(ModItemTagProvider::new);
		pack.addProvider(ModEnchantmentGenerator::new);
		pack.addProvider(ModDamageTypeProvider::new);
		pack.addProvider(ModAdvancements::new);
		pack.addProvider(ModParticleProvider::new);
	}

	@Override
	public void buildRegistry(RegistrySetBuilder registryBuilder) {
		registryBuilder.add(Registries.DAMAGE_TYPE, ModDamageTypeProvider::bootstrap);
		registryBuilder.add(Registries.ENCHANTMENT, ModEnchantmentGenerator::bootstrap);
	}
}