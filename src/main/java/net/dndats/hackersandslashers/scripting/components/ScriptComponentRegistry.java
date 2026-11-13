package net.dndats.hackersandslashers.scripting.components;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.ScriptableObject;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.UltimateAbility;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Central registry responsible for parsing loose root-level {@link ScriptComponent} blocks
 * from {@link JsonObject} definitions and attaching them to {@link ScriptableObject} instances.
 */
public final class ScriptComponentRegistry {

    @FunctionalInterface
    private interface ComponentExtractor {
        ScriptComponent extract(ScriptableObject owner, JsonObject rootJson);
    }

    private static final List<ComponentExtractor> EXTRACTORS = List.of(
            extractForAny("attributes", AttributesComponent::fromJson),
            elementExtractor(
                    owner -> true,
                    AbilitiesComponent::fromJson,
                    "abilities", "attachedAbilities", "attached_abilities"
            ),
            objectExtractor(CombatItem.class, FightStyle.class, "weaponAttributes", WeaponAttributesComponent::fromJson),
            (owner, root) -> TooltipComponent.fromRootJson(root),
            objectExtractor(CombatItem.class, FightStyle.class, "handling", WeaponHandlingComponent::fromJson),
            objectExtractor(CombatItem.class, FightStyle.class, "hitboxData", HitboxComponent::fromJson),
            objectExtractor(CombatItem.class, FightStyle.class, "progressionScaling", ProgressionScalingComponent::fromJson),
            objectExtractor(CombatItem.class, FightStyle.class, "progression_scaling", ProgressionScalingComponent::fromJson),
            elementExtractor(
                    owner -> owner instanceof CombatItem || owner instanceof FightStyle,
                    ParryParticleComponent::fromJson,
                    "parryParticle", "parryTrail"
            ),
            elementExtractor(
                    owner -> owner instanceof CombatItem || owner instanceof FightStyle,
                    SpinTrailComponent::fromJson,
                    "spinTrail", "motionTrail"
            ),
            stringExtractor(
                    owner -> owner instanceof CombatItem || owner instanceof FightStyle,
                    WeaponDisplayIconComponent::new,
                    "weaponDisplayIcon", "displayIcon"
            ),
            stringExtractor(
                    owner -> owner instanceof CombatItem || owner instanceof FightStyle,
                    CombatSoundComponent::new,
                    "attackSound", "attack_sound"
            ),
            (owner, root) -> (owner instanceof CombatItem || owner instanceof FightStyle)
                    ? VisualTransformComponent.fromRootJson(root)
                    : null,
            (owner, root) -> (owner instanceof RuneDefinition)
                    ? AugmentVisualsComponent.fromRootJson(root)
                    : null,
            (owner, root) -> (owner instanceof UltimateAbility)
                    ? UltimateConfigComponent.fromRootJson(root)
                    : null,
            (owner, root) -> (owner instanceof Ability)
                    ? AbilityPropertiesComponent.fromRootJson(root)
                    : null,
            (owner, root) -> (owner instanceof TrailDefinition && hasAnyKey(root,
                    "thicknessLayers", "impactParticle", "impactParticles",
                    "terrainSliceParticle", "terrainSliceParticles",
                    "parryParticle", "parryParticles", "uvMode", "referenceLength", "arcLength"))
                    ? TrailExtrasComponent.fromRootJson(root)
                    : null,
            (owner, root) -> (owner instanceof MobModifiersOverride && root.has("stances") && root.get("stances").isJsonObject())
                    ? MobStancesComponent.fromJson(root.getAsJsonObject("stances"))
                    : null,
            (owner, root) -> (owner instanceof MobModifiersOverride && root.has("perception") && root.get("perception").isJsonObject())
                    ? MobPerceptionComponent.fromJson(root.getAsJsonObject("perception"))
                    : null,
            (owner, root) -> (owner instanceof MobModifiersOverride && root.has("combat") && root.get("combat").isJsonObject())
                    ? MobCombatComponent.fromJson(root.getAsJsonObject("combat"))
                    : null
    );

    private ScriptComponentRegistry() {
    }

    /**
     * Extracts all matching loose root-level components from {@code rootJson} and registers them on {@code owner}.
     *
     * @param owner    The target {@link ScriptableObject}.
     * @param rootJson The parsed root JSON object.
     */
    public static void populateLooseComponents(ScriptableObject owner, JsonObject rootJson) {
        if (owner == null || rootJson == null) {
            return;
        }
        for (ComponentExtractor extractor : EXTRACTORS) {
            ScriptComponent component = extractor.extract(owner, rootJson);
            if (component != null) {
                owner.addComponent(component);
            }
        }
    }

    private static ComponentExtractor extractForAny(String key, Function<JsonElement, ScriptComponent> parser) {
        return (owner, root) -> root.has(key) ? parser.apply(root.get(key)) : null;
    }

    private static ComponentExtractor objectExtractor(
            Class<?> primaryType,
            Class<?> secondaryType,
            String key,
            Function<JsonObject, ScriptComponent> parser
    ) {
        return (owner, root) -> {
            if (!primaryType.isInstance(owner) && !secondaryType.isInstance(owner)) {
                return null;
            }
            if (root.has(key) && root.get(key).isJsonObject()) {
                return parser.apply(root.getAsJsonObject(key));
            }
            return null;
        };
    }

    private static ComponentExtractor elementExtractor(
            Predicate<ScriptableObject> ownerGuard,
            Function<JsonElement, ScriptComponent> parser,
            String... keys
    ) {
        return (owner, root) -> {
            if (!ownerGuard.test(owner)) {
                return null;
            }
            for (String key : keys) {
                if (root.has(key) && !root.get(key).isJsonNull()) {
                    return parser.apply(root.get(key));
                }
            }
            return null;
        };
    }

    private static ComponentExtractor stringExtractor(
            Predicate<ScriptableObject> ownerGuard,
            Function<String, ScriptComponent> factory,
            String... keys
    ) {
        return (owner, root) -> {
            if (!ownerGuard.test(owner)) {
                return null;
            }
            for (String key : keys) {
                if (root.has(key) && !root.get(key).isJsonNull()) {
                    return factory.apply(root.get(key).getAsString());
                }
            }
            return null;
        };
    }

    private static boolean hasAnyKey(JsonObject json, String... keys) {
        for (String key : keys) {
            if (json.has(key)) {
                return true;
            }
        }
        return false;
    }
}
