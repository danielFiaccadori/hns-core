package net.dndats.hackersandslashers.impl.combat.mechanics.ability;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.PlayerRuneData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.VanillaResourceProviders;
import net.dndats.hackersandslashers.impl.combat.resources.style.StyleResourceHelper;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject.TooltipAbility;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Stateless helper resolving active/ultimate abilities equipped on weapons, fight styles, and socketed runes,
 * and handling polymorphic resource validation and deduction for ability activations.
 */
public final class AbilityHelper {

    private static final List<String> AUTO_SLOT_KEYBINDS = List.of("ability_1", "ability_2", "ability_3", "ability_4");

    /**
     * Resolved triggerable ability together with its attachment parameter overrides and ownership scope.
     */
    public record ResolvedAbility(
            Ability ability,
            @Nullable Map<String, Object> paramOverrides,
            boolean weaponBound,
            @Nullable String effectiveKeybind
    ) {
        @Nullable
        public ResourceLocation id() {
            return this.ability != null ? this.ability.getId() : null;
        }
    }

    private AbilityHelper() {
    }

    /**
     * Resolves all active/ultimate abilities currently available on the player's equipped weapon,
     * active fightstyle, and socketed runes (deduplicated by ability ID).
     */
    public static List<ResolvedAbility> resolveTriggerableAbilities(@Nullable Player player) {
        if (player == null) {
            return List.of();
        }
        List<ResolvedAbility> resolved = new ArrayList<>();
        Set<ResourceLocation> seenIds = new HashSet<>();
        int nextAutoSlotIdx = 0;

        ItemStack mainHand = player.getMainHandItem();
        CombatItem combatItem = ItemHelper.resolveScriptStats(mainHand, player);
        if (combatItem != null) {
            nextAutoSlotIdx = collectFromOwner(combatItem, true, seenIds, resolved, nextAutoSlotIdx);

            ResourceLocation styleId = FightStyleManager.getRedirectedStyle(player);
            if (styleId == null && combatItem.fightstyle != null && !combatItem.fightstyle.isBlank()) {
                styleId = parseId(combatItem.fightstyle);
            }
            if (styleId != null) {
                FightStyle fightStyle = FightStyleLoader.INSTANCE.getStyle(styleId);
                if (fightStyle != null) {
                    nextAutoSlotIdx = collectFromOwner(fightStyle, true, seenIds, resolved, nextAutoSlotIdx);
                }
            }

            if (combatItem.ultimateId != null && seenIds.add(combatItem.ultimateId)) {
                Ability ult = AbilityLoader.INSTANCE.getAbility(combatItem.ultimateId);
                if (ult != null && ult.isActiveTriggerable()) {
                    String bind = ult.getKeybind() != null ? ult.getKeybind() : "ultimate";
                    resolved.add(new ResolvedAbility(ult, null, true, bind));
                }
            }
        }

        PlayerRuneData runeData = player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
        if (runeData != null) {
            for (ItemStack runeStack : runeData.getAllRunes()) {
                if (runeStack.isEmpty()) {
                    continue;
                }
                RuneDefinition rune = RuneManager.getRuneDefinition(runeStack);
                if (rune != null) {
                    nextAutoSlotIdx = collectFromOwner(rune, false, seenIds, resolved, nextAutoSlotIdx);
                }
            }
        }

        return resolved;
    }

