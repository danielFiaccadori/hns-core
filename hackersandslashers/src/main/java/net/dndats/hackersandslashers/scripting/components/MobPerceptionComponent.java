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
 * Component encapsulating mob AI perception overrides (sight, hearing, FOV, search behavior).
 */
@HnsComponent(
        value = "perception",
        targets = {MobModifiersOverride.class},
        scope = PropertyScope.ROOT_ONLY
)
public class MobPerceptionComponent implements ScriptComponent {

    private MobModifiersOverride.PerceptionConfig perception;

    public MobPerceptionComponent() {
        this.perception = new MobModifiersOverride.PerceptionConfig();
    }

    public MobPerceptionComponent(MobModifiersOverride.PerceptionConfig perception) {
        this.perception = perception != null ? perception : new MobModifiersOverride.PerceptionConfig();
    }

    @HnsPostLoad
    private void onLoad(JsonObject json) {
        this.perception = HnsComponentSchema.of(MobModifiersOverride.PerceptionConfig.class).instantiateAndPopulate(json, null);
    }

    @Override
    public String getComponentId() {
        return "perception";
    }

    public MobModifiersOverride.PerceptionConfig getPerception() {
        return this.perception;
    }

    @Override
    public void applyTo(ScriptableObject owner) {
        if (owner instanceof MobModifiersOverride mob) {
            mob.perception = this.perception;
        }
    }
}

