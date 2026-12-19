package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.entity.ShipEntity;
import com.cogstocosmos.ships.menu.ShipMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/** Placeholder GUI drawn with plain fills (no texture yet). */
public class ShipScreen extends AbstractContainerScreen<ShipMenu> {
    private static final int BAR_X = 70;

    public ShipScreen(ShipMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = menu.playerInventoryY + 82;
        this.inventoryLabelY = menu.playerInventoryY - 11;
    }

    @Override
    protected void init() {
        super.init();
        // Pick the ship up as an item (same as sneak + attack); the server checks the owner
        Component label = Component.translatable("gui.ctcships.ship.pick_up");
        int width = font.width(label) + 10;
        addRenderableWidget(Button.builder(label, button -> {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ShipMenu.BUTTON_PICK_UP);
            }
        }).bounds(leftPos + imageWidth - width - 6, topPos + 3, width, 14).build());
    }

    /** The fuel bar makes room for the coordinate card slots when the navigation system is installed. */
    private int barWidth() {
        ShipEntity ship = menu.ship();
        return ship != null && ship.hasNavigation() ? ShipMenu.CARD_SLOT_X - BAR_X - 4 : 98;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFFC6C6C6);
        g.renderOutline(x, y, imageWidth, imageHeight, 0xFF555555);
        for (Slot slot : menu.slots) {
            if (!slot.isActive()) {
                continue;
            }
            g.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xFF8B8B8B);
            g.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xFF5A5A5A);
        }
        // Arrow from the fuel input to the output slot
        g.drawString(font, "→", x + ShipMenu.FUEL_SLOT_X + 22, y + ShipMenu.FUEL_SLOT_Y + 4, 0xFF404040, false);

        int barY = y + ShipMenu.FUEL_SLOT_Y;
        g.fill(x + BAR_X - 1, barY - 1, x + BAR_X + barWidth() + 1, barY + 17, 0xFF373737);
        g.fill(x + BAR_X, barY, x + BAR_X + barWidth(), barY + 16, 0xFF1E1E1E);
        ShipEntity ship = menu.ship();
        if (ship != null) {
            FluidStack fuel = ship.clientFuel();
            int width = fuel.isEmpty() ? 0 : Math.max(1, Math.round(barWidth() * (float) fuel.getAmount() / ship.fuelCapacity()));
            if (width > 0) {
                drawFluid(g, fuel, x + BAR_X, barY, Math.min(width, barWidth()), 16);
            }
        }
    }

    private static void drawFluid(GuiGraphics g, FluidStack fluid, int x, int y, int w, int h) {
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fluid.getFluid());
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(ext.getStillTexture(fluid));
        int tint = ext.getTintColor(fluid);
        float r = ((tint >> 16) & 0xFF) / 255F;
        float gr = ((tint >> 8) & 0xFF) / 255F;
        float b = (tint & 0xFF) / 255F;
        for (int dx = 0; dx < w; dx += 16) {
            g.blit(x + dx, y, 0, Math.min(16, w - dx), h, sprite, r, gr, b, 1.0F);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        ShipEntity ship = menu.ship();
        int bx = leftPos + BAR_X;
        int by = topPos + ShipMenu.FUEL_SLOT_Y;
        if (ship != null && mouseX >= bx && mouseX < bx + barWidth() && mouseY >= by && mouseY < by + 16) {
            FluidStack fuel = ship.clientFuel();
            Component name = fuel.isEmpty() ? Component.translatable("gui.ctcships.ship.no_fuel") : fuel.getHoverName();
            g.renderComponentTooltip(font, List.of(name,
                    Component.translatable("gui.ctcships.ship.fuel_amount", fuel.getAmount(), ship.fuelCapacity()),
                    Component.translatable("gui.ctcships.ship.fuel_stats", ship.tankTier(), ship.efficiencyTier(),
                            ship.launchCost(fuel), com.cogstocosmos.ships.entity.FuelEconomy.burnPerSecond(ship.efficiencyTier()))),
                    mouseX, mouseY);
        }
    }
}
