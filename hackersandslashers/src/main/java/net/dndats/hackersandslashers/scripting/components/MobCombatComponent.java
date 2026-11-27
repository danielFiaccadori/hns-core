package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hnscript.api.annotations.HnsComponent;
import net.dndats.hnscript.api.annotations.HnsPostLoad;
import net.dndats.hnscript.api.annotations.PropertyScope;
import net.dndats.hnscript.scripting.components.ScriptComponent;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;

/**
 * Component encapsulating mob combat configuration overrides (movesets, parry windows, attack range, windup).
 */
@HnsComponent(
        value = "combat",
        targets = {MobModifiersOverride.class},
        scope = PropertyScope.ROOT_ONLY
)
public class MobCombatComponent implements ScriptComponent {

    private MobModifiersOverride.CombatConfig combat;

    public MobCombatComponent() {
        this.combat = new MobModifiersOverride.CombatConfig();
    }

    public MobCombatComponent(MobModifiersOverride.CombatConfig combat) {
        this.combat = combat != null ? combat : new MobModifiersOverride.CombatConfig();
    }

    @HnsPostLoad
    private void onLoad(JsonObject json) {
        this.combat = HnsComponentSchema.of(MobModifiersOverride.CombatConfig.class).instantiateAndPopulate(json, null);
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
}

