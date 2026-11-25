package net.dndats.hackersandslashers.impl.tooltips;

public enum WeaponWeight {

    LIGHT("Light"),
    MEDIUM("Medium"),
    HEAVY("Heavy"),
    NONE("None");

    private final String description;

    WeaponWeight(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

}
