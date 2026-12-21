package net.dndats.hackersandslashers.utils.helper;

import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent.AbilityEntry;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hackersandslashers.scripting.enums.AugmentType;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.ArtifactDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.SynergyData;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

public final class ObjectConventionValidator {

    @FunctionalInterface
    public interface DiagnosticSink {
        void reportError(String category, String ownerId, String message, String suggestion);
    }

    private ObjectConventionValidator() {
    }

    public static void validateCombatItem(@Nullable ResourceLocation ownerId, @Nullable CombatItem item, DiagnosticSink sink) {
        if (item == null || sink == null) {
            return;
        }
        String idStr = ownerId != null ? ownerId.toString() : "unknown";
        int[] counts = countActiveAndUltimate(AbilitiesComponent.getAttachedEntries(item));
        reportWeaponAbilityLimits("PRESET", idStr, counts[0], counts[1], sink);

        if (item.synergies != null) {
            for (Map.Entry<String, SynergyData> entry : item.synergies.entrySet()) {
                SynergyData synergy = entry.getValue();
                if (synergy == null || synergy.abilities == null) {
                    continue;
                }
                int[] synCounts = countActiveAndUltimate(synergy.abilities.getEntries());
                reportWeaponAbilityLimits("SYNERGY", idStr + " -> " + entry.getKey(), synCounts[0], synCounts[1], sink);
            }
        }
    }

    private static int[] countActiveAndUltimate(List<AbilityEntry> entries) {
        int activeCount = 0;
        int ultimateCount = 0;
        for (AbilityEntry entry : entries) {
            Ability ability = entry.resolveActiveAbility();
            if (ability == null || ability.getType() == null) {
                continue;
            }
            switch (ability.getType()) {
                case ACTIVE -> activeCount++;
                case ULTIMATE -> ultimateCount++;
                case PASSIVE -> {
                }
            }
        }
        return new int[]{activeCount, ultimateCount};
    }

    private static void reportWeaponAbilityLimits(String category, String ownerId, int activeCount, int ultimateCount, DiagnosticSink sink) {
        if (activeCount > 1) {
            sink.reportError(category, ownerId,
                    "Combat item declares " + activeCount + " ACTIVE abilities (maximum allowed is 1).",
                    "Keep at most 1 ACTIVE basic weapon ability on a combat_item and move extra active skills to artifacts.");
        }
        if (ultimateCount > 1) {
            sink.reportError(category, ownerId,
                    "Combat item declares " + ultimateCount + " ULTIMATE abilities (maximum allowed is 1).",
                    "Keep at most 1 ULTIMATE ability on a combat_item.");
        }
    }

    public static void validateArtifact(@Nullable ResourceLocation ownerId, @Nullable ArtifactDefinition artifact, DiagnosticSink sink) {
        if (artifact == null || sink == null) {
            return;
        }
        String idStr = ownerId != null ? ownerId.toString() : "unknown";
        AbilityEntry entry = artifact.getAbilityEntry();
        if (entry == null) {
            sink.reportError("ARTIFACT", idStr,
                    "Artifact is missing a singular 'ability' declaration.",
                    "Declare 'ability = <active_ability_id>' inside the artifact script.");
            return;
        }
        Ability ability = entry.resolveActiveAbility();
        if (ability == null) {
            sink.reportError("ARTIFACT", idStr,
                    "References missing ability: " + entry.formatCandidateIds(),
                    "Ensure ability definition exists in data/<namespace>/scripts/abilities/.");
            return;
        }
        if (ability.getType() != AbilityType.ACTIVE) {
            sink.reportError("ARTIFACT", idStr,
                    "Artifact references ability '" + entry.formatCandidateIds() + "' of type '" + ability.getType() + "', but only ACTIVE abilities are allowed.",
                    "Artifacts strictly host 1 ACTIVE ability.");
        }
    }

    public static void validateAugment(@Nullable ResourceLocation ownerId, @Nullable RuneDefinition augment, DiagnosticSink sink) {
        if (augment == null || sink == null) {
            return;
        }
        String idStr = ownerId != null ? ownerId.toString() : "unknown";
        AugmentType type = augment.augmentType();
        if (type == null) {
            return;
        }
        if (!type.allowsAttributes() && augment.attributes() != null && !augment.attributes().isEmpty()) {
            sink.reportError("AUGMENT", idStr,
                    "Augment of type '" + type + "' cannot declare attribute modifiers.",
                    "Move attribute modifiers to a FRAGMENT/SHARD augment.");
        }
        List<AbilityEntry> entries = AbilitiesComponent.getAttachedEntries(augment);
        if (!type.allowsAbilities() && !entries.isEmpty()) {
            sink.reportError("AUGMENT", idStr,
                    "Augment of type '" + type + "' cannot declare abilities.",
                    "Move passive abilities to a RUNE augment.");
        }
        if (!type.allowsEvents() && (!augment.getEvents().isEmpty() || !augment.getEventBlocks().isEmpty())) {
            sink.reportError("AUGMENT", idStr,
                    "Augment of type '" + type + "' cannot declare combat events.",
                    "Move reactive combat events to a RUNE augment.");
        }
        for (AbilityEntry entry : entries) {
            Ability ability = entry.resolveActiveAbility();
            if (ability == null) {
                continue;
            }
            if (!type.allowsAbilityType(ability.getType())) {
                sink.reportError("AUGMENT", idStr,
                        "Augment of type '" + type + "' references ability '" + entry.formatCandidateIds()
                                + "' of type '" + ability.getType() + "', which is disallowed.",
                        "RUNE augments only host PASSIVE abilities; FRAGMENT/SHARD augments host only attributes.");
            }
        }
    }
}
