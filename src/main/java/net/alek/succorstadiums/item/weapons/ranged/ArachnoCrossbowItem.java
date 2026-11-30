package net.alek.succorstadiums.item.weapons.ranged;

import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import org.jspecify.annotations.NonNull;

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

    // Delay vanilla's charge logic by the extra ticks so loading finishes 0.7s later
    @Override
    public void onUseTick(@NonNull Level level, @NonNull LivingEntity entity, @NonNull ItemStack itemStack, int ticksRemaining) {
        super.onUseTick(level, entity, itemStack, ticksRemaining + EXTRA_CHARGE_TICKS);
    }

    // Remove enchantment glint from item
    @Override
    public boolean isFoil(@NonNull ItemStack itemStack) {
        return false;
    }
}
