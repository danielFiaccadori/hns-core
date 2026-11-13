package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonElement;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptableObject;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponTrailOverride;

/**
 * Component storing weapon parry particle trail overrides.
 */
public class ParryParticleComponent implements ScriptComponent {

    private final WeaponTrailOverride parryParticle;

    public ParryParticleComponent(WeaponTrailOverride parryParticle) {
        this.parryParticle = parryParticle;
    }

    @Override
    public String getComponentId() {
        return "parryParticle";
    }

    public WeaponTrailOverride getParryParticle() {
        return this.parryParticle;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof CombatItem item) {
            item.parryParticle = this.parryParticle;
        }
    }

    /**
     * Parses a {@link ParryParticleComponent} from a JSON string or object element.
     *
     * @param element The JSON element.
     * @return The parsed component, or null if invalid.
     */
    public static ParryParticleComponent fromJson(JsonElement element) {
        WeaponTrailOverride override = WeaponTrailOverride.fromJson(element);
        return override != null ? new ParryParticleComponent(override) : null;
    }
}

