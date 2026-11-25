package net.dndats.hackersandslashers.impl.manager.stats;

public enum ArmorWeights {

    LIGHT("Light armor"),
    MEDIUM("Medium armor"),
    HEAVY("Heavy armor");

    private ArmorWeights(final String description) {
        this.description = description;
    }

    private final String description;

    public String getDescription() {
        return description;
    }

}
