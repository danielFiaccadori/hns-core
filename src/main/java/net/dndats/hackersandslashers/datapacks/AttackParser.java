package net.dndats.hackersandslashers.datapacks;

public class AttackParser {

    public static int getFrameHit(WeaponComboStep comboStep) {
        if (comboStep == null || comboStep.frameHit == null) return 0;

        return comboStep.frameHit;
    }

}
