package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.CtcShips;
import com.cogstocosmos.ships.entity.ShipEntity;
import com.cogstocosmos.ships.entity.ShipInput;
import com.cogstocosmos.ships.network.ShipActionPayload;
import com.cogstocosmos.ships.registry.ModRegistries;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import com.cogstocosmos.ships.network.ShipOrientationPayload;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

@Mod(value = CtcShips.MOD_ID, dist = Dist.CLIENT)
public final class ShipsClient {
    private static final String CATEGORY = "key.categories.ctcships";
    public static final KeyMapping LEAVE = new KeyMapping("key.ctcships.leave",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);
    public static final KeyMapping INVENTORY = new KeyMapping("key.ctcships.inventory",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_I, CATEGORY);
    public static final KeyMapping ROLL_LEFT = new KeyMapping("key.ctcships.roll_left",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Q, CATEGORY);
    public static final KeyMapping ROLL_RIGHT = new KeyMapping("key.ctcships.roll_right",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_E, CATEGORY);

    public static final KeyMapping DESCEND = new KeyMapping("key.ctcships.descend",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY);

    public static final KeyMapping TRAVEL = new KeyMapping("key.ctcships.travel",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F, CATEGORY);

    public static final KeyMapping FIND_DOCK = new KeyMapping("key.ctcships.find_dock",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, CATEGORY);

    /** The ship the rushing-air sound plays for (a new one after every dimension change). */
    @Nullable
    private static ShipEntity soundShip;

    /** Camera type before boarding, restored on leaving; null while not in a ship. */
    @Nullable
    private static CameraType cameraBeforeBoarding;
    /** The view the pilot last used in a ship (F5 switches): boarding starts with it again. */
    private static CameraType cameraInShip = CameraType.THIRD_PERSON_BACK;

    public ShipsClient(IEventBus modBus) {
        modBus.addListener(ShipsClient::registerRenderers);
        modBus.addListener(ShipsClient::registerReloadListeners);
        modBus.addListener(ShipsClient::registerScreens);
        modBus.addListener(ShipsClient::registerKeys);
        NeoForge.EVENT_BUS.addListener(ShipsClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(ShipsClient::onCameraDistance);
        NeoForge.EVENT_BUS.addListener(ShipsClient::hidePilot);
        NeoForge.EVENT_BUS.addListener(ShipsClient::hideHand);
        ShipEntity.inputReader = ShipsClient::readInput;
        com.cogstocosmos.ships.network.DockListPayload.clientHandler =
                payload -> Minecraft.getInstance().setScreen(new DockSelectScreen(payload));
        ShipEntity.actionSender = action -> PacketDistributor.sendToServer(new ShipActionPayload(action));
        ShipEntity.entryDoneSender = ship -> PacketDistributor.sendToServer(new ShipActionPayload(ShipActionPayload.ENTRY_DONE));
        ShipEntity.orientationSender = ship -> PacketDistributor.sendToServer(new ShipOrientationPayload(new Quaternionf(ship.orientation())));
        NeoForge.EVENT_BUS.addListener(ShipsClient::onCameraAngles);
        NeoForge.EVENT_BUS.addListener(ShipsClient::onClientTickPre);
        NeoForge.EVENT_BUS.addListener(ShipsClient::onRenderFrame);
        NeoForge.EVENT_BUS.addListener(ShipsClient::onComputeFov);
        modBus.addListener(ShipHud::register);
        NeoForge.EVENT_BUS.addListener(ShipHud::projectDock);
        // Ponder comes with Create; without it the mod simply has no scenes
        if (net.neoforged.fml.ModList.get().isLoaded("ponder")) {
            ShipsPonder.register();
        }
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModRegistries.YARD_ENTITY.get(), YardRenderer::new);
        event.registerBlockEntityRenderer(ModRegistries.DOCK_BLOCK_ENTITY.get(), DockRenderer::new);
        for (var model : ModRegistries.SHIPS) {
            event.registerEntityRenderer(model.entity().get(), context -> new ShipRenderer(context, model.id()));
        }
    }

