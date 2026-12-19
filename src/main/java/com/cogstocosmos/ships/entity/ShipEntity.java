package com.cogstocosmos.ships.entity;

import com.cogstocosmos.ships.ShipsConfig;
import com.cogstocosmos.ships.compat.AdAstraTravel;
import com.cogstocosmos.ships.dock.DockInfo;
import com.cogstocosmos.ships.dock.DockNavigation;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import com.cogstocosmos.ships.item.UpgradeItem;
import com.cogstocosmos.ships.menu.ShipMenu;
import com.cogstocosmos.ships.registry.ModRegistries;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The pilotable ship.
 *
 * <p>Movement is simulated by the pilot's client (like a boat): the client reads the pilot's keys, moves the
 * entity and vanilla sends the position to the server ({@code ServerboundMoveVehiclePacket}). The ship has no
 * gravity of its own, so it hovers when no key is held. With no pilot, the server slows it to a stop.
 */
public class ShipEntity extends Entity {
    private static final int LEGACY_CARGO_SIZE = 27;
    public static final int FUEL_IN = 0;
    public static final int FUEL_OUT = 1;

    /** Fluids an Ad Astra rocket of any tier accepts. */
    @SuppressWarnings("unchecked")
    public static final TagKey<Fluid>[] ROCKET_FUEL_TAGS = new TagKey[]{
            fluidTag("tier_1_rocket_fuel"), fluidTag("tier_2_rocket_fuel"),
            fluidTag("tier_3_rocket_fuel"), fluidTag("tier_4_rocket_fuel")};

