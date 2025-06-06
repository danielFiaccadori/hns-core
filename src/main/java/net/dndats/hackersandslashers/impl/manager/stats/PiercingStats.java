package net.dndats.hackersandslashers.impl.manager.stats;

public class PiercingStats {

    public float armorPenetration;
    public float lethality;

    public float round(float value) {
        return Math.max(0, ((int)(value * 10)) / 10f);
    }

    public float getFinalArmorPenetrationRounded() {
        return round(armorPenetration);
    }

    public float getFinalLethalityRounded() {
        return round(lethality);
    }

}