    /**
     * Finds the first triggerable {@link ResolvedAbility} bound to {@code keybind} on the player.
     */
    @Nullable
    public static ResolvedAbility findAbilityByKeybind(@Nullable Player player, @Nullable String keybind) {
        if (player == null || keybind == null || keybind.isBlank()) {
            return null;
        }
        String normalized = keybind.trim();
        for (ResolvedAbility candidate : resolveTriggerableAbilities(player)) {
            if (candidate.effectiveKeybind() != null && candidate.effectiveKeybind().equalsIgnoreCase(normalized)) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * Checks whether {@code player} satisfies all Style and polymorphic resource requirements to cast {@code ability}.
     */
    public static boolean canAffordAbility(@Nullable Player player, @Nullable Ability ability) {
        if (player == null || ability == null) {
            return false;
        }
        ResourceCostSpec costSpec = ability.getCostSpec();
        int requiredStyle = resolveEffectiveRequiredStyle(ability, costSpec);
        if (requiredStyle > 0 && StyleResourceHelper.getStylePoints(player) < requiredStyle) {
            return false;
        }
        return CombatResourceHelper.canAffordCostSpec(player, costSpec);
    }

    /**
     * Atomically validates and deducts Style Points and polymorphic {@link ResourceCostSpec} clauses for {@code ability}.
     *
     * @return {@code true} if all costs were satisfied and consumed.
     */
    public static boolean consumeAbilityCosts(@Nullable Player player, @Nullable Ability ability) {
        if (player == null || ability == null) {
            return false;
        }
        ResourceCostSpec costSpec = ability.getCostSpec();
        int requiredStyle = resolveEffectiveRequiredStyle(ability, costSpec);
        if (requiredStyle > 0 && StyleResourceHelper.getStylePoints(player) < requiredStyle) {
            return false;
        }
        if (!CombatResourceHelper.consumeCostSpec(player, costSpec, false, false)) {
            return false;
        }
        boolean styleActive = CombatResourceRegistry.isResourceActive(VanillaResourceProviders.STYLE_ID);
        if (styleActive) {
            if (ability.isConsumeAllStyle()) {
                StyleResourceHelper.setStylePoints(player, (byte) 0);
            } else if (requiredStyle > 0 && !hasExplicitStyleClause(costSpec)) {
                StyleResourceHelper.setStylePoints(player,
                        (byte) Math.max(0, StyleResourceHelper.getStylePoints(player) - requiredStyle));
            }
        }
        return true;
    }

    /**
     * Builds the parameter override map combining declared {@code param var} defaults and weapon overrides.
     */
    @Nullable
    public static Map<String, Object> mergeAbilityParameters(
            @Nullable Ability ability,
            @Nullable Map<String, Object> entryOverrides
    ) {
        if (ability == null) {
            return entryOverrides;
        }
        Map<String, Object> declared = ability.getDeclaredParameters();
        boolean hasDeclared = declared != null && !declared.isEmpty();
        boolean hasOverrides = entryOverrides != null && !entryOverrides.isEmpty();
        if (!hasDeclared && !hasOverrides) {
            return null;
        }
        Map<String, Object> merged = new HashMap<>();
        if (hasDeclared) {
            merged.putAll(declared);
        }
        if (hasOverrides) {
            merged.putAll(entryOverrides);
        }
        return merged;
    }

    /**
     * Resolves all tooltip entries to render for a {@link CombatItem}, combining explicit
     * {@code tooltipItemAbilities} declared on the item with descriptions defined directly on
     * attached {@link Ability} scripts and the item's ultimate ability.
     * Abilities without tooltip text (or with {@code showInTooltip = false}) remain hidden.
     */
    public static List<TooltipAbility> resolveItemTooltipAbilities(@Nullable CombatItem combatItem) {
        if (combatItem == null) {
            return List.of();
        }

        List<TooltipAbility> result = new ArrayList<>();
        Set<String> manualTitles = new HashSet<>();
        if (combatItem.tooltipData != null && combatItem.tooltipData.tooltipItemAbilities != null) {
            for (TooltipAbility manual : combatItem.tooltipData.tooltipItemAbilities) {
                if (manual == null) {
                    continue;
                }
                result.add(manual);
                if (manual.abilityTitle != null && !manual.abilityTitle.isBlank()) {
                    manualTitles.add(manual.abilityTitle.trim());
                }
            }
        }

        Set<ResourceLocation> seenAbilityIds = new HashSet<>();
        collectTooltipAbilitiesFromOwner(combatItem, seenAbilityIds, manualTitles, result);

        FightStyle linkedStyle = null;
        if (combatItem.fightstyle != null && !combatItem.fightstyle.isBlank()) {
            ResourceLocation styleId = parseId(combatItem.fightstyle);
            linkedStyle = styleId != null ? FightStyleLoader.INSTANCE.getStyle(styleId) : null;
            if (linkedStyle != null) {
                collectTooltipAbilitiesFromOwner(linkedStyle, seenAbilityIds, manualTitles, result);
            }
        }

        ResourceLocation resolvedUltimateId = combatItem.ultimateId != null
                ? combatItem.ultimateId
                : (linkedStyle != null ? linkedStyle.ultimateId : null);
        if (resolvedUltimateId != null && seenAbilityIds.add(resolvedUltimateId)) {
            Ability ultimate = AbilityLoader.INSTANCE.getAbility(resolvedUltimateId);
            appendAbilityTooltipIfVisible(ultimate, null, manualTitles, result);
        }

        return result;
    }

    private static void collectTooltipAbilitiesFromOwner(
            ScriptableObject owner,
            Set<ResourceLocation> seenAbilityIds,
            Set<String> manualTitles,
            List<TooltipAbility> out
    ) {
        for (AbilitiesComponent.AbilityEntry entry : AbilitiesComponent.getAttachedEntries(owner)) {
            Ability ability = entry.resolveActiveAbility();
            if (ability == null) {
                continue;
            }
            ResourceLocation id = ability.getId() != null ? ability.getId() : entry.abilityId();
            if (id != null && !seenAbilityIds.add(id)) {
                continue;
            }
            Map<String, Object> mergedParams = mergeAbilityParameters(ability, entry.parameters());
            appendAbilityTooltipIfVisible(ability, mergedParams, manualTitles, out);
        }
    }

    private static void appendAbilityTooltipIfVisible(
            @Nullable Ability ability,
            @Nullable Map<String, Object> mergedParams,
            Set<String> manualTitles,
            List<TooltipAbility> out
    ) {
        if (ability == null || !ability.shouldDisplayInTooltip()) {
            return;
        }
        TooltipAbility generated = ability.toTooltipAbility(mergedParams);
        if (generated == null) {
            return;
        }
        if (generated.abilityTitle != null && !generated.abilityTitle.isBlank()
                && manualTitles.contains(generated.abilityTitle.trim())) {
            return;
        }
        out.add(generated);
    }

    private static int collectFromOwner(
            ScriptableObject owner,
            boolean weaponBound,
            Set<ResourceLocation> seenIds,
            List<ResolvedAbility> out,
            int nextAutoSlotIdx
    ) {
        for (AbilitiesComponent.AbilityEntry entry : AbilitiesComponent.getAttachedEntries(owner)) {
            Ability ability = entry.resolveActiveAbility();
            if (ability == null || !ability.isActiveTriggerable()) {
                continue;
            }
            ResourceLocation id = ability.getId() != null ? ability.getId() : entry.abilityId();
            if (id == null || !seenIds.add(id)) {
                continue;
            }
            String bind = ability.getKeybind();
            if (bind == null || bind.isBlank()) {
                if (ability.isUltimate()) {
                    bind = "ultimate";
                } else if (nextAutoSlotIdx < AUTO_SLOT_KEYBINDS.size()) {
                    bind = AUTO_SLOT_KEYBINDS.get(nextAutoSlotIdx++);
                }
            }
            out.add(new ResolvedAbility(ability, entry.parameters(), weaponBound, bind));
        }
        return nextAutoSlotIdx;
    }

    private static int resolveEffectiveRequiredStyle(Ability ability, ResourceCostSpec costSpec) {
        int required = ability.getRequiredStylePoints();
        if (required <= 0) {
            return 0;
        }
        if (!CombatResourceRegistry.isResourceActive(VanillaResourceProviders.STYLE_ID)
                && (costSpec == null || !costSpec.requireResource())) {
            return 0;
        }
        return required;
    }

    private static boolean hasExplicitStyleClause(@Nullable ResourceCostSpec spec) {
        if (spec == null || spec.isEmpty()) {
            return false;
        }
        for (ResourceCostSpec.CostClause clause : spec.clauses()) {
            if (clause.matchesResource("hackersandslashers:style")) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private static ResourceLocation parseId(String raw) {
        String clean = raw.trim();
        if (!clean.contains(":")) {
            clean = HackersAndSlashers.MODID + ":" + clean;
        }
        return ResourceLocation.tryParse(clean);
    }
}
