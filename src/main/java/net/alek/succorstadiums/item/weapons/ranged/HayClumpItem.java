package net.alek.succorstadiums.item.weapons.ranged;

import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;

import org.jspecify.annotations.NonNull;

import net.alek.succorstadiums.entity.projectile.HayClumpEntity;

// HayClumpItem class
public class HayClumpItem extends Item implements ProjectileItem {
    public HayClumpItem(Properties properties) {
        super(properties);
    }

    @Override
    public @NonNull InteractionResult use(final Level level, final Player player, final @NonNull InteractionHand hand) {
        ItemStack itemStack = player.getItemInHand(hand);

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL,
                0.5F, 0.65F
        );

        if (level instanceof ServerLevel serverLevel) {
            Projectile.spawnProjectileFromRotation(HayClumpEntity::new, serverLevel, itemStack, player, 0.0F, 1.5F, 1.0F);
        }

        itemStack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public @NonNull Projectile asProjectile(@NonNull Level level, Position position, @NonNull ItemStack itemStack, @NonNull Direction direction) {
        return new HayClumpEntity(level, position.x(), position.y(), position.z(), itemStack);
    }
}
