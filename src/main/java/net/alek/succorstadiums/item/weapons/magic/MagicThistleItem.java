package net.alek.succorstadiums.item.weapons.magic;

import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.NonNull;

import net.alek.succorstadiums.entity.projectile.ThistleEntity;
import net.alek.succorstadiums.sound.ModSounds;
import net.alek.succorstadiums.mana.ManaHelper;

// MagicThistleItem class
public class MagicThistleItem extends Item implements MagicIndicator {

    private static final int FULL_CHARGE_TICKS = 30; // 1.5 seconds
    private static final int CHARGING_SOUND_TICKS = 4; // Wait 0.2 seconds, so quick shots don't play the charging sound
    private static final int COOLDOWN_TICKS = 15; // 0.75 seconds
    private static final int MAX_USE_TICKS = 72000; // Same as vanilla bows, so it can be held for as long as wanted

    // Distance in front of the eyes the thistle spawns at. Kept short so mobs right next to the player still get hit
    private static final double SPAWN_DISTANCE = 0.6;

    private static final Component NOT_ENOUGH_MANA_MESSAGE =
            Component.translatable("message.succorstadiums.not_enough_mana");

    // Everything that differs between the two shots
    private enum Shot {
        UNCHARGED(3.0F, 3.0F, 20 * 6, 1, 1), // Half a star
        CHARGED(6.0F, 5.0F, 20 * 12, 2, 2); // 1 Star

        private final float damage;
        private final float blocksPerSecond;
        private final int lifetimeTicks;
        private final int manaCost;
        private final int durabilityUse;

        Shot(float damage, float blocksPerSecond, int lifetimeTicks, int manaCost, int durabilityUse) {
            this.damage = damage;
            this.blocksPerSecond = blocksPerSecond;
            this.lifetimeTicks = lifetimeTicks;
            this.manaCost = manaCost;
            this.durabilityUse = durabilityUse;
        }
    }

    public MagicThistleItem(Properties properties) {
        super(properties);
    }

    // Right click pressed: start charging. This runs on both sides so the client shows the charging pose
    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
        int mana = ManaHelper.get(player).getMana() + ManaHelper.getHypermana(player).getHypermana();
        if (mana < Shot.UNCHARGED.manaCost) {
            if (!level.isClientSide()) sendNotEnoughMana(level, player);
            return InteractionResult.FAIL;
        }

        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    // Play the charging sound at the start of a charge, and a chime once the shot is fully charged
    @Override
    public void onUseTick(@NonNull Level level, @NonNull LivingEntity entity, @NonNull ItemStack itemStack, int ticksRemaining) {
        if (level.isClientSide()) return;

        int ticksHeld = this.getUseDuration(itemStack, entity) - ticksRemaining;
        if (ticksHeld == CHARGING_SOUND_TICKS) {
            level.playSound(null, entity, ModSounds.MAGIC_THISTLE_CHARGING, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else if (ticksHeld == FULL_CHARGE_TICKS) {
            level.playSound(null, entity, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F);
        }
    }

    // Right click released: fire
    @Override
    public boolean releaseUsing(@NonNull ItemStack itemStack, @NonNull Level level, @NonNull LivingEntity entity, int remainingTime) {
        if (!(entity instanceof Player player)) return false;
        if (level.isClientSide()) return true;

        int ticksHeld = this.getUseDuration(itemStack, entity) - remainingTime;
        Shot shot = ticksHeld >= FULL_CHARGE_TICKS ? Shot.CHARGED : Shot.UNCHARGED;

        // Check if player has enough mana for this shot
        if (!ManaHelper.consumeMana(player, shot.manaCost)) {
            sendNotEnoughMana(level, player);
            return false;
        }

        // Spawn at head height in front of the player, or closer if a block is in the way
        Vec3 look = player.getLookAngle();
        Vec3 eyes = player.getEyePosition();
        HitResult wall = level.clip(new ClipContext(eyes, eyes.add(look.scale(SPAWN_DISTANCE)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 spawn = wall.getType() == HitResult.Type.MISS ? wall.getLocation() : eyes;

        // Speed is in blocks per tick. shoot() ignores the player's own movement, so the speed is always the same
        ThistleEntity thistle = new ThistleEntity(level, player, shot.damage, shot.lifetimeTicks, shot == Shot.CHARGED);
        thistle.setPos(spawn.x, spawn.y - thistle.getBbHeight() / 2, spawn.z);
        thistle.shoot(look.x, look.y, look.z, shot.blocksPerSecond / 20.0F, 0.0F);
        level.addFreshEntity(thistle);

        // Start the cooldown before taking durability, because breaking the item empties the stack
        player.getCooldowns().addCooldown(itemStack, COOLDOWN_TICKS);
        itemStack.hurtAndBreak(shot.durabilityUse, player, player.getUsedItemHand());
        level.playSound(null, player, SoundEvents.SHULKER_SHOOT, SoundSource.PLAYERS, 0.7F, 1.4F);
        return true;
    }

    private static void sendNotEnoughMana(Level level, Player player) {
        level.playSound(null, player, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.UI, 1.0f, 0.5f);
        player.sendOverlayMessage(NOT_ENOUGH_MANA_MESSAGE);
    }

    @Override
    public int getUseDuration(@NonNull ItemStack itemStack, @NonNull LivingEntity user) {
        return MAX_USE_TICKS;
    }

    @Override
    public @NonNull ItemUseAnimation getUseAnimation(@NonNull ItemStack itemStack) {
        return ItemUseAnimation.BOW;
    }
}
