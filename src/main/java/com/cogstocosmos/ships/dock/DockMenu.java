package com.cogstocosmos.ships.dock;

import com.cogstocosmos.ships.entity.ShipEntity;
import com.cogstocosmos.ships.item.UpgradeItem;
import com.cogstocosmos.ships.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The dock's GUI: the upgrade slots of the ship standing on the pad, and the public/private switch. Putting an
 * upgrade in a slot installs it, taking it out removes it. Without a ship the slots accept nothing.
 */
public class DockMenu extends AbstractContainerMenu {
    public static final int PLAYER_INV_Y = 150;
    private static final int INVENTORY_X = DockLayout.CENTER_X - 80;
    public static final int DATA_COUNT = 2;
    /** {@link #clickMenuButton} id: switch between public and private (owner only). */
    public static final int BUTTON_TOGGLE_PUBLIC = 0;
    private static final int UPGRADES = ShipEntity.UPGRADE_SLOTS;

    private final BlockPos pos;
    @Nullable
    private final ShipEntity ship;
    private final ContainerData data;

    public DockMenu(int id, Inventory inventory, BlockPos pos, @Nullable ShipEntity ship, ContainerData data) {
        super(ModRegistries.DOCK_MENU.get(), id);
        this.pos = pos;
        this.ship = ship;
        this.data = data;
        addDataSlots(data);
        Container upgrades = ship != null ? ship.upgrades() : new SimpleContainer(UPGRADES);
        for (int i = 0; i < UPGRADES; i++) {
            UpgradeItem.Kind kind = UpgradeItem.Kind.values()[i];
            DockLayout.Mount mount = DockLayout.mount(ship == null ? "ship" : ship.modelId(), kind);
            addSlot(new Slot(upgrades, i, mount.screenX() - 8, mount.screenY() - 8) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return DockMenu.this.ship != null
                            && stack.getItem() instanceof UpgradeItem upgrade && upgrade.kind() == kind;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return kind != UpgradeItem.Kind.FUEL_TANK || ship == null || ship.canRemoveTank();
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, INVENTORY_X + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, INVENTORY_X + col * 18, PLAYER_INV_Y + 58));
        }
    }

    public static DockMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int shipId = buf.readVarInt();
        return new DockMenu(id, inventory, pos,
                inventory.player.level().getEntity(shipId) instanceof ShipEntity ship ? ship : null,
                new SimpleContainerData(DATA_COUNT));
    }

    @Nullable
    public ShipEntity ship() {
        return ship;
    }

    public boolean isPublic() {
        return data.get(0) != 0;
    }

    public boolean viewerIsOwner() {
        return data.get(1) != 0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_TOGGLE_PUBLIC && player.level().getBlockEntity(pos) instanceof DockBlockEntity dock
                && dock.isOwner(player)) {
            dock.toggleOpen(player);
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        if (!player.level().getBlockState(pos).is(ModRegistries.SHIP_DOCK.get())
                || player.distanceToSqr(pos.getCenter()) > 64.0) {
            return false;
        }
        // The ship has to stay on the pad while its upgrades are open
        return ship == null || player.level().isClientSide
                || (ship.isAlive() && player.level().getBlockEntity(pos) instanceof DockBlockEntity dock
                && dock.dockedShip() == ship);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index < UPGRADES) {
            if (!moveItemStackTo(stack, UPGRADES, UPGRADES + 36, true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, UPGRADES, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }
}
