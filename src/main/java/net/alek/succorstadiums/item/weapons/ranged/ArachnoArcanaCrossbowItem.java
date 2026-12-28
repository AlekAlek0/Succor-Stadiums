package net.alek.succorstadiums.item.weapons.ranged;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.NonNull;

import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.UUID;
import java.util.Map;

import net.alek.succorstadiums.item.weapons.magic.MagicIndicator;
import net.alek.succorstadiums.effect.ModEffects;
import net.alek.succorstadiums.mana.ManaHelper;

// ArachnoArcanaCrossbowItem class
public class ArachnoArcanaCrossbowItem extends CrossbowItem implements MagicIndicator {
    public ArachnoArcanaCrossbowItem(Properties properties) {
        super(properties.delayedComponent(DataComponents.ENCHANTMENTS, (context) -> {

            // Enchant item with piercing 2
            ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            mutable.set(context.getOrThrow(Enchantments.PIERCING), 2);
            return mutable.toImmutable();
        }));
    }

    // Extra charge time on top of vanilla's 1.25s (0.7s = 14 ticks)
    private static final int EXTRA_CHARGE_TICKS = 14;

    // Instant reload costs
    private static final int INSTANT_RELOAD_MANA_COST = 6; // 3 Stars
    private static final int INSTANT_RELOAD_COOLDOWN_TICKS = 20 * 20; // 20 seconds
    private static final int MANA_SICKNESS_TICKS = 20 * 10; // 10 seconds

    // Game time each player can next instant reload (server side only).
    // Kept separate from vanilla's item cooldown, because that would also stop the player firing the crossbow
    private static final Map<UUID, Long> INSTANT_RELOAD_READY_AT = new ConcurrentHashMap<>();

    private static final Component NOT_ENOUGH_MANA_MESSAGE =
            Component.translatable("message.succorstadiums.not_enough_mana");

    private static final Component RELOAD_ON_COOLDOWN_MESSAGE =
            Component.translatable("message.succorstadiums.instant_reload_on_cooldown");

    // Arrow damage at full speed (11-15 damage = 5.5-7.5 hearts), rolled once per arrow when fired
    private static final int MIN_ARROW_DAMAGE = 11;
    private static final int MAX_ARROW_DAMAGE = 15;

    // Vanilla's crossbow arrow speed: arrow damage on hit is speed x base damage, rounded up
    private static final float ARROW_POWER = 3.15F;

    // Delay vanilla's charge logic by the extra ticks
    @Override
    public void onUseTick(@NonNull Level level, @NonNull LivingEntity entity, @NonNull ItemStack itemStack, int ticksRemaining) {
        super.onUseTick(level, entity, itemStack, ticksRemaining + EXTRA_CHARGE_TICKS);
    }

    // Set the damage of each arrow (normal or Bale Arrow) this crossbow fires. Fireworks are left as vanilla
    @Override
    protected @NonNull Projectile createProjectile(@NonNull Level level, @NonNull LivingEntity shooter, @NonNull ItemStack heldItem,
                                                   @NonNull ItemStack projectile, boolean isCrit) {
        Projectile projectileEntity = super.createProjectile(level, shooter, heldItem, projectile, isCrit);

        if (projectileEntity instanceof AbstractArrow arrow) {
            int damage = MIN_ARROW_DAMAGE + shooter.getRandom().nextInt(MAX_ARROW_DAMAGE - MIN_ARROW_DAMAGE + 1);

            // Turn off vanilla's random crit bonus so the damage stays inside 11-15
            arrow.setCritArrow(false);

            // Pick the base damage that gives exactly this damage at full speed (0.01 under, so rounding up doesn't add 1)
            arrow.setBaseDamage((damage - 0.01) / ARROW_POWER);
        }
        return projectileEntity;
    }

    // Called on the server when the player left clicks while drawing this crossbow
    public static void tryInstantReload(ServerPlayer player) {
        ItemStack crossbow = player.getUseItem();
        Level level = player.level();

        // Only while drawing this crossbow, and only if it isn't loaded already
        if (!player.isUsingItem() || !(crossbow.getItem() instanceof ArachnoArcanaCrossbowItem)) return;
        if (isCharged(crossbow)) return;

        // Still on cooldown from the last instant reload, so warn the player. The normal draw carries on
        long now = level.getGameTime();
        if (now < INSTANT_RELOAD_READY_AT.getOrDefault(player.getUUID(), 0L)) {
            level.playSound(null, player, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.UI, 1.0f, 1.0f);
            player.sendOverlayMessage(RELOAD_ON_COOLDOWN_MESSAGE);
            return;
        }

        // No arrows or fireworks to load, so don't take any mana
        ItemStack ammo = player.getProjectile(crossbow);
        if (ammo.isEmpty()) return;

        // Check if player has enough mana to instant reload
        if (!ManaHelper.consumeMana(player, INSTANT_RELOAD_MANA_COST)) {
            level.playSound(null, player, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.UI, 1.0f, 0.5f);
            player.sendOverlayMessage(NOT_ENOUGH_MANA_MESSAGE);
            return;
        }

        // Load the crossbow the same way vanilla does when the draw finishes
        List<ItemStack> drawn = draw(crossbow, ammo, player);
        if (drawn.isEmpty()) return;
        crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(drawn));

        // Start the cooldown, give mana sickness and play the vanilla "loaded" click
        INSTANT_RELOAD_READY_AT.put(player.getUUID(), now + INSTANT_RELOAD_COOLDOWN_TICKS);
        player.addEffect(new MobEffectInstance(ModEffects.MANA_SICKNESS, MANA_SICKNESS_TICKS, 0));
        level.playSound(null, player, SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 1.0f, 1.0f);
    }
}
