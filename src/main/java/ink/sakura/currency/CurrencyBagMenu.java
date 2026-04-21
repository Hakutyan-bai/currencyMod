package ink.sakura.currency;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

public class CurrencyBagMenu extends AbstractContainerMenu {
    public static final int BAG_SLOT_COUNT = 9;
    private static final int PLAYER_INVENTORY_START = BAG_SLOT_COUNT;
    private static final int HOTBAR_START = PLAYER_INVENTORY_START + 27;
    private static final int HOTBAR_END = HOTBAR_START + 9;

    private final Player player;
    private final InteractionHand hand;
    private final Container container;
    private final int lockedHotbarSlot;

    public CurrencyBagMenu(int containerId, Inventory inventory, InteractionHand hand) {
        super(Currency.CURRENCY_BAG_MENU.get(), containerId);
        this.player = inventory.player;
        this.hand = hand;
        this.lockedHotbarSlot = hand == InteractionHand.MAIN_HAND ? inventory.selected : -1;
        this.container = createContainer(getBagStack());

        addBagSlots();
        addPlayerInventory(inventory);
    }

    private void addBagSlots() {
        for (int slot = 0; slot < BAG_SLOT_COUNT; slot++) {
            this.addSlot(new Slot(this.container, slot, 8 + slot * 18, 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return Currency.isCurrency(stack.getItem());
                }
            });
        }
    }

    private void addPlayerInventory(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                int slot = column + row * 9 + 9;
                this.addSlot(new Slot(inventory, slot, 8 + column * 18, 50 + row * 18));
            }
        }

        for (int column = 0; column < 9; column++) {
            int slot = column;
            this.addSlot(slot == this.lockedHotbarSlot
                    ? new LockedSlot(inventory, slot, 8 + column * 18, 108)
                    : new Slot(inventory, slot, 8 + column * 18, 108));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        ItemStack bagStack = player.getItemInHand(this.hand);
        return !bagStack.isEmpty() && bagStack.is(Currency.CURRENCY_BAG.get());
    }

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (container == this.container) {
            saveToBag();
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index < BAG_SLOT_COUNT) {
            if (!this.moveItemStackTo(stack, PLAYER_INVENTORY_START, HOTBAR_END, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!Currency.isCurrency(stack.getItem()) || !this.moveItemStackTo(stack, 0, BAG_SLOT_COUNT, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        return copy;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        saveToBag();
    }

    private ItemStack getBagStack() {
        return this.player.getItemInHand(this.hand);
    }

    private Container createContainer(ItemStack bagStack) {
        SimpleContainer simpleContainer = new SimpleContainer(BAG_SLOT_COUNT);
        ItemContainerContents contents = bagStack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        NonNullList<ItemStack> items = NonNullList.withSize(BAG_SLOT_COUNT, ItemStack.EMPTY);
        contents.copyInto(items);

        for (int slot = 0; slot < BAG_SLOT_COUNT; slot++) {
            ItemStack stack = items.get(slot);
            if (!stack.isEmpty() && Currency.isCurrency(stack.getItem())) {
                simpleContainer.setItem(slot, stack.copy());
            }
        }

        return simpleContainer;
    }

    private void saveToBag() {
        if (this.player.level().isClientSide) {
            return;
        }

        ItemStack bagStack = getBagStack();
        if (!bagStack.is(Currency.CURRENCY_BAG.get())) {
            return;
        }

        bagStack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(((SimpleContainer) this.container).getItems()));
    }

    private static class LockedSlot extends Slot {
        private LockedSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }
}
