package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.common.setup.ModDataPackRegistries;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.CombatScriptLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.MovesetActionData;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailLayer;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.scripting.script_classes.CombatScript;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Utility helper responsible for validating the semantic integrity and cross-references
 * of loaded datapacks (weapon presets, movesets, and trail definitions).
 */
public class DatapackValidatorHelper {

    /**
     * Performs a complete validation sweep across all loaded datapacks, checking for
     * broken references, missing animations, invalid timing, or missing textures.
     * Flushes the resulting diagnostic box to FancyLogger.
     *
     * @param server Optional MinecraftServer instance for accessing custom registries.
     * @param triggeringPlayer Optional player who triggered the reload.
     */
    public static void validateAll(@Nullable MinecraftServer server, @Nullable Player triggeringPlayer) {
        validateWeaponPresets(server);
        validateMoves(server);
        validateTrails(server);

        FancyLogger.flushDatapackDiagnostics(triggeringPlayer);
    }

    /**
     * Validates weapon presets and overrides against defined moves and registered trails.
     *
     * @param server Optional MinecraftServer instance.
     */
    private static void validateWeaponPresets(@Nullable MinecraftServer server) {
        Optional<Registry<TrailDefinition>> trailRegistry = getTrailRegistry(server);

        for (Map.Entry<ResourceLocation, CombatScript> entry : CombatScriptLoader.INSTANCE.overrides.entrySet()) {
            ResourceLocation presetId = entry.getKey();
            CombatScript preset = entry.getValue();

            if (preset == null) {
                FancyLogger.recordDatapackError("PRESET", presetId.toString(), "Preset definition is null.", "Verify file contents.");
                continue;
            }

            if (preset.moveset != null && preset.moveset.actions != null) {
                for (Map.Entry<String, MovesetActionData> actionEntry : preset.moveset.actions.entrySet()) {
                    String actionName = actionEntry.getKey();
                    MovesetActionData actionData = actionEntry.getValue();
                    if (actionData == null) continue;

                    validateComboSteps(presetId, actionName, "oneHanded", actionData.oneHanded, trailRegistry);
                    validateComboSteps(presetId, actionName, "dualHanded", actionData.dualHanded, trailRegistry);
                }
            }

            if (preset.parryParticle != null && preset.parryParticle.base_trail != null && trailRegistry.isPresent()) {
                if (!trailRegistry.get().containsKey(preset.parryParticle.base_trail)) {
                    FancyLogger.recordDatapackWarn("PRESET", presetId.toString(),
                            "Referenced parry trail '" + preset.parryParticle.base_trail + "' is not registered.",
                            "Check trail definition in data/<namespace>/trail_definitions/.");
                }
            }
        }
    }

    /**
     * Validates a list of combo steps for missing move references or unregistered trails.
     */
    private static void validateComboSteps(ResourceLocation presetId, String actionName, String handedness,
                                           List<WeaponComboStep> steps, Optional<Registry<TrailDefinition>> trailRegistry) {
        if (steps == null) return;

        for (int i = 0; i < steps.size(); i++) {
            WeaponComboStep step = steps.get(i);
            if (step == null) continue;

            String stepContext = actionName + "[" + handedness + "#" + i + "]";

            if (step.moveId == null || step.moveId.isBlank()) {
                FancyLogger.recordDatapackError("PRESET", presetId.toString(),
                        "Step " + stepContext + " has no 'attack' property defined.",
                        "Specify a valid move ID in 'attack'.");
            } else {
                MoveDefinition move = MoveDefinitionLoader.getMove(step.moveId);
                if (move == null) {
                    FancyLogger.recordDatapackError("PRESET", presetId.toString(),
                            "Step " + stepContext + " references missing move: " + step.moveId,
                            "Ensure move definition exists in data/<namespace>/moves/" + step.moveId + ".json");
                }
            }

            if (step.moveCritId != null && !step.moveCritId.isBlank()) {
                MoveDefinition critMove = MoveDefinitionLoader.getMove(step.moveCritId);
                if (critMove == null) {
                    FancyLogger.recordDatapackError("PRESET", presetId.toString(),
                            "Step " + stepContext + " references missing crit move: " + step.moveCritId,
                            "Ensure move definition exists in data/<namespace>/moves/" + step.moveCritId + ".json");
                }
            }

            if (step.trailParticle != null && step.trailParticle.base_trail != null && trailRegistry.isPresent()) {
                if (!trailRegistry.get().containsKey(step.trailParticle.base_trail)) {
                    FancyLogger.recordDatapackWarn("PRESET", presetId.toString(),
                            "Step " + stepContext + " references unregistered trail: " + step.trailParticle.base_trail,
                            "Ensure trail definition exists in data/<namespace>/trail_definitions/.");
                }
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

            if (move.trailParticle != null && move.trailParticle.base_trail != null && trailRegistry.isPresent()) {
                if (!trailRegistry.get().containsKey(move.trailParticle.base_trail)) {
                    FancyLogger.recordDatapackWarn("MOVE", moveId.toString(),
                            "Referenced trail '" + move.trailParticle.base_trail + "' is not registered.",
                            "Ensure trail exists in data/<namespace>/trail_definitions/.");
                }
            }
        }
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
