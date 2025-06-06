package net.dndats.hackersandslashers.impl.tooltips;

public enum WeaponCategory {

    LIGHT("Light"),
    MEDIUM("Medium"),
    HEAVY("Heavy"),
    NONE("None");

    private final String description;

    WeaponCategory(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

}
