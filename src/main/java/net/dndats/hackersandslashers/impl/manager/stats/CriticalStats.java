package net.dndats.hackersandslashers.impl.manager.stats;

public class CriticalStats {

    public float baseMultiplier;
    public float enchantmentBonus;
    public float finalMultiplier;

    public float round(float value) {
        return Math.max(1, ((int)(value * 10)) / 10f);
    }

    public float getFinalRounded() {
        return round(finalMultiplier);
    }

}
