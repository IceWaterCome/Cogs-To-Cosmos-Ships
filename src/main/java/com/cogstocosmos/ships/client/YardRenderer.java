package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.registry.ModRegistries;
import com.cogstocosmos.ships.yard.YardBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

public final class YardRenderer implements BlockEntityRenderer<YardBlockEntity> {
    private final BlockRenderDispatcher blocks;

    public YardRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public AABB getRenderBoundingBox(YardBlockEntity yard) {
        return new AABB(yard.center()).inflate(4.5, 0, 4.5).expandTowards(0, 6, 0);
    }

    @Override
    public void render(YardBlockEntity yard, float partial, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        ShipMesh mesh = ShipMesh.get(yard.model());
        if (mesh == null) return;
        float t = yard.progress(partial);
        // The light handed in is the console's own position, a solid block: dark. Light the hall from its middle
        if (yard.getLevel() != null) {
            light = net.minecraft.client.renderer.LevelRenderer.getLightColor(yard.getLevel(), yard.center().above(2));
        }
        var delta = yard.center().subtract(yard.getBlockPos());
        pose.pushPose();
        pose.translate(delta.getX() + .5, 1, delta.getZ() + .5);
        pose.mulPose(Axis.YP.rotationDegrees(-yard.forward().toYRot()));
        mesh.assemble(pose, buffers, light, t);
        if (t < 1) {
            // The bridge rides beneath the two rails. The copper carriage traverses the beam.
            float z = (t - .5f) * 8;
            double x = Math.sin(t * Math.PI * 12) * 1.65;
            for (int i = -3; i <= 3; i++) {
                part(pose, buffers, ModRegistries.YARD_FRAME.get(), i, 3.85, z, 1, .3, .55, light);
            }
            part(pose, buffers, Blocks.COPPER_BLOCK, x, 3.6, z, .86, .64, .88, light);
            part(pose, buffers, Blocks.IRON_BLOCK, x, 3.07, z, .29, .42, .29, light);
            part(pose, buffers, Blocks.SEA_LANTERN, x, 2.77, z, .19, .2, .19,
                    yard.assembling() ? LightTexture.FULL_BRIGHT : light);
        }
        pose.popPose();
    }

    private void part(PoseStack pose, MultiBufferSource buffers, Block block, double x, double y, double z,
                      double w, double h, double d, int light) {
        pose.pushPose();
        pose.translate(x - w / 2, y - h / 2, z - d / 2);
        pose.scale((float) w, (float) h, (float) d);
        blocks.renderSingleBlock(block.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
