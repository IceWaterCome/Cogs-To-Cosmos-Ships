package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.CtcShips;
import com.cogstocosmos.ships.HudConfig;
import com.cogstocosmos.ships.compat.AdAstraTravel;
import com.cogstocosmos.ships.entity.ShipEntity;
import com.cogstocosmos.ships.registry.ModRegistries;
import com.mojang.math.Axis;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.joml.Vector4f;

final class ShipHud {
    private static final int[] SIDES = {-1, 1};
    private static final int PAPER = 0xFFFFF3CE, BRASS = 0xFFD99E50, SHADOW = 0xFF30251D;
    private static final int GREEN = 0xFF78EBC3, RED = 0xFFFF6954, AMBER = 0xFFFFBC54;
    private static final int INK = 0xFF162124, DIM = 0xFF596566;
    private static final String[] DIRECTIONS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    private static final String[] TICKS = new String[24];
    static {
        for (int i = 0; i < TICKS.length; i++) {
            TICKS[i] = i % 3 == 0 ? DIRECTIONS[i / 3] : Integer.toString(i * 15);
        }
    }
    private static final FlightInstruments data = new FlightInstruments();
    private static final Vector4f target = new Vector4f();
    private static BlockPos projected;
    private static ItemStack[] modules;
    private static int lastTier = -1;
    private final GuiGraphics g;
    private final Font font;
    private final ShipEntity ship;
    private final int width, height, cx, cy, accent, glass;
    private final boolean compact;

