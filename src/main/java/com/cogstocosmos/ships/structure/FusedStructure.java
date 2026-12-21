package com.cogstocosmos.ships.structure;

import net.minecraft.world.level.Level;

/** The console of a multiblock whose blocks become structure parts once it is complete. */
public interface FusedStructure {
    /** Ticks the forming animation takes on the client. */
    int FORM_TICKS = 50;

    /** Server: turns every part back into its block. Called when one of the parts is removed. */
    void unfuse();

    /**
     * Client: how far the forming animation is, 0..1. A structure that was already fused when it came into view
     * does not replay it.
     */
    final class FormClock {
        private long formedAt = Long.MIN_VALUE;
        private boolean seenOpen;

        public float progress(Level level, boolean fused, float partial) {
            if (!fused) {
                seenOpen = true;
                formedAt = Long.MIN_VALUE;
                return 0;
            }
            if (formedAt == Long.MIN_VALUE) {
                formedAt = seenOpen ? level.getGameTime() : level.getGameTime() - FORM_TICKS;
            }
            return Math.clamp((level.getGameTime() - formedAt + partial) / FORM_TICKS, 0F, 1F);
        }
    }
}
