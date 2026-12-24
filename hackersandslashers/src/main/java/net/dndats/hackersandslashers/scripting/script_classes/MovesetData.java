package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hnscript.api.annotations.HnsProperty;

import java.util.ArrayList;
import java.util.List;

public class MovesetData {

    @HnsProperty("onBasicAttack")
    public List<WeaponComboStep> onBasicAttack = new ArrayList<>();

    @HnsProperty("onMountedAttack")
    public List<WeaponComboStep> onMountedAttack = new ArrayList<>();

    public MovesetData mergeWith(MovesetData fallback) {
        if (fallback == null) {
            return this;
        }
        MovesetData merged = new MovesetData();
        merged.onBasicAttack = !isNullOrEmpty(this.onBasicAttack)
                ? copyStepList(this.onBasicAttack)
                : copyStepList(fallback.onBasicAttack);
        merged.onMountedAttack = !isNullOrEmpty(this.onMountedAttack)
                ? copyStepList(this.onMountedAttack)
                : copyStepList(fallback.onMountedAttack);
        return merged;
    }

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

    public List<WeaponComboStep> getEffectiveMountedSteps() {
        return hasMountedAttackSteps() ? this.onMountedAttack : this.onBasicAttack;
    }

    private static boolean isNullOrEmpty(List<WeaponComboStep> list) {
        return list == null || list.isEmpty();
    }

    private static List<WeaponComboStep> copyStepList(List<WeaponComboStep> source) {
        List<WeaponComboStep> copy = new ArrayList<>();
        if (source == null) {
            return copy;
        }
        for (WeaponComboStep step : source) {
            if (step == null) {
                continue;
            }
            copy.add(step.copyShallow());
        }
        return copy;
    }
}
