package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.dock.DockBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Draws a finished dock's pad as one structure (its plates are invisible structure parts): the deck, four guide
 * pylons that rise when the dock forms, a landing mark and a ring of running lights around the edge.
 */
public final class DockRenderer implements BlockEntityRenderer<DockBlockEntity> {
    private static final int RADIUS = DockBlockEntity.PAD_RADIUS;
    /** The pad's edge cells as {x, z} from the centre, in order around the pad. */
    private static final List<int[]> EDGE = edge();

    public DockRenderer(BlockEntityRendererProvider.Context context) {
    }

    private static boolean onPad(int x, int z) {
        return Math.abs(x) <= RADIUS && Math.abs(z) <= RADIUS && Math.abs(x) + Math.abs(z) <= 6;
    }

    private static List<int[]> edge() {
        List<int[]> cells = new ArrayList<>();
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                if (onPad(x, z) && !(onPad(x + 1, z) && onPad(x - 1, z) && onPad(x, z + 1) && onPad(x, z - 1))) {
                    cells.add(new int[]{x, z});
                }
            }
        }
        cells.sort(Comparator.comparingDouble(cell -> Math.atan2(cell[1], cell[0])));
        return cells;
    }

    @Override
    public AABB getRenderBoundingBox(DockBlockEntity dock) {
        return new AABB(dock.padCentre()).inflate(RADIUS + 0.5, 0, RADIUS + 0.5).expandTowards(0, 2.5, 0)
                .minmax(new AABB(dock.getBlockPos()));
    }

    @Override
    public boolean shouldRenderOffScreen(DockBlockEntity dock) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void render(DockBlockEntity dock, float partial, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        float form = dock.formProgress(partial);
        if (form <= 0 || dock.getLevel() == null) {
            return;
        }
        BlockPos centre = dock.padCentre();
        // The light handed in is the console's own; the pad is lit from just above its middle
        light = LevelRenderer.getLightColor(dock.getLevel(), centre.above());
        float time = dock.getLevel().getGameTime() + partial;
        BlockPos delta = centre.subtract(dock.getBlockPos());
        pose.pushPose();
        // Origin: the middle of the pad, on top of the deck
        pose.translate(delta.getX() + 0.5, 1, delta.getZ() + 0.5);
        StructureBoxes boxes = new StructureBoxes(pose, buffers, light);
        var base = StructureBoxes.sprite("ctcships:block/dock_plating_base");
        var plate = StructureBoxes.sprite("ctcships:block/dock_plating");
        var frame = StructureBoxes.sprite("ctcships:block/yard_frame");
        var lamp = StructureBoxes.sprite("minecraft:block/sea_lantern");
        var dark = StructureBoxes.sprite("minecraft:block/gray_concrete");
        var mark = StructureBoxes.sprite("minecraft:block/light_blue_concrete");

        for (int z = -RADIUS; z <= RADIUS; z++) {
            int half = Math.min(RADIUS, 6 - Math.abs(z));
            boxes.box(-half - 0.5, -1, z - 0.5, half + 0.5, 0, z + 0.5, base, plate);
        }

        // Guide pylons rise out of the deck, their lamps come on at the top
        float rise = ease(form / 0.6F);
        float fit = ease((form - 0.6F) / 0.4F);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                double x = 3 * sx, z = 3 * sz;
                boxes.light(light).box(x - 0.3, 0, z - 0.3, x + 0.3, 0.12, z + 0.3, plate);
                boxes.box(x - 0.16, 0.12, z - 0.16, x + 0.16, 0.12 + 0.7 * rise, z + 0.16, frame);
                if (fit > 0) {
                    double top = 0.82 + 0.03 * Math.sin(time * 0.15 + sx + 2 * sz);
                    boxes.light(LightTexture.FULL_BRIGHT).box(x - 0.2, top, z - 0.2, x + 0.2, top + 0.18 * fit, z + 0.2, lamp);
                }
            }
        }

        // Landing mark: a square around the middle, drawn outwards from the centre as the dock forms
        if (fit > 0) {
            double r = 1.5 * fit, w = 0.1;
            boxes.light(LightTexture.FULL_BRIGHT);
            boxes.inlay(-r, -r, r, -r + w, 0.004, mark, 0, 0, 1, 0.1F);
            boxes.inlay(-r, r - w, r, r, 0.004, mark, 0, 0, 1, 0.1F);
            boxes.inlay(-r, -r, -r + w, r, 0.004, mark, 0, 0, 0.1F, 1);
            boxes.inlay(r - w, -r, r, r, 0.004, mark, 0, 0, 0.1F, 1);
            boxes.inlay(-0.15, -0.15, 0.15, 0.15, 0.004, mark, 0, 0, 0.3F, 0.3F);
        }

        // Running lights: they come on one after the other while forming, then four bright groups circle the pad
        int count = EDGE.size();
        int shown = Mth.ceil(count * form);
        float phase = time * 0.25F;
        for (int i = 0; i < shown; i++) {
            int[] cell = EDGE.get(i);
            // Towards the outside of the pad
            double x = cell[0] + 0.3 * Math.signum(cell[0]), z = cell[1] + 0.3 * Math.signum(cell[1]);
            boolean bright = form < 1 || Math.floorMod(i - (int) phase, count / 4) < 3;
            boxes.light(bright ? LightTexture.FULL_BRIGHT : light)
                    .box(x - 0.08, 0, z - 0.08, x + 0.08, 0.05, z + 0.08, bright ? lamp : dark);
        }
        pose.popPose();
    }

    private static float ease(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
