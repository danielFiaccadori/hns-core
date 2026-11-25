package net.dndats.hackersandslashers.scripting.components;

import net.dndats.hnscript.scripting.components.ScriptComponent;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component encapsulating mob combat configuration overrides (movesets, parry windows, attack range, windup).
 */
public class MobCombatComponent implements ScriptComponent {

    private final MobModifiersOverride.CombatConfig combat;

    public MobCombatComponent(MobModifiersOverride.CombatConfig combat) {
        this.combat = combat != null ? combat : new MobModifiersOverride.CombatConfig();
    }

    @Override
    public String getComponentId() {
        return "combat";
    }

    public MobModifiersOverride.CombatConfig getCombat() {
        return this.combat;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof MobModifiersOverride mob) {
            mob.combat = this.combat;
        }
    }

    /**
     * Parses a {@link MobCombatComponent} from a JSON object.
     *
     * @param json The combat JSON object.
     * @return The parsed component.
     */
    public static MobCombatComponent fromJson(JsonObject json) {
        return new MobCombatComponent(MobModifiersOverride.CombatConfig.fromJson(json));
    }
}

