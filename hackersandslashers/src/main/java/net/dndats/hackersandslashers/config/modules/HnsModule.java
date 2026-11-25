package net.dndats.hackersandslashers.config.modules;

public enum HnsModule {

    DAGGERS_AND_THIEVES("daggersandthieves"),
    BLADES_AND_HONOR("bladesandhonor");

    private String modId;

    HnsModule(String modId) {
        this.modId = modId;
    }

}
