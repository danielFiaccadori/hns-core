package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.common.setup.ModDataPackRegistries;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.loaders.ArtifactLoader;
import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.TrailDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.ArtifactDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.MovesetData;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.SynergyData;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.scripting.loaders.EventEmitterLoader;
import net.dndats.hnscript.scripting.script_classes.EventEmitterDefinition;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.helper.ScriptIdHelper;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class DatapackValidatorHelper {

    /**
     * Performs a complete validation sweep across all loaded datapacks, checking for
     * broken references, missing abilities/styles/moves, invalid timing, or missing textures.
     * Flushes the resulting diagnostic box to FancyLogger.
     *
     * @param server Optional MinecraftServer instance for accessing custom registries.
     * @param triggeringPlayer Optional player who triggered the reload.
     */
    public static void validateAll(@Nullable MinecraftServer server, @Nullable Player triggeringPlayer) {
        validateWeaponPresets(server);
        validateFightStyles(server);
        validateAugments();
        validateArtifacts();
        validateEventEmitters();
        validateMoves(server);
        validateTrails(server);

        FancyLogger.flushDatapackDiagnostics(triggeringPlayer);
    }

    /**
     * Validates weapon presets and overrides against defined fight styles, abilities, moves, and trails.
     */
    private static void validateWeaponPresets(@Nullable MinecraftServer server) {
        Optional<Registry<TrailDefinition>> trailRegistry = getTrailRegistry(server);

        for (Map.Entry<ResourceLocation, CombatItem> entry : CombatItemLoader.INSTANCE.overrides.entrySet()) {
            ResourceLocation presetId = entry.getKey();
            CombatItem preset = entry.getValue();

            if (preset == null) {
                FancyLogger.recordDatapackError("PRESET", presetId.toString(), "Preset definition is null.", "Verify file contents.");
                continue;
            }

            if (preset.fightstyle != null && !preset.fightstyle.isBlank()) {
                ResourceLocation styleId = ScriptIdHelper.resolveScriptId(preset.fightstyle);
                if (styleId == null || FightStyleLoader.INSTANCE.getStyle(styleId) == null) {
                    FancyLogger.recordDatapackError("PRESET", presetId.toString(),
                            "References missing fightstyle: " + preset.fightstyle,
                            "Ensure fightstyle definition exists in data/<namespace>/fightstyles/.");
                }
            }

            validateAttachedAbilities("PRESET", presetId, preset);
            ObjectConventionValidator.validateCombatItem(presetId, preset, FancyLogger::recordDatapackError);
            validateMovesetActions("PRESET", presetId, preset.moveset, trailRegistry);
            validateSynergies(presetId, preset);
        }
    }

    private static void validateSynergies(ResourceLocation presetId, CombatItem preset) {
        if (preset.synergies == null || preset.synergies.isEmpty()) {
            return;
        }
        for (Map.Entry<String, SynergyData> entry : preset.synergies.entrySet()) {
            String rawPartner = entry.getKey();
            SynergyData synergy = entry.getValue();
            ResourceLocation partnerId = SynergyHelper.resolveSynergyPartnerId(presetId, rawPartner);
            if (partnerId == null || !CombatItemLoader.INSTANCE.hasItem(partnerId)) {
                FancyLogger.recordDatapackError("SYNERGY", presetId.toString(),
                        "Synergy references missing combat_item: " + rawPartner,
                        "Ensure combat_item definition exists in data/<namespace>/scripts/combat_items/.");
            }
            if (synergy == null) {
                continue;
            }
            if (synergy.fightstyle != null && !synergy.fightstyle.isBlank()) {
                ResourceLocation styleId = ScriptIdHelper.resolveScriptId(synergy.fightstyle);
                if (styleId == null || FightStyleLoader.INSTANCE.getStyle(styleId) == null) {
                    FancyLogger.recordDatapackError("SYNERGY", presetId + " -> " + rawPartner,
                            "Synergy references missing fightstyle: " + synergy.fightstyle,
                            "Ensure fightstyle definition exists in data/<namespace>/scripts/fightstyles/.");
                }
            }
            if (synergy.abilities != null) {
                for (AbilitiesComponent.AbilityEntry abilityEntry : synergy.abilities.getEntries()) {
                    if (abilityEntry.resolveActiveAbility() == null) {
                        FancyLogger.recordDatapackError("SYNERGY", presetId + " -> " + rawPartner,
                                "Synergy references missing ability: " + abilityEntry.formatCandidateIds(),
                                "Ensure ability definition exists in data/<namespace>/abilities/ or ultimates/.");
                    }
                }
            }
        }
    }

    /**
     * Validates loaded fight styles against attached abilities, moves, and trails.
     */
    private static void validateFightStyles(@Nullable MinecraftServer server) {
        Optional<Registry<TrailDefinition>> trailRegistry = getTrailRegistry(server);

        for (Map.Entry<ResourceLocation, FightStyle> entry : FightStyleLoader.INSTANCE.fightStyles.entrySet()) {
            ResourceLocation styleId = entry.getKey();
            FightStyle style = entry.getValue();

            if (style == null) {
                FancyLogger.recordDatapackError("FIGHT_STYLE", styleId.toString(), "Fight style definition is null.", "Verify file contents.");
                continue;
            }

            validateAttachedAbilities("FIGHT_STYLE", styleId, style);
            validateMovesetActions("FIGHT_STYLE", styleId, style.moveset, trailRegistry);
        }
    }

    /**
     * Validates attached abilities on loaded rune and fragment augments.
     */
    private static void validateAugments() {
        for (Map.Entry<ResourceLocation, RuneDefinition> entry : RuneDefinitionLoader.INSTANCE.runes.entrySet()) {
            ResourceLocation runeId = entry.getKey();
            RuneDefinition rune = entry.getValue();
            if (rune == null) {
                FancyLogger.recordDatapackError("AUGMENT", runeId.toString(), "Augment definition is null.", "Verify file contents.");
                continue;
            }
            validateAttachedAbilities("AUGMENT", runeId, rune);
            ObjectConventionValidator.validateAugment(runeId, rune, FancyLogger::recordDatapackError);
        }
    }

    private static void validateArtifacts() {
        for (Map.Entry<ResourceLocation, ArtifactDefinition> entry : ArtifactLoader.INSTANCE.artifacts.entrySet()) {
            ResourceLocation artifactId = entry.getKey();
            ArtifactDefinition artifact = entry.getValue();
            if (artifact == null) {
                FancyLogger.recordDatapackError("ARTIFACT", artifactId.toString(), "Artifact definition is null.", "Verify file contents.");
                continue;
            }
            ObjectConventionValidator.validateArtifact(artifactId, artifact, FancyLogger::recordDatapackError);
        }
    }

    /**
     * Validates attached abilities on loaded global event emitters.
     */
    private static void validateEventEmitters() {
        for (Map.Entry<ResourceLocation, EventEmitterDefinition> entry : EventEmitterLoader.INSTANCE.getAllEmitters().entrySet()) {
            ResourceLocation emitterId = entry.getKey();
            EventEmitterDefinition emitter = entry.getValue();
            if (emitter == null) {
                continue;
            }
            validateAttachedAbilities("EVENT_EMITTER", emitterId, emitter);
        }
    }

    private static void validateAttachedAbilities(String category, ResourceLocation ownerId, ScriptableObject owner) {
        for (AbilitiesComponent.AbilityEntry entry : AbilitiesComponent.getAttachedEntries(owner)) {
            if (entry.resolveActiveAbility() == null) {
                FancyLogger.recordDatapackError(category, ownerId.toString(),
                        "References missing ability: " + entry.formatCandidateIds(),
                        "Ensure ability definition exists in data/<namespace>/abilities/ or data/<namespace>/ultimates/.");
            }
        }
    }

    private static void validateMovesetActions(String category, ResourceLocation ownerId,
                                               @Nullable MovesetData moveset,
                                               Optional<Registry<TrailDefinition>> trailRegistry) {
        if (moveset == null) {
            return;
        }
        validateComboSteps(category, ownerId, "onBasicAttack", moveset.onBasicAttack, trailRegistry);
        validateComboSteps(category, ownerId, "onMountedAttack", moveset.onMountedAttack, trailRegistry);
    }

    /**
     * Validates a list of combo steps for missing move references or unregistered trails.
     */
    private static void validateComboSteps(String category, ResourceLocation ownerId, String actionName,
                                           List<WeaponComboStep> steps, Optional<Registry<TrailDefinition>> trailRegistry) {
        if (steps == null) return;

        for (int i = 0; i < steps.size(); i++) {
            WeaponComboStep step = steps.get(i);
            if (step == null) continue;

            String stepContext = actionName + "[#" + i + "]";

            if (step.moveId == null || step.moveId.isBlank()) {
                FancyLogger.recordDatapackError(category, ownerId.toString(),
                        "Step " + stepContext + " has no 'attack' property defined.",
                        "Specify a valid move ID in 'attack'.");
            } else {
                MoveDefinition move = MoveDefinitionLoader.getMove(step.moveId);
                if (move == null) {
                    FancyLogger.recordDatapackError(category, ownerId.toString(),
                            "Step " + stepContext + " references missing move: " + step.moveId,
                            "Ensure move definition exists in data/<namespace>/moves/" + step.moveId + ".json");
                }
            }

            if (step.weaponVfx != null && step.weaponVfx.base_vfx != null && !isTrailRegistered(step.weaponVfx.base_vfx, trailRegistry)) {
                FancyLogger.recordDatapackWarn(category, ownerId.toString(),
                        "Step " + stepContext + " references unregistered weapon_vfx: " + step.weaponVfx.base_vfx,
                        "Ensure weapon_vfx definition exists in data/<namespace>/scripts/weapon_vfx/.");
            }
        }
    }

    /**
     * Validates loaded move definitions for missing animations, inverted attack windows, or unregistered trails.
     *
     * @param server Optional MinecraftServer instance.
     */
    private static void validateMoves(@Nullable MinecraftServer server) {
        Optional<Registry<TrailDefinition>> trailRegistry = getTrailRegistry(server);

        for (Map.Entry<ResourceLocation, MoveDefinition> entry : MoveDefinitionLoader.INSTANCE.moves.entrySet()) {
            ResourceLocation moveId = entry.getKey();
            MoveDefinition move = entry.getValue();

            if (move == null) {
                FancyLogger.recordDatapackError("MOVE", moveId.toString(), "Move definition is null.", "Verify file contents.");
                continue;
            }

            if (move.animation == null || move.animation.isBlank()) {
                FancyLogger.recordDatapackError("MOVE", moveId.toString(),
                        "Missing or blank 'animation' property.",
                        "Define a valid player animation identifier (e.g. 'hackersandslashers:hnsattack_...').");
            }

            if (move.attackWindowStart != null && move.attackWindowEnd != null && move.attackWindowStart > move.attackWindowEnd) {
                FancyLogger.recordDatapackWarn("MOVE", moveId.toString(),
                        "attack_window_start (" + move.attackWindowStart + "s) is greater than attack_window_end (" + move.attackWindowEnd + "s).",
                        "Adjust the attack window timestamps so start precedes end.");
            }

            if (move.weaponVfx != null && move.weaponVfx.base_vfx != null && !isTrailRegistered(move.weaponVfx.base_vfx, trailRegistry)) {
                FancyLogger.recordDatapackWarn("MOVE", moveId.toString(),
                        "Referenced weapon_vfx '" + move.weaponVfx.base_vfx + "' is not registered.",
                        "Ensure weapon_vfx exists in data/<namespace>/scripts/weapon_vfx/.");
            }
        }
    }

    private static boolean isTrailRegistered(ResourceLocation vfxId, Optional<Registry<TrailDefinition>> trailRegistry) {
        if (TrailDefinitionLoader.INSTANCE.hasTrail(vfxId)) {
            return true;
        }
        if (trailRegistry.isPresent()) {
            return trailRegistry.get().containsKey(vfxId);
        }
        return TrailDefinitionLoader.INSTANCE.trails.isEmpty();
    }

    /**
     * Validates loaded trail definitions for missing layers or textures.
     *
     * @param server Optional MinecraftServer instance.
     */
    private static void validateTrails(@Nullable MinecraftServer server) {
        Optional<Registry<TrailDefinition>> trailRegistry = getTrailRegistry(server);
        if (trailRegistry.isEmpty()) return;

        for (var entry : trailRegistry.get().entrySet()) {
            ResourceLocation trailId = entry.getKey().location();
            TrailDefinition trail = entry.getValue();

            if (trail.getLayers().isEmpty() && trail.getThicknessLayers().isEmpty()) {
                FancyLogger.recordDatapackWarn("TRAIL", trailId.toString(),
                        "Trail definition has no active ribbon or thickness layers.",
                        "Add at least one layer to 'layers' or 'thicknessLayers'.");
            }

            for (TrailLayer layer : trail.getLayers()) {
                if (layer.getTextures() == null || layer.getTextures().isEmpty()) {
                    FancyLogger.recordDatapackWarn("TRAIL", trailId.toString(),
                            "Trail layer '" + (layer.getId() != null ? layer.getId() : "default") + "' has no textures defined.",
                            "Define at least one texture path under 'textures'.");
                }
            }
        }
    }

    private static Optional<Registry<TrailDefinition>> getTrailRegistry(@Nullable MinecraftServer server) {
        if (server == null) return Optional.empty();
        return server.registryAccess().registry(ModDataPackRegistries.TRAIL_DEFINITION_REGISTRY);
    }
}
