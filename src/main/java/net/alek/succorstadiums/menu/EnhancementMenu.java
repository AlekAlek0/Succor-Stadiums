package net.alek.succorstadiums.menu;

import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Container;

import org.jspecify.annotations.NonNull;

import net.alek.succorstadiums.block.ModBlocks;

// EnhancementMenu class
public class EnhancementMenu extends AbstractContainerMenu {

    private static final Identifier MATERIAL_SLOT_ICON =
            Identifier.fromNamespaceAndPath("succorstadiums", "slot/enhancement_material");

    private final ContainerLevelAccess access;
    private final Container inputs = new SimpleContainer(2) {
        @Override
        public void setChanged() {
            super.setChanged();
            EnhancementMenu.this.slotsChanged(this);
        }
    };

    // Client constructor (the MenuType uses this one)
    public EnhancementMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public EnhancementMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(ModMenus.ENHANCEMENT, containerId);
        this.access = access;

        this.addSlot(new Slot(inputs, 0, 8, 48));
        this.addSlot(new Slot(inputs, 1, 44, 48) {

            @Override
            public Identifier getNoItemIcon() {
                return MATERIAL_SLOT_ICON;
            }
        });

        Container result = new SimpleContainer(1);
        this.addSlot(new Slot(result, 0, 98, 48) {
            @Override
            public boolean mayPlace(@NonNull ItemStack stack) {
                return false;
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        }
    }

    @Override
    public boolean stillValid(@NonNull Player player) {
        return stillValid(access, player, ModBlocks.ENHANCEMENT_ANVIL);
    }

    @Override
    public void removed(@NonNull Player player) {
        super.removed(player);
        access.execute((level, pos) -> clearContainer(player, inputs));
    }

    @Override
    public @NonNull ItemStack quickMoveStack(@NonNull Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            copy = stack.copy();
            if (index < 3) {
                if (!this.moveItemStackTo(stack, 3, 39, true)) return ItemStack.EMPTY;
            } else if (!this.moveItemStackTo(stack, 0, 2, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        }
        return copy;
    }
}
