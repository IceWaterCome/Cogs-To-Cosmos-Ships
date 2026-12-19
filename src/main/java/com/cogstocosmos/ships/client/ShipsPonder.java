package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.CtcShips;
import com.cogstocosmos.ships.dock.DockBlock;
import com.cogstocosmos.ships.entity.ShipEntity;
import com.cogstocosmos.ships.registry.ModRegistries;
import java.util.ArrayList;
import java.util.List;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The mod's Ponder scenes: the ship, building a dock, installing upgrades, and the dock autopilot. Only loaded
 * when Ponder is installed (it comes with Create).
 *
 * <p>The schematics ({@code assets/ctcships/ponder/*.nbt}) and the lang entries come from
 * {@code tools/make_ponder.py}, which also checks that every English text here matches its list. The dock
 * schematic is an 11x11 plate with the console at (5, 1, 0) facing south and the pad's centre at (5, 1, 5).
 */
public final class ShipsPonder implements PonderPlugin {
    private static final ResourceLocation TAG = ResourceLocation.fromNamespaceAndPath(CtcShips.MOD_ID, "ships");
    private static final BlockPos CONSOLE = new BlockPos(5, 1, 0);
    private static final BlockPos PAD_CENTRE = new BlockPos(5, 1, 5);
    /** Where a ship stands on the pad. */
    private static final Vec3 ON_PAD = new Vec3(5.5, 2, 5.5);

    public static void register() {
        PonderIndex.addPlugin(new ShipsPonder());
    }

    @Override
    public String getModId() {
        return CtcShips.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(ModRegistries.SHIPS.stream().map(model -> model.item().getId()).toList())
                .addStoryBoard("ship", ShipsPonder::ship)
                .addStoryBoard("ship_dock", ShipsPonder::upgrades)
                .addStoryBoard("ship_dock", ShipsPonder::navigation);
        helper.forComponents(ModRegistries.SHIP_DOCK.getId(), ModRegistries.DOCK_PLATING.getId())
                .addStoryBoard("ship_dock", ShipsPonder::dock)
                .addStoryBoard("ship_dock", ShipsPonder::upgrades);
        List<ResourceLocation> yard = new ArrayList<>();
        yard.add(ModRegistries.SHIPYARD.getId());
        yard.add(ModRegistries.YARD_FRAME.getId());
        ModRegistries.BLUEPRINTS.forEach(bp -> yard.add(bp.getId()));
        ModRegistries.SHIPS.forEach(model -> yard.add(model.item().getId()));
        helper.forComponents(yard).addStoryBoard("shipyard", ShipsPonder::shipyard);
        List<ResourceLocation> upgrades = new ArrayList<>();
        upgrades.add(ModRegistries.ANTI_GRAVITY_ENGINE.getId());
        ModRegistries.LAUNCH_THRUSTERS.forEach(thruster -> upgrades.add(thruster.getId()));
        ModRegistries.FUEL_TANKS.forEach(item -> upgrades.add(item.getId()));
        ModRegistries.FUEL_EFFICIENCIES.forEach(item -> upgrades.add(item.getId()));
        upgrades.add(ModRegistries.LIFE_SUPPORT.getId());
        helper.forComponents(upgrades).addStoryBoard("ship_dock", ShipsPonder::upgrades);
        helper.forComponents(ModRegistries.NAVIGATION_SYSTEM.getId(), ModRegistries.COORDINATE_CARD.getId())
                .addStoryBoard("ship_dock", ShipsPonder::navigation)
                .addStoryBoard("ship_dock", ShipsPonder::upgrades);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.registerTag(TAG)
                .addToIndex()
                .item(ModRegistries.SHIP_ITEM.get(), true, false)
                .title("Spaceships")
                .description("The ship, its dock and its upgrades")
                .register();
        var tag = helper.addToTag(TAG);
        ModRegistries.SHIPS.forEach(model -> tag.add(model.item().getId()));
        ModRegistries.BLUEPRINTS.forEach(bp -> tag.add(bp.getId()));
        tag.add(ModRegistries.SHIPYARD.getId()).add(ModRegistries.YARD_FRAME.getId());
        tag.add(ModRegistries.SHIP_DOCK.getId())
                .add(ModRegistries.DOCK_PLATING.getId())
                .add(ModRegistries.ANTI_GRAVITY_ENGINE.getId());
        ModRegistries.LAUNCH_THRUSTERS.forEach(thruster -> tag.add(thruster.getId()));
        ModRegistries.FUEL_TANKS.forEach(item -> tag.add(item.getId()));
        ModRegistries.FUEL_EFFICIENCIES.forEach(item -> tag.add(item.getId()));
        tag.add(ModRegistries.LIFE_SUPPORT.getId())
                .add(ModRegistries.NAVIGATION_SYSTEM.getId())
                .add(ModRegistries.COORDINATE_CARD.getId());
    }

    // ---- helpers ----

    private static ElementLink<EntityElement> spawnShip(SceneBuilder scene, Vec3 pos) {
        return scene.world().createEntity(level -> {
            ShipEntity ship = new ShipEntity(ModRegistries.SHIP.get(), level);
            ship.setPos(pos);
            ship.xo = pos.x;
            ship.yo = pos.y;
            ship.zo = pos.z;
            return ship;
        });
    }

    /** Moves the ship in a straight line, easing in and out, and waits until it is there. */
    private static void fly(SceneBuilder scene, ElementLink<EntityElement> ship, Vec3 from, Vec3 to, int ticks) {
        for (int i = 1; i <= ticks; i++) {
            float t = i / (float) ticks;
            Vec3 pos = from.lerp(to, t * t * (3 - 2 * t));
            scene.world().modifyEntity(ship, entity -> entity.setPos(pos));
            scene.idle(1);
        }
    }

    /** The finished dock, all at once. */
    private static void showDock(SceneBuilder scene, SceneBuildingUtil util, String id, String title) {
        scene.title(id, title);
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(0.55F);
        scene.world().modifyBlock(CONSOLE, state -> state.setValue(DockBlock.FORMED, true), false);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(0, 1, 0, 10, 2, 10), Direction.DOWN);
        scene.idle(20);
    }

    private static ItemStack stack(net.minecraft.world.level.ItemLike item) {
        return new ItemStack(item);
    }

    // ---- scenes ----

    private static void ship(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("ship", "Flying the ship");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.65F);
        scene.showBasePlate();
        scene.idle(15);
        Vec3 ground = new Vec3(4.5, 1, 4.5);
        Vec3 air = new Vec3(4.5, 3.5, 4.5);
        Vec3 hull = ground.add(0, 1.5, 0);

        scene.overlay().showControls(util.vector().topOf(4, 0, 4), Pointing.DOWN, 30)
                .rightClick().withItem(stack(ModRegistries.SHIP_ITEM.get()));
        scene.idle(10);
        ElementLink<EntityElement> ship = spawnShip(scene, ground);
        scene.overlay().showText(80).placeNearTarget().attachKeyFrame()
                .text("Place the ship on the ground. It belongs to the player who places it first")
                .pointAt(hull);
        scene.idle(90);
        scene.overlay().showControls(hull, Pointing.DOWN, 40).rightClick();
        scene.overlay().showText(80).placeNearTarget().attachKeyFrame()
                .text("Right-click it to board. Sneak and right-click to open its cargo and its fuel tank")
                .pointAt(hull);
        scene.idle(90);
        scene.overlay().showControls(hull, Pointing.DOWN, 60)
                .withItem(stack(ModRegistries.ANTI_GRAVITY_ENGINE.get()));
        scene.overlay().showText(90).placeNearTarget().colored(PonderPalette.RED).attachKeyFrame()
                .text("On high-gravity planets, install the Anti-Gravity Engine at a dock, refuel and press the toggle key (default G)")
                .pointAt(hull);
        scene.idle(100);
        scene.addKeyframe();
        fly(scene, ship, ground, air, 30);
        scene.overlay().showText(100).placeNearTarget()
                .text("The mouse steers and the roll keys roll. Forward speeds up, back brakes. Let go and it hovers")
                .pointAt(air.add(0, 1.5, 0));
        scene.idle(110);
        scene.overlay().showText(70).placeNearTarget().attachKeyFrame()
                .text("Hold the descend key to sink straight down. The leave key gets you out")
                .pointAt(air.add(0, 1.5, 0));
        scene.idle(20);
        fly(scene, ship, air, ground, 40);
        scene.idle(30);
        scene.overlay().showText(90).placeNearTarget().attachKeyFrame()
                .text("Anti-gravity consumes fuel while active. Launching to space also costs fuel and requires a Launch Thruster.")
                .pointAt(hull);
        scene.idle(100);
        scene.overlay().showControls(hull, Pointing.DOWN, 40).leftClick().whileSneaking();
        scene.overlay().showText(90).placeNearTarget().attachKeyFrame()
                .text("Sneak and attack an empty ship to pick it up. It keeps its cargo, fuel, upgrades and owner")
                .pointAt(hull);
        scene.idle(100);
        scene.markAsFinished();
    }

    private static void shipyard(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("shipyard", "Build a Shipyard");
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(.52f);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().position(CONSOLE), Direction.DOWN);
        for (int z = 1; z <= 9; z++) {
            scene.world().showSection(util.select().fromTo(1, 1, z, 9, 1, z), Direction.DOWN);
            scene.idle(3);
        }
        scene.overlay().showText(100).placeNearTarget().attachKeyFrame()
                .text("Face into the yard when placing the console. Lay a full 9 by 9 deck of Dock Plating level with it.").pointAt(util.vector().topOf(CONSOLE));
        scene.idle(110);
        for (int y = 2; y <= 5; y++) {
            scene.world().showSection(util.select().fromTo(1, y, 2, 9, y, 8), Direction.DOWN);
            scene.idle(8);
        }
        scene.overlay().showText(100).placeNearTarget().attachKeyFrame()
                .text("At both ends of rows 2 and 8, place a copper block and stack three Gantry Frames on it.").pointAt(util.vector().topOf(1, 2, 2));
        scene.idle(110);
        for (int z : new int[]{2, 8}) {
            scene.world().showSection(util.select().fromTo(1, 6, z, 9, 6, z), Direction.DOWN);
        }
        scene.overlay().showText(100).placeNearTarget().attachKeyFrame()
                .text("At height 5, bridge both pairs with frames and a glowstone in the middle of each beam.").pointAt(util.vector().topOf(5, 6, 2));
        scene.idle(110);
        for (int x : new int[]{1, 9}) {
            scene.world().showSection(util.select().fromTo(x, 6, 3, x, 6, 7), Direction.DOWN);
        }
        scene.overlay().showText(100).placeNearTarget().attachKeyFrame()
                .text("Join the beams with five frames per side. Keep the central seven lanes clear for assembly.").pointAt(util.vector().topOf(9, 6, 4));
        scene.idle(110);
        Vec3 console = util.vector().topOf(CONSOLE);
        scene.overlay().showControls(console, Pointing.DOWN, 100).withItem(stack(ModRegistries.BLUEPRINTS.get(0).get()));
        scene.overlay().showText(100).placeNearTarget().attachKeyFrame()
                .text("Insert a reusable blueprint, supply all six part types and press Build. Watch the gantry for 20 seconds.").pointAt(console);
        scene.idle(110);
        spawnShip(scene, ON_PAD);
        scene.overlay().showText(100).placeNearTarget().attachKeyFrame()
                .text("Collect the finished ship at the console. A damaged structure pauses construction until repaired.").pointAt(console);
        scene.idle(110);
        scene.markAsFinished();
    }

    private static void dock(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("ship_dock", "Building a Ship Dock");
        scene.configureBasePlate(0, 0, 11);
        scene.scaleSceneView(0.55F);
        scene.showBasePlate();
        scene.idle(15);

        scene.world().showSection(util.select().position(CONSOLE), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(80).placeNearTarget().attachKeyFrame()
                .text("A Ship Dock starts with a Ship Dock Console. The pad goes on the side you face when you place it")
                .pointAt(util.vector().topOf(CONSOLE));
        scene.overlay().showLine(PonderPalette.GREEN, util.vector().centerOf(CONSOLE).add(0, 0.6, 0),
                util.vector().centerOf(5, 1, 4).add(0, 0.6, 0), 80);
        scene.idle(90);

        scene.addKeyframe();
        for (int z = 1; z <= 9; z++) {
            scene.world().showSection(util.select().fromTo(1, 1, z, 9, 1, z), Direction.DOWN);
            scene.idle(4);
        }
        scene.idle(10);
        scene.overlay().showText(100).placeNearTarget()
                .text("Lay Dock Plating on the console's level: a 9x9 pad with clipped corners. Its rows are 5, 7, 9, 9, 9, 9, 9, 7 and 5 plates long")
                .pointAt(util.vector().topOf(PAD_CENTRE));
        scene.idle(110);
        scene.overlay().showOutlineWithText(util.select().fromTo(3, 1, 1, 7, 1, 1), 70).attachKeyFrame()
                .colored(PonderPalette.GREEN)
                .text("The middle of the pad's first row touches the console")
                .pointAt(util.vector().topOf(5, 1, 1));
        scene.idle(80);

        scene.addKeyframe();
        for (int x = 2; x <= 8; x += 6) {
            for (int z = 2; z <= 8; z += 6) {
                scene.world().showSection(util.select().position(x, 2, z), Direction.DOWN);
                scene.idle(6);
            }
        }
        scene.overlay().showText(90).placeNearTarget()
                .text("Four spots take a second plate on top: three blocks out from the centre along both directions")
                .pointAt(util.vector().topOf(2, 2, 2));
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().topOf(PAD_CENTRE), util.vector().topOf(2, 1, 5), 90);
        scene.overlay().showLine(PonderPalette.BLUE, util.vector().topOf(2, 1, 5), util.vector().topOf(2, 1, 2), 90);
        scene.idle(100);

        scene.world().modifyBlock(CONSOLE, state -> state.setValue(DockBlock.FORMED, true), false);
        scene.effects().indicateSuccess(CONSOLE);
        scene.overlay().showText(90).placeNearTarget().attachKeyFrame()
                .text("With all 73 plates in place the console lights up. Now ships can be flown here and upgraded here")
                .pointAt(util.vector().topOf(CONSOLE));
        scene.idle(100);
        scene.overlay().showControls(util.vector().topOf(CONSOLE), Pointing.DOWN, 50).rightClick();
        scene.overlay().showText(100).placeNearTarget().attachKeyFrame()
                .text("The dock belongs to the player who placed the console. It is private until the owner makes it public in the console's screen")
                .pointAt(util.vector().topOf(CONSOLE));
        scene.idle(110);
        scene.markAsFinished();
    }

    private static void upgrades(SceneBuilder scene, SceneBuildingUtil util) {
        showDock(scene, util, "ship_upgrades", "Installing ship upgrades");
        Vec3 above = ON_PAD.add(0, 6, 0);
        Vec3 hull = ON_PAD.add(0, 1.5, 0);
        Vec3 console = util.vector().topOf(CONSOLE);

        ElementLink<EntityElement> ship = spawnShip(scene, above);
        fly(scene, ship, above, ON_PAD, 50);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "pad", new AABB(1, 2, 1, 10, 5.5, 10), 80);
        scene.overlay().showText(80).placeNearTarget().attachKeyFrame()
                .text("Land the ship on the pad of a finished dock, or hover just above it")
                .pointAt(hull);
        scene.idle(90);
        scene.overlay().showControls(console, Pointing.DOWN, 50).rightClick();
        scene.overlay().showText(80).placeNearTarget().attachKeyFrame()
                .text("Right-click the console. Drag an upgrade to the highlighted mount on the ship. Hold Space to inspect.")
                .pointAt(console);
        scene.idle(90);

        scene.overlay().showControls(console, Pointing.DOWN, 80)
                .withItem(stack(ModRegistries.ANTI_GRAVITY_ENGINE.get()));
        scene.overlay().showText(80).placeNearTarget().attachKeyFrame()
                .text("Toggle anti-gravity in flight (default G). It burns fuel and allows flight in strong gravity.")
                .pointAt(hull);
        scene.idle(90);
        scene.overlay().showControls(console, Pointing.DOWN, 90)
                .withItem(stack(ModRegistries.LAUNCH_THRUSTERS.get(0).get()));
        scene.overlay().showText(90).placeNearTarget().attachKeyFrame()
                .text("A Launch Thruster is needed to launch into space. Its tier decides which planets the ship can reach")
                .pointAt(hull);
        scene.idle(100);
        scene.overlay().showControls(console, Pointing.DOWN, 70)
                .withItem(stack(ModRegistries.LIFE_SUPPORT.get()));
        scene.overlay().showText(70).placeNearTarget().attachKeyFrame()
                .text("With Life Support the people aboard need no space suit")
                .pointAt(hull);
        scene.idle(80);
        scene.overlay().showControls(console, Pointing.DOWN, 70)
                .withItem(stack(ModRegistries.NAVIGATION_SYSTEM.get()));
        scene.overlay().showText(70).placeNearTarget().attachKeyFrame()
                .text("The Navigation System gives the ship three slots for Coordinate Cards")
                .pointAt(hull);
        scene.idle(80);
        scene.overlay().showText(90).placeNearTarget().attachKeyFrame()
                .text("Taking an item back out removes the upgrade. Upgrades stay in the ship when it is picked up")
                .pointAt(console);
        scene.idle(100);
        scene.overlay().showControls(console, Pointing.DOWN, 90).withItem(stack(ModRegistries.FUEL_TANKS.get(0).get()));
        scene.overlay().showText(90).placeNearTarget().attachKeyFrame()
                .text("Four tank tiers add 50% capacity per tier. Reduce fuel to base capacity before removal.")
                .pointAt(console);
        scene.idle(100);
        scene.overlay().showControls(console, Pointing.DOWN, 90).withItem(stack(ModRegistries.FUEL_EFFICIENCIES.get(0).get()));
        scene.overlay().showText(90).placeNearTarget().attachKeyFrame()
                .text("Efficiency tiers reduce launch and anti-gravity fuel use by 10% per tier.")
                .pointAt(console);
        scene.idle(100);
        scene.markAsFinished();
    }

    private static void navigation(SceneBuilder scene, SceneBuildingUtil util) {
        showDock(scene, util, "ship_navigation", "Flying to docks on autopilot");
        Vec3 console = util.vector().topOf(CONSOLE);
        Vec3 awayHigh = new Vec3(-7.5, 7, 5.5);
        Vec3 padHigh = ON_PAD.add(0, 5, 0);
        ItemStack card = stack(ModRegistries.COORDINATE_CARD.get());

        scene.overlay().showControls(console, Pointing.DOWN, 60).rightClick().withItem(card);
        scene.overlay().showText(80).placeNearTarget().attachKeyFrame()
                .text("Use a Coordinate Card near a dock to save that dock on the card")
                .pointAt(console);
        scene.idle(90);

        ElementLink<EntityElement> ship = spawnShip(scene, awayHigh);
        Vec3 start = new Vec3(-1.5, 7, 5.5);
        fly(scene, ship, awayHigh, start, 30);
        Vec3 hull = start.add(0, 1.5, 0);
        scene.overlay().showControls(hull, Pointing.DOWN, 60).withItem(card);
        scene.overlay().showText(80).placeNearTarget().attachKeyFrame()
                .text("A ship with a Navigation System takes up to three cards in its screen")
                .pointAt(hull);
        scene.idle(90);
        scene.overlay().showText(100).placeNearTarget().attachKeyFrame()
                .text("Aboard, the dock list key shows the docks close by and the docks on the cards. Choose one and the autopilot flies there")
                .pointAt(hull);
        scene.idle(110);

        scene.addKeyframe();
        scene.overlay().showLine(PonderPalette.GREEN, start.add(0, 1, 0), padHigh.add(0, 1, 0), 110);
        scene.overlay().showLine(PonderPalette.GREEN, padHigh.add(0, 1, 0), ON_PAD.add(0, 1, 0), 110);
        scene.overlay().showText(100).placeNearTarget()
                .text("To a dock close by it flies straight: up, across, and down onto the pad")
                .pointAt(padHigh.add(0, 1.5, 0));
        fly(scene, ship, start, padHigh, 50);
        fly(scene, ship, padHigh, ON_PAD, 50);
        scene.effects().indicateSuccess(PAD_CENTRE);
        scene.idle(20);

        Vec3 parked = ON_PAD.add(0, 1.5, 0);
        scene.overlay().showControls(parked, Pointing.DOWN, 80)
                .withItem(stack(ModRegistries.LAUNCH_THRUSTERS.get(0).get()));
        scene.overlay().showText(100).placeNearTarget().attachKeyFrame()
                .text("To a dock far away or on another planet it goes through space. That takes a Launch Thruster and launch fuel")
                .pointAt(parked);
        scene.idle(110);
        scene.overlay().showText(90).placeNearTarget().attachKeyFrame()
                .text("Forward, back or the descend key hand the controls back to you. So does anything in the autopilot's way")
                .pointAt(parked);
        scene.idle(100);
        scene.overlay().showText(70).placeNearTarget().colored(PonderPalette.RED).attachKeyFrame()
                .text("Private docks are listed only for their owner")
                .pointAt(console);
        scene.idle(80);
        scene.markAsFinished();
    }
}
