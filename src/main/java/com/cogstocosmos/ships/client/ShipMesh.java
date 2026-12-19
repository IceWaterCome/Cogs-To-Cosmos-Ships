package com.cogstocosmos.ships.client;

import com.cogstocosmos.ships.CtcShips;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

/**
 * The ship's triangle mesh, converted from the Blockbench model by tools/convert_model.py (format documented there).
 * Loaded on every resource reload; coordinates are scaled to blocks here, nose towards +Z, bottom at y = 0.
 */
public final class ShipMesh {
    public static final ResourceLocation LOCATION = CtcShips.id("models/entity/ship.mesh");
    /**
     * Model units (Blockbench pixels) to blocks. 1/16 would be true Minecraft scale; 0.16 makes the 50 px long
     * model about 8 blocks long and 5.6 wide.
     */
    public static final float SCALE = 0.16F;

    @Nullable
    private static ShipMesh instance;

    private final float[] vertices; // x y z u v nx ny nz
    private final int[] triangles;
    private final boolean[] glowing;
    private final boolean anyGlowing;

    private ShipMesh(float[] vertices, int[] triangles, boolean[] glowing) {
        this.vertices = vertices;
        this.triangles = triangles;
        this.glowing = glowing;
        boolean any = false;
        for (boolean g : glowing) {
            any |= g;
        }
        this.anyGlowing = any;
    }

    public boolean hasGlowing() {
        return anyGlowing;
    }

    @Nullable
    public static ShipMesh get() {
        return instance;
    }

    public static void reload(ResourceManager resources) {
        try (InputStream raw = resources.open(LOCATION);
             DataInputStream in = new DataInputStream(new BufferedInputStream(raw))) {
            if (in.readInt() != 0x4354434D) { // "CTCM"
                throw new IOException("not a ship mesh");
            }
            int vertexCount = in.readInt();
            float[] vertices = new float[vertexCount * 8];
            float minY = Float.MAX_VALUE;
            for (int i = 0; i < vertices.length; i++) {
                vertices[i] = in.readFloat();
                if (i % 8 == 1) {
                    minY = Math.min(minY, vertices[i]);
                }
            }
            for (int v = 0; v < vertexCount; v++) {
                vertices[v * 8] *= SCALE;
                vertices[v * 8 + 1] = (vertices[v * 8 + 1] - minY) * SCALE;
                vertices[v * 8 + 2] *= SCALE;
            }
            int triangleCount = in.readInt();
            int[] triangles = new int[triangleCount * 3];
            boolean[] glowing = new boolean[triangleCount];
            for (int t = 0; t < triangleCount; t++) {
                triangles[t * 3] = in.readInt();
                triangles[t * 3 + 1] = in.readInt();
                triangles[t * 3 + 2] = in.readInt();
                glowing[t] = in.readByte() != 0;
            }
            instance = new ShipMesh(vertices, triangles, glowing);
        } catch (IOException e) {
            CtcShips.LOGGER.error("Could not load the ship mesh {}", LOCATION, e);
            instance = null;
        }
    }

    /** Emits each triangle as a quad with its last corner doubled (entity render types draw quads). */
    public void render(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, boolean glowingOnly) {
        for (int t = 0; t < glowing.length; t++) {
            if (glowingOnly && !glowing[t]) {
                continue;
            }
            int a = triangles[t * 3];
            int b = triangles[t * 3 + 1];
            int c = triangles[t * 3 + 2];
            vertex(pose, buffer, a, light, overlay);
            vertex(pose, buffer, b, light, overlay);
            vertex(pose, buffer, c, light, overlay);
            vertex(pose, buffer, c, light, overlay);
        }
    }

    private void vertex(PoseStack.Pose pose, VertexConsumer buffer, int index, int light, int overlay) {
        int o = index * 8;
        buffer.addVertex(pose, vertices[o], vertices[o + 1], vertices[o + 2])
                .setColor(0xFFFFFFFF)
                .setUv(vertices[o + 3], vertices[o + 4])
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(pose, vertices[o + 5], vertices[o + 6], vertices[o + 7]);
    }
}
