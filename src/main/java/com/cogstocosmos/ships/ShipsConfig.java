package com.cogstocosmos.ships;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Common config (config/ctcships-common.toml). */
public final class ShipsConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue FUEL_CAPACITY;
    public static final ModConfigSpec.DoubleValue FORWARD_SPEED;
    public static final ModConfigSpec.DoubleValue STRAFE_SPEED;
    public static final ModConfigSpec.DoubleValue DESCENT_SPEED;
    public static final ModConfigSpec.DoubleValue THRUST_ACCELERATION;
    public static final ModConfigSpec.DoubleValue COAST_DECELERATION;
    public static final ModConfigSpec.DoubleValue BRAKE_DECELERATION;
    public static final ModConfigSpec.DoubleValue GRIP;
    public static final ModConfigSpec.DoubleValue ACCELERATION;
    public static final ModConfigSpec.DoubleValue ANTI_GRAVITY_THRESHOLD;
    public static final ModConfigSpec.IntValue DOCK_SCAN_RADIUS;
    public static final ModConfigSpec.IntValue DOCK_DIRECT_RANGE;
    public static final ModConfigSpec.DoubleValue ROLL_SPEED;
    public static final ModConfigSpec.DoubleValue BANKING;
    public static final ModConfigSpec.DoubleValue AUTO_LEVEL;
    public static final ModConfigSpec.IntValue AUTO_LEVEL_DELAY;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> ARRIVAL_POINTS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.push("fuel");
        FUEL_CAPACITY = b.comment("Base tank capacity in mB before upgrades. Launch cost uses the Ad Astra base rate before efficiency discounts.")
                .defineInRange("capacity", 6000, 1000, 1_000_000);
        b.pop();

        b.push("flight");
        FORWARD_SPEED = b.comment("Top speed along the nose (W), in blocks per tick. Reverse (S) is 30% of it.")
                .defineInRange("forwardSpeed", 1.0, 0.05, 5.0);
        STRAFE_SPEED = b.comment("Top sideways speed (A/D), in blocks per tick.")
                .defineInRange("strafeSpeed", 0.6, 0.05, 5.0);
        DESCENT_SPEED = b.comment("Straight-down speed with the descent key, and of an empty ship sinking to the ground, in blocks per tick.")
                .defineInRange("descentSpeed", 0.45, 0.05, 5.0);
        THRUST_ACCELERATION = b.comment("Speed gained per tick while W is held (blocks per tick, per tick). 0.02 = about 2.5 s to top speed.")
                .defineInRange("thrustAcceleration", 0.02, 0.001, 1.0);
        COAST_DECELERATION = b.comment("Speed lost per tick with neither W nor S held. 0.012 = about 4 s from top speed to a stop.")
                .defineInRange("coastDeceleration", 0.012, 0.001, 1.0);
        BRAKE_DECELERATION = b.comment("Speed lost per tick while braking (S while moving forward, or the descent key).")
                .defineInRange("brakeDeceleration", 0.035, 0.001, 1.0);
        GRIP = b.comment("How fast the velocity follows the nose in a turn, 0..1 per tick. Lower = more drift.")
                .defineInRange("grip", 0.25, 0.02, 1.0);
        ACCELERATION = b.comment("How fast sideways movement (A/D) reaches its speed, 0..1 of the difference per tick.")
                .defineInRange("acceleration", 0.12, 0.01, 1.0);
        ANTI_GRAVITY_THRESHOLD = b.comment(
                        "Gravity (m/s^2, Ad Astra planet value) from which the ship needs the anti-gravity engine to",
                        "hover and climb. Default: Venus (8.87), so Venus and Earth (9.807) need the upgrade.")
                .defineInRange("antiGravityThreshold", 8.87, 0.0, 1000.0);
        ROLL_SPEED = b.comment("Roll speed with the roll keys (Q/E), in degrees per tick.")
                .defineInRange("rollSpeed", 4.0, 0.5, 45.0);
        BANKING = b.comment("How much the ship rolls into a turn: degrees of roll per degree of mouse yaw. 0 = off.")
                .defineInRange("banking", 0.35, 0.0, 2.0);
        AUTO_LEVEL = b.comment(
                        "Auto-level: share of the remaining roll taken back each tick once the ship has stood still",
                        "for autoLevelDelay, so the wings come back level by themselves. 0 = off (free roll stays).")
                .defineInRange("autoLevel", 0.06, 0.0, 1.0);
        AUTO_LEVEL_DELAY = b.comment(
                        "Ticks the ship must stand still, without steering or rolling, before the wings start to",
                        "level. In flight the roll stays as the pilot left it.")
                .defineInRange("autoLevelDelay", 40, 0, 1200);
        b.pop();

        b.push("dock");
        DOCK_SCAN_RADIUS = b.comment(
                        "Horizontal distance, in blocks, within which the dock list (J in a ship) and a coordinate",
                        "card find docks. Default: 2 chunks.")
                .defineInRange("scanRadius", 32, 1, 4096);
        DOCK_DIRECT_RANGE = b.comment(
                        "Docks up to this many blocks away in the same dimension are flown to directly by the",
                        "autopilot. Farther docks (from coordinate cards) are reached through space, like a launch.")
                .defineInRange("directRange", 128, 1, 4096);
        b.pop();

        b.push("travel");
        ARRIVAL_POINTS = b.comment(
                        "Fixed arrival points for ships that pick a planet in the planet selection: \"dimension,x,z\".",
                        "In these dimensions the ship arrives above that point instead of above where it launched.",
                        "Default: the landing pad of the pack's space station (keep in step with PAD in",
                        "tools/space-station/generate.mjs of the workspace repo).")
                .defineListAllowEmpty("arrivalPoints", java.util.List.of("cogstocosmos:space,0,158"), () -> "",
                        o -> o instanceof String s && s.split(",").length == 3);
        b.pop();

        SPEC = b.build();
    }

    /** The fixed arrival point (block x, z) of a dimension, or null if it has none. */
    @org.jetbrains.annotations.Nullable
    public static int[] arrivalPoint(net.minecraft.resources.ResourceLocation dimension) {
        for (String entry : ARRIVAL_POINTS.get()) {
            String[] parts = entry.split(",");
            if (parts.length == 3 && parts[0].trim().equals(dimension.toString())) {
                try {
                    return new int[] {Integer.parseInt(parts[1].trim()), Integer.parseInt(parts[2].trim())};
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }
        return null;
    }

    private ShipsConfig() {
    }
}
