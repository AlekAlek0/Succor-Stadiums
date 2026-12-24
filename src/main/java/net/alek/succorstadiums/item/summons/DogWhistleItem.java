package net.alek.succorstadiums.item.summons;

import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.WolfVariants;
import net.minecraft.world.entity.animal.wolf.WolfVariant;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.InteractionResult;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Holder;

import net.fabricmc.fabric.api.event.player.UseItemCallback;

import org.jspecify.annotations.NonNull;

import java.util.HashMap;
import java.util.Objects;
import java.util.UUID;
import java.util.Map;

import net.alek.succorstadiums.item.weapons.magic.MagicIndicator;
import net.alek.succorstadiums.effect.ModEffects;
import net.alek.succorstadiums.mana.ManaHelper;

// DogWhistleItem class
public class DogWhistleItem extends Item implements MagicIndicator {
    public DogWhistleItem(Properties properties) {
        super(properties);
    }

    // Ticks for cooldown and despawn timers
    private static final int COOLDOWN_TICKS = 20 * 35; // 35 seconds
    private static final int DESPAWN_TICKS = 20 * 45; // 45 seconds
    private static final int MANA_SICKNESS_TICKS = 20 * 15; // 15 seconds
    private static final int MANA_COST = 8; // 4 Stars

    // Holding right click repeats the use every 4 ticks, so uses this close together count as one hold
    private static final int HELD_USE_TICKS = 6;

    private static final Component NOT_ENOUGH_MANA_MESSAGE =
            Component.translatable("message.succorstadiums.not_enough_mana");

    private static final Component DOGS_ALREADY_SUMMONED_MESSAGE =
            Component.translatable("message.succorstadiums.dogs_already_summoned");

    // Tracks wolves and the game time they should despawn at
    public static final Map<UUID, Long> SUMMONED_WOLVES = new HashMap<>();

    // Tracks the game time each player last tried to use a dog whistle
    private static final Map<UUID, Long> LAST_USE_ATTEMPT = new HashMap<>();

    // Call once from the mod initializer to warn players who use the whistle during its cooldown
    // Minecraft skips the item's use method while it is on cooldown, but this event still runs
    public static void registerCooldownWarning() {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack itemStack = player.getItemInHand(hand);

            if (!level.isClientSide() && !player.isSpectator() && itemStack.getItem() instanceof DogWhistleItem) {
                long now = level.getGameTime();
                Long lastAttempt = LAST_USE_ATTEMPT.put(player.getUUID(), now);

                // Warn once per click, not repeatedly while right click is held
                boolean isHeld = lastAttempt != null && now >= lastAttempt && now - lastAttempt <= HELD_USE_TICKS;

                if (!isHeld && player.getCooldowns().isOnCooldown(itemStack)) {
                    level.playSound(null, player, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.UI, 1.0f, 1.0f);
                    player.sendOverlayMessage(DOGS_ALREADY_SUMMONED_MESSAGE);
                }
            }

            // Pass so the item's own use behavior still runs normally
            return InteractionResult.PASS;
        });
    }

    // Override the use method in Item
    @Override
    @NonNull
    public InteractionResult use(Level level, @NonNull Player player, @NonNull InteractionHand hand) {

        // Check to see if level is not client sided
        if (!level.isClientSide()) {

            // Create a new server level and get player position as a vector
            ServerLevel serverLevel = (ServerLevel) level;
            Vec3 playerPos = player.position();

            // Get the item in player hand as itemStack
            ItemStack itemStack = player.getItemInHand(hand);

            // Get the wolf wood variant
            Holder<WolfVariant> woodsVariant = serverLevel.registryAccess()
                    .lookupOrThrow(Registries.WOLF_VARIANT)
                    .getOrThrow(WolfVariants.WOODS);

            // Check if player has enough mana to cast staff
            if (!ManaHelper.consumeMana(player, MANA_COST)) {
                level.playSound(null, player, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.UI, 1.0f, 0.5f);
                player.sendOverlayMessage(NOT_ENOUGH_MANA_MESSAGE);
                return InteractionResult.FAIL;
            }

            // Give the player mana sickness, which slows their mana regen
            player.addEffect(new MobEffectInstance(ModEffects.MANA_SICKNESS, MANA_SICKNESS_TICKS, 0));

            int WOLF_COUNT = 3;
            for (int i = 0; i < WOLF_COUNT; i++) {
                // Create a new wolf
                Wolf wolf = EntityTypes.WOLF.create(serverLevel, EntitySpawnReason.MOB_SUMMONED);
                
                // If wolf is not null then set properties for wolf
                if (wolf != null) {

                    // Create offsets for the players x and z position
                    double offsetX = (serverLevel.getRandom().nextDouble() - 0.5) * 3;
                    double offsetZ = (serverLevel.getRandom().nextDouble() - 0.5) * 3;

                    // Set wolf position to the player x, y and z, with offsets
                    wolf.setPos(playerPos.x + offsetX, playerPos.y, playerPos.z + offsetZ);

                    // Set the wolf owner, tamed state, hp to 4 hearts, variant, and target to null
                    wolf.setOwner(player);
                    wolf.setTame(true, false);
                    wolf.setHealth(8F);
                    wolf.setComponent(DataComponents.WOLF_VARIANT, woodsVariant);
                    wolf.setTarget(null);

                    // Set wolf max health to 4 hearts
                    if (wolf.getAttribute(Attributes.MAX_HEALTH) != null) {
                        Objects.requireNonNull(wolf.getAttribute(Attributes.MAX_HEALTH)).setBaseValue(8.0);
                    }

                    // Set wolf attack damage to half a heart
                    if (wolf.getAttribute(Attributes.ATTACK_DAMAGE) != null) {
                        Objects.requireNonNull(wolf.getAttribute(Attributes.ATTACK_DAMAGE)).setBaseValue(1.0);
                    }

                    // Set wolf attack range to 5 blocks
                    if (wolf.getAttribute(Attributes.ENTITY_INTERACTION_RANGE) != null) {
                        Objects.requireNonNull(wolf.getAttribute(Attributes.ENTITY_INTERACTION_RANGE)).setBaseValue(5.0);
                    }

                    // Give speed 1 to each wolf
                    wolf.addEffect(new MobEffectInstance(MobEffects.SPEED, DESPAWN_TICKS, 0));

                    // Add the wolf to the level
                    serverLevel.addFreshEntity(wolf);

                    // Store after adding so the UUID is finalized
                    SUMMONED_WOLVES.put(wolf.getUUID(), serverLevel.getGameTime() + DESPAWN_TICKS);
                }
            }

            // Damage the item by 1 durability if damageable
            if (itemStack.isDamageableItem()) {
                itemStack.hurtAndBreak(1, player, hand);
            }
        }

        // Set Cooldown, play a sound effect and return a success value for the interaction result
        player.getCooldowns().addCooldown(this.getDefaultInstance(), COOLDOWN_TICKS);
        level.playSound(null, player, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(1).value(), SoundSource.PLAYERS, 1.0F, 1.0F);
        return InteractionResult.SUCCESS;
    }
}