package net.luderspieler.dnd.knockout;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Inventory of an unconscious player shown in a vanilla 9x5 chest window. */
public class LootMenu extends AbstractContainerMenu {

    private static final int TARGET_SLOTS = 45;
    private static final int STORAGE_SLOTS = 36;
    private static final double RANGE_SQR = 16.0;

    private final ServerPlayer target;

    private LootMenu(int id, Inventory looter, ServerPlayer target) {
        super(MenuType.GENERIC_9x5, id);
        this.target = target;

        Inventory inv = target.getInventory();
        Container unused = new SimpleContainer(TARGET_SLOTS);
        for (int i = 0; i < TARGET_SLOTS; i++) {
            int x = 8 + (i % 9) * 18;
            int y = 18 + (i / 9) * 18;
            if (i < 27) addSlot(new Slot(inv, i + 9, x, y));
            else if (i < STORAGE_SLOTS) addSlot(new Slot(inv, i - 27, x, y));
            else if (i < 40) addSlot(takeOnly(inv, 39 - (i - STORAGE_SLOTS), x, y));
            else if (i == 40) addSlot(new Slot(inv, 40, x, y));
            else addSlot(takeOnly(unused, i, x, y));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(looter, col + row * 9 + 9, 8 + col * 18, 121 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(looter, col, 8 + col * 18, 179));
        }
    }

    private static Slot takeOnly(Container container, int index, int x, int y) {
        return new Slot(container, index, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        };
    }

    public static void open(ServerPlayer looter, ServerPlayer target) {
        looter.openMenu(new SimpleMenuProvider(
                (id, inventory, player) -> new LootMenu(id, inventory, target),
                Component.literal(target.getName().getString() + " (unconscious)")));
    }

    @Override
    public boolean stillValid(Player player) {
        return target.isAlive() && !target.hasDisconnected() && KnockoutManager.isKnocked(target)
                && !KnockoutManager.isKnocked(player) && player.distanceToSqr(target) <= RANGE_SQR;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < TARGET_SLOTS) {
            if (!moveItemStackTo(stack, TARGET_SLOTS, this.slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, 0, STORAGE_SLOTS, false)) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }
}