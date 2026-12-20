package net.alek.succorstadiums.item.weapons.ranged;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;

// CreepbowItem class
public class CreepbowItem extends BowItem implements ModdedBow {
    public CreepbowItem(Properties properties) {
        super(properties);
    }

    // Vanilla velocity is 3.0F
    public static final float VELOCITY_MULTIPLIER = 2.60F;

    private static final int FULL_CHARGE_TICKS = 20;
    private static final int HOLD_AFTER_FULL_CHARGE_TICKS = 30;
    private static final int TRIGGER_TICK = FULL_CHARGE_TICKS + HOLD_AFTER_FULL_CHARGE_TICKS;

    private static final double BLAST_RADIUS = 3.5;
    private static final float MOB_DAMAGE = 3.0F;
    private static final double KNOCKBACK_STRENGTH = 1.5;

    private static final double DETONATION_ARROW_DAMAGE = 16.0;

    // Arrows fired by the explosive shot
    private static final int DETONATION_ARROW_COUNT = 2;

    // Durability lost per shot (vanilla bows lose 1)
    private static final int DURABILITY_USE = 2;

    private boolean firingDetonationArrow = false;

    // Vanilla calls this once per shot to decide how much durability to take
    @Override
    protected int getDurabilityUse(@NonNull ItemStack stack) {
        return DURABILITY_USE;
    }

    @Override
    protected @NonNull Projectile createProjectile(@NonNull Level level, @NonNull LivingEntity shooter, @NonNull ItemStack weapon, @NonNull ItemStack ammo, boolean isCrit) {
        Projectile projectile = super.createProjectile(level, shooter, weapon, ammo, isCrit);
        if (firingDetonationArrow && projectile instanceof AbstractArrow arrow) {
            arrow.setBaseDamage(DETONATION_ARROW_DAMAGE);
        }
        return projectile;
    }

    @Override
    public boolean releaseUsing(final @NonNull ItemStack itemStack, final @NonNull Level level, final @NonNull LivingEntity entity, final int remainingTime) {

        // Return false if instance is not a player
        if (!(entity instanceof Player player)) {
            return false;
        }

        // Get player ammo and if projectile is empty return false
        ItemStack projectile = player.getProjectile(itemStack);
        if (projectile.isEmpty()) {
            return false;
        }

        // Get how long the bow was drawn for and convert that to draw power
        int timeHeld = this.getUseDuration(itemStack, entity) - remainingTime;
        float pow = getPowerForTime(timeHeld);

        // Check power for a minimum power before firing
        if (pow < 0.1F) {
            return false;
        }

        // Resolve which projectile actually gets fired
        List<ItemStack> firedProjectiles = new ArrayList<>(draw(itemStack, projectile, player));

        // The explosive shot fires extra arrows, each taken from the player's ammo
        if (firingDetonationArrow) {
            for (int i = 1; i < DETONATION_ARROW_COUNT; i++) {
                ItemStack extraAmmo = player.getProjectile(itemStack);
                if (extraAmmo.isEmpty()) {
                    break;
                }
                firedProjectiles.addAll(draw(itemStack, extraAmmo, player));
            }
        }

        // Check if level is instanceof server level and fire the projectile if it is not empty
        if (level instanceof ServerLevel serverLevel && !firedProjectiles.isEmpty()) {
            this.shoot(serverLevel, player, player.getUsedItemHand(), itemStack, firedProjectiles, pow * VELOCITY_MULTIPLIER, 1.0F, pow == 1.0F, null);
        }

        // Play sound effect and return true
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0F, 1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + pow * 0.5F);
        return true;
    }

    @Override
    public void onUseTick(@NonNull Level level, @NonNull LivingEntity livingEntity, @NonNull ItemStack stack, int remainingUseDuration) {
        super.onUseTick(level, livingEntity, stack, remainingUseDuration);

        if (!(livingEntity instanceof Player)) {
            return;
        }

        int useDuration = getUseDuration(stack, livingEntity);
        int ticksInUse = useDuration - remainingUseDuration;

        // Start the sound the first tick the bow is pulled back and if level is not client side
        if (ticksInUse == 1 && !level.isClientSide()) {
            level.playSound(null, livingEntity.getX(), livingEntity.getY(), livingEntity.getZ(), SoundEvents.CREEPER_PRIMED, SoundSource.PLAYERS, 1.0F, 1.0F);
        }

        if (ticksInUse == TRIGGER_TICK) {
            if (!level.isClientSide()) {
                firingDetonationArrow = true;
                try {
                    this.releaseUsing(stack, level, livingEntity, 0);
                } finally {
                    firingDetonationArrow = false;
                }
            }
            detonate(level, livingEntity);
        }
    }

    private void detonate(Level level, LivingEntity livingEntity) {
        if (level.isClientSide()) {
            return;
        }

        Vec3 center = livingEntity.position().add(0, 1.0, 0);

        if (level instanceof ServerLevel serverLevel) {
            for (int explosion_count = 0; explosion_count < 3; explosion_count++) {
                serverLevel.sendParticles(ParticleTypes.EXPLOSION,
                        center.x, center.y, center.z, 1, 0.0, 0.0, 0.0, 0.0
                );
            }
            applyMobOnlyExplosion(serverLevel, livingEntity, center);
        }

        level.playSound(
                null,
                livingEntity.getX(), livingEntity.getY(), livingEntity.getZ(),
                SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS,
                1.0F, 1.0F
        );

        livingEntity.stopUsingItem();
    }

    private void applyMobOnlyExplosion(ServerLevel level, LivingEntity source, Vec3 center) {
        AABB affectedArea = new AABB(
                center.x - BLAST_RADIUS, center.y - BLAST_RADIUS, center.z - BLAST_RADIUS,
                center.x + BLAST_RADIUS, center.y + BLAST_RADIUS, center.z + BLAST_RADIUS
        );

        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, affectedArea, Mob::isAlive);
        DamageSource damageSource = level.damageSources().explosion(null, source);
        double radiusSqr = BLAST_RADIUS * BLAST_RADIUS;

        for (Mob mob : mobs) {
            Vec3 mobCenter = mob.position().add(0, mob.getBbHeight() / 2.0, 0);
            if (mobCenter.distanceToSqr(center) > radiusSqr) {
                continue;
            }

            if (mob.hurtServer(level, damageSource, MOB_DAMAGE)) {
                mob.knockback(KNOCKBACK_STRENGTH, center.x - mob.getX(), center.z - mob.getZ(), damageSource, MOB_DAMAGE);
            }
        }
    }

    // Return the custom velocity multiplier for ModdedBow interface for mobs
    @Override
    public float getVelocityMultiplier() {
        return VELOCITY_MULTIPLIER;
    }
}