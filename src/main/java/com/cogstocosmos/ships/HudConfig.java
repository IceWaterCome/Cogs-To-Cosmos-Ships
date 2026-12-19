package com.cogstocosmos.ships;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class HudConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue SCALE;
    public static final ModConfigSpec.DoubleValue OPACITY;
    public static final ModConfigSpec.BooleanValue COMPACT;
    public static final ModConfigSpec.BooleanValue SOUNDS;

    static {
        var builder = new ModConfigSpec.Builder();
        builder.push("flightHud");
        SCALE = builder.comment("Instrument scale. Automatically limited on smaller screens.")
                .defineInRange("scale", 1.0, 0.65, 1.5);
        OPACITY = builder.comment("Panel background opacity.").defineInRange("opacity", 0.82, 0.0, 1.0);
        COMPACT = builder.comment("Hide the attitude ladder and module rack.").define("compact", false);
        SOUNDS = builder.comment("Play a soft chime when a critical warning starts.").define("warningSounds", true);
        builder.pop();
        SPEC = builder.build();
    }

    private HudConfig() {}
}
