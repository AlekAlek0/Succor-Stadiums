package net.alek.succorstadiums.entity.projectile;

import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.NonNull;

import java.util.Comparator;

import net.alek.succorstadiums.entity.ModEntityTypes;
import net.alek.succorstadiums.sound.ModSounds;
import net.alek.succorstadiums.item.ModItems;

// ThistleEntity class: the slow projectile fired by the Magic Thistle
public class ThistleEntity extends Projectile {

    // How far around the thistle to look for other projectiles. Fast arrows move about 3 blocks per tick
    private static final double PROJECTILE_SEARCH_RANGE = 6.0;

    private float damage;
    private int ticksLeft;
    private boolean charged;

    public ThistleEntity(EntityType<? extends ThistleEntity> type, Level level) {
        super(type, level);
    }

    public ThistleEntity(Level level, LivingEntity owner, float damage, int lifetimeTicks, boolean charged) {
        this(ModEntityTypes.THISTLE, level);
        this.setOwner(owner);
        this.damage = damage;
        this.ticksLeft = lifetimeTicks;
        this.charged = charged;
    }

    // Nothing extra needs to be sent to the client
    @Override
    protected void defineSynchedData(SynchedEntityData.@NonNull Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();

        // No gravity or drag is ever applied, so the thistle flies in a straight line at a steady speed.
        // The client only moves it, and the server decides what it hits
        Vec3 movement = this.getDeltaMovement();
        if (!(this.level() instanceof ServerLevel level)) {
            this.setPos(this.position().add(movement));
            return;
        }

        // Ran out of time without hitting anything
        if (this.ticksLeft-- <= 0) {
            this.destroy(level, SoundEvents.SWEET_BERRY_BUSH.breakSound().orElseThrow().value());
            return;
        }

        // Stop at the first block in the way
        Vec3 center = this.getBoundingBox().getCenter();
        BlockHitResult blockHit = level.clip(new ClipContext(center, center.add(movement),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        boolean hitBlock = blockHit.getType() != HitResult.Type.MISS;
        Vec3 step = hitBlock ? blockHit.getLocation().subtract(center) : movement;

        // The space the thistle passes through this tick
        AABB path = this.getBoundingBox().expandTowards(step);
        this.setPos(this.position().add(step));

        if (this.collideWithProjectile(level, path)) return;

        // The thistle is slow enough for mobs to walk into it, so check for overlap instead of
        // vanilla's thin line check, which misses mobs that already surround the projectile
        Entity target = level.getEntities(this, path, this::canHitEntity).stream()
                .min(Comparator.comparingDouble(entity -> entity.getBoundingBox().distanceToSqr(center)))
                .orElse(null);

        if (target != null) {
            this.hitTargetOrDeflectSelf(new EntityHitResult(target));
        } else if (hitBlock) {
            this.hitTargetOrDeflectSelf(blockHit);
        }
    }

    // Destroys the thistle and the first projectile in flight that touched it. Vanilla projectiles ignore each other
    private boolean collideWithProjectile(ServerLevel level, AABB path) {
        for (Projectile other : level.getEntitiesOfClass(Projectile.class, path.inflate(PROJECTILE_SEARCH_RANGE),
                projectile -> projectile != this && projectile.isAlive())) {

            // Arrows stuck in a block have no movement
            if (other.getDeltaMovement().lengthSqr() < 1.0E-6) continue;

            // Check the whole line the other projectile just travelled, so a fast one can't skip past
            AABB otherBox = other.getBoundingBox();
            Vec3 end = otherBox.getCenter();
            Vec3 start = end.add(other.oldPosition().subtract(other.position()));
            AABB hitArea = path.inflate(otherBox.getXsize() / 2, otherBox.getYsize() / 2, otherBox.getZsize() / 2);

            if (hitArea.contains(start) || hitArea.contains(end) || hitArea.clip(start, end).isPresent()) {
                other.discard();
                this.destroy(level, this.getHitSound());
                return true;
            }
        }
        return false;
    }

    // Never hit the shooter, because a player can walk faster than an uncharged thistle flies
    @Override
    protected boolean canHitEntity(@NonNull Entity entity) {
        return super.canHitEntity(entity) && !entity.noPhysics && !this.ownedBy(entity);
    }

    @Override
    protected void onHitEntity(@NonNull EntityHitResult hitResult) {
        super.onHitEntity(hitResult);
        if (this.level() instanceof ServerLevel level) {
            hitResult.getEntity().hurtServer(level, this.damageSources().thrown(this, this.getOwner()), this.damage);
        }
    }

    @Override
    protected void onHit(@NonNull HitResult hitResult) {
        super.onHit(hitResult);
        if (this.level() instanceof ServerLevel level) {
            this.destroy(level, this.getHitSound());
        }
    }

    private SoundEvent getHitSound() {
        return this.charged ? ModSounds.THISTLE_PROJECTILE_CHARGED_HIT : ModSounds.THISTLE_PROJECTILE_UNCHARGED_HIT;
    }

    // Break apart with a few Magic Thistle bits and a sound
    private void destroy(ServerLevel level, SoundEvent sound) {
        ItemParticleOption particle = new ItemParticleOption(ParticleTypes.ITEM,
                ItemStackTemplate.fromNonEmptyStack(new ItemStack(ModItems.MAGIC_THISTLE)));
        level.sendParticles(particle, this.getX(), this.getY(), this.getZ(), 8, 0.1, 0.1, 0.1, 0.05);
        this.playSound(sound, 1.0F, 1.0F);
        this.discard();
    }

    // Save the shot's details, so a thistle keeps working if the world is closed mid flight
    @Override
    protected void addAdditionalSaveData(@NonNull ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putFloat("Damage", this.damage);
        output.putInt("TicksLeft", this.ticksLeft);
        output.putBoolean("Charged", this.charged);
    }

    @Override
    protected void readAdditionalSaveData(@NonNull ValueInput input) {
        super.readAdditionalSaveData(input);
        this.damage = input.getFloatOr("Damage", 0.0F);
        this.ticksLeft = input.getIntOr("TicksLeft", 0);
        this.charged = input.getBooleanOr("Charged", false);
    }
}
