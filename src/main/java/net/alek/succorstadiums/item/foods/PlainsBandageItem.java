package net.alek.succorstadiums.item.foods;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;

import org.jspecify.annotations.NonNull;

// PlainsBandageItem class
public class PlainsBandageItem extends Item {
    public PlainsBandageItem(Properties properties) {
        super(properties);
    }


    private static final Component HEALTH_FULL_MESSAGE =
            Component.translatable("message.succorstadiums.health_full");

    // Override the use method in Item
    @Override
    public @NonNull InteractionResult use(@NonNull Level level, Player player, @NonNull InteractionHand hand) {

        // Don't allow eating if health is full
        if (player.getHealth() >= player.getMaxHealth()) {
            level.playSound(null, player, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.UI, 1.0f, 1.0f);
            player.sendOverlayMessage(HEALTH_FULL_MESSAGE);
            return InteractionResult.FAIL;
        }
        return super.use(level, player, hand);
    }
}