    static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, CtcShips.id("ship_hud"), ShipHud::render);
    }

    // World matrices include banking, camera distance and dynamic FOV. GUI uses a different projection.
    static void projectDock(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        projected = null;
        if (!(event.getCamera().getEntity().getVehicle() instanceof ShipEntity ship)) return;
        BlockPos pos = ship.dockTarget();
        if (pos == null) return;
        Vec3 delta = Vec3.atBottomCenterOf(pos.above()).subtract(event.getCamera().getPosition());
        target.set((float) delta.x, (float) delta.y, (float) delta.z, 1);
        event.getModelViewMatrix().transform(target);
        event.getProjectionMatrix().transform(target);
        if (target.isFinite()) projected = pos;
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof ShipEntity ship)) {
            data.reset();
            return;
        }
        if (mc.options.hideGui || mc.screen != null) return;
        data.update(ship, delta.getGameTimeDeltaPartialTick(true));
        float scale = Math.min(HudConfig.SCALE.get().floatValue(),
                Math.min(g.guiWidth() / 320f, g.guiHeight() / 226f));
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1);
        new ShipHud(g, mc.font, ship, scale).draw();
        g.pose().popPose();
    }

    private ShipHud(GuiGraphics g, Font font, ShipEntity ship, float scale) {
        this.g = g;
        this.font = font;
        this.ship = ship;
        width = (int) (g.guiWidth() / scale);
        height = (int) (g.guiHeight() / scale);
        cx = width / 2;
        cy = height / 2;
        compact = HudConfig.COMPACT.get() || (g.guiWidth() - 200) / scale < 230;
        glass = (int) (HudConfig.OPACITY.get() * 255) << 24 | 0x111C20;
        accent = switch (ship.modelId()) {
            case "kingfisher" -> GREEN;
            case "ironwhale" -> 0xFFB9D3DA;
            default -> AMBER;
        };
    }

    private static String tr(String key) {
        return Component.translatable("hud.ctcships." + key).getString();
    }

    private static String decimal(double value) {
        long n = Math.round(Math.abs(value) * 10);
        return (value < 0 && n != 0 ? "-" : "") + n / 10 + "." + n % 10;
    }

    private void text(String label, int x, int y, int color) {
        g.drawString(font, label, x, y, color, true);
    }

    private void center(String label, int x, int y, int color) {
        text(label, x - font.width(label) / 2, y, color);
    }

    private void right(String label, int x, int y, int color) {
        text(label, x - font.width(label), y, color);
    }

    private void plate(int x, int y, int w, int h) {
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, glass);
        g.fill(x + 2, y, x + w - 2, y + 1, BRASS);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, SHADOW);
        for (int edge = x; edge < x + w; edge += w - 2) {
            g.fill(edge, y + 2, edge + 2, y + h - 2, SHADOW);
            for (int top = y + 1; top < y + h - 1; top += h - 5) {
                g.fill(edge, top, edge + 2, top + 3, BRASS);
                g.fill(edge, top, edge + 1, top + 1, PAPER);
            }
        }
    }

    private void draw() {
        if (data.dock != null && data.dock.equals(projected)) marker();
        compass();
        if (!compact) horizon();
        int y = compact ? 6 : height - 65;
        if (compact) {
            plate(4, y, 80, 42);
            text(decimal(data.speed) + " m/s", 10, y + 5, accent);
            text(tr("fuel") + " " + Math.round(data.fuelRatio * 100) + "%", 10, y + 17, fuelColor());
            text(tr("cargo") + " " + ship.cargoUsed() + "/" + ship.cargoCapacity(), 10, y + 29, PAPER);
            plate(width - 84, y, 80, 42);
            center("Y " + Math.round(ship.getY()), width - 44, y + 5, PAPER);
            center(decimal(data.vertical) + " m/s", width - 44, y + 17, accent);
            center(altimeter(), width - 44, y + 29, PAPER);
        } else {
            resources(6, y);
            systems(width - 112, y);
            instruments();
        }
        keyHints(y);
        status();
    }

    private void keyHints(int panelY) {
        int w = compact ? 80 : 106;
        int x = compact ? 4 : 6;
        int y = compact ? panelY + 44 : panelY - 25;
        int other = width - x - w;
        hint(x, y, w, ShipsClient.INVENTORY, tr("cargo"), PAPER);
        hint(x, y + 12, w, ShipsClient.FIND_DOCK, tr("keys.nav"), PAPER);
        hint(other, y, w, ShipsClient.TRAVEL, tr("keys.launch"), ship.thrusterTier() > 0 ? PAPER : 0xFFACB7B8);
        String status = !ship.hasAntiGravityEngine() ? "absent" : ship.antiGravityOn() ? "on" : "off";
        hint(other, y + 12, w, ShipsClient.GRAVITY, tr("keys." + status),
                ship.antiGravityOn() ? GREEN : ship.hasAntiGravityEngine() ? AMBER : 0xFFACB7B8);
    }

    private void hint(int x, int y, int w, KeyMapping binding, String label, int color) {
        String key = binding.getTranslatedKeyMessage().getString();
        int max = w - font.width(label) - 10;
        if (font.width(key) > max) {
            key = font.plainSubstrByWidth(key, Math.max(0, max - font.width("…"))) + "…";
        }
        g.fill(x, y, x + w, y + 11, glass);
        g.fill(x, y, x + 2, y + 11, accent);
        text(key, x + 5, y + 1, accent);
        right(label, x + w - 3, y + 1, color);
    }

    private void compass() {
        int span = compact ? 68 : 91;
        plate(cx - span, 5, span * 2, 21);
        int tick = Math.round(data.heading / 5);
        for (int i = tick - 9; i <= tick + 9; i++) {
            int x = cx + Math.round((i * 5 - data.heading) * 2);
            if (Math.abs(x - cx) > span - 12) continue;
            int n = Math.floorMod(i, 72);
            if (n % 3 == 0) center(TICKS[n / 3], x, 9, n % 9 == 0 ? accent : 0xFFC5C3AB);
            g.fill(x, n % 3 == 0 ? 18 : 21, x + 1, 24, PAPER);
        }
        g.fill(cx - 2, 22, cx + 3, 24, BRASS);
        g.fill(cx, 20, cx + 1, 26, BRASS);
        String degrees = Integer.toString(1000 + Math.round(data.heading) % 360).substring(1);
        center(degrees + "°", cx, 28, PAPER);
    }

    private void horizon() {
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(-data.bank));
        int step = Math.round(data.pitch / 10);
        // Put pitch labels on the side opposite the waypoint in the banked reference frame.
        double bank = Math.toRadians(data.bank);
        int labelSide = projected != null && target.x * cx * Math.cos(bank)
                + target.y * cy * Math.sin(bank) > 0 ? -1 : 1;
        for (int i = step - 2; i <= step + 2; i++) {
            int y = Math.round((data.pitch - i * 10) * 1.7f);
            if (Math.abs(y) > (height < 250 ? 23 : 34) || Math.abs(i) > 9) continue;
            int len = i == 0 ? 42 : 30;
            int color = i == 0 ? accent : 0xBDE9E6CA;
            for (int side : SIDES) {
                int x = side * len;
                g.fill(x, y, side * 15, y + 1, color);
                g.fill(x, y, x + 1, y + (i < 0 ? -3 : 3), color);
            }
            if (i != 0 && height >= 250) {
                center(Integer.toString(i * 10), labelSide * (len + 12), y - 4, color);
            }
        }
        g.pose().popPose();
        // Fixed wing tips leave the centre clear for the vanilla crosshair.
        g.fill(cx - 13, cy, cx - 7, cy + 2, BRASS);
        g.fill(cx + 8, cy, cx + 14, cy + 2, BRASS);
    }

    private String altimeter() {
        return Double.isNaN(data.clearance) ? tr("agl") + " --" : tr("agl") + " " + decimal(data.clearance);
    }

    private void instruments() {
        int dx = Math.min(143, width / 2 - 42);
        int left = cx - dx, right = cx + dx;
        plate(left - 34, cy - 23, 68, 47);
        center(tr("speed"), left, cy - 18, accent);
        center(decimal(data.speed) + " m/s", left, cy - 6, PAPER);
        int pointer = left - 26 + Math.round(52 * data.speedRatio * data.boot);
        for (int i = 0; i <= 10; i++) {
            int x = left - 26 + Math.round(i * 5.2f);
            g.fill(x, cy + 7, x + 1, cy + (i % 5 == 0 ? 14 : 11), i == 10 ? AMBER : PAPER);
        }
        g.fill(pointer - 1, cy + 5, pointer + 1, cy + 17, accent);
        g.fill(pointer - 2, cy + 16, pointer + 2, cy + 18, BRASS);
        plate(right - 37, cy - 23, 74, 47);
        center("Y " + Math.round(ship.getY()), right, cy - 17, PAPER);
        center((data.vertical > .05 ? "+" : "") + decimal(data.vertical) + " m/s", right, cy - 4, accent);
        center(altimeter(), right, cy + 9, data.landing ? AMBER : PAPER);
    }

    private int fuelColor() {
        return data.fuelRatio < .2 ? RED : AMBER;
    }

    private void resources(int x, int y) {
        plate(x, y, 106, 59);
        text(tr("model." + ship.modelId()), x + 7, y + 5, accent);
        right(Math.round(data.fuelRatio * 100) + "%", x + 99, y + 5, fuelColor());
        text(tr("fuel"), x + 7, y + 18, PAPER);
        right(data.fuel + " mB", x + 99, y + 18, PAPER);
        g.fill(x + 7, y + 29, x + 99, y + 37, INK);
        int end = x + 9 + Math.round(88 * data.fuelRatio * data.boot);
        g.fill(x + 9, y + 30, end, y + 36, fuelColor());
        g.fill(x + 9, y + 31, end, y + 32, 0x99FFFFFF);
        for (int i = 0; i <= 4; i++) {
            int p = x + 8 + 22 * i;
            g.fill(p, y + 29, p + 1, y + 33, PAPER);
        }
        text(tr("cargo"), x + 7, y + 42, PAPER);
        int used = ship.cargoUsed();
        right(used + "/" + ship.cargoCapacity(), x + 99, y + 42, used >= ship.cargoCapacity() ? AMBER : accent);
        if (ship.modelId().equals("ironwhale")) {
            for (int i = 0; i < ship.cargoCapacity(); i++) {
                int p = x + 8 + i * 2;
                g.fill(p, y + 53, p + 1, y + 56, i < used ? accent : DIM);
            }
        }
    }

    private void systems(int x, int y) {
        plate(x, y, 106, 59);
        int tier = ship.thrusterTier();
        if (modules == null || tier != lastTier) {
            lastTier = tier;
            modules = new ItemStack[]{
                    ModRegistries.ANTI_GRAVITY_ENGINE.get().getDefaultInstance(),
                    ModRegistries.LAUNCH_THRUSTERS.get(Mth.clamp(tier - 1, 0, 3)).get().getDefaultInstance(),
                    ModRegistries.LIFE_SUPPORT.get().getDefaultInstance(),
                    ModRegistries.NAVIGATION_SYSTEM.get().getDefaultInstance()};
        }
        String header = ship.tankTier() + ship.efficiencyTier() == 0 ? tr("systems")
                : tr("tank") + " " + ship.tankTier() + "  " + tr("eco") + " " + ship.efficiencyTier();
        center(header, x + 53, y + 5, accent);
        boolean[] active = {ship.hasAntiGravityEngine(), tier > 0, ship.hasLifeSupport(), ship.hasNavigation()};
        for (int i = 0; i < 4; i++) {
            int px = x + 9 + 24 * i;
            g.fill(px - 1, y + 17, px + 17, y + 35, INK);
            g.renderItem(modules[i], px, y + 18);
            if (!active[i]) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.fill(px, y + 18, px + 16, y + 34, 0xA0111719);
                g.pose().popPose();
            }
            g.fill(px + 2, y + 37, px + 14, y + 39, active[i] ? (i == 0 && !ship.antiGravityOn() ? AMBER : GREEN) : DIM);
            center(i == 1 && tier > 0 ? "T" + tier : active[i] ? "+" : "-", px + 8, y + 44, active[i] ? PAPER : DIM);
        }
    }

    private void status() {
        int mode = ship.mode();
        String label = tr("state." + data.state);
        int available = compact ? 138 : width - 24;
        if (mode == ShipEntity.MODE_CLIMB) {
            int ceiling = Math.max(1, AdAstraTravel.atmosphereLeave());
            float progress = Mth.clamp((float) ship.getY() / ceiling, 0, 1);
            label += " " + Math.round(100 * progress) + "%";
            g.fill(cx - 45, 50, cx + 45, 53, INK);
            g.fill(cx - 45, 50, cx - 45 + Math.round(90 * progress), 53, accent);
        }
        center(font.plainSubstrByWidth(label, available), cx, 39, data.grounded ? RED : accent);
        if (!ship.dockName().isEmpty() && (data.dock != null || mode == ShipEntity.MODE_CLIMB)) {
            center(font.plainSubstrByWidth(ship.dockName(), 140), cx, mode == ShipEntity.MODE_CLIMB ? 56 : 50, PAPER);
        }
        if (data.warning != null && !data.grounded) {
            String warning = tr("warning." + data.warning);
            int color = data.critical() ? (ship.tickCount % 16 < 8 ? RED : PAPER) : AMBER;
            int y = compact && data.dock != null ? cy + 32 :
                    mode == ShipEntity.MODE_CLIMB ? 68 : ship.dockName().isEmpty() ? 52 : 61;
            int half = font.width(warning) / 2 + 5;
            g.fill(cx - half, y - 2, cx + half, y + 10, glass);
            center(warning, cx, y, color);
        }
        int detailY = compact ? 63 : cy + 50;
        if (data.dock != null) {
            String detail = tr("dock") + " " + Math.round(data.distance) + " m";
            if (data.distance < 32) {
                detail = (data.aligned ? tr("aligned") : tr("offset") + " " + decimal(data.offset))
                        + "   ΔY " + decimal(data.heightDelta);
            } else {
                // Estimate the current approach leg only while actually closing on the pad.
                double dx = data.dock.getX() + .5 - ship.getX();
                double dz = data.dock.getZ() + .5 - ship.getZ();
                double rate = (dx * (ship.getX() - ship.xo) * 20 + dz * (ship.getZ() - ship.zo) * 20
                        - data.heightDelta * data.vertical) / data.distance;
                if (rate > 1) detail += "  ~" + (int) Math.ceil(data.distance / rate) + " s";
            }
            int half = font.width(detail) / 2 + 4;
            g.fill(cx - half, detailY - 2, cx + half, detailY + 10, glass);
            center(detail, cx, detailY, data.aligned ? GREEN : PAPER);
        } else if (data.landing && !ship.onGround() && !compact && !Double.isNaN(data.clearance)) {
            center(tr("landing") + "  " + decimal(data.clearance) + " m", cx, detailY, AMBER);
        }
    }

    private void marker() {
        float dx = target.x * cx;
        float dy = -target.y * cy;
        float boundX = cx - 16, boundY = cy - 84;
        float edge = Math.max(Math.abs(dx) / boundX, Math.abs(dy) / boundY);
        int color = data.aligned ? GREEN : accent;
        if (target.w <= .001f || edge > target.w) {
            if (edge < .0001f) {
                dy = boundY;
                edge = 1;
            }
            g.pose().pushPose();
            float x = dx / edge, y = dy / edge;
            // Keep edge arrows clear of the side gauges and the bottom guidance readout.
            if (!compact && Math.abs(y) < 30 && Math.abs(x) > cx - 44) {
                y = Math.copySign(32, y);
            }
            if (!compact && Math.abs(x) < 75 && y > 0 && Math.abs(y - 50) < 12) y = 36;
            g.pose().translate(cx + x, cy + y, 0);
            g.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dx, -dy)));
            for (int i = 0; i < 6; i++) g.fill(-i, i - 4, i + 1, i - 3, color);
            g.pose().popPose();
        } else {
            int x = cx + Math.round(dx / target.w), y = cy + Math.round(dy / target.w);
            int size = data.distance < 32 ? 11 : 6;
            for (int i : SIDES) {
                for (int j : SIDES) {
                    int u = x + i * size, v = y + j * size;
                    g.fill(u, v, u - i * 5, v - j, color);
                    g.fill(u, v, u - i, v - j * 5, color);
                }
            }
        }
    }
}