    private static void registerReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) ShipMesh::reload);
    }

    /** The pilot sits inside the hull: do not draw them. */
    private static void hidePilot(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity().getVehicle() instanceof ShipEntity) {
            event.setCanceled(true);
        }
    }

    /** First person in a ship looks out from the cockpit: no hand, no held item. */
    private static void hideHand(net.neoforged.neoforge.client.event.RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.getVehicle() instanceof ShipEntity) {
            event.setCanceled(true);
        }
    }

    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModRegistries.SHIP_MENU.get(), ShipScreen::new);
        event.register(ModRegistries.DOCK_MENU.get(), DockScreen::new);
        event.register(ModRegistries.YARD_MENU.get(), YardScreen::new);
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(LEAVE);
        event.register(INVENTORY);
        event.register(ROLL_LEFT);
        event.register(ROLL_RIGHT);
        event.register(DESCEND);
        event.register(TRAVEL);
        event.register(FIND_DOCK);
    }

    private static ShipInput readInput(ShipEntity ship) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.getVehicle() != ship) {
            return ShipInput.NONE;
        }
        var input = player.input;
        float roll = (ROLL_RIGHT.isDown() ? 1 : 0) - (ROLL_LEFT.isDown() ? 1 : 0);
        return new ShipInput(input.forwardImpulse, input.leftImpulse, DESCEND.isDown(), roll);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        boolean inShip = player != null && player.getVehicle() instanceof ShipEntity;

        if (inShip && cameraBeforeBoarding == null) {
            cameraBeforeBoarding = mc.options.getCameraType();
            mc.options.setCameraType(cameraInShip);
            mc.gui.setOverlayMessage(Component.translatable("hud.ctcships.boarded",
                    LEAVE.getTranslatedKeyMessage(), INVENTORY.getTranslatedKeyMessage(),
                    DESCEND.getTranslatedKeyMessage(), TRAVEL.getTranslatedKeyMessage()), false);

        } else if (!inShip && cameraBeforeBoarding != null) {
            cameraInShip = mc.options.getCameraType();
            mc.options.setCameraType(cameraBeforeBoarding);
            cameraBeforeBoarding = null;
        }

        if (inShip && player.getVehicle() != soundShip) {
            soundShip = (ShipEntity) player.getVehicle();
            mc.getSoundManager().play(new ShipSoundInstance(soundShip, player));
        } else if (!inShip) {
            soundShip = null;
        }
        while (FIND_DOCK.consumeClick()) {
            if (inShip) {
                PacketDistributor.sendToServer(new ShipActionPayload(ShipActionPayload.FIND_DOCK));
            }
        }
        while (TRAVEL.consumeClick()) {
            if (inShip) {
                PacketDistributor.sendToServer(new ShipActionPayload(ShipActionPayload.TRAVEL));
            }
        }
        while (LEAVE.consumeClick()) {
            if (inShip) {
                PacketDistributor.sendToServer(new ShipActionPayload(ShipActionPayload.LEAVE));
            }
        }
        while (INVENTORY.consumeClick()) {
            if (inShip) {
                PacketDistributor.sendToServer(new ShipActionPayload(ShipActionPayload.OPEN_INVENTORY));
            }
        }
    }

    /** Ship keys win over vanilla keys on the same button while piloting: drop (Q), inventory (E), swap hands (F). */
    private static void onClientTickPre(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getVehicle() instanceof ShipEntity && mc.screen == null) {
            for (KeyMapping roll : new KeyMapping[]{ROLL_LEFT, ROLL_RIGHT, TRAVEL, DESCEND, INVENTORY, FIND_DOCK}) {
                for (KeyMapping vanilla : new KeyMapping[]{mc.options.keyDrop, mc.options.keyInventory, mc.options.keySwapOffhand}) {
                    if (vanilla.same(roll)) {
                        while (vanilla.consumeClick()) {
                            // swallowed: the key belongs to the ship
                        }
                    }
                }
            }
        }
    }

    /** Roll and auto-level run once per frame, so they look smooth at any frame rate. */
    private static void onRenderFrame(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getVehicle() instanceof ShipEntity ship
                && ship.getControllingPassenger() == mc.player && !mc.isPaused()) {
            ship.steerFrame(readInput(ship), event.getPartialTick().getGameTimeDeltaTicks());
        }
    }

    /** The view widens a little with speed. */
    private static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (event.getCamera().getEntity().getVehicle() instanceof ShipEntity ship) {
            double top = Math.max(0.1, ship.maxForwardSpeed());
            double share = Math.min(1.0, ship.speed((float) event.getPartialTick()) / top);
            event.setFOV(event.getFOV() * (1.0 + 0.12 * share * share));
        }
    }

    /** The camera follows the ship's nose and rolls with it. */
    private static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (event.getCamera().getEntity().getVehicle() instanceof ShipEntity ship) {
            Quaternionf q = ship.renderOrientation((float) event.getPartialTick());
            Vector3f fwd = q.transform(new Vector3f(0, 0, 1));
            event.setYaw((float) Math.toDegrees(Math.atan2(-fwd.x, fwd.z)));
            event.setPitch((float) Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, -fwd.y)))));
            event.setRoll(ShipEntity.rollDegrees(q));
        }
    }

    private static void onCameraDistance(CalculateDetachedCameraDistanceEvent event) {
        if (event.getCamera().getEntity().getVehicle() instanceof ShipEntity && event.getDistance() < 12.0F) {
            event.setDistance(12.0F);
        }
    }
}
