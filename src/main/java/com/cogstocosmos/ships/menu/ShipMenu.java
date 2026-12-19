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

/** Cargo (3x9) plus a fuel input slot (filled container in) and output slot (empty container out). */
public class ShipMenu extends AbstractContainerMenu {
    public static final int FUEL_SLOT_X = 8;
    public static final int FUEL_SLOT_Y = 20;
    public static final int CARGO_Y = 46;
    public static final int PLAYER_INV_Y = 116;

    private static final int FUEL_SLOTS = 2;
    private static final int CARGO_END = FUEL_SLOTS + ShipEntity.CARGO_SIZE;
    private static final int INV_END = CARGO_END + 36;
    private static final int CARD_END = INV_END + ShipEntity.CARD_SLOTS;
    public static final int CARD_SLOT_X = 116;

    @Nullable
    private final ShipEntity ship;

    public ShipMenu(int id, Inventory inventory, @Nullable ShipEntity ship) {
        super(ModRegistries.SHIP_MENU.get(), id);
        this.ship = ship;
        Container fuel = ship != null ? ship.fuelSlots() : new SimpleContainer(2);
        Container cargo = ship != null ? ship.cargo() : new SimpleContainer(ShipEntity.CARGO_SIZE);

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
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(cargo, col + row * 9, 8 + col * 18, CARGO_Y + row * 18));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, PLAYER_INV_Y + 58));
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
                inventory.player.level().getEntity(entityId) instanceof ShipEntity ship ? ship : null);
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
        if (index < CARGO_END || index >= INV_END) {
            if (!moveItemStackTo(stack, CARGO_END, INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            boolean moved = slots.get(INV_END).mayPlace(stack) && moveItemStackTo(stack, INV_END, CARD_END, false);
            moved = moved || slots.get(ShipEntity.FUEL_IN).mayPlace(stack) && isFuelContainer(stack)
                    && moveItemStackTo(stack, ShipEntity.FUEL_IN, ShipEntity.FUEL_IN + 1, false);
            if (!moved && !moveItemStackTo(stack, FUEL_SLOTS, CARGO_END, false)) {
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
