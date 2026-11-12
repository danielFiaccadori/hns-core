package net.dndats.hackersandslashers.scripting.script_classes;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Concrete scriptable weapon envelopment (overlay / coating) definition.
 * Subclass and naming alias for {@link EnvelopmentDefinition}.
 */
public class WeaponEnvelopment extends EnvelopmentDefinition {

    public WeaponEnvelopment(ResourceLocation id, List<TrailLayer> layers) {
        super(id, layers);
    }
}

