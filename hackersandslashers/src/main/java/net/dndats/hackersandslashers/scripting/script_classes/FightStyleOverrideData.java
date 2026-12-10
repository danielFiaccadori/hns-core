package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hnscript.api.annotations.HnsProperty;

/**
 * Partial stance and moveset overrides applied when pairing a {@link FightStyle}
 * with another weapon style or empty hand via {@code withOffhand}.
 */
public class FightStyleOverrideData {

    /**
     * Partial stance overrides merged on top of the active base {@link StancesData}.
     */
    @HnsProperty("stances")
    public StancesData stances = null;

    /**
     * Partial moveset overrides merged on top of the active base {@link MovesetData}.
     */
    @HnsProperty("moveset")
    public MovesetData moveset = null;
}
