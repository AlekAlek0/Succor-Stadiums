package net.alek.succorstadiums;

import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.api.ModInitializer;

import org.slf4j.LoggerFactory;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Map;

import net.alek.succorstadiums.network.item.weapons.ranged.ArachnoArcanaReloadPayload;
import net.alek.succorstadiums.network.item.weapons.ranged.ArachnoArcanaReloadHandler;
import net.alek.succorstadiums.network.item.armor.ArachnoDoubleJumpResultPayload;
import net.alek.succorstadiums.network.item.trinkets.ResurrectionAmuletPayload;
import net.alek.succorstadiums.advancement.criterion.summon.SummonItemHandler;
import net.alek.succorstadiums.network.item.armor.ArachnoDoubleJumpHandler;
import net.alek.succorstadiums.network.item.armor.ArachnoDoubleJumpPayload;
import net.alek.succorstadiums.item.weapons.ranged.ArachnoCrossbowItem;
import net.alek.succorstadiums.network.backpack.BackpackPacketHandler;
import net.alek.succorstadiums.network.backpack.OpenBackpackPayload;
import net.alek.succorstadiums.creativemodetab.ModCreativeModeTabs;
import net.alek.succorstadiums.item.armor.ArachnoCarapaceArmorItem;
import net.alek.succorstadiums.loottable.ModLootTableModifiers;
import net.alek.succorstadiums.network.item.equipment.pouch.*;
import net.alek.succorstadiums.item.armor.RedClothArmorItem;
import net.alek.succorstadiums.item.summons.DogWhistleItem;
import net.alek.succorstadiums.entity.ModEntityAttributes;
import net.alek.succorstadiums.arena.ArenaSessionManager;
import net.alek.succorstadiums.attachment.ModAttachments;
import net.alek.succorstadiums.advancement.ModCriteria;
import net.alek.succorstadiums.attribute.ModAttributes;
import net.alek.succorstadiums.arena.MobPresetManager;
import net.alek.succorstadiums.food.ModConsumeEffects;
import net.alek.succorstadiums.arena.MobArenaManager;
import net.alek.succorstadiums.entity.ModEntityTypes;
import net.alek.succorstadiums.mana.ManaRegenHandler;
import net.alek.succorstadiums.particle.ModParticles;
import net.alek.succorstadiums.command.ModCommands;
import net.alek.succorstadiums.registries.ModFuels;
import net.alek.succorstadiums.effect.ModEffects;
import net.alek.succorstadiums.block.ModBlocks;
import net.alek.succorstadiums.network.arena.*;
import net.alek.succorstadiums.sound.ModSounds;
import net.alek.succorstadiums.item.ModItems;
import net.alek.succorstadiums.menu.ModMenus;
import net.alek.succorstadiums.component.*;

// SuccorStadiums class (Mod initializer class)
public class SuccorStadiums implements ModInitializer {

	// Define mod id and logger
	public static final String MOD_ID = "succorstadiums";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	// Initialize mod
	@Override
	public void onInitialize() {

		// Register mod content
		ModCreativeModeTabs.registerModCreativeModeTabs();
		ModCommands.registerModCommands();
		ModSounds.registerModSounds();
		ModEffects.registerModEffects();
		ModBlocks.registerModBlocks();
		ModItems.registerModItems();
		ModFuels.registerModFuels();
		ModAttributes.registerModAttributes();
		ModComponents.registerModComponents();
		ModMenus.registerModMenus();
		ModConsumeEffects.registerModConsumeEffects();
		ModCriteria.registerModCriteria();
		ModParticles.registerModParticles();

		// Register mod entity types and attributes
		ModEntityTypes.registerModEntityTypes();
		ModEntityAttributes.register();

		// Register loot table modifiers for vanilla mobs
		ModLootTableModifiers.registerModLootTableModifiers();

		// Register item network packets
		PayloadTypeRegistry.clientboundPlay().register(ResurrectionAmuletPayload.TYPE, ResurrectionAmuletPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ArachnoDoubleJumpPayload.TYPE, ArachnoDoubleJumpPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ArachnoDoubleJumpResultPayload.TYPE, ArachnoDoubleJumpResultPayload.CODEC);
		ArachnoCarapaceArmorItem.registerSetBonus();
		ArachnoCrossbowItem.registerSetBonus();
		RedClothArmorItem.registerSetBonus();
		ArachnoDoubleJumpHandler.register();
		PayloadTypeRegistry.serverboundPlay().register(ArachnoArcanaReloadPayload.TYPE, ArachnoArcanaReloadPayload.CODEC);
		ArachnoArcanaReloadHandler.register();
		SummonItemHandler.register();
		DogWhistleItem.registerCooldownWarning();

		// Register mob arena network packets
		PayloadTypeRegistry.clientboundPlay().register(OpenMobArenaPayload.TYPE, OpenMobArenaPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ArenaDataPayload.TYPE, ArenaDataPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(AdvancementListPayload.TYPE, AdvancementListPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RewardReceivedPayload.TYPE, RewardReceivedPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(MobPresetsPayload.TYPE, MobPresetsPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(MobPresetActionPayload.TYPE, MobPresetActionPayload.CODEC);

		PayloadTypeRegistry.serverboundPlay().register(ArenaPasteWavePayload.TYPE, ArenaPasteWavePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ArenaSetRewardsPayload.TYPE, ArenaSetRewardsPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ArenaSaveWavePayload.TYPE, ArenaSaveWavePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(OpenMobArenaRequestPayload.TYPE, OpenMobArenaRequestPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ArenaActionPayload.TYPE, ArenaActionPayload.CODEC);
		ArenaPacketHandler.register();

		// Register Mana System
		ModAttachments.MANA.toString();
		ManaRegenHandler.register();

		// Register plains coin pouch network packets and backpack network packet
		PayloadTypeRegistry.serverboundPlay().register(PouchScrollTransferPayload.TYPE, PouchScrollTransferPayload.CODEC);
		PouchScrollTransferHandler.register();
		PayloadTypeRegistry.serverboundPlay().register(SetPouchAutoDepositPayload.TYPE, SetPouchAutoDepositPayload.CODEC);
		SetPouchAutoDepositHandler.register();
		PayloadTypeRegistry.serverboundPlay().register(WithdrawExactCoinsPayload.TYPE, WithdrawExactCoinsPayload.CODEC);
		WithdrawExactCoinsHandler.register();
		PayloadTypeRegistry.serverboundPlay().register(OpenBackpackPayload.TYPE, OpenBackpackPayload.CODEC);
		BackpackPacketHandler.register();

		// Start Mob arenas on server start
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			MobArenaManager.init(server);
			MobPresetManager.init(server);
			ArenaSessionManager.init();
		});

		// Mod Advancement Vincible
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
			if (entity instanceof ServerPlayer serverPlayer) {
				ModCriteria.PLAYER_DEATH.trigger(serverPlayer);
			}
		});


		// Wolf despawn tick
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerLevel serverLevel : server.getAllLevels()) {
				long currentTime = serverLevel.getGameTime();
				List<UUID> toRemove = new ArrayList<>();

				for (Map.Entry<UUID, Long> entry : DogWhistleItem.SUMMONED_WOLVES.entrySet()) {
					if (currentTime >= entry.getValue()) {
						Entity entity = serverLevel.getEntity(entry.getKey());
						if (entity instanceof Wolf wolf) {
							wolf.discard();
						}
						toRemove.add(entry.getKey());
					}
				}
				toRemove.forEach(DogWhistleItem.SUMMONED_WOLVES.keySet()::remove);
			}
		});
	}
}