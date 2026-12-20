package net.dndats.hackersandslashers.client.gui.inspection;

import net.neoforged.bus.api.Event;

import java.util.Objects;

public class RegisterInspectionSectionsEvent extends Event {

    public void register(InspectionSection section) {
        Objects.requireNonNull(section, "section");
        InspectionManager.register(section);
    }
}
