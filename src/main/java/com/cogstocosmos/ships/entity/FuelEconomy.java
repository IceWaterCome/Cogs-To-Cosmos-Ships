package com.cogstocosmos.ships.entity;

/** Fuel is integer mB. Keep the fractional anti-gravity charge in twentieths of a mB. */
public final class FuelEconomy {
    public static final int UNITS_PER_MB = 20;

    public static int capacity(int base, int tier) {
        return base + base * tier / 2;
    }

    public static int burnPerSecond(int efficiencyTier) {
        return 10 - efficiencyTier;
    }

    public static int launchCost(int base, int efficiencyTier) {
        return (int) (((long) base * burnPerSecond(efficiencyTier) + 9) / 10);
    }

    private FuelEconomy() {}
}
