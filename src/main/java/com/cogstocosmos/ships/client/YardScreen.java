package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.registry.ModRegistries;
import com.cogstocosmos.ships.yard.BlueprintItem;
import com.cogstocosmos.ships.yard.YardBlockEntity;
import com.cogstocosmos.ships.yard.YardMenu;
import com.cogstocosmos.ships.yard.YardStructure;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class YardScreen extends AbstractContainerScreen<YardMenu> {
    private static final int GOLD = 0xFFEABB6E, WHITE = 0xFFF8EAD1, GREEN = 0xFF74DFBA, ALERT = 0xFFFF9168;
    private Button action;
    private boolean showPlan;

    public YardScreen(YardMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 256;
        imageHeight = 230;
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("yard.ctcships." + key, args);
    }

    @Override
    protected void init() {
        super.init();
        action = addRenderableWidget(Button.builder(tr("start"), button -> {
            if (minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.busy() ? YardMenu.CANCEL : YardMenu.START);
            }
        }).bounds(leftPos + 199, topPos + 91, 51, 18).build());
        Button help = addRenderableWidget(Button.builder(Component.literal("?"), b -> showPlan = !showPlan)
                .bounds(leftPos + 233, topPos + 4, 17, 15).build());
        help.setTooltip(Tooltip.create(tr("guide")));
    }

    private String model() {
        ItemStack result = menu.getSlot(YardBlockEntity.OUTPUT).getItem();
        for (var type : ModRegistries.SHIPS) {
            if (result.is(type.item().get())) return type.id();
        }
        return menu.blueprint() == null ? "" : menu.blueprint().model().id();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        action.setMessage(tr(menu.busy() ? "cancel" : "start"));
        if (menu.busy()) showPlan = false;
        action.active = menu.busy() || (menu.ready() && menu.fault().part() == YardStructure.Part.READY);
        super.render(g, mx, my, partial);
        if (hoveredSlot != null && hoveredSlot.index <= BlueprintItem.PARTS && !hoveredSlot.hasItem()
                && menu.getCarried().isEmpty()) {
            BlueprintItem bp = menu.blueprint();
            int i = hoveredSlot.index - 1;
            Component hint = i < 0 || bp == null ? tr("insert") :
                    Component.literal(bp.required(i) + " x ").append(bp.part(i).getDescription());
            g.renderTooltip(font, hint, mx, my);
        } else {
            renderTooltip(g, mx, my);
        }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mx, int my) {
        g.pose().pushPose();
        g.pose().translate(leftPos, topPos, 0);
        g.fill(0, 0, imageWidth, imageHeight, 0xFF111D23);
        g.renderOutline(1, 1, imageWidth - 2, imageHeight - 2, GOLD);
        g.fill(4, 3, 252, 20, 0xFF26353C);
        g.fill(4, 144, 252, 227, 0xFF29363A);
        g.fill(77, 23, 197, 110, 0xFF102838);
        for (int x = 77; x < 197; x += 10) g.fill(x, 23, x + 1, 110, 0xFF193949);
        for (int y = 23; y < 110; y += 10) g.fill(77, y, 197, y + 1, 0xFF193949);
        BlueprintItem bp = menu.blueprint();
        for (Slot slot : menu.slots) {
            int i = slot.index - 1;
            int line = slot.index <= YardBlockEntity.OUTPUT ? GOLD : 0xFF101A1E;
            if (bp != null && i >= 0 && i < BlueprintItem.PARTS) {
                line = slot.getItem().is(bp.part(i)) && slot.getItem().getCount() >= bp.required(i) ? GREEN : ALERT;
            }
            g.fill(slot.x - 1, slot.y - 1, slot.x + 17, slot.y + 17, line);
            g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0xFF435057);
            if (bp != null && i >= 0 && i < BlueprintItem.PARTS && !slot.hasItem()) {
                ItemStack sample = new ItemStack(bp.part(i), bp.required(i));
                g.renderItem(sample, slot.x, slot.y);
                g.pose().pushPose();
                g.pose().translate(0, 0, 210);
                g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0x980F1F25);
                g.drawString(font, Integer.toString(bp.required(i)), slot.x + 10, slot.y + 8, WHITE);
                g.pose().popPose();
            }
        }
        boolean running = menu.fault().part() == YardStructure.Part.READY;
        float progress = menu.busy() ? (menu.elapsed() + (running ? partial : 0)) / YardBlockEntity.DURATION : 1f;
        ShipMesh mesh = ShipMesh.get(model());
        if (showPlan || mesh == null) {
            // Plan view. Crossbars are over the second and eighth deck rows.
            for (int z = 0; z < 9; z++) {
                for (int x = 0; x < 9; x++) {
                    boolean beam = z == 1 || z == 7;
                    boolean rail = x == 0 || x == 8;
                    int color = beam && rail ? 0xFF8C9EAF : beam && x == 4 ? 0xFFD8FFFF :
                            beam || rail && z > 1 && z < 7 ? 0xFF72C8CE : 0xFF476075;
                    g.fill(106 + x * 7, 30 + z * 7, 112 + x * 7, 36 + z * 7, color);
                }
            }
            g.fill(134, 94, 140, 100, GOLD);
        } else {
            DockScreen.preview(g, mesh, leftPos + 77, topPos + 23, 120, 87, 137, 69, -74, 35, 12.5f, progress);
        }
        g.fill(8, 114, 248, 119, 0xFF3B484C);
        if (menu.busy() || menu.getSlot(YardBlockEntity.OUTPUT).hasItem()) {
            g.fill(8, 114, 8 + Math.round(240 * progress), 119, running ? GREEN : GOLD);
        }
        g.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 7, GOLD);
        String model = model();
        if (!model.isEmpty()) g.drawCenteredString(font, Component.translatable("hud.ctcships.model." + model), 137, 7, WHITE);
        g.drawString(font, tr("plan"), 40, 34, WHITE);
        g.drawString(font, tr("parts"), 10, 55, WHITE);
        g.drawCenteredString(font, tr("output"), 226, 38, WHITE);
        if (menu.busy()) g.drawCenteredString(font, menu.elapsed() * 100 / YardBlockEntity.DURATION + "%", 225, 78, GREEN);
        var problem = menu.fault().part();
        Component status;
        int color = GREEN;
        if (menu.getSlot(YardBlockEntity.OUTPUT).hasItem()) {
            status = tr("finished");
        } else if (problem != YardStructure.Part.READY) {
            var pos = menu.problemPosition(minecraft.player);
            status = tr(menu.busy() ? "paused" : "missing", tr(problem.name().toLowerCase(Locale.ROOT)),
                    pos.getX(), pos.getY(), pos.getZ());
            color = ALERT;
        } else if (menu.busy()) {
            status = tr("working", (YardBlockEntity.DURATION - menu.elapsed() + 19) / 20);
        } else {
            status = tr(menu.blueprint() == null ? "insert" : menu.ready() ? "ready" : "supply");
        }
        g.drawCenteredString(font, font.plainSubstrByWidth(status.getString(), 242), 128, 127, color);
    }
}
