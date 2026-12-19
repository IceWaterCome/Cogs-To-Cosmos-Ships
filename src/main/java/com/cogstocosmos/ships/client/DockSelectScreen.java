package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.network.DockEntry;
import com.cogstocosmos.ships.network.DockListPayload;
import com.cogstocosmos.ships.network.DockSelectPayload;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * A list of docks to choose from: to fly to (J in a ship) or to save on a coordinate card. Click a line or press
 * its number (1-9).
 */
public class DockSelectScreen extends Screen {
    private static final int LINE_HEIGHT = 22;
    private static final int LINE_WIDTH = 260;
    private final int purpose;
    private final List<DockEntry> docks;

    public DockSelectScreen(DockListPayload payload) {
        super(Component.translatable(payload.purpose() == DockListPayload.FLY
                ? "gui.ctcships.dock_select.fly" : "gui.ctcships.dock_select.save"));
        this.purpose = payload.purpose();
        this.docks = payload.docks();
    }

    @Override
    protected void init() {
        int top = (height - docks.size() * LINE_HEIGHT) / 2;
        for (int i = 0; i < docks.size(); i++) {
            DockEntry dock = docks.get(i);
            Button button = Button.builder(line(i, dock), b -> choose(dock))
                    .bounds((width - LINE_WIDTH) / 2, top + i * LINE_HEIGHT, LINE_WIDTH, 20).build();
            button.active = dock.available();
            addRenderableWidget(button);
        }
    }

    private static Component line(int index, DockEntry dock) {
        MutableComponent name = dock.name().isEmpty()
                ? (dock.owner().isEmpty() ? Component.translatable("gui.ctcships.dock_select.unnamed")
                : Component.translatable("gui.ctcships.dock_select.owned", dock.owner()))
                : Component.literal(dock.name());
        Component where = !dock.available() ? Component.translatable("gui.ctcships.dock_select.unavailable")
                : dock.distance() >= 0 ? Component.translatable("gui.ctcships.dock_select.distance", dock.distance())
                : Component.literal(dock.console().dimension().location().getPath());
        MutableComponent text = Component.literal((index + 1) + ". ").append(name).append("  ").append(where);
        return dock.fromCard() ? text.append("  ").append(Component.translatable("gui.ctcships.dock_select.card")) : text;
    }

    private void choose(DockEntry dock) {
        if (dock.available()) {
            PacketDistributor.sendToServer(new DockSelectPayload(purpose, dock.console()));
            onClose();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        int index = keyCode - GLFW.GLFW_KEY_1;
        if (index >= 0 && index < docks.size()) {
            choose(docks.get(index));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int top = (height - docks.size() * LINE_HEIGHT) / 2;
        g.drawCenteredString(font, title, width / 2, top - 18, 0xFFFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
