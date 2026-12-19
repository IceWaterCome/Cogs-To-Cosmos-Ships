package com.cogstocosmos.ships.dock;

import com.cogstocosmos.ships.ShipsConfig;
import com.cogstocosmos.ships.entity.ShipEntity;
import com.cogstocosmos.ships.item.CardTarget;
import com.cogstocosmos.ships.item.CoordinateCardItem;
import com.cogstocosmos.ships.network.DockEntry;
import com.cogstocosmos.ships.network.DockListPayload;
import com.cogstocosmos.ships.network.DockSelectPayload;
import com.cogstocosmos.ships.registry.ModRegistries;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** Server side of the dock lists: what a player may choose from, and what choosing does. */
public final class DockNavigation {
    /** The selection screen has number keys 1-9: longer lists are cut, nearest docks first. */
    private static final int MAX_ENTRIES = 9;

    /** Docks the player may use within the scan radius (config dock.scanRadius) around them, nearest first. */
    private static List<DockEntry> nearby(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos from = player.blockPosition();
        int radius = ShipsConfig.DOCK_SCAN_RADIUS.get();
        List<DockEntry> entries = new ArrayList<>();
        DockSavedData.get(level).all().forEach((console, info) -> {
            int distance = horizontalDistance(from, info.pad());
            if (distance <= radius && info.usableBy(player)) {
                entries.add(new DockEntry(GlobalPos.of(level.dimension(), console), info.pad(), info.name(),
                        info.ownerName(), distance, false, true));
            }
        });
        entries.sort(Comparator.comparingInt(DockEntry::distance));
        return entries;
    }

    private static int horizontalDistance(BlockPos a, BlockPos b) {
        return (int) Math.sqrt(Math.pow(a.getX() - b.getX(), 2) + Math.pow(a.getZ() - b.getZ(), 2));
    }

    /** The docks on the coordinate cards in the ship, if it has a navigation system. */
    private static List<DockEntry> fromCards(ServerPlayer player, ShipEntity ship) {
        List<DockEntry> entries = new ArrayList<>();
        if (!ship.hasNavigation()) {
            return entries;
        }
        for (int i = 0; i < ship.cards().getContainerSize(); i++) {
            CardTarget target = ship.cards().getItem(i).get(ModRegistries.CARD_TARGET.get());
            if (target == null) {
                continue;
            }
            DockInfo info = lookup(player, target.console());
            boolean sameDimension = target.console().dimension() == player.level().dimension();
            entries.add(new DockEntry(target.console(), info != null ? info.pad() : target.pad(),
                    info != null ? info.name() : target.name(), info != null ? info.ownerName() : "",
                    sameDimension ? horizontalDistance(player.blockPosition(), target.pad()) : -1,
                    true, info != null));
        }
        return entries;
    }

    /** The dock at a console position if it still exists and the player may use it. */
    @Nullable
    private static DockInfo lookup(ServerPlayer player, GlobalPos console) {
        ServerLevel level = player.server.getLevel(console.dimension());
        DockInfo info = level == null ? null : DockSavedData.get(level).get(console.pos());
        return info != null && info.usableBy(player) ? info : null;
    }

    /** J in a ship: nearby docks and the docks on the ship's cards. */
    public static void sendFlyList(ServerPlayer player, ShipEntity ship) {
        List<DockEntry> entries = nearby(player);
        for (DockEntry card : fromCards(player, ship)) {
            if (entries.stream().noneMatch(e -> e.console().equals(card.console()))) {
                entries.add(card);
            }
        }
        send(player, DockListPayload.FLY, entries);
    }

    /** Using a coordinate card: nearby docks. */
    public static void sendCardList(ServerPlayer player) {
        send(player, DockListPayload.SAVE_TO_CARD, nearby(player));
    }

    private static void send(ServerPlayer player, int purpose, List<DockEntry> entries) {
        if (entries.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.ctcships.dock.none_nearby",
                    ShipsConfig.DOCK_SCAN_RADIUS.get()), true);
            return;
        }
        PacketDistributor.sendToPlayer(player, new DockListPayload(purpose,
                List.copyOf(entries.subList(0, Math.min(MAX_ENTRIES, entries.size())))));
    }

    public static void handleSelection(ServerPlayer player, DockSelectPayload payload) {
        GlobalPos console = payload.console();
        DockInfo info = lookup(player, console);
        if (info == null) {
            player.displayClientMessage(Component.translatable("message.ctcships.dock.unavailable"), true);
            return;
        }
        boolean isNearby = nearby(player).stream().anyMatch(e -> e.console().equals(console));
        if (payload.purpose() == DockListPayload.SAVE_TO_CARD) {
            ItemStack card = heldCard(player);
            if (card.isEmpty() || !isNearby) {
                return;
            }
            String name = displayName(info);
            card.set(ModRegistries.CARD_TARGET.get(), new CardTarget(console, info.pad(), name));
            player.displayClientMessage(Component.translatable("message.ctcships.card.saved", name), true);
        } else if (player.getVehicle() instanceof ShipEntity ship && ship.getControllingPassenger() == player) {
            boolean onCard = fromCards(player, ship).stream().anyMatch(e -> e.console().equals(console));
            if (isNearby || onCard) {
                ship.flyToDock(player, console, info);
            }
        }
    }

    private static ItemStack heldCard(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).getItem() instanceof CoordinateCardItem) {
                return player.getItemInHand(hand);
            }
        }
        return ItemStack.EMPTY;
    }

    /** A dock's name for messages and cards: its custom name, or "<owner>'s dock", or its coordinates. */
    public static String displayName(DockInfo info) {
        if (!info.name().isEmpty()) {
            return info.name();
        }
        String at = info.pad().getX() + ", " + info.pad().getZ();
        return info.ownerName().isEmpty() ? at : info.ownerName() + " (" + at + ")";
    }

    private DockNavigation() {
    }
}
