package com.cogstocosmos.ships.client;

import net.minecraft.core.Direction;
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
        return new AABB(yard.center()).inflate(4.5, 0, 4.5).expandTowards(0, 6, 0).minmax(new AABB(yard.getBlockPos()));
    }

    @Override
    public boolean shouldRenderOffScreen(YardBlockEntity yard) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void render(YardBlockEntity yard, float partial, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        ShipMesh mesh = ShipMesh.get(yard.model());
        float form = yard.formProgress(partial);
        if (mesh == null && form <= 0) return;
        float t = yard.progress(partial);
        // The light handed in is the console's own position, a solid block: dark. Light the hall from its middle
        if (yard.getLevel() != null) {
            light = net.minecraft.client.renderer.LevelRenderer.getLightColor(yard.getLevel(), yard.center().above(2));
        }
        var delta = yard.center().subtract(yard.getBlockPos());
        pose.pushPose();
        pose.translate(delta.getX() + .5, 1, delta.getZ() + .5);
        pose.mulPose(Axis.YP.rotationDegrees(-yard.forward().toYRot()));
        if (form > 0) structure(pose, buffers, light, form, yard.getLevel().getGameTime() + partial);
        if (mesh != null) mesh.assemble(pose, buffers, light, t);
        // A fused yard keeps its crane: parked at the console's end while idle, rolled in last when the yard forms
        boolean working = mesh != null && t < 1;
        if (working || form > .75f) {
            // The bridge rides beneath the two rails. The steel carriage traverses the beam.
            float z = working ? (t - .5f) * 8 : -3.4f - 6 * (1 - ease((form - .75f) / .25f));
            double x = working ? Math.sin(t * Math.PI * 12) * 1.65 : 0;
            truss(pose, buffers, light, -4, 3.79, z, Direction.EAST, 8, .15, 12);
            part(pose, buffers, Blocks.POLISHED_DEEPSLATE, x, 3.6, z, .86, .64, .88, light);
            part(pose, buffers, Blocks.SEA_LANTERN, x, 3.48, z, .88, .055, .9, LightTexture.FULL_BRIGHT);
            part(pose, buffers, Blocks.IRON_BLOCK, x, 3.07, z, .29, .42, .29, light);
            part(pose, buffers, Blocks.SEA_LANTERN, x, 2.77, z, .19, .2, .19,
                    yard.assembling() ? LightTexture.FULL_BRIGHT : light);
        }
        pose.popPose();
    }

    /**
     * The fused yard as one structure (its blocks are invisible structure parts). Origin: the middle of the deck, on
     * top of it; z runs from the console into the hall. While forming, the legs grow, the rails close, the lamps drop.
     */
    private static void structure(PoseStack pose, MultiBufferSource buffers, int light, float form, float time) {
        StructureBoxes boxes = new StructureBoxes(pose, buffers, light);
        var base = StructureBoxes.sprite("ctcships:block/dock_plating_base");
        var plate = StructureBoxes.sprite("ctcships:block/dock_plating");
        var frame = StructureBoxes.sprite("ctcships:block/yard_frame");
        var foot = StructureBoxes.sprite("minecraft:block/polished_deepslate");
        var trim = StructureBoxes.sprite("ctcships:block/yard_brace");
        var lamp = StructureBoxes.sprite("minecraft:block/sea_lantern");
        var dark = StructureBoxes.sprite("minecraft:block/gray_concrete");
        float legs = ease(form / .45f), rails = ease((form - .35f) / .4f), fit = ease((form - .75f) / .25f);

        boxes.box(-4.5, -1, -4.5, 4.5, 0, 4.5, base, plate);
        // Hazard stripes around the deck: the two-pixel border of the plating texture
        float e = 2 / 16f;
        boxes.inlay(-4.5, -4.5, 4.5, -4.5 + e, .003, plate, 0, 0, 1, e);
        boxes.inlay(-4.5, 4.5 - e, 4.5, 4.5, .003, plate, 0, 1 - e, 1, 1);
        boxes.inlay(-4.5, -4.5, -4.5 + e, 4.5, .003, plate, 0, 0, e, 1);
        boxes.inlay(4.5 - e, -4.5, 4.5, 4.5, .003, plate, 1 - e, 0, 1, 1);

        for (int sx = -1; sx <= 1; sx += 2) {
            double x = 4 * sx;
            for (int sz = -1; sz <= 1; sz += 2) {
                double z = 3 * sz;
                boxes.box(x - .48, 0, z - .48, x + .48, .18, z + .48, foot);
                boxes.box(x - .4, .18, z - .4, x + .4, .44, z + .4, frame);
                boxes.box(x - .44, .44, z - .44, x + .44, .5, z + .44, trim);
                truss(pose, buffers, light, x, .5, z, Direction.UP, 3.5 * legs, .26, 4);
                truss(pose, buffers, light, x, 4.3, sz * 2.74, sz < 0 ? Direction.SOUTH : Direction.NORTH,
                        2.74 * rails, .18, 4);
            }
        }
        for (int sz = -1; sz <= 1; sz += 2) {
            double z = 3 * sz;
            truss(pose, buffers, light, -4.5, 4.3, z, Direction.EAST, 4.5 * rails, .25, 5);
            truss(pose, buffers, light, 4.5, 4.3, z, Direction.WEST, 4.5 * rails, .25, 5);
            if (fit > 0) {
                boxes.light(light).box(-.86, 4.31 - .18 * fit, z - .29, .86, 4.31, z + .29, foot);
                boxes.light(LightTexture.FULL_BRIGHT).box(-.7, 4.31 - .28 * fit, z - .2, .7, 4.31 - .18 * fit, z + .2, lamp);
            }
        }
        // Guide lights down both sides of the hall; a bright pair runs from the console to the far end
        if (fit > 0) {
            for (int i = -4; i <= 4; i++) {
                boolean bright = Math.floorMod(i + 4 - (int) (time * .2f), 9) < 2;
                boxes.light(bright ? LightTexture.FULL_BRIGHT : light);
                for (int sx = -1; sx <= 1; sx += 2) {
                    boxes.box(3.2 * sx - .08, 0, i - .08, 3.2 * sx + .08, .05, i + .08, bright ? lamp : dark);
                }
            }
        }
    }

    // Local Y follows the beam. Opposite faces share the same zigzag in silhouette.
    private static void truss(PoseStack pose, MultiBufferSource buffers, int light, double x, double y, double z,
                              Direction direction, double length, double r, int bays) {
        if (length < .01) return;
        pose.pushPose();
        pose.translate(x, y, z);
        switch (direction) {
            case EAST, WEST -> pose.mulPose(Axis.ZP.rotationDegrees(-90 * direction.getStepX()));
            case SOUTH, NORTH -> pose.mulPose(Axis.XP.rotationDegrees(90 * direction.getStepZ()));
        }
        var steel = StructureBoxes.sprite("ctcships:block/yard_frame");
        var brace = StructureBoxes.sprite("ctcships:block/yard_brace");
        var boxes = new StructureBoxes(pose, buffers, light);
        double w = r * .21;
        for (int a = -1; a <= 1; a += 2) {
            for (int b = -1; b <= 1; b += 2) {
                boxes.box(a*r-w, 0, b*r-w, a*r+w, length, b*r+w, steel);
            }
            for (double end : new double[]{0, length - w}) {
                boxes.box(-r+w, end, a*r-w, r-w, end+w, a*r+w, steel);
                boxes.box(a*r-w, end, -r+w, a*r+w, end+w, r-w, steel);
            }
        }
        double pitch = length / bays;
        double half = Math.hypot(2*r, pitch) / 2;
        float angle = (float) Math.toDegrees(Math.atan2(2*r, pitch));
        for (int side = 0; side < 4; side++) {
            if (direction != Direction.UP && side % 2 != Math.abs(direction.getStepZ())) continue;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(90 * side));
            for (int i = 0; i < bays; i++) {
                pose.pushPose();
                pose.translate(0, pitch * (i + .5), r);
                pose.mulPose(Axis.ZP.rotationDegrees((i % 2 == 0) == (side < 2) ? angle : -angle));
                double d = w * .72;
                new StructureBoxes(pose, buffers, light).box(-d, -half, -d, d, half, d, brace);
                pose.popPose();
            }
            pose.popPose();
        }
        pose.popPose();
    }

    private static float ease(float t) {
        t = Math.clamp(t, 0f, 1f);
        return t * t * (3 - 2 * t);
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
