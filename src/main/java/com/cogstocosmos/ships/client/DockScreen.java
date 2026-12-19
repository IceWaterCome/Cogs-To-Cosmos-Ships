package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.dock.DockMenu;
import com.cogstocosmos.ships.entity.ShipEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.lwjgl.glfw.GLFW;

/** Placeholder GUI drawn with plain fills (no texture yet), like {@link ShipScreen}. */
public class DockScreen extends AbstractContainerScreen<DockMenu> {
    private static final String[] SLOT_LABELS = {"gui.ctcships.dock.engine", "gui.ctcships.dock.thruster",
            "gui.ctcships.dock.life_support", "gui.ctcships.dock.navigation",
            "gui.ctcships.dock.fuel_tank", "gui.ctcships.dock.fuel_efficiency"};
    private Button accessButton;

    public DockScreen(DockMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = DockMenu.PLAYER_INV_Y + 82;
        this.inventoryLabelY = DockMenu.PLAYER_INV_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        // Public / private switch; only the owner can press it (P does the same)
        accessButton = addRenderableWidget(Button.builder(Component.empty(), button -> toggleAccess())
                .bounds(leftPos + imageWidth - 62, topPos + 4, 56, 14).build());
    }

    private void toggleAccess() {
        if (menu.viewerIsOwner() && minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, DockMenu.BUTTON_TOGGLE_PUBLIC);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_P) {
            toggleAccess();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFFC6C6C6);
        g.renderOutline(x, y, imageWidth, imageHeight, 0xFF555555);
        boolean hasShip = menu.ship() != null;
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            boolean disabled = i < ShipEntity.UPGRADE_SLOTS && !hasShip;
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xFF8B8B8B);
            g.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, disabled ? 0xFF3A2A2A : 0xFF5A5A5A);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        accessButton.setMessage(Component.translatable(menu.isPublic() ? "gui.ctcships.dock.public" : "gui.ctcships.dock.private"));
        accessButton.active = menu.viewerIsOwner();
        super.render(g, mouseX, mouseY, partialTick);
        if (menu.ship() != null && !menu.ship().canRemoveTank()) {
            g.drawString(font, Component.translatable("gui.ctcships.dock.tank_locked"),
                    leftPos + 8, topPos + 33, 0xFF942820, false);
        }
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        ShipEntity ship = menu.ship();
        Component status = ship == null ? Component.translatable("gui.ctcships.dock.no_ship")
                : Component.translatable("gui.ctcships.dock.ship", ship.getDisplayName(), ship.clientFuel().getAmount());
        g.drawString(font, status, 8, 22, ship == null ? 0xFF9A2A2A : 0xFF206020, false);
        for (int i = 0; i < SLOT_LABELS.length; i++) {
            Component label = Component.translatable(SLOT_LABELS[i]);
            g.pose().pushPose();
            g.pose().translate(DockMenu.SLOT_X[i] + 8, DockMenu.SLOT_Y + 20, 0);
            float scale = Math.min(0.75F, 26f / Math.max(1, font.width(label)));
            g.pose().scale(scale, scale, 1);
            g.drawString(font, label, -font.width(label) / 2, 0, 0xFF404040, false);
            g.pose().popPose();
        }
    }
}
