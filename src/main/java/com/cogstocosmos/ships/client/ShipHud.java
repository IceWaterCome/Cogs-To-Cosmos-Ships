package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.CtcShips;
import com.cogstocosmos.ships.ShipsConfig;
import com.cogstocosmos.ships.entity.ShipEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.fluids.FluidStack;

/** Flight instruments shown while piloting: speed, altitude, heading, fuel and the flight state. */
public final class ShipHud {
    private static final int WIDTH = 112;
    private static final int TEXT = 0xFFE8F6FF;
    private static final int LABEL = 0xFF7FD4E8;
    private static final int MISSING = 0xFF4A5560;
    private static final int BAR_BACK = 0xFF15202A;
    private static final String[] ARROWS = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};
    private static final String[] COMPASS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, CtcShips.id("ship_hud"), ShipHud::render);
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !(mc.player.getVehicle() instanceof ShipEntity ship)) {
            return;
        }
        Font font = mc.font;
        float partial = delta.getGameTimeDeltaPartialTick(true);
        int x = 6;
        var dock = ship.dockTarget();
        boolean showDock = dock != null;
        int extra = showDock ? 20 : 10;
        int y = g.guiHeight() - 78 - extra;
        g.fill(x - 3, y - 3, x + WIDTH + 3, y + 71 + extra, 0x90000A12);
        g.renderOutline(x - 3, y - 3, WIDTH + 6, 74 + extra, 0xFF2A6C80);

        // Speed, in blocks per second, with a bar up to the top speed
        float speed = ship.speed(partial);
        float top = ShipsConfig.FORWARD_SPEED.get().floatValue();
        row(g, font, x, y, "hud.ctcships.speed", String.format("%.1f m/s", speed * 20));
        bar(g, x, y + 10, speed / top, 0xFF35D6F2);

        row(g, font, x, y + 18, "hud.ctcships.altitude", String.format("%.0f", ship.getY()));
        int heading = Math.floorMod(Math.round(ship.getYRot()), 360);
        row(g, font, x, y + 28, "hud.ctcships.heading",
                String.format("%s %03d", COMPASS[Math.floorMod(Math.round(heading / 45.0F), 8)], (heading + 180) % 360));

        FluidStack fuel = ship.clientFuel();
        row(g, font, x, y + 38, "hud.ctcships.fuel", fuel.getAmount() + " mB");
        float share = (float) fuel.getAmount() / Math.max(1, ship.fuelCapacity());
        bar(g, x, y + 48, share, share < 0.2F ? 0xFFE0503A : 0xFFF2A035);

        if (showDock) {
            // Distance to the dock and an arrow relative to the nose (up = straight ahead)
            double dx = dock.getX() + 0.5 - ship.getX();
            double dz = dock.getZ() + 0.5 - ship.getZ();
            float bearing = (float) Math.toDegrees(Math.atan2(-dx, dz));
            int arrow = Math.floorMod(Math.round(Mth.wrapDegrees(bearing - ship.getYRot()) / 45.0F), 8);
            row(g, font, x, y + 68, "hud.ctcships.dock", String.format("%.0f m %s", Math.sqrt(dx * dx + dz * dz), ARROWS[arrow]));
        }
        // Installed upgrades: bright when installed, dim when missing
        boolean grounded = ship.isGroundedByGravity();
        Component engine = Component.translatable("hud.ctcships.upgrade.engine");
        Component thruster = Component.translatable("hud.ctcships.upgrade.thruster", Math.max(ship.thrusterTier(), 0));
        Component life = Component.translatable("hud.ctcships.upgrade.life_support");
        g.drawString(font, engine, x, y + 58, ship.hasAntiGravityEngine() ? TEXT : grounded ? 0xFFE0503A : MISSING, false);
        Component navigation = Component.translatable("hud.ctcships.upgrade.navigation");
        g.drawString(font, thruster, x + 30, y + 58, ship.thrusterTier() > 0 ? TEXT : MISSING, false);
        g.drawString(font, life, x + 60, y + 58, ship.hasLifeSupport() ? TEXT : MISSING, false);
        g.drawString(font, navigation, x + WIDTH - font.width(navigation), y + 58, ship.hasNavigation() ? TEXT : MISSING, false);
        int mode = ship.mode();
        Component state = Component.translatable(mode == ShipEntity.MODE_CLIMB ? "hud.ctcships.state.launching"
                : mode == ShipEntity.MODE_DOCK ? "hud.ctcships.state.autopilot"
                : mode == ShipEntity.MODE_ENTRY ? "hud.ctcships.state.entry"
                : mode == ShipEntity.MODE_ORBIT ? "hud.ctcships.state.orbit"
                : grounded ? "hud.ctcships.state.gravity"
                : ship.onGround() ? "hud.ctcships.state.landed"
                : ship.isSinking() ? "hud.ctcships.state.descending"
                : speed < 0.03F ? "hud.ctcships.state.hovering" : "hud.ctcships.state.flying");
        g.drawString(font, state, x + (WIDTH - font.width(state)) / 2, y + 58 + extra, grounded ? 0xFFE0503A : ship.isSinking() || mode != ShipEntity.MODE_NORMAL ? 0xFFF2A035 : LABEL, false);
    }

    private static void row(GuiGraphics g, Font font, int x, int y, String labelKey, String value) {
        g.drawString(font, Component.translatable(labelKey), x, y, LABEL, false);
        g.drawString(font, value, x + WIDTH - font.width(value), y, TEXT, false);
    }

    private static void bar(GuiGraphics g, int x, int y, float share, int colour) {
        g.fill(x, y, x + WIDTH, y + 4, BAR_BACK);
        g.fill(x, y, x + Math.round(WIDTH * Mth.clamp(share, 0, 1)), y + 4, colour);
    }

    private ShipHud() {
    }
}
