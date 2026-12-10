package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hnscript.api.annotations.HnsProperty;

import java.util.ArrayList;
import java.util.List;


/**
 * Data model declaring typed combo sequences for basic and mounted attacks.
 */
public class MovesetData {

    /** Basic ground/air attack combo steps ({@code onBasicAttack = [...]}). */
    @HnsProperty("onBasicAttack")
    public List<WeaponComboStep> onBasicAttack = new ArrayList<>();

    /** Mounted attack combo steps ({@code onMountedAttack = [...]}). */
    @HnsProperty("onMountedAttack")
    public List<WeaponComboStep> onMountedAttack = new ArrayList<>();

    /**
     * Merges this moveset with a fallback moveset, keeping any non-empty event list declared here
     * and falling back per event list when empty.
     *
     * @param fallback base moveset providing default steps for omitted events
     * @return merged {@link MovesetData}
     */
    public MovesetData mergeWith(MovesetData fallback) {
        if (fallback == null) {
            return this;
        }
        MovesetData merged = new MovesetData();
        merged.onBasicAttack = !isNullOrEmpty(this.onBasicAttack)
                ? copyStepList(this.onBasicAttack, false)
                : copyStepList(fallback.onBasicAttack, false);
        merged.onMountedAttack = !isNullOrEmpty(this.onMountedAttack)
                ? copyStepList(this.onMountedAttack, false)
                : copyStepList(fallback.onMountedAttack, false);
        return merged;
    }

    /**
     * Creates a copy of this moveset with {@code RIGHT} and {@code LEFT} handedness swapped on every step,
     * used when applying a bidirectional {@code withOffhand} override in reverse hand order.
     *
     * @return new {@link MovesetData} with mirrored {@code usedHand} values
     */
    public MovesetData copyWithSwappedHands() {
        MovesetData swapped = new MovesetData();
        swapped.onBasicAttack = copyStepList(this.onBasicAttack, true);
        swapped.onMountedAttack = copyStepList(this.onMountedAttack, true);
        return swapped;
    }

    /**
     * Returns {@code true} if no basic or mounted combo steps are defined.
     */
    public boolean isEmpty() {
        return isNullOrEmpty(this.onBasicAttack)
                && isNullOrEmpty(this.onMountedAttack);
    }

    public boolean hasBasicAttackSteps() {
        return !isNullOrEmpty(this.onBasicAttack);
    }

    public boolean hasMountedAttackSteps() {
        return !isNullOrEmpty(this.onMountedAttack);
    }

    /**
     * Resolves mounted attack steps when present, otherwise falling back to {@code onBasicAttack}.
     */
    public List<WeaponComboStep> getEffectiveMountedSteps() {
        return hasMountedAttackSteps() ? this.onMountedAttack : this.onBasicAttack;
    }

    private static boolean isNullOrEmpty(List<WeaponComboStep> list) {
        return list == null || list.isEmpty();
    }

    private static List<WeaponComboStep> copyStepList(List<WeaponComboStep> source, boolean swapHands) {
        List<WeaponComboStep> copy = new ArrayList<>();
        if (source == null) {
            return copy;
        }
        for (WeaponComboStep step : source) {
            if (step == null) {
                continue;
            }
            copy.add(swapHands ? step.copyWithSwappedHand() : step.copyShallow());
        }
        return copy;
    }
}
