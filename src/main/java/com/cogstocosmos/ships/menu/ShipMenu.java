package com.cogstocosmos.ships.menu;

import com.cogstocosmos.ships.entity.ShipEntity;
import com.cogstocosmos.ships.item.CoordinateCardItem;
import com.cogstocosmos.ships.registry.ModRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.jetbrains.annotations.Nullable;

/** Model-specific cargo plus a fuel input slot (filled container in) and output slot (empty container out). */
public class ShipMenu extends AbstractContainerMenu {
    public static final int FUEL_SLOT_X = 8;
    public static final int FUEL_SLOT_Y = 20;
    public static final int CARGO_Y = 46;
    public final int playerInventoryY;

    private static final int FUEL_SLOTS = 2;
    private final int storageEnd;
    private final int cargoEnd;
    private final int inventoryEnd;
    private final int cardEnd;
    public static final int CARD_SLOT_X = 116;

    @Nullable
    private final ShipEntity ship;

    public ShipMenu(int id, Inventory inventory, @Nullable ShipEntity ship, int size, int capacity) {
        super(ModRegistries.SHIP_MENU.get(), id);
        this.ship = ship;
        storageEnd = FUEL_SLOTS + capacity;
        cargoEnd = FUEL_SLOTS + size;
        inventoryEnd = cargoEnd + 36;
        cardEnd = inventoryEnd + ShipEntity.CARD_SLOTS;
        playerInventoryY = CARGO_Y + size / 9 * 18 + 16;
        Container fuel = ship != null ? ship.fuelSlots() : new SimpleContainer(2);
        Container cargo = ship != null && !inventory.player.level().isClientSide
                ? ship.cargo() : new SimpleContainer(size);

        addSlot(new Slot(fuel, ShipEntity.FUEL_IN, FUEL_SLOT_X, FUEL_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getCapability(Capabilities.FluidHandler.ITEM) != null;
            }
        });
        addSlot(new Slot(fuel, ShipEntity.FUEL_OUT, FUEL_SLOT_X + 36, FUEL_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        for (int i = 0; i < size; i++) {
            int x = 8 + i % 9 * 18;
            int y = CARGO_Y + i / 9 * 18;
            if (i < capacity) {
                addSlot(new Slot(cargo, i, x, y));
            } else {
                addSlot(new Slot(cargo, i, x, y) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, playerInventoryY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, playerInventoryY + 58));
        }
        // Coordinate cards, next to the fuel bar: only there while the navigation system is installed
        Container cards = ship != null ? ship.cards() : new SimpleContainer(ShipEntity.CARD_SLOTS);
        for (int i = 0; i < ShipEntity.CARD_SLOTS; i++) {
            addSlot(new Slot(cards, i, CARD_SLOT_X + i * 18, FUEL_SLOT_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return isActive() && stack.getItem() instanceof CoordinateCardItem;
                }

                @Override
                public boolean isActive() {
                    return ShipMenu.this.ship != null && ShipMenu.this.ship.hasNavigation();
                }
            });
        }
    }

    public static ShipMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        int entityId = buf.readVarInt();
        return new ShipMenu(id, inventory,
                inventory.player.level().getEntity(entityId) instanceof ShipEntity ship ? ship : null,
                buf.readVarInt(), buf.readVarInt());
    }

    @Nullable
    public ShipEntity ship() {
        return ship;
    }

    public static final int BUTTON_PICK_UP = 0;

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_PICK_UP && ship != null && stillValid(player)) {
            return ship.pickUp(player);
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        return ship != null && ship.isAlive()
                && (player.getVehicle() == ship || player.distanceToSqr(ship) < 64.0);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < cargoEnd || index >= inventoryEnd) {
            if (!moveItemStackTo(stack, cargoEnd, inventoryEnd, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            boolean moved = slots.get(inventoryEnd).mayPlace(stack) && moveItemStackTo(stack, inventoryEnd, cardEnd, false);
            moved = moved || slots.get(ShipEntity.FUEL_IN).mayPlace(stack) && isFuelContainer(stack)
                    && moveItemStackTo(stack, ShipEntity.FUEL_IN, ShipEntity.FUEL_IN + 1, false);
            if (!moved && !moveItemStackTo(stack, FUEL_SLOTS, storageEnd, false)) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    private static boolean isFuelContainer(ItemStack stack) {
        var handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
        return handler != null && handler.getTanks() > 0 && ShipEntity.isFuel(handler.getFluidInTank(0));
    }
}
