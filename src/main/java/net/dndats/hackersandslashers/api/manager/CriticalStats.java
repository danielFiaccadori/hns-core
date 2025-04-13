package net.dndats.hackersandslashers.api.manager;

public class CriticalStats {
    public float baseMultiplier;
    public float attackSpeedFactor;
    public float damageFactor;
    public float categoryBonus;
    public float sharpnessBonus;
    public float finalMultiplier;

    public float round(float value) {
        return Math.max(1, ((int)(value * 10)) / 10f);
    }

    public float getFinalRounded() {
        return round(finalMultiplier);
    }
}