    private static final EntityDataAccessor<Integer> CARGO_USED =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> DOCK_NAME =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> FUEL_AMOUNT =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> FUEL_FLUID =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Quaternionf> ORIENTATION =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.QUATERNION);

    private static final EntityDataAccessor<Integer> MODE =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);

    public static final int UPGRADE_SLOTS = UpgradeItem.Kind.values().length;
    public static final int CARD_SLOTS = 3;

    private static final EntityDataAccessor<Boolean> GRAVITY_ON =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> BASE_CAPACITY =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);
    private int burnRemainder;
    // Flags 0..2: engine, life support, navigation. Three bits each for thruster, tank and efficiency.
    private static final EntityDataAccessor<Integer> UPGRADE_BITS =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.INT);

    /** Flying freely. */
    public static final int MODE_NORMAL = 0;
    /** Launched: autopilot climbs to the edge of the atmosphere. */
    public static final int MODE_CLIMB = 1;
    /** At the edge of the atmosphere with the launch paid: the planet selection can be opened. */
    public static final int MODE_ORBIT = 2;
    /** Just arrived on a planet: autopilot descends until the ship is near the ground. */
    public static final int MODE_ENTRY = 3;
    /** Autopilot flies to a dock's pad and lands on it. */
    public static final int MODE_DOCK = 4;

    /** The pad the dock autopilot flies to (its centre block). */
    private static final EntityDataAccessor<Optional<BlockPos>> DOCK_TARGET =
            SynchedEntityData.defineId(ShipEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);

    /** Sends a ShipActionPayload action to the server; set by the client setup. */
    public static java.util.function.IntConsumer actionSender = action -> {
    };

    @Nullable
    private UUID owner;
    private String ownerName = "";
    /** Server: the dock a climb is heading for (dimension and pad), instead of the planet selection. */
    @Nullable
    private GlobalPos pendingDock;
    /** Client: the dock autopilot's flying height, NaN until worked out. */
    private double dockCruiseY = Double.NaN;
    private int stuckTicks;
    /** Client: ticks the ship has stood still without steering; the wings level after ShipsConfig.AUTO_LEVEL_DELAY. */
    private float levelIdle;
    /** Client: the part of the roll that came from banking into mouse turns, degrees. */
    private float bankRoll;
    /** Client: the dock autopilot has told the server that it arrived or gave up. */
    private boolean autopilotReported;

    private static final double CLIMB_SPEED = 2.0;
    private static final double ENTRY_SPEED = 2.5;
    /** The entry autopilot hands over this many blocks above the ground. */
    private static final int ENTRY_HANDOVER_HEIGHT = 60;

    /** Tells the server that the entry autopilot has finished; set by the client setup. */
    public static java.util.function.Consumer<ShipEntity> entryDoneSender = ship -> {
    };

    /** Heading the autopilot holds, degrees (client). */
    private float autoYaw;
    private boolean entryDoneSent;
    /** Server: ticks spent in the current mode. */
    private int modeTicks;

    /** Sends the pilot's orientation to the server each tick; set by the client setup. */
    public static java.util.function.Consumer<ShipEntity> orientationSender = ship -> {
    };

    private final Quaternionf orientation = new Quaternionf();
    private final Quaternionf prevOrientation = new Quaternionf();
    /** Height of the point the model rotates about, blocks above the entity's feet. */
    public static final float MODEL_PIVOT = 1.2F;

    /** Ticks left before auto-level may act again after a mouse turn. */
    private float turnCooldown;
    /** Current roll rate from the roll keys, degrees per tick. */
    private float rollRate;
    /** Signed speed along the nose, blocks per tick. */
    private double throttle;
    private double strafe;
    /** Straight-down speed (descent key, or nobody aboard), blocks per tick. */
    private double sink;
    /** Velocity without the sink; lags behind the nose direction. */
    private Vec3 drift = Vec3.ZERO;
    private float speed;
    private float speedO;
    private float visualRoll;
    private float visualRollO;

    /** Reads the local pilot's keys; set by the client setup, a no-op on a dedicated server. */
    public static Function<ShipEntity, ShipInput> inputReader = ship -> ShipInput.NONE;

    private final ModRegistries.ShipModel model;
    private SimpleContainer cargo;
    private final SimpleContainer fuelSlots = new SimpleContainer(2);
    /** Installed upgrades, one slot per UpgradeItem.Kind (the ordinal is the slot). Changed at a ship dock. */
    private final SimpleContainer upgrades = new SimpleContainer(UPGRADE_SLOTS);
    /** Coordinate cards; usable only with the navigation system. */
    private final SimpleContainer cards = new SimpleContainer(CARD_SLOTS);
    private final FluidTank tank = new FluidTank(ShipsConfig.FUEL_CAPACITY.getDefault(), ShipEntity::isFuel) {
        @Override
        protected void onContentsChanged() {
            syncFuel();
        }
    };

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;
    private double lerpYRot;
    private double lerpXRot;

    public ShipEntity(EntityType<? extends ShipEntity> type, Level level) {
        super(type, level);
        model = ModRegistries.modelFor(type);
        cargo = new SimpleContainer(cargoCapacity());
        this.blocksBuilding = true;
        if (!level.isClientSide) {
            entityData.set(BASE_CAPACITY, ShipsConfig.FUEL_CAPACITY.get());
            tank.setCapacity(fuelCapacity());
            this.upgrades.addListener(container -> syncUpgrades());
        }
    }

    private static TagKey<Fluid> fluidTag(String path) {
        return TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("ad_astra", path));
    }

    public static boolean isFuel(FluidStack stack) {
        for (TagKey<Fluid> tag : ROCKET_FUEL_TAGS) {
            if (stack.is(tag)) {
                return true;
            }
        }
        return false;
    }

    // ---- synced data and saving ----

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CARGO_USED, 0);
        builder.define(DOCK_NAME, "");
        builder.define(FUEL_AMOUNT, 0);
        builder.define(FUEL_FLUID, "minecraft:empty");
        builder.define(ORIENTATION, new Quaternionf());
        builder.define(MODE, MODE_NORMAL);
        builder.define(UPGRADE_BITS, 0);
        builder.define(GRAVITY_ON, false);
        builder.define(BASE_CAPACITY, ShipsConfig.FUEL_CAPACITY.getDefault());
        builder.define(DOCK_TARGET, Optional.empty());
    }

    private void syncUpgrades() {
        UpgradeItem thruster = upgrade(UpgradeItem.Kind.LAUNCH_THRUSTER);
        UpgradeItem storage = upgrade(UpgradeItem.Kind.FUEL_TANK);
        UpgradeItem economy = upgrade(UpgradeItem.Kind.FUEL_EFFICIENCY);
        entityData.set(UPGRADE_BITS, (upgrade(UpgradeItem.Kind.ANTI_GRAVITY_ENGINE) != null ? 1 : 0)
                | (upgrade(UpgradeItem.Kind.LIFE_SUPPORT) != null ? 2 : 0)
                | (upgrade(UpgradeItem.Kind.NAVIGATION) != null ? 4 : 0)
                | (thruster != null ? thruster.tier() << 3 : 0)
                | (storage != null ? storage.tier() << 6 : 0)
                | (economy != null ? economy.tier() << 9 : 0));
        tank.setCapacity(fuelCapacity());
        if (!hasAntiGravityEngine()) {
            entityData.set(GRAVITY_ON, false);
        }
    }

    public boolean hasAntiGravityEngine() {
        return (entityData.get(UPGRADE_BITS) & 1) != 0;
    }

    /** With life support the people aboard need no space suit: no oxygen, temperature or acid rain damage. */
    public boolean hasLifeSupport() {
        return (entityData.get(UPGRADE_BITS) & 2) != 0;
    }

    /** Tier of the installed launch thruster (which planets it reaches), 0 without one. */
    public int thrusterTier() {
        return (entityData.get(UPGRADE_BITS) >> 3) & 7;
    }

    public int tankTier() {
        return (entityData.get(UPGRADE_BITS) >> 6) & 7;
    }

    public int efficiencyTier() {
        return (entityData.get(UPGRADE_BITS) >> 9) & 7;
    }

    public int launchCost(FluidStack fuel) {
        return FuelEconomy.launchCost(AdAstraTravel.launchCost(fuel), efficiencyTier());
    }

    public boolean canRemoveTank() {
        int amount = level().isClientSide ? entityData.get(FUEL_AMOUNT) : tank.getFluidAmount();
        return amount <= entityData.get(BASE_CAPACITY);
    }

    public boolean antiGravityOn() {
        return hasAntiGravityEngine() && entityData.get(GRAVITY_ON);
    }

    public void toggleAntiGravity(ServerPlayer pilot) {
        if (getControllingPassenger() != pilot) {
            return;
        }
        String status;
        if (!hasAntiGravityEngine()) {
            status = "missing";
        } else if (antiGravityOn()) {
            entityData.set(GRAVITY_ON, false);
            status = "off";
        } else if (tank.isEmpty() && !pilot.getAbilities().instabuild) {
            status = "empty";
        } else {
            entityData.set(GRAVITY_ON, true);
            status = "on";
        }
        pilot.displayClientMessage(Component.translatable("message.ctcships.gravity." + status), true);
    }

    private void tickAntiGravity() {
        if (!(getControllingPassenger() instanceof ServerPlayer pilot)) {
            entityData.set(GRAVITY_ON, false);
            return;
        }
        if (antiGravityOn() && !pilot.getAbilities().instabuild) {
            burnRemainder += FuelEconomy.burnPerSecond(efficiencyTier());
            if (burnRemainder >= FuelEconomy.UNITS_PER_MB) {
                burnRemainder -= FuelEconomy.UNITS_PER_MB;
                tank.drain(1, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            }
            if (tank.isEmpty()) {
                entityData.set(GRAVITY_ON, false);
                pilot.displayClientMessage(Component.translatable("message.ctcships.gravity.empty"), true);
            }
        }
        // Powered launch and atmospheric entry use their own thrust. Local dock flight needs hover.
        if (mode() == MODE_DOCK && isGroundedByGravity()) {
            setMode(MODE_NORMAL);
            pilot.displayClientMessage(Component.translatable("message.ctcships.needs_anti_gravity"), true);
        }
    }

    /** With the navigation system the ship takes coordinate cards, whose docks appear in the dock list. */
    public boolean hasNavigation() {
        return (entityData.get(UPGRADE_BITS) & 4) != 0;
    }

    /**
     * True where the planet's gravity is too strong for the ship's own hover (config antiGravityThreshold) and no
     * anti-gravity engine is running: the ship cannot leave the ground there, and sinks if it is in the air.
     */
    public boolean isGroundedByGravity() {
        return !antiGravityOn()
                && AdAstraTravel.gravity(level()) + 0.001F >= ShipsConfig.ANTI_GRAVITY_THRESHOLD.get();
    }

    private void syncFuel() {
        if (!level().isClientSide) {
            this.entityData.set(FUEL_AMOUNT, tank.getFluidAmount());
            this.entityData.set(FUEL_FLUID, BuiltInRegistries.FLUID.getKey(tank.getFluid().getFluid()).toString());
        }
    }

    /** Fuel as the client sees it (synced from the server). */
    public FluidStack clientFuel() {
        int amount = this.entityData.get(FUEL_AMOUNT);
        Fluid fluid = BuiltInRegistries.FLUID.get(ResourceLocation.parse(this.entityData.get(FUEL_FLUID)));
        return amount <= 0 || fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
    }

    public int fuelCapacity() {
        return FuelEconomy.capacity(entityData.get(BASE_CAPACITY), tankTier());
    }

    public SimpleContainer upgrades() {
        return upgrades;
    }

    /** The installed upgrade of a kind, or null. */
    @Nullable
    public UpgradeItem upgrade(UpgradeItem.Kind kind) {
        return upgrades.getItem(kind.ordinal()).getItem() instanceof UpgradeItem item && item.kind() == kind ? item : null;
    }

    public SimpleContainer cards() {
        return cards;
    }

    // ---- owner ----

    public boolean hasOwner() {
        return owner != null;
    }

    /** The player who first placed the ship owns it, also after it was picked up. Summoned ships have no owner. */
    public void setOwner(Player player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().getName();
    }

    /** Only the owner (or an operator) may board the ship, open it or pick it up; ownerless ships are free. */
    public boolean mayUse(Player player) {
        return owner == null || owner.equals(player.getUUID()) || player.hasPermissions(2);
    }

    private void tellNotOwner(Player player) {
        player.displayClientMessage(Component.translatable("message.ctcships.ship.not_owner", ownerName), true);
    }

    // ---- flying to a dock ----

    /** The pad the dock autopilot flies to, while it is on. */
    @Nullable
    public BlockPos dockTarget() {
        return mode() == MODE_DOCK ? entityData.get(DOCK_TARGET).orElse(null) : null;
    }

    /**
     * Server: starts the trip to a dock. Close by in the same dimension (config dock.directRange) the autopilot
     * flies there. Anything else goes through space like a launch (thruster, fuel, planet tier): climb to the
     * atmosphere's edge, jump to the same height above the dock, descend onto the pad.
     */
    public void flyToDock(ServerPlayer player, GlobalPos console, DockInfo info) {
        boolean inOrbit = mode() == MODE_ORBIT;
        if (mode() != MODE_NORMAL && !inOrbit) {
            return;
        }
        if (isGroundedByGravity()) {
            player.displayClientMessage(Component.translatable("message.ctcships.needs_anti_gravity"), true);
            return;
        }
        BlockPos pad = info.pad();
        String name = DockNavigation.displayName(info);
        boolean sameDimension = console.dimension() == level().dimension();
        double distance = Math.sqrt(Math.pow(pad.getX() + 0.5 - getX(), 2) + Math.pow(pad.getZ() + 0.5 - getZ(), 2));
        if (sameDimension && !inOrbit && distance <= ShipsConfig.DOCK_DIRECT_RANGE.get()) {
            entityData.set(DOCK_NAME, name);
            entityData.set(DOCK_TARGET, Optional.of(pad));
            setMode(MODE_DOCK);
            player.displayClientMessage(Component.translatable("message.ctcships.dock.flying", name), true);
            return;
        }
        net.minecraft.server.level.ServerLevel target = player.server.getLevel(console.dimension());
        if (target == null) {
            return;
        }
        if (thrusterTier() <= 0) {
            player.displayClientMessage(Component.translatable("message.ctcships.needs_thruster"), true);
            return;
        }
        if (!sameDimension && AdAstraTravel.planetTier(target) > thrusterTier()) {
            player.displayClientMessage(Component.translatable("message.ctcships.dock.tier",
                    AdAstraTravel.planetTier(target)), true);
            return;
        }
        pendingDock = GlobalPos.of(console.dimension(), pad);
        if (inOrbit) {
            entityData.set(DOCK_NAME, name);
            arriveAboveDock();
            return;
        }
        if (!AdAstraTravel.canLaunchFrom(level())) {
            pendingDock = null;
            player.displayClientMessage(Component.translatable("message.ctcships.cannot_launch_here"), true);
            return;
        }
        if (!payLaunch(player)) {
            pendingDock = null;
            return;
        }
        entityData.set(DOCK_NAME, name);
        setMode(MODE_CLIMB);
        player.displayClientMessage(Component.translatable("message.ctcships.dock.launching", name), true);
    }

    /** Takes the launch fuel (not in creative mode). False, with a message, if there is not enough. */
    private boolean payLaunch(ServerPlayer player) {
        if (player.getAbilities().instabuild) {
            return true;
        }
        int cost = launchCost(tank.getFluid());
        if (tank.getFluidAmount() < cost) {
            player.displayClientMessage(Component.translatable("message.ctcships.not_enough_fuel",
                    tank.getFluidAmount(), cost), true);
            return false;
        }
        tank.drain(cost, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        return true;
    }

    /** Server, at the atmosphere's edge: jumps to the same height above the pending dock and lets the autopilot land. */
    private void arriveAboveDock() {
        String name = dockName();
        GlobalPos dock = pendingDock;
        pendingDock = null;
        net.minecraft.server.level.ServerLevel target = dock == null || getServer() == null ? null : getServer().getLevel(dock.dimension());
        if (target == null) {
            setMode(MODE_NORMAL);
            return;
        }
        Vec3 pos = new Vec3(dock.pos().getX() + 0.5, AdAstraTravel.atmosphereLeave(), dock.pos().getZ() + 0.5);
        boolean powered = antiGravityOn();
        Entity moved = changeDimension(new net.minecraft.world.level.portal.DimensionTransition(
                target, pos, Vec3.ZERO, getYRot(), 0.0F, net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));
        if (moved instanceof ShipEntity ship) {
            ship.entityData.set(GRAVITY_ON, powered && ship.hasAntiGravityEngine());
            ship.entityData.set(DOCK_NAME, name);
            ship.entityData.set(DOCK_TARGET, Optional.of(dock.pos()));
            ship.setMode(MODE_DOCK);
        }
    }

    /** Server: the pilot's client reports that the dock autopilot gave up (blocked) or was switched off. */
    public void abortDockFlight(ServerPlayer player, boolean blocked) {
        if (mode() == MODE_DOCK) {
            setMode(MODE_NORMAL);
            player.displayClientMessage(Component.translatable(
                    blocked ? "message.ctcships.dock.blocked" : "message.ctcships.dock.cancelled"), true);
        }
    }

    /**
     * Client: one tick of the dock autopilot. Three legs, so terrain in between does not matter: straight up to
     * above everything on the way, level to above the pad, straight down onto it. Whatever blocks a leg for two
     * seconds (a roof over the ship or over the pad) ends the autopilot; the pilot takes over.
     */
    private void flyToDockTick() {
        BlockPos pad = entityData.get(DOCK_TARGET).orElse(null);
        if (pad == null || autopilotReported) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        ShipInput input = inputReader.apply(this);
        if (input.forward() != 0 || input.descend()) {
            autopilotReported = true;
            actionSender.accept(com.cogstocosmos.ships.network.ShipActionPayload.DOCK_ABORT);
            return;
        }
        double targetX = pad.getX() + 0.5;
        double targetZ = pad.getZ() + 0.5;
        double targetY = pad.getY() + 1.0;
        double dx = targetX - getX();
        double dz = targetZ - getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (Double.isNaN(dockCruiseY)) {
            dockCruiseY = cruiseAltitude(dx, dz, horizontal, targetY);
        }
        Vec3 desired = Vec3.ZERO;
        double desiredSink;
        if (horizontal > 0.15) {
            if (getY() < dockCruiseY - 0.3) {
                desiredSink = -Math.min(0.6, (dockCruiseY - getY()) * 0.15 + 0.05);
            } else {
                desiredSink = 0;
                double cruise = Math.min(maxForwardSpeed() * 0.8, horizontal * 0.08 + 0.03);
                desired = new Vec3(dx / horizontal * cruise, 0, dz / horizontal * cruise);
                if (horizontal > 2) {
                    autoYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
                }
            }
        } else {
            double remaining = getY() - targetY;
            desiredSink = Mth.clamp(remaining * 0.05, 0.06, remaining > 80 ? ENTRY_SPEED : 0.5);
            desired = new Vec3(dx * 0.5, 0, dz * 0.5);
        }
        throttle = 0;
        strafe = 0;
        drift = drift.add(desired.subtract(drift).scale(0.2));
        sink = approach(sink, desiredSink, 0.05);
        Vec3 before = position();
        Vec3 velocity = drift.add(0, -sink, 0);
        setDeltaMovement(velocity);
        move(MoverType.SELF, velocity);

        // Landed means standing on the pad itself, not on something built above it
        if (horizontal <= 0.15 && onGround() && getY() - targetY < 0.1) {
            autopilotReported = true;
            sink = 0;
            drift = Vec3.ZERO;
            entryDoneSender.accept(this);
        } else if (position().distanceToSqr(before) < 1.0E-5) {
            if (++stuckTicks > 40) {
                autopilotReported = true;
                sink = 0;
                drift = Vec3.ZERO;
                actionSender.accept(com.cogstocosmos.ships.network.ShipActionPayload.DOCK_BLOCKED);
            }
        } else {
            stuckTicks = 0;
        }
        orientationSender.accept(this);
    }

    /** Height to fly at: above the highest block under the ship's path (3 blocks to each side), never below now. */
    private double cruiseAltitude(double dx, double dz, double horizontal, double targetY) {
        double needed = targetY + 4;
        int steps = Math.max(1, (int) horizontal);
        for (int i = 0; i <= steps; i++) {
            double x = getX() + dx * i / steps;
            double z = getZ() + dz * i / steps;
            for (int side = -3; side <= 3; side += 3) {
                double sx = horizontal < 0.01 ? 0 : -dz / horizontal * side;
                double sz = horizontal < 0.01 ? 0 : dx / horizontal * side;
                needed = Math.max(needed, 3 + level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                        Mth.floor(x + sx), Mth.floor(z + sz)));
            }
        }
        return Math.max(getY(), needed);
    }

    public double maxForwardSpeed() {
        return ShipsConfig.FORWARD_SPEED.get() * model.speedFactor();
    }

    public String modelId() {
        return model.id();
    }

    public int cargoUsed() {
        return entityData.get(CARGO_USED);
    }

    public String dockName() {
        return entityData.get(DOCK_NAME);
    }

    public int cargoCapacity() {
        return model.cargoRows() * 9;
    }

    // Old Kingfishers may still have cargo in the former third row.
    private int visibleCargoSize() {
        for (int i = cargoCapacity(); i < cargo.getContainerSize(); i++) {
            if (!cargo.getItem(i).isEmpty()) {
                return cargo.getContainerSize();
            }
        }
        return cargoCapacity();
    }

    public SimpleContainer cargo() {
        return cargo;
    }

    public SimpleContainer fuelSlots() {
        return fuelSlots;
    }

    public FluidTank tank() {
        return tank;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        loadShipData(tag, registryAccess());
        // Ships load level (pilots leave level ships); only the heading is kept
        orientation.rotationY((float) Math.toRadians(-getYRot()));
        prevOrientation.set(orientation);
        entityData.set(ORIENTATION, new Quaternionf(orientation));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        saveShipData(tag, registryAccess());
    }

    /** Everything that travels with the ship item when it is picked up. */
    public void saveShipData(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Cargo", ContainerHelper.saveAllItems(new CompoundTag(), cargo.getItems(), registries));
        tag.putInt("GravityBurnRemainder", burnRemainder);
        tag.put("FuelSlots", ContainerHelper.saveAllItems(new CompoundTag(), fuelSlots.getItems(), registries));
        tag.put("Fuel", tank.writeToNBT(registries, new CompoundTag()));
        tag.put("Upgrades", ContainerHelper.saveAllItems(new CompoundTag(), upgrades.getItems(), registries));
        // The owner stays with the ship item: picking the ship up and placing it again does not change it
        if (owner != null) {
            tag.putUUID("Owner", owner);
            tag.putString("OwnerName", ownerName);
        }
        tag.put("Cards", ContainerHelper.saveAllItems(new CompoundTag(), cards.getItems(), registries));
    }

    public void loadShipData(CompoundTag tag, HolderLookup.Provider registries) {
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        if (tag.contains("Cargo")) {
            if (cargoCapacity() < LEGACY_CARGO_SIZE) {
                cargo = new SimpleContainer(LEGACY_CARGO_SIZE);
            }
            loadContainer(cargo, tag.getCompound("Cargo"), registries);
            if (visibleCargoSize() < cargo.getContainerSize()) {
                SimpleContainer compact = new SimpleContainer(cargoCapacity());
                for (int i = 0; i < cargoCapacity(); i++) {
                    compact.setItem(i, cargo.getItem(i));
                }
                cargo = compact;
            }
        }
        burnRemainder = Mth.clamp(tag.getInt("GravityBurnRemainder"), 0, FuelEconomy.UNITS_PER_MB - 1);
        if (tag.contains("FuelSlots")) {
            loadContainer(fuelSlots, tag.getCompound("FuelSlots"), registries);
        }
        if (tag.contains("Cards")) {
            loadContainer(cards, tag.getCompound("Cards"), registries);
        }
        if (tag.contains("Upgrades")) {
            loadContainer(upgrades, tag.getCompound("Upgrades"), registries);
        }
        syncUpgrades();
        if (tag.contains("Fuel")) {
            tank.readFromNBT(registries, tag.getCompound("Fuel"));
        }
        syncFuel();
    }

    private static void loadContainer(SimpleContainer container, CompoundTag tag, HolderLookup.Provider registries) {
        NonNullList<ItemStack> items = NonNullList.withSize(container.getContainerSize(), ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        for (int i = 0; i < items.size(); i++) {
            container.setItem(i, items.get(i));
        }
    }

    // ---- riding ----

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().isEmpty();
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        // Middle of the hull, so the third-person camera circles the ship; the pilot is not drawn
        return new Vec3(0.0, 0.8, 0.0);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        // Step out to the left of the ship, or on top if that is blocked
        Vec3 side = Vec3.directionFromRotation(0, getYRot() - 90).scale(getBbWidth() / 2 + 0.6);
        Vec3 out = position().add(side);
        if (level().noCollision(passenger, passenger.getBoundingBox().move(out.subtract(passenger.position())))) {
            return out;
        }
        return new Vec3(getX(), getBoundingBox().maxY, getZ());
    }

    /** Leave key: the only way out (Shift descends). */
    public void leave(ServerPlayer player) {
        player.stopRiding();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!level().isClientSide && !mayUse(player)) {
            tellNotOwner(player);
            return InteractionResult.CONSUME;
        }
        if (player.isSecondaryUseActive()) {
            if (player instanceof ServerPlayer serverPlayer) {
                openMenu(serverPlayer);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (player.getVehicle() == this || !canAddPassenger(player)) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide) {
            return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    public void openMenu(ServerPlayer player) {
        int size = visibleCargoSize();
        player.openMenu(new SimpleMenuProvider((id, inventory, p) ->
                new ShipMenu(id, inventory, this, size, cargoCapacity()), getDisplayName()), buf -> {
            buf.writeVarInt(getId());
            buf.writeVarInt(size);
            buf.writeVarInt(cargoCapacity());
        });
    }

    // ---- breaking and picking up ----

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Sneak + attack with nobody aboard picks the ship up as an item that keeps cargo and fuel. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved() || isInvulnerableTo(source)) {
            return false;
        }
        if (source.getEntity() instanceof Player player && player.isShiftKeyDown() && !isVehicle()) {
            return pickUp(player);
        }
        return false;
    }

    /**
     * Server: turns the ship into an item in the player's inventory (dropped if it is full). Only for the owner;
     * anyone aboard is put down first. Used by sneak + attack and by the button in the ship GUI.
     */
    public boolean pickUp(Player player) {
        if (level().isClientSide || isRemoved()) {
            return false;
        }
        if (!mayUse(player)) {
            tellNotOwner(player);
            return false;
        }
        ejectPassengers();
        ItemStack stack = toItem();
        if (!player.getInventory().add(stack)) {
            spawnAtLocation(stack);
        }
        playSound(SoundEvents.ITEM_PICKUP, 1.0F, 1.0F);
        discard();
        return true;
    }

    public ItemStack toItem() {
        ItemStack stack = new ItemStack(model.item().get());
        CompoundTag data = new CompoundTag();
        saveShipData(data, registryAccess());
        stack.set(ModRegistries.SHIP_DATA.get(), CustomData.of(data));
        if (hasCustomName()) {
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, getCustomName());
        }
        return stack;
    }

    @Override
    public void remove(RemovalReason reason) {
        // Killed by a command or the void: spill what it carried instead of deleting it
        if (reason == RemovalReason.KILLED && !level().isClientSide) {
            Containers.dropContents(level(), blockPosition(), cargo);
            Containers.dropContents(level(), blockPosition(), fuelSlots);
            Containers.dropContents(level(), blockPosition(), upgrades);
            Containers.dropContents(level(), blockPosition(), cards);
        }
        super.remove(reason);
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(model.item().get());
    }

    // ---- ticking and flight ----

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && isVehicle() && tickCount % 5 == 0) {
            int occupied = 0;
            for (ItemStack stack : cargo.getItems()) {
                if (!stack.isEmpty()) {
                    occupied++;
                }
            }
            entityData.set(CARGO_USED, occupied);
        }
        prevOrientation.set(orientation);
        if (isControlledByLocalInstance()) {
            lerpSteps = 0;
            syncPacketPositionCodec(getX(), getY(), getZ());
            fly();
        } else {
            tickLerp();
        }
        if (!level().isClientSide) {
            tickAntiGravity();
            if (tank.getFluidAmount() < tank.getCapacity()) {
                transferFuelItems();
            }
            serverTravelTick();
        } else {
            clientEffects();
        }
    }

    /**
     * One tick of movement, on whoever controls the ship: the pilot's client, or the server when nobody is aboard.
     *
     * <p>Forward speed is a throttle that builds up and bleeds off slowly; the velocity follows the nose with a
     * little drift. There is no climb/descend key: the ship goes where the nose points. The descent key sinks it
     * straight down, and an empty ship in the air sinks by itself until it stands on the ground.
     */
    private void fly() {
        boolean piloted = getControllingPassenger() instanceof Player;
        if (piloted && isAutopilot()) {
            flyAutopilot();
            return;
        }
        ShipInput input = piloted ? inputReader.apply(this) : ShipInput.NONE;
        boolean grounded = isGroundedByGravity();
        boolean descending = !piloted || input.descend() || grounded;
        double maxSpeed = maxForwardSpeed();

        // Throttle: W speeds up, S brakes and then reverses, nothing held coasts down
        double accel = ShipsConfig.THRUST_ACCELERATION.get();
        if (descending) {
            throttle = approach(throttle, 0, ShipsConfig.BRAKE_DECELERATION.get());
        } else if (input.forward() > 0) {
            throttle = approach(throttle, maxSpeed, throttle < 0 ? ShipsConfig.BRAKE_DECELERATION.get() : accel);
        } else if (input.forward() < 0) {
            throttle = approach(throttle, -maxSpeed * 0.3, throttle > 0 ? ShipsConfig.BRAKE_DECELERATION.get() : accel);
        } else {
            throttle = approach(throttle, 0, ShipsConfig.COAST_DECELERATION.get());
        }
        strafe += ((grounded ? 0 : input.left()) * ShipsConfig.STRAFE_SPEED.get() - strafe) * ShipsConfig.ACCELERATION.get();
        // A cancelled launch (sink < 0: still rising) stops faster than a descent does
        sink = approach(sink, descending && !onGround() ? ShipsConfig.DESCENT_SPEED.get() : 0, sink < 0 ? 0.08 : 0.03);

        // The velocity turns towards the nose a little late: the ship drifts through turns
        Vec3 desired = axis(0, 0, 1).scale(throttle).add(axis(1, 0, 0).scale(strafe));
        drift = drift.add(desired.subtract(drift).scale(ShipsConfig.GRIP.get()));
        Vec3 velocity = drift.add(0, -sink, 0);

        if (velocity.lengthSqr() < 1.0E-6) {
            setDeltaMovement(Vec3.ZERO);
            // A parked ship still checks now and then that the ground is still there
            if (!piloted && tickCount % 20 == 0) {
                move(MoverType.SELF, new Vec3(0, -0.05, 0));
            }
        } else {
            setDeltaMovement(velocity);
            move(MoverType.SELF, velocity);
            if (horizontalCollision) {
                throttle *= 0.5;
                strafe *= 0.5;
                drift = drift.scale(0.5);
            }
            if (onGround()) {
                sink = 0;
            }
        }

        if (piloted && level().isClientSide) {
            orientationSender.accept(this);
        }
    }

    /** Climb after launch and descent after arrival: straight up or down, no pilot input. */
    private void flyAutopilot() {
        if (mode() == MODE_DOCK) {
            flyToDockTick();
            return;
        }
        throttle = 0;
        strafe = 0;
        drift = drift.scale(0.9);
        if (mode() == MODE_CLIMB) {
            sink = approach(sink, -CLIMB_SPEED, 0.04);
        } else {
            int ground = level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                    getBlockX(), getBlockZ());
            double remaining = getY() - (ground + ENTRY_HANDOVER_HEIGHT);
            sink = approach(sink, Mth.clamp(remaining * 0.04, 0.25, ENTRY_SPEED), 0.05);
            if ((remaining <= 0.5 || onGround()) && !entryDoneSent) {
                entryDoneSent = true;
                entryDoneSender.accept(this);
            }
        }
        Vec3 velocity = drift.add(0, -sink, 0);
        setDeltaMovement(velocity);
        move(MoverType.SELF, velocity);
        if (level().isClientSide) {
            orientationSender.accept(this);
        }
    }

    // ---- travel between planets ----

    public int mode() {
        return entityData.get(MODE);
    }

    public boolean isAutopilot() {
        int mode = mode();
        return mode == MODE_CLIMB || mode == MODE_ENTRY || mode == MODE_DOCK;
    }

    private void setMode(int mode) {
        if (mode == MODE_NORMAL) {
            entityData.set(DOCK_NAME, "");
            pendingDock = null;
        }
        if (mode != MODE_DOCK) {
            entityData.set(DOCK_TARGET, Optional.empty());
        }
        entityData.set(MODE, mode);
        modeTicks = 0;
    }

    /** Travel key, on the server. */
    public void requestTravel(ServerPlayer player) {
        switch (mode()) {
            case MODE_CLIMB -> {
                setMode(MODE_NORMAL);
                player.displayClientMessage(Component.translatable("message.ctcships.launch_cancelled"), true);
            }
            case MODE_ORBIT -> AdAstraTravel.openPlanetSelection(player);
            case MODE_NORMAL -> {
                if (!AdAstraTravel.canLaunchFrom(level())) {
                    player.displayClientMessage(Component.translatable("message.ctcships.cannot_launch_here"), true);
                    return;
                }
                if (isGroundedByGravity()) {
                    player.displayClientMessage(Component.translatable("message.ctcships.needs_anti_gravity"), true);
                    return;
                }
                if (thrusterTier() <= 0) {
                    player.displayClientMessage(Component.translatable("message.ctcships.needs_thruster"), true);
                    return;
                }
                if (!payLaunch(player)) {
                    return;
                }
                setMode(MODE_CLIMB);
                player.displayClientMessage(Component.translatable("message.ctcships.launching"), true);
            }
            default -> {
            }
        }
    }

    /** The pilot's client reports that the entry autopilot reached its hand-over height. */
    public void finishEntry() {
        if (mode() == MODE_DOCK && getControllingPassenger() instanceof Player pilot) {
            pilot.displayClientMessage(Component.translatable("message.ctcships.dock.arrived"), true);
        }
        if (mode() == MODE_ENTRY || mode() == MODE_DOCK) {
            setMode(MODE_NORMAL);
        }
    }

    private void serverTravelTick() {
        int mode = mode();
        if (mode == MODE_NORMAL) {
            return;
        }
        modeTicks++;
        int leave = AdAstraTravel.atmosphereLeave();
        if (!(getControllingPassenger() instanceof ServerPlayer pilot)) {
            setMode(MODE_NORMAL);
        } else if (mode == MODE_CLIMB && getY() >= leave) {
            if (pendingDock != null) {
                arriveAboveDock();
            } else {
                setMode(MODE_ORBIT);
                AdAstraTravel.openPlanetSelection(pilot);
            }
        } else if (mode == MODE_ORBIT && getY() < leave - 40) {
            // Came back down without travelling: the next launch costs fuel again
            setMode(MODE_NORMAL);
        } else if (mode == MODE_ENTRY && modeTicks > 20 * 90) {
            setMode(MODE_NORMAL);
        }
    }

    /** Whether the pilot may pick this planet in the planet selection. */
    public boolean canTravelTo(Player player, earth.terrarium.adastra.api.planets.Planet planet) {
        // Unlike Ad Astra's rockets, creative mode does not lift the limits: the ship's upgrades always count
        return mode() == MODE_ORBIT && thrusterTier() >= planet.tier() && !AdAstraTravel.isDisabled(planet);
    }

    /** Moves the ship and everyone aboard to another dimension (or place), then lets the entry autopilot land. */
    public void travelTo(net.minecraft.server.level.ServerLevel target, Vec3 pos) {
        int[] arrival = ShipsConfig.arrivalPoint(target.dimension().location());
        if (arrival != null) {
            pos = new Vec3(arrival[0] + 0.5, pos.y, arrival[1] + 0.5);
        }
        boolean powered = antiGravityOn();
        Entity moved = changeDimension(new net.minecraft.world.level.portal.DimensionTransition(
                target, pos, Vec3.ZERO, getYRot(), 0.0F, net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));
        if (moved instanceof ShipEntity ship) {
            ship.entityData.set(GRAVITY_ON, powered && ship.hasAntiGravityEngine());
            ship.setMode(AdAstraTravel.isSpace(target) ? MODE_NORMAL : MODE_ENTRY);
        }
    }

    private static double approach(double value, double target, double step) {
        return value < target ? Math.min(value + step, target) : Math.max(value - step, target);
    }

    /** Client: speed, visual tilt and exhaust, from how the ship actually moved this tick (any viewer). */
    private void clientEffects() {
        Vec3 moved = new Vec3(getX() - xo, getY() - yo, getZ() - zo);
        speedO = speed;
        speed += ((float) moved.length() - speed) * 0.5F;
        // Lean into sideways movement (drift and strafing); positive = right wing down
        float sideways = (float) moved.dot(axis(1, 0, 0));
        visualRollO = visualRoll;
        visualRoll += (Mth.clamp(-sideways * 35.0F, -18.0F, 18.0F) - visualRoll) * 0.2F;

        if (speed > 0.06F) {
            Vec3 back = axis(0, 0, -1);
            int count = speed > 0.5F ? 2 : 1;
            for (int side = -1; side <= 1; side += 2) {
                Vec3 nozzle = modelPoint(side * 0.96F, 0.95F, -3.2F);
                for (int i = 0; i < count; i++) {
                    level().addParticle(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME,
                            nozzle.x + (random.nextDouble() - 0.5) * 0.3,
                            nozzle.y + (random.nextDouble() - 0.5) * 0.3,
                            nozzle.z + (random.nextDouble() - 0.5) * 0.3,
                            back.x * 0.15 + moved.x * 0.5, back.y * 0.15 + moved.y * 0.5, back.z * 0.15 + moved.z * 0.5);
                }
            }
        }
    }

    /** A point of the model (ship space, blocks, y from the bottom) in the world. */
    public Vec3 modelPoint(float x, float y, float z) {
        Vector3f v = orientation.transform(new Vector3f(x, y - MODEL_PIVOT, z));
        return new Vec3(getX() + v.x, getY() + MODEL_PIVOT + v.y, getZ() + v.z);
    }

    /** Speed in blocks per tick, smoothed, for the HUD, sound and camera. */
    public float speed(float partialTick) {
        return Mth.lerp(partialTick, speedO, speed);
    }

    /** Extra roll drawn on top of the real orientation, degrees. */
    public float visualRoll(float partialTick) {
        return Mth.lerp(partialTick, visualRollO, visualRoll);
    }

    /** True while the ship sinks straight down (descent key, or nobody aboard). */
    public boolean isSinking() {
        return sink > 0.01;
    }

    // ---- orientation ----
    // The ship has a full 3D orientation: a rotation from ship space (nose +Z, up +Y, left +X) to the world.
    // The pilot's client changes it (mouse turns about the ship's own axes, roll keys, banking, auto-level)
    // and sends it to the server, which shares it with everyone else through ORIENTATION.

    public Quaternionf orientation() {
        return orientation;
    }

    /** Orientation between the last two ticks, for rendering. The pilot sees the latest one. */
    public Quaternionf renderOrientation(float partialTick) {
        if (isControlledByLocalInstance()) {
            return new Quaternionf(orientation);
        }
        return new Quaternionf(prevOrientation).slerp(orientation, partialTick);
    }

    /** A ship-space direction in world space. */
    public Vec3 axis(float x, float y, float z) {
        Vector3f v = orientation.transform(new Vector3f(x, y, z));
        return new Vec3(v.x, v.y, v.z);
    }

    /** Mouse movement of the pilot, in degrees (already scaled like vanilla's look). Client only. */
    public void turn(float yawDegrees, float pitchDegrees) {
        if (isAutopilot()) {
            return;
        }
        orientation.rotateY((float) Math.toRadians(-yawDegrees))
                .rotateX((float) Math.toRadians(pitchDegrees));
        // Bank into turns: roll towards the side the ship turns to
        float bank = ShipsConfig.BANKING.get().floatValue();
        if (bank > 0) {
            // Only this lean is taken back after the turn; roll the pilot set with the roll keys stays
            float lean = Mth.clamp(bankRoll + yawDegrees * bank, -40, 40) - bankRoll;
            bankRoll += lean;
            orientation.rotateZ((float) Math.toRadians(lean));
        }
        if (Math.abs(yawDegrees) > 0.05F) {
            turnCooldown = 6;
        }
        orientation.normalize();
        syncRotationFields();
    }

    /**
     * Roll keys, auto-level and levelling for descent, once per rendered frame on the pilot's client
     * (per tick it would look like 20 steps a second).
     *
     * @param dt time since the last frame, in ticks
     */
    public void steerFrame(ShipInput input, float dt) {
        if (dt <= 0) {
            return;
        }
        dt = Math.min(dt, 3);
        if (isAutopilot()) {
            // Nose up for the climb, a little down for the descent, on the heading the ship had
            float pitch = mode() == MODE_CLIMB ? -70 : mode() == MODE_DOCK ? 0 : 20;
            Quaternionf target = new Quaternionf().rotationY((float) Math.toRadians(-autoYaw))
                    .rotateX((float) Math.toRadians(pitch));
            orientation.slerp(target, 1 - (float) Math.pow(0.95, dt)).normalize();
            rollRate = 0;
            syncRotationFields();
            return;
        }
        // Roll has a little inertia: it spins up and down instead of starting and stopping at once
        float targetRate = input.roll() * ShipsConfig.ROLL_SPEED.get().floatValue();
        rollRate += (targetRate - rollRate) * (1 - (float) Math.pow(0.75, dt));
        if (Math.abs(rollRate) > 0.01F) {
            orientation.rotateZ((float) Math.toRadians(rollRate * dt));
        }
        turnCooldown = Math.max(0, turnCooldown - dt);
        if (turnCooldown <= 0 && bankRoll != 0) {
            // The turn is over: ease out of the lean it caused
            float back = Math.abs(bankRoll) < 0.05F ? bankRoll : bankRoll * (1 - (float) Math.pow(0.93, dt));
            bankRoll -= back;
            orientation.rotateZ((float) Math.toRadians(-back));
        }

        if (input.descend() || isGroundedByGravity()) {
            // Come level (pitch and roll) while sinking
            float yaw = (float) Math.atan2(-axis(0, 0, 1).x, axis(0, 0, 1).z);
            orientation.slerp(new Quaternionf().rotationY(-yaw), 1 - (float) Math.pow(0.92, dt));
            levelIdle = 0;
        } else if (input.roll() == 0 && turnCooldown <= 0 && input.forward() == 0 && input.left() == 0
                && getDeltaMovement().lengthSqr() < 0.03 * 0.03) {
            // Wings come level only once the ship has stood still, untouched, for a while; then gently:
            // the pull fades in over a second and never turns faster than 1.5 degrees per tick
            levelIdle += dt;
            float level = ShipsConfig.AUTO_LEVEL.get().floatValue();
            float roll = rollDegrees(orientation);
            float ease = Mth.clamp((levelIdle - ShipsConfig.AUTO_LEVEL_DELAY.get()) / 20.0F, 0, 1);
            if (level > 0 && ease > 0 && Math.abs(roll) > 0.02F) {
                float step = roll * (1 - (float) Math.pow(1 - level, dt)) * ease;
                orientation.rotateZ((float) Math.toRadians(-Mth.clamp(step, -1.5F * dt, 1.5F * dt)));
            }
        } else {
            levelIdle = 0;
        }
        orientation.normalize();
        syncRotationFields();
    }

    /** Server: the pilot's client reports the orientation it flies with. */
    public void setOrientationFromPilot(Quaternionf q) {
        if (Float.isFinite(q.x) && Float.isFinite(q.y) && Float.isFinite(q.z) && Float.isFinite(q.w) && q.lengthSquared() > 0.5F) {
            orientation.set(q).normalize();
            syncRotationFields();
            entityData.set(ORIENTATION, new Quaternionf(orientation));
        }
    }

    /** Keeps vanilla's yaw/pitch (and the pilot's view) in step with the nose. */
    private void syncRotationFields() {
        Vec3 fwd = axis(0, 0, 1);
        float yaw = (float) Math.toDegrees(Math.atan2(-fwd.x, fwd.z));
        float pitch = (float) Math.toDegrees(Math.asin(Mth.clamp(-fwd.y, -1, 1)));
        setYRot(yaw);
        setXRot(pitch);
        if (level().isClientSide && getControllingPassenger() instanceof Player pilot) {
            // Shift the previous-tick values too (as vanilla's Entity.turn does): the camera position is
            // interpolated between them, and would otherwise jump back every tick
            float dYaw = Mth.wrapDegrees(yaw - pilot.getYRot());
            float dPitch = pitch - pilot.getXRot();
            pilot.setYRot(pilot.getYRot() + dYaw);
            pilot.yRotO += dYaw;
            pilot.setXRot(pitch);
            pilot.xRotO += dPitch;
            pilot.setYHeadRot(pilot.getYRot());
            pilot.yHeadRotO = pilot.yRotO;
        }
    }

    /** Roll about the nose, degrees, positive = right wing down; 0 when wings are level. */
    public static float rollDegrees(Quaternionf q) {
        Vector3f fwd = q.transform(new Vector3f(0, 0, 1));
        Vector3f up = q.transform(new Vector3f(0, 1, 0));
        float yaw = (float) Math.atan2(-fwd.x, fwd.z);
        float pitch = (float) Math.asin(Mth.clamp(-fwd.y, -1, 1));
        Quaternionf noRoll = new Quaternionf().rotationY(-yaw).rotateX(pitch);
        Vector3f up0 = noRoll.transform(new Vector3f(0, 1, 0));
        Vector3f left0 = noRoll.transform(new Vector3f(1, 0, 0));
        return (float) Math.toDegrees(Math.atan2(-up.dot(left0), up.dot(up0)));
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!level().isClientSide) {
            entityData.set(GRAVITY_ON, false);
        }
        // Empty ships sit level, facing where the nose pointed, and sink to the ground (see fly())
        throttle = 0;
        strafe = 0;
        rollRate = 0;
        drift = Vec3.ZERO;
        orientation.rotationY((float) Math.toRadians(-getYRot()));
        prevOrientation.set(orientation);
        setXRot(0);
        if (!level().isClientSide) {
            entityData.set(ORIENTATION, new Quaternionf(orientation));
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key == ORIENTATION && level().isClientSide && !isControlledByLocalInstance()) {
            orientation.set(entityData.get(ORIENTATION));
        }
        if ((key == MODE || key == DOCK_TARGET) && level().isClientSide) {
            dockCruiseY = Double.NaN;
            stuckTicks = 0;
            autopilotReported = false;
        }
        if (key == MODE && level().isClientSide) {
            autoYaw = getYRot();
            entryDoneSent = false;
        }
    }

    private void transferFuelItems() {
        ItemStack in = fuelSlots.getItem(FUEL_IN);
        if (in.isEmpty()) {
            return;
        }
        ItemStack one = in.copyWithCount(1);
        FluidActionResult result = FluidUtil.tryEmptyContainer(one, tank, tank.getSpace(), null, false);
        if (!result.isSuccess()) {
            return;
        }
        ItemStack emptied = result.getResult();
        ItemStack out = fuelSlots.getItem(FUEL_OUT);
        boolean fits = emptied.isEmpty() || out.isEmpty()
                || (ItemStack.isSameItemSameComponents(out, emptied) && out.getCount() + emptied.getCount() <= out.getMaxStackSize());
        if (!fits) {
            return;
        }
        FluidUtil.tryEmptyContainer(one, tank, tank.getSpace(), null, true);
        in.shrink(1);
        fuelSlots.setItem(FUEL_IN, in);
        if (!emptied.isEmpty()) {
            if (out.isEmpty()) {
                fuelSlots.setItem(FUEL_OUT, emptied);
            } else {
                out.grow(emptied.getCount());
                fuelSlots.setItem(FUEL_OUT, out);
            }
        }
    }

    // ---- smooth movement on other clients ----

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpYRot = yRot;
        this.lerpXRot = xRot;
        this.lerpSteps = 10;
    }

    @Override
    public double lerpTargetX() {
        return lerpSteps > 0 ? lerpX : getX();
    }

    @Override
    public double lerpTargetY() {
        return lerpSteps > 0 ? lerpY : getY();
    }

    @Override
    public double lerpTargetZ() {
        return lerpSteps > 0 ? lerpZ : getZ();
    }

    @Override
    public float lerpTargetYRot() {
        return lerpSteps > 0 ? (float) lerpYRot : getYRot();
    }

    @Override
    public float lerpTargetXRot() {
        return lerpSteps > 0 ? (float) lerpXRot : getXRot();
    }

    private void tickLerp() {
        if (lerpSteps > 0) {
            lerpPositionAndRotationStep(lerpSteps, lerpX, lerpY, lerpZ, lerpYRot, lerpXRot);
            lerpSteps--;
        }
    }

    @Override
    public Component getDisplayName() {
        return hasCustomName() ? super.getDisplayName() : getType().getDescription();
    }

    @Override
    public BlockPos getOnPos() {
        return blockPosition().below();
    }
}
