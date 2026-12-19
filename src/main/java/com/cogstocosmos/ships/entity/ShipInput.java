package com.cogstocosmos.ships.entity;

/**
 * The pilot's keys for one tick.
 *
 * @param forward W = 1, S = -1
 * @param left    A = 1, D = -1
 * @param descend descent key: sink straight down
 * @param roll    roll right (E) = 1, roll left (Q) = -1
 */
public record ShipInput(float forward, float left, boolean descend, float roll) {
    public static final ShipInput NONE = new ShipInput(0, 0, false, 0);
}
