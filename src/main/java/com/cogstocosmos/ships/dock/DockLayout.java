package com.cogstocosmos.ships.dock;

import com.cogstocosmos.ships.item.UpgradeItem;

/** Mounts are in the same model units as tools/kestrel.py: +Z is the bow, +X is port. */
public final class DockLayout {
    public static final int WIDTH = 306;
    public static final int CENTER_X = WIDTH / 2;
    public static final int CENTER_Y = 84;
    public static final float YAW = -74;
    public static final float PITCH = 39;
    public static final float SCALE = 3.15F;
    public static final int PIVOT_Y = 7;

    public record Mount(int x, int y, int z) {
        public int screenX() {
            double yaw = Math.toRadians(YAW);
            return CENTER_X + (int) Math.round(SCALE * (x * Math.cos(yaw) + z * Math.sin(yaw)));
        }

        public int screenY() {
            double yaw = Math.toRadians(YAW);
            double pitch = Math.toRadians(PITCH);
            double depth = z * Math.cos(yaw) - x * Math.sin(yaw);
            return CENTER_Y + (int) Math.round(SCALE * (depth * Math.sin(pitch) - (y - PIVOT_Y) * Math.cos(pitch)));
        }
    }

    public static Mount mount(String model, UpgradeItem.Kind kind) {
        boolean racer = model.equals("kingfisher");
        boolean hauler = model.equals("ironwhale");
        return switch (kind) {
            case ANTI_GRAVITY_ENGINE -> hauler ? new Mount(13, 10, 11)
                    : racer ? new Mount(6, 7, 6) : new Mount(9, 8, 6);
            case LAUNCH_THRUSTER -> hauler ? new Mount(5, 7, -21)
                    : racer ? new Mount(0, 7, -21) : new Mount(9, 6, -21);
            case LIFE_SUPPORT -> hauler ? new Mount(-8, 11, 3)
                    : racer ? new Mount(-5, 8, 3) : new Mount(-8, 10, 5);
            case NAVIGATION -> hauler ? new Mount(0, 13, 15)
                    : racer ? new Mount(0, 9, 14) : new Mount(0, 8, 14);
            case FUEL_TANK -> hauler ? new Mount(8, 10, -8)
                    : racer ? new Mount(8, 9, -9) : new Mount(8, 8, -8);
            case FUEL_EFFICIENCY -> hauler ? new Mount(-9, 9, -11) : new Mount(-8, 10, -10);
        };
    }

    private DockLayout() {}
}
