package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.dock.DockLayout;
import com.cogstocosmos.ships.dock.DockMenu;
import com.cogstocosmos.ships.entity.ShipEntity;
import com.cogstocosmos.ships.item.UpgradeItem;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Native container slots over the hull. Inspection never changes the real ship's pose. */
public class DockScreen extends AbstractContainerScreen<DockMenu> {
    private static final int INK = 0xFF111B20, STEEL = 0xFF26343A, RIM = 0xFF596365;
    private static final int GOLD = 0xFFE2AE62, PAPER = 0xFFF2E8CE, MUTED = 0xFF9DAFAD;
    private static final int GREEN = 0xFF71E3BD, RED = 0xFFFF8163;
    private static final UpgradeItem.Kind[] KINDS = UpgradeItem.Kind.values();
    private Button accessButton;
    private boolean inspecting;

    public DockScreen(DockMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = DockLayout.WIDTH;
        imageHeight = DockMenu.PLAYER_INV_Y + 82;
    }

    private static Component label(String key) {
        return Component.translatable("gui.ctcships.dock." + key);
    }

    @Override
    protected void init() {
        super.init();
        inspecting = false;
        accessButton = addRenderableWidget(Button.builder(Component.empty(), button -> toggleAccess())
                .bounds(leftPos + imageWidth - 61, topPos + 4, 55, 15).build());
    }

