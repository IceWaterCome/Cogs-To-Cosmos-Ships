package com.cogstocosmos.ships.registry;

import com.cogstocosmos.ships.CtcShips;
import com.cogstocosmos.ships.yard.BlueprintItem;
import com.cogstocosmos.ships.yard.YardBlock;
import com.cogstocosmos.ships.yard.YardBlockEntity;
import com.cogstocosmos.ships.yard.YardMenu;
import com.cogstocosmos.ships.dock.DockBlock;
import com.cogstocosmos.ships.dock.DockBlockEntity;
import com.cogstocosmos.ships.dock.PlatingBlock;
import com.cogstocosmos.ships.dock.DockMenu;
import com.cogstocosmos.ships.entity.ShipEntity;
import com.cogstocosmos.ships.item.CardTarget;
import com.cogstocosmos.ships.item.CoordinateCardItem;
import com.cogstocosmos.ships.item.UpgradeItem;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import com.cogstocosmos.ships.item.ShipItem;
import com.cogstocosmos.ships.menu.ShipMenu;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistries {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, CtcShips.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CtcShips.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, CtcShips.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, CtcShips.MOD_ID);

    public record ShipModel(String id, DeferredHolder<EntityType<?>, EntityType<ShipEntity>> entity,
                            DeferredItem<ShipItem> item, int cargoRows, double speedFactor) {}

    private static ShipModel registerShip(String id, int cargoRows, double speedFactor) {
        DeferredHolder<EntityType<?>, EntityType<ShipEntity>> type = ENTITIES.register(id,
                () -> EntityType.Builder.<ShipEntity>of(ShipEntity::new, MobCategory.MISC)
                        .sized(3.0F, 2.0F)
                        .clientTrackingRange(10)
                        .build(CtcShips.id(id).toString()));
        return new ShipModel(id, type, ITEMS.register(id,
                () -> new ShipItem(new Item.Properties().stacksTo(1), type)), cargoRows, speedFactor);
    }

    private static final ShipModel KESTREL = registerShip("ship", 3, 1.0);
    public static final DeferredHolder<EntityType<?>, EntityType<ShipEntity>> SHIP = KESTREL.entity();
    public static final DeferredItem<ShipItem> SHIP_ITEM = KESTREL.item();
    public static final List<ShipModel> SHIPS = List.of(
            KESTREL, registerShip("kingfisher", 2, 1.15), registerShip("ironwhale", 4, 0.85));

    public static ShipModel modelFor(EntityType<?> type) {
        for (ShipModel model : SHIPS) {
            if (model.entity().get() == type) {
                return model;
            }
        }
        throw new IllegalArgumentException("Unknown ship type " + type);
    }

    public static final DeferredHolder<MenuType<?>, MenuType<ShipMenu>> SHIP_MENU = MENUS.register("ship",
            () -> IMenuTypeExtension.create(ShipMenu::fromNetwork));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CtcShips.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CtcShips.MOD_ID);

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F, 6.0F)
                .requiresCorrectToolForDrops().sound(SoundType.METAL);
    }

    /** Invisible stand-in for the blocks of a finished shipyard or dock; it has no item. */
    public static final DeferredBlock<com.cogstocosmos.ships.structure.StructurePartBlock> STRUCTURE_PART =
            BLOCKS.register("structure_part", () -> new com.cogstocosmos.ships.structure.StructurePartBlock(
                    BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.0F, 6.0F).sound(SoundType.METAL)
                            .noOcclusion().isViewBlocking((state, level, pos) -> false)
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                            .lightLevel(state -> state.getValue(
                                    com.cogstocosmos.ships.structure.StructurePartBlock.LIT) ? 15 : 0)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<
            com.cogstocosmos.ships.structure.StructurePartBlockEntity>> STRUCTURE_PART_ENTITY =
            BLOCK_ENTITIES.register("structure_part", () -> BlockEntityType.Builder.of(
                    com.cogstocosmos.ships.structure.StructurePartBlockEntity::new, STRUCTURE_PART.get()).build(null));

    public static final DeferredBlock<YardBlock> SHIPYARD =
            BLOCKS.register("shipyard", () -> new YardBlock(metal()));
    public static final DeferredBlock<Block> YARD_FRAME =
            BLOCKS.register("yard_frame", () -> new Block(metal().noOcclusion()));
    public static final DeferredItem<BlockItem> SHIPYARD_ITEM = ITEMS.registerSimpleBlockItem(SHIPYARD);
    public static final DeferredItem<BlockItem> FRAME_ITEM = ITEMS.registerSimpleBlockItem(YARD_FRAME);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<YardBlockEntity>> YARD_ENTITY =
            BLOCK_ENTITIES.register("shipyard",
                    () -> BlockEntityType.Builder.of(YardBlockEntity::new, SHIPYARD.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<YardMenu>> YARD_MENU = MENUS.register("shipyard",
            () -> IMenuTypeExtension.create(YardMenu::fromNetwork));
    public static final List<DeferredItem<BlueprintItem>> BLUEPRINTS = SHIPS.stream()
            .map(model -> ITEMS.register(model.id() + "_blueprint", () -> new BlueprintItem(model))).toList();
    /**
     * Ship parts: made at a crafting table, put together in the shipyard. The order is the order of the yard's
     * part slots (BlueprintItem.part).
     */
    public static final List<DeferredItem<Item>> SHIP_PARTS = java.util.stream.Stream.of("ship_cockpit", "ship_wing",
            "ship_landing_gear", "ship_engine", "ship_avionics", "ship_hull_panel").map(ITEMS::registerSimpleItem).toList();

    /** The dock's console; see DockBlock for the multiblock's shape. */
    public static final DeferredBlock<DockBlock> SHIP_DOCK = BLOCKS.register("ship_dock", () -> new DockBlock(metal()));
    /** The dock's landing pad is made of this. */
    public static final DeferredBlock<PlatingBlock> DOCK_PLATING =
            BLOCKS.register("dock_plating", () -> new PlatingBlock(metal()));
    public static final DeferredItem<BlockItem> SHIP_DOCK_ITEM = ITEMS.registerSimpleBlockItem(SHIP_DOCK);
    public static final DeferredItem<BlockItem> DOCK_PLATING_ITEM = ITEMS.registerSimpleBlockItem(DOCK_PLATING);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DockBlockEntity>> DOCK_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("ship_dock",
                    () -> BlockEntityType.Builder.of(DockBlockEntity::new, SHIP_DOCK.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<DockMenu>> DOCK_MENU = MENUS.register("ship_dock",
            () -> IMenuTypeExtension.create(DockMenu::fromNetwork));

    public static final DeferredItem<UpgradeItem> LIFE_SUPPORT = ITEMS.register("life_support",
            () -> new UpgradeItem(UpgradeItem.Kind.LIFE_SUPPORT, 0, new Item.Properties()));
    public static final DeferredItem<UpgradeItem> NAVIGATION_SYSTEM = ITEMS.register("navigation_system",
            () -> new UpgradeItem(UpgradeItem.Kind.NAVIGATION, 0, new Item.Properties()));
    public static final DeferredItem<CoordinateCardItem> COORDINATE_CARD = ITEMS.register("coordinate_card",
            () -> new CoordinateCardItem(new Item.Properties()));
    /** The dock saved on a coordinate card. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CardTarget>> CARD_TARGET =
            COMPONENTS.registerComponentType("card_target", b -> b
                    .persistent(CardTarget.CODEC)
                    .networkSynchronized(CardTarget.STREAM_CODEC));
    /** Launch thrusters, tier 1 to 4 (index 0 to 3). */
    private static List<DeferredItem<UpgradeItem>> fuelUpgrades(String id, UpgradeItem.Kind kind) {
        return IntStream.rangeClosed(1, 4)
                .mapToObj(tier -> ITEMS.register(id + "_tier_" + tier,
                        () -> new UpgradeItem(kind, tier, new Item.Properties())))
                .toList();
    }

    public static final List<DeferredItem<UpgradeItem>> FUEL_TANKS =
            fuelUpgrades("fuel_tank", UpgradeItem.Kind.FUEL_TANK);
    public static final List<DeferredItem<UpgradeItem>> FUEL_EFFICIENCIES =
            fuelUpgrades("fuel_efficiency", UpgradeItem.Kind.FUEL_EFFICIENCY);

    public static final List<DeferredItem<UpgradeItem>> LAUNCH_THRUSTERS = IntStream.rangeClosed(1, 4)
            .mapToObj(tier -> ITEMS.register("launch_thruster_tier_" + tier,
                    () -> new UpgradeItem(UpgradeItem.Kind.LAUNCH_THRUSTER, tier, new Item.Properties())))
            .toList();

    /** A picked-up ship's saved state (cargo, fuel, upgrades), restored when placed again. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> SHIP_DATA =
            COMPONENTS.registerComponentType("ship_data", b -> b
                    .persistent(CustomData.CODEC)
                    .networkSynchronized(CustomData.STREAM_CODEC));

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ITEMS.register(modBus);
        MENUS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(ModRegistries::addToTabs);
    }

    private static void addToTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            SHIPS.forEach(model -> event.accept(model.item().get()));
            event.accept(SHIPYARD_ITEM.get());
            event.accept(FRAME_ITEM.get());
            BLUEPRINTS.forEach(bp -> event.accept(bp.get()));
            SHIP_PARTS.forEach(part -> event.accept(part.get()));
            event.accept(SHIP_DOCK_ITEM.get());
            event.accept(DOCK_PLATING_ITEM.get());
            LAUNCH_THRUSTERS.forEach(thruster -> event.accept(thruster.get()));
            FUEL_TANKS.forEach(item -> event.accept(item.get()));
            FUEL_EFFICIENCIES.forEach(item -> event.accept(item.get()));
            event.accept(LIFE_SUPPORT.get());
            event.accept(NAVIGATION_SYSTEM.get());
            event.accept(COORDINATE_CARD.get());
        }
    }

    private ModRegistries() {
    }
}
