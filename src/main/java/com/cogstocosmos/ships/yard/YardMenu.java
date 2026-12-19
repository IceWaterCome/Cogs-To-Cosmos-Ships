package com.cogstocosmos.ships.yard;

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

public final class YardMenu extends AbstractContainerMenu {
    private static final int OUTPUT = YardBlockEntity.OUTPUT;
    public static final int START = 0, CANCEL = 1;
    private final Container items;
    private final ContainerData data;
    @Nullable
    private final YardBlockEntity yard;
    private final BlockPos pos;

    public YardMenu(int id, Inventory inv, @Nullable YardBlockEntity yard, BlockPos pos, ContainerData data) {
        super(ModRegistries.YARD_MENU.get(), id);
        this.yard = yard;
        this.pos = pos;
        this.data = data;
        items = yard == null ? new SimpleContainer(OUTPUT + 1) : yard.items;
        addDataSlots(data);
        for (int i = 0; i <= OUTPUT; i++) {
            int slotId = i;
            int x = i == 0 ? 18 : i == OUTPUT ? 222 : 10 + (i - 1) % 3 * 23;
            int y = i == 0 ? 30 : i == OUTPUT ? 56 : 71 + (i - 1) / 3 * 22;
            addSlot(new Slot(items, i, x, y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    if (busy() || slotId == OUTPUT) return false;
                    if (slotId == 0) return stack.getItem() instanceof BlueprintItem;
                    BlueprintItem bp = plan(items);
                    return bp != null && stack.is(bp.part(slotId - 1));
                }

                @Override
                public boolean mayPickup(Player player) {
                    return !busy();
                }
            });
        }
        for (int i = 0; i < 36; i++) {
            addSlot(new Slot(inv, (i + 9) % 36, 48 + i % 9 * 18, 147 + i / 9 * 18 + (i >= 27 ? 4 : 0)));
        }
    }

    public static YardMenu fromNetwork(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        return new YardMenu(id, inv, null, pos, new SimpleContainerData(5));
    }

    @Nullable
    static BlueprintItem plan(Container inv) {
        return inv.getItem(0).getItem() instanceof BlueprintItem bp ? bp : null;
    }

    @Nullable
    public BlueprintItem blueprint() {
        return plan(items);
    }

    static boolean ready(Container inv) {
        BlueprintItem bp = plan(inv);
        if (bp == null || !inv.getItem(OUTPUT).isEmpty()) return false;
        for (int i = 0; i < BlueprintItem.PARTS; i++) {
            ItemStack slot = inv.getItem(i + 1);
            if (slot.isEmpty() || !slot.is(bp.part(i)) || slot.getCount() < bp.required(i)) return false;
        }
        return true;
    }

    public boolean ready() {
        return ready(items);
    }

    public boolean busy() {
        return yard != null ? yard.busy() : data.get(0) > 0;
    }

    public int elapsed() {
        return Math.max(0, data.get(0) - 1);
    }

    public BlockPos problemPosition(Player player) {
        var state = player.level().getBlockState(pos);
        return state.hasProperty(YardBlock.FACING) ? YardStructure.at(pos, state.getValue(YardBlock.FACING), fault()) : pos;
    }

    public YardStructure.Cell fault() {
        return new YardStructure.Cell(data.get(2), data.get(3), data.get(4), YardStructure.Part.values()[data.get(1)]);
    }

    @Override
    public boolean stillValid(Player player) {
        return yard == null ? player.level().isClientSide :
                !yard.isRemoved() && player.level().getBlockEntity(yard.getBlockPos()) == yard
                        && player.distanceToSqr(yard.getBlockPos().getCenter()) <= 64;
    }

    @Override
    public void broadcastChanges() {
        if (yard != null) yard.refreshMenu();
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        return yard != null && stillValid(player) && (id == START || id == CANCEL) && yard.action(id == CANCEL);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = getSlot(index);
        if (busy() || !slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        if (index <= OUTPUT) {
            if (!moveItemStackTo(stack, OUTPUT + 1, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            // Vanilla merges into occupied stacks before checking mayPlace. Restrict the target range first.
            int destination = -1;
            for (int i = 0; i < OUTPUT; i++) {
                if (getSlot(i).mayPlace(stack)) {
                    destination = i;
                    break;
                }
            }
            if (destination < 0 || !moveItemStackTo(stack, destination, destination + 1, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