    private void toggleAccess() {
        if (menu.viewerIsOwner() && minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, DockMenu.BUTTON_TOGGLE_PUBLIC);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_SPACE && menu.ship() != null && menu.getCarried().isEmpty()) {
            inspecting = true;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_P) {
            toggleAccess();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_SPACE && inspecting) {
            inspecting = false;
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    protected boolean isHovering(int x, int y, int w, int h, double mouseX, double mouseY) {
        return !(inspecting && y < DockMenu.PLAYER_INV_Y) && super.isHovering(x, y, w, h, mouseX, mouseY);
    }

    @Override
    protected void renderSlot(GuiGraphics g, Slot slot) {
        if (!inspecting || slot.index >= ShipEntity.UPGRADE_SLOTS) super.renderSlot(g, slot);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        accessButton.setMessage(label(menu.isPublic() ? "public" : "private"));
        accessButton.active = menu.viewerIsOwner();
        if (!menu.getCarried().isEmpty() || !minecraft.isWindowActive()) inspecting = false;
        super.render(g, mouseX, mouseY, partialTick);
        if (hoveredSlot != null && hoveredSlot.index < KINDS.length && menu.getCarried().isEmpty()) {
            UpgradeItem.Kind kind = KINDS[hoveredSlot.index];
            if (kind == UpgradeItem.Kind.FUEL_TANK && menu.ship() != null && !menu.ship().canRemoveTank()) {
                g.renderTooltip(font, label("tank_locked"), mouseX, mouseY);
                return;
            }
            if (!hoveredSlot.hasItem()) {
                g.renderTooltip(font, mountLabel(kind), mouseX, mouseY);
                return;
            }
        }
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.pose().pushPose();
        g.pose().translate(leftPos, topPos, 0);
        g.fill(0, 0, imageWidth, imageHeight, INK);
        g.renderOutline(1, 1, imageWidth - 2, imageHeight - 2, GOLD);
        g.fill(3, 3, imageWidth - 3, 21, STEEL);
        g.fill(3, 144, imageWidth - 3, imageHeight - 3, STEEL);
        g.fill(4, 143, imageWidth - 4, 144, RIM);
        for (int x = 9; x < imageWidth - 4; x += 12) g.fill(x, 22, x + 1, 143, 0xFF18262B);
        for (int y = 24; y < 143; y += 12) g.fill(4, y, imageWidth - 4, y + 1, 0xFF18262B);
        for (int i = KINDS.length; i < menu.slots.size(); i++) {
            Slot s = menu.getSlot(i);
            g.fill(s.x - 1, s.y - 1, s.x + 17, s.y + 17, INK);
            g.fill(s.x, s.y, s.x + 16, s.y + 16, i >= KINDS.length + 27 ? 0xFF635445 : 0xFF46535A);
        }

        ShipEntity ship = menu.ship();
        if (ship != null) {
            renderShip(g, ship, mouseX - leftPos, mouseY - topPos);
            if (!inspecting) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 24);
                for (int i = 0; i < KINDS.length; i++) {
                    drawMount(g, ship, menu.getSlot(i), KINDS[i], mouseX, mouseY);
                }
                g.pose().popPose();
            }
        } else {
            g.drawCenteredString(font, label("no_ship"), DockLayout.CENTER_X, 78, GOLD);
        }
        g.pose().popPose();
    }

    private void renderShip(GuiGraphics g, ShipEntity ship, int mx, int my) {
        ShipMesh mesh = ShipMesh.get(ship.modelId());
        if (mesh == null) {
            g.drawCenteredString(font, label("missing_model"), DockLayout.CENTER_X, 32, RED);
            return;
        }
        float yaw = DockLayout.YAW;
        float pitch = DockLayout.PITCH;
        float scale = DockLayout.SCALE / ShipMesh.SCALE;
        if (inspecting) {
            yaw += (mx - DockLayout.CENTER_X) * 1.35f;
            pitch = Mth.clamp(pitch + (DockLayout.CENTER_Y - my) * .7f, -75, 85);
            // Fit even the Kingfisher's swept wings at the steepest viewing angle.
            scale *= .61f;
        }

        preview(g, mesh, leftPos + 5, topPos + 22, imageWidth - 10, 120, DockLayout.CENTER_X,
                DockLayout.CENTER_Y, yaw, pitch, scale, 1);
    }

    static void preview(GuiGraphics g, ShipMesh mesh, int left, int top, int w, int h, int cx, int cy,
                        float yaw, float pitch, float scale, float progress) {
        g.enableScissor(left, top, left + w, top + h);
        g.flush();
        var pose = g.pose();
        pose.pushPose();
        try {
            pose.translate(cx, cy, 11);
            // Compress only vertex depth, leaving the normal matrix intact. Sockets render at z=24.
            pose.last().pose().scale(1, 1, .085f);
            pose.scale(scale, -scale, scale);
            pose.mulPose(Axis.XP.rotationDegrees(pitch));
            pose.mulPose(Axis.YP.rotationDegrees(yaw));
            pose.translate(0, -DockLayout.PIVOT_Y * ShipMesh.SCALE, 0);
            Lighting.setupForEntityInInventory();
            mesh.assemble(pose, g.bufferSource(), LightTexture.FULL_BRIGHT, progress);
            // GuiGraphics.flush disables depth testing, which would reveal the back of the hull.
            g.bufferSource().endBatch();
        } finally {
            pose.popPose();
            Lighting.setupFor3DItems();
            g.disableScissor();
        }
    }

    private static Component mountLabel(UpgradeItem.Kind kind) {
        return label("mount." + kind.name().toLowerCase(Locale.ROOT));
    }

    private void drawMount(GuiGraphics g, ShipEntity ship, Slot slot, UpgradeItem.Kind kind, int mx, int my) {
        boolean left = switch (kind) {
            case LIFE_SUPPORT, NAVIGATION, ANTI_GRAVITY_ENGINE -> true;
            default -> false;
        };
        int row = switch (kind) {
            case LIFE_SUPPORT, FUEL_EFFICIENCY -> 44;
            case NAVIGATION, LAUNCH_THRUSTER -> 83;
            case ANTI_GRAVITY_ENGINE, FUEL_TANK -> 122;
        };
        int x = slot.x + 8, y = slot.y + 8;
        boolean locked = kind == UpgradeItem.Kind.FUEL_TANK && !ship.canRemoveTank() && slot.hasItem();
        ItemStack held = menu.getCarried();
        boolean hover = isHovering(slot.x, slot.y, 16, 16, mx, my);
        boolean match = !held.isEmpty() && slot.mayPlace(held);
        boolean focus = hover || match;
        int color = locked || (hover && !held.isEmpty() && !match) ? RED :
                focus ? PAPER : !held.isEmpty() ? RIM : slot.hasItem() ? GREEN : GOLD;
        int side = left ? 1 : -1;
        int start = left ? 62 : imageWidth - 62;
        int end = x - side * 10;
        int elbow = end - side * Math.abs(y - row);
        g.hLine(start, elbow, row, color);
        for (int i = 0; i < Math.abs(y - row); i++) {
            int u = elbow + side * i, v = row + Integer.signum(y - row) * i;
            g.fill(u, v, u + 1, v + 2, color);
        }

        int labelX = left ? 34 : imageWidth - 34;
        g.fill(labelX - 27, row - 13, labelX + 27, row + 13, 0xF025343A);
        g.fill(start - 1, row - 12, start + 1, row + 12, color);
        g.drawCenteredString(font, mountLabel(kind), labelX, row - 10, PAPER);
        Component info = label("empty");
        if (slot.getItem().getItem() instanceof UpgradeItem item) {
            info = locked ? label("locked") : item.tier() == 0 ? label("installed") : Component.literal("T" + item.tier());
        }
        g.drawCenteredString(font, info, labelX, row + 2, color);

        g.fill(x - 10, y - 10, x + 10, y + 10, focus ? 0xFF36514C : 0xE410191E);
        g.renderOutline(x - 10, y - 10, 20, 20, color);
        if (focus) g.renderOutline(x - 11, y - 11, 22, 22, color);
        if (!slot.hasItem()) {
            g.fill(x - 4, y - 1, x + 4, y + 1, color);
            g.fill(x - 1, y - 4, x + 1, y + 4, color);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ShipEntity ship = menu.ship();
        g.drawString(font, font.plainSubstrByWidth(title.getString(), 84), 9, 8, GOLD);
        if (ship == null) return;
        Component name = ship.hasCustomName() ? ship.getDisplayName()
                : Component.translatable("hud.ctcships.model." + ship.modelId());
        g.drawCenteredString(font, font.plainSubstrByWidth(name.getString(), 112), DockLayout.CENTER_X, 8, PAPER);
        int used = 0;
        for (int i = 0; i < KINDS.length; i++) {
            if (menu.getSlot(i).hasItem()) used++;
        }
        int fuel = ship.clientFuel().getAmount();
        int cap = ship.fuelCapacity();
        g.drawCenteredString(font, Component.translatable("hud.ctcships.fuel"), 37, 154, GOLD);
        g.drawCenteredString(font, Integer.toString(fuel), 37, 169, PAPER);
        g.fill(12, 182, 62, 187, INK);
        g.fill(12, 182, 12 + Mth.clamp(Math.round(50f * fuel / cap), 0, 50), 187, GOLD);
        g.drawCenteredString(font, Integer.toString(cap), 37, 192, MUTED);
        g.drawCenteredString(font, "mB", 37, 207, MUTED);
        int right = imageWidth - 37;
        g.drawCenteredString(font, label("modules"), right, 154, GOLD);
        g.drawCenteredString(font, used + " / " + KINDS.length, right, 169, GREEN);
        g.fill(right - 23, 186, right + 23, 187, RIM);
        g.drawCenteredString(font, label("space"), right, 194, PAPER);
        g.drawCenteredString(font, label(inspecting ? "rotate" : "inspect"), right, 207, MUTED);
    }
}
