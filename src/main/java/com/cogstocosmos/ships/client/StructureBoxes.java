package com.cogstocosmos.ships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws the fused shipyard and dock: boxes textured with block sprites, tiled once per block so a long beam does not
 * stretch its texture. One instance lives for one render call.
 */
final class StructureBoxes {
    private final PoseStack.Pose pose;
    private final VertexConsumer out;
    private int light;

    StructureBoxes(PoseStack pose, MultiBufferSource buffers, int light) {
        this.pose = pose.last();
        this.out = buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        this.light = light;
    }

    static TextureAtlasSprite sprite(String id) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(ResourceLocation.parse(id));
    }

    /** The light of everything drawn from now on; glowing parts use {@link LightTexture#FULL_BRIGHT}. */
    StructureBoxes light(int light) {
        this.light = light;
        return this;
    }

    /** A box with the same sprite on all sides. */
    void box(double x0, double y0, double z0, double x1, double y1, double z1, TextureAtlasSprite sprite) {
        box(x0, y0, z0, x1, y1, z1, sprite, sprite);
    }

    /** A box with one sprite on top and bottom and another on its sides. */
    void box(double x0, double y0, double z0, double x1, double y1, double z1,
             TextureAtlasSprite ends, TextureAtlasSprite sides) {
        if (x1 - x0 < 1e-4 || y1 - y0 < 1e-4 || z1 - z0 < 1e-4) {
            return;
        }
        float dx = (float) (x1 - x0), dy = (float) (y1 - y0), dz = (float) (z1 - z0);
        face(x0, y1, z0, 1, 0, 0, dx, 0, 0, 1, dz, 0, 1, 0, ends, false);
        face(x0, y0, z0, 1, 0, 0, dx, 0, 0, 1, dz, 0, -1, 0, ends, false);
        face(x0, y0, z0, 1, 0, 0, dx, 0, 1, 0, dy, 0, 0, -1, sides, true);
        face(x0, y0, z1, 1, 0, 0, dx, 0, 1, 0, dy, 0, 0, 1, sides, true);
        face(x0, y0, z0, 0, 0, 1, dz, 0, 1, 0, dy, -1, 0, 0, sides, true);
        face(x1, y0, z0, 0, 0, 1, dz, 0, 1, 0, dy, 1, 0, 0, sides, true);
    }

    /**
     * A flat piece lying on top of something: one part of a sprite (u and v in 0..1), repeated along its longer side.
     */
    void inlay(double x0, double z0, double x1, double z1, double y, TextureAtlasSprite sprite,
               float u0, float v0, float u1, float v1) {
        boolean alongX = x1 - x0 >= z1 - z0;
        double length = alongX ? x1 - x0 : z1 - z0;
        for (double a = 0; a < length - 1e-4; a += 1) {
            double b = Math.min(a + 1, length);
            float part = (float) (b - a);
            if (alongX) {
                quad(x0 + a, y, z0, x0 + b, y, z0, x0 + b, y, z1, x0 + a, y, z1,
                        sprite.getU(u0), sprite.getV(v0), sprite.getU(u0 + (u1 - u0) * part), sprite.getV(v1), 0, 1, 0, false);
            } else {
                quad(x0, y, z0 + a, x1, y, z0 + a, x1, y, z0 + b, x0, y, z0 + b,
                        sprite.getU(u0), sprite.getV(v0), sprite.getU(u1), sprite.getV(v0 + (v1 - v0) * part), 0, 1, 0, false);
            }
        }
    }

    /** One side of a box, cut into tiles of at most one block. The second axis runs upwards on a vertical side. */
    private void face(double ox, double oy, double oz, int ux, int uy, int uz, float lengthU,
                      int vx, int vy, int vz, float lengthV, int nx, int ny, int nz,
                      TextureAtlasSprite sprite, boolean upright) {
        // A side narrower than a block shows the whole sprite, squeezed, instead of a cut-off piece of it
        float fitU = Math.min(1, lengthU), fitV = Math.min(1, lengthV);
        for (float a = 0; a < lengthU - 1e-4F; a += 1) {
            float a1 = Math.min(a + 1, lengthU);
            for (float b = 0; b < lengthV - 1e-4F; b += 1) {
                float b1 = Math.min(b + 1, lengthV);
                quad(ox + ux * a + vx * b, oy + uy * a + vy * b, oz + uz * a + vz * b,
                        ox + ux * a1 + vx * b, oy + uy * a1 + vy * b, oz + uz * a1 + vz * b,
                        ox + ux * a1 + vx * b1, oy + uy * a1 + vy * b1, oz + uz * a1 + vz * b1,
                        ox + ux * a + vx * b1, oy + uy * a + vy * b1, oz + uz * a + vz * b1,
                        sprite.getU(0), sprite.getV(upright ? 1 : 0),
                        sprite.getU((a1 - a) / fitU), sprite.getV(upright ? 1 - (b1 - b) / fitV : (b1 - b) / fitV),
                        nx, ny, nz, false);
            }
        }
    }

    /** Corners in order: (u0, v0), (u1, v0), (u1, v1), (u0, v1). */
    private void quad(double x0, double y0, double z0, double x1, double y1, double z1,
                      double x2, double y2, double z2, double x3, double y3, double z3,
                      float u0, float v0, float u1, float v1, int nx, int ny, int nz, boolean unused) {
        vertex(x0, y0, z0, u0, v0, nx, ny, nz);
        vertex(x1, y1, z1, u1, v0, nx, ny, nz);
        vertex(x2, y2, z2, u1, v1, nx, ny, nz);
        vertex(x3, y3, z3, u0, v1, nx, ny, nz);
    }

    private void vertex(double x, double y, double z, float u, float v, int nx, int ny, int nz) {
        out.addVertex(pose, (float) x, (float) y, (float) z).setColor(255, 255, 255, 255).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
