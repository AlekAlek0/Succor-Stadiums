package net.alek.succorstadiums.client.toast;

import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.world.item.Item;
import net.minecraft.core.Holder;

import org.jspecify.annotations.NonNull;

import java.util.Optional;

// Top-right popup that shows an item the player got from an arena reward.
// It is drawn like the vanilla advancement toast, and the UI_TOAST_IN ping plays when it appears.
public class RewardToast implements Toast {

    // Same background sprite the advancement toast uses
    private static final Identifier BACKGROUND_SPRITE = Identifier.withDefaultNamespace("toast/advancement");
    // Same time the advancement toast stays on screen
    private static final long DISPLAY_TIME = 5000L;
    // Text is wrapped to this width so it stays inside the toast next to the item icon
    private static final int TEXT_WIDTH = 125;

    // The item and count this toast shows
    private final ItemStack stack;
    // Starts hidden; the first update() call from ToastManager decides whether it shows
    private Toast.Visibility wantedVisibility = Toast.Visibility.HIDE;

    public RewardToast(ItemStack stack) {
        this.stack = stack;
    }

    // Called from the client when a RewardReceivedPayload arrives. Unknown item IDs are skipped.
    public static void show(Identifier itemId, int count) {
        Optional<Item> item = BuiltInRegistries.ITEM.getOptional(itemId);
        if (item.isEmpty()) return;
        Minecraft.getInstance().gui.toastManager().addToast(new RewardToast(new ItemStack(item.get(), count)));
    }

    // ToastManager reads this every frame to decide whether to keep drawing the toast or remove it
    @Override
    public Toast.@NonNull Visibility getWantedVisibility() {
        return wantedVisibility;
    }

    // Hides the toast once it has been fully visible for DISPLAY_TIME, scaled by the game's notification time setting
    @Override
    public void update(ToastManager manager, long fullyVisibleForMs) {
        double displayTime = DISPLAY_TIME * manager.getNotificationDisplayTimeMultiplier();
        wantedVisibility = fullyVisibleForMs >= displayTime ? Toast.Visibility.HIDE : Toast.Visibility.SHOW;
    }

    // ToastManager plays this ping once, when the toast first appears
    @Override
    public @NonNull Holder<SoundEvent> getSoundEvent() {
        return SoundEvents.UI_TOAST_IN;
    }

    // Drawn every frame: background, item icon, then the title and item name
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, @NonNull Font font, long fullyVisibleForMs) {
        graphics.blitSprite(GuiPipeline.TEXTURED, BACKGROUND_SPRITE, 0, 0, width(), height());

        // Item icon on the left, like the advancement toast
        graphics.fakeItem(stack, 8, 8);

        graphics.text(font, Component.literal("Arena Reward"), 30, 7, 0xFFFFFF00, false);

        // Adds " x3" after the name when more than one was given
        Component name = stack.getCount() > 1
                ? stack.getHoverName().copy().append(" x" + stack.getCount())
                : stack.getHoverName();
        // Only the first line is shown, so a very long name is cut off instead of overlapping the toast
        graphics.text(font, font.split(name, TEXT_WIDTH).getFirst(), 30, 18, 0xFFFFFFFF, false);
    }
}
