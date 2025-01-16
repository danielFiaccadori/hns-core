package net.dndats.hackersandslashers.api.item;

public enum WeaponCategory {

    SHORT("Short"),
    MEDIUM("Medium"),
    HEAVY("Heavy"),
    NIMBLE("Nimble");

    private final String description;

    WeaponCategory(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

}
