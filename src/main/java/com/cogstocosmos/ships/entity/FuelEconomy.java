package com.cogstocosmos.ships.entity;

/** Fuel is integer mB. */
public final class FuelEconomy {
    public static int capacity(int base, int tier) {
        return base + base * tier / 2;
    }

    public static int launchCost(int base, int efficiencyTier) {
        // 10% less per efficiency tier, rounded up
        return (int) (((long) base * (10 - efficiencyTier) + 9) / 10);
    }

    private FuelEconomy() {}
}
