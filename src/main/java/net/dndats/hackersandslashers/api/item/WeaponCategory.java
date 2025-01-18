package net.dndats.hackersandslashers.api.item;

public enum WeaponCategory {

    LIGHT("Light"),
    MEDIUM("Medium"),
    HEAVY("Heavy");

    private final String description;

    WeaponCategory(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

}
