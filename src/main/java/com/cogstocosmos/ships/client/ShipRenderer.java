package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.CtcShips;
import com.cogstocosmos.ships.entity.ShipEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public class ShipRenderer extends EntityRenderer<ShipEntity> {
    private final String model;
    private final ResourceLocation texture;
    private final ResourceLocation glow;

    public ShipRenderer(EntityRendererProvider.Context context, String model) {
        super(context);
        this.model = model;
        texture = CtcShips.id("textures/entity/" + model + ".png");
        glow = CtcShips.id("textures/entity/" + model + "_emissive.png");
        this.shadowRadius = 2.6F;
    }

    @Override
    public void render(ShipEntity ship, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight) {
        ShipMesh mesh = ShipMesh.get(model);
        if (mesh != null) {
            poseStack.pushPose();
            // Full orientation (pitch, yaw, roll) about the middle of the hull
            float time = ship.tickCount + partialTick;
            // Hovering in the air: a slow bob, fading out as the ship gets going
            float hover = ship.onGround() ? 0 : Math.max(0, 1 - ship.speed(partialTick) * 5);
            poseStack.translate(0, ShipEntity.MODEL_PIVOT + Math.sin(time * 0.09F) * 0.05F * hover, 0);
            poseStack.mulPose(ship.renderOrientation(partialTick));
            // Lean into sideways movement, and sway a little while hovering
            poseStack.mulPose(Axis.ZP.rotationDegrees(ship.visualRoll(partialTick) + (float) Math.sin(time * 0.06F) * 0.8F * hover));
            poseStack.translate(0, -ShipEntity.MODEL_PIVOT, 0);
            mesh.render(poseStack.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(texture)),
                    packedLight, OverlayTexture.NO_OVERLAY, false);
            if (mesh.hasGlowing()) {
                mesh.render(poseStack.last(), buffers.getBuffer(RenderType.eyes(glow)),
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, true);
            }
            poseStack.popPose();
        }
        super.render(ship, yaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(ShipEntity ship) {
        return texture;
    }
}
