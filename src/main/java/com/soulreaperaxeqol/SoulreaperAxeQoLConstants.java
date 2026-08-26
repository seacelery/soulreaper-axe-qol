package com.soulreaperaxeqol;

import java.awt.Color;

public final class SoulreaperAxeQoLConstants
{
    private SoulreaperAxeQoLConstants() {}

    public static final Color NATIVE_SPEC_ORB_DISABLED_COLOR = new Color(0x878885);

    public static final int DEFAULT_TOTAL_SPEC_REGEN_TICKS = 50;
    public static final int LIGHTBEARER_TOTAL_SPEC_REGEN_TICKS = DEFAULT_TOTAL_SPEC_REGEN_TICKS / 2;

    public static final int SOULREAPER_MAX_STACKS = 5;
    public static final int SOULREAPER_STACK_DECREMENT_TICKS = 50;

    public static final int SOULREAPER_ATTACK_ANIMATION_1 = 10171;
    public static final int SOULREAPER_ATTACK_ANIMATION_2 = 10172;
    public static final int SOULREAPER_SPEC_ANIMATION = 10173;

    /**
     * Reproduces [proc,orbs_update].cs2's colour ramp exactly: red at 0, through yellow at the
     * halfway point, to green at max. Every orb in the game (health, prayer, run energy, spec,
     * and the Soulreaper stack orb itself) uses this same two-segment interpolation.
     */
    public static Color getOrbTextColor(int value, int max)
    {
        if (max <= 0) max = 1;
        if (value < 0) value = 0;
        if (value > max) value = max;

        int half = max / 2;
        if (half <= 0) {
            return value >= max ? new Color(0, 255, 0) : new Color(255, 0, 0);
        }

        if (value > half) {
            int red = 255 - 255 * (value - half) / half;
            return new Color(red, 255, 0);
        }

        int green = value * 255 / half;
        return new Color(255, green, 0);
    }
}
