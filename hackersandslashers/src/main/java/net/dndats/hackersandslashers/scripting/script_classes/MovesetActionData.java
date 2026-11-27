package net.dndats.hackersandslashers.scripting.script_classes;

import net.dndats.hnscript.api.annotations.HnsProperty;

import java.util.ArrayList;
import java.util.List;

public class MovesetActionData {

    @HnsProperty("oneHanded")
    public List<WeaponComboStep> oneHanded = new ArrayList<>();

    @HnsProperty("dualHanded")
    public List<WeaponComboStep> dualHanded = new ArrayList<>();

    public boolean hasAnySteps() {
        return (this.oneHanded != null && !this.oneHanded.isEmpty())
                || (this.dualHanded != null && !this.dualHanded.isEmpty());
    }
}
