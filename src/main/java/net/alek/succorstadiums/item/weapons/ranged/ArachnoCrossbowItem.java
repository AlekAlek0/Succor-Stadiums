package net.alek.succorstadiums.item.weapons.ranged;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import org.jspecify.annotations.NonNull;

import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;
import java.util.Set;

import net.alek.succorstadiums.item.armor.ArachnoCarapaceArmorItem;
import net.alek.succorstadiums.effect.ModEffects;

// ArachnoCrossbowItem class
public class ArachnoCrossbowItem extends CrossbowItem {
    public ArachnoCrossbowItem(Properties properties) {
        super(properties.delayedComponent(DataComponents.ENCHANTMENTS, (context) -> {

            // Enchant item with piercing 1
            ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            mutable.set(context.getOrThrow(Enchantments.PIERCING), 1);
            return mutable.toImmutable();
        }));
    }

    // Extra charge time on top of vanilla's 1.25s (0.7s = 14 ticks)
    private static final int EXTRA_CHARGE_TICKS = 14;

    // Chance per reload for the full set bonus to double reload speed
    private static final float FAST_RELOAD_CHANCE = 0.125f;

    // Chance per arrow hit for the full set bonus to paralyze the target, and for how long
    private static final float PARALYSIS_CHANCE = 0.5f;
    private static final int PARALYSIS_TICKS = 20 * 4; // 4 seconds

    // Players whose current reload rolled the fast reload bonus (server side only)
    private static final Set<UUID> FAST_RELOAD_PLAYERS = ConcurrentHashMap.newKeySet();

    // Call once from the mod initializer to enable the paralysis set bonus.
    // Fabric runs this on the server each time a living entity survives being damaged
    public static void registerSetBonus() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((target, source, baseDamage, damageTaken, blocked) -> {
            // Shield blocked the arrow
            if (blocked) return;

            // Only arrows fired from this crossbow (an arrow remembers the weapon that shot it)
            if (!(source.getDirectEntity() instanceof AbstractArrow arrow)) return;
            ItemStack weapon = arrow.getWeaponItem();
            if (weapon == null || !(weapon.getItem() instanceof ArachnoCrossbowItem)) return;

            // Only if the shooter is wearing the full set when the arrow hits
            if (source.getEntity() instanceof Player shooter
                    && ArachnoCarapaceArmorItem.isWearingFullArachnoSet(shooter)
                    && shooter.getRandom().nextFloat() < PARALYSIS_CHANCE) {
                target.addEffect(new MobEffectInstance(ModEffects.PARALYSIS, PARALYSIS_TICKS, 0), shooter);
            }
        });
    }

    // Roll the bonus once when the player starts drawing the crossbow
    @Override
    public @NonNull InteractionResult use(@NonNull Level level, @NonNull Player player, @NonNull InteractionHand hand) {
        if (!level.isClientSide() && !isCharged(player.getItemInHand(hand))) {
            if (ArachnoCarapaceArmorItem.isWearingFullArachnoSet(player)
                    && player.getRandom().nextFloat() < FAST_RELOAD_CHANCE) {
                FAST_RELOAD_PLAYERS.add(player.getUUID());
            } else {
                FAST_RELOAD_PLAYERS.remove(player.getUUID());
            }
        }
        return super.use(level, player, hand);
    }

    // Delay vanilla's charge logic by the extra ticks, and double the charge rate if the bonus rolled
    @Override
    public void onUseTick(@NonNull Level level, @NonNull LivingEntity entity, @NonNull ItemStack itemStack, int ticksRemaining) {
        int adjusted = ticksRemaining + EXTRA_CHARGE_TICKS;

        if (entity instanceof ServerPlayer player && FAST_RELOAD_PLAYERS.contains(player.getUUID())) {
            // elapsed' = 2 * elapsed - extra  ->  total reload time is halved (extra delay included)
            int useDuration = this.getUseDuration(itemStack, entity);
            adjusted = 2 * ticksRemaining - useDuration + EXTRA_CHARGE_TICKS;
        }

        super.onUseTick(level, entity, itemStack, adjusted);
    }

    // Remove enchantment glint from item
    @Override
    public boolean isFoil(@NonNull ItemStack itemStack) {
        return false;
    }
}