package net.dndats.hackersandslashers.impl.combat.mechanics.ability;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.PlayerArtifactData;
import net.dndats.hackersandslashers.common.data.PlayerRuneData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.VanillaResourceProviders;
import net.dndats.hackersandslashers.impl.combat.resources.style.StyleResourceHelper;
import net.dndats.hackersandslashers.impl.manager.ArtifactManager;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.components.AbilityHudComponent;
import net.dndats.hackersandslashers.scripting.components.ResourceCostSpec;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.ArtifactDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.TooltipEntry;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hnscript.scripting.script_classes.ScriptableObject;
import net.dndats.hackersandslashers.utils.helper.ArtifactHelper;
import net.dndats.hackersandslashers.utils.helper.FightStyleHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

        /**
         * Resolves an integer parameter value from attachment overrides first,
         * then the ability's declared {@code param var} defaults, returning {@code fallback} if absent.
         *
         * @param paramName Optional parameter key name.
         * @param fallback  Default fallback integer.
         * @return Resolved integer parameter value.
         */
        public int resolveEffectiveIntParam(@Nullable String paramName, int fallback) {
            if (paramName != null && !paramName.isBlank()) {
                if (this.paramOverrides != null && this.paramOverrides.get(paramName) instanceof Number num) {
                    return num.intValue();
                }
                if (this.ability != null && this.ability.getDeclaredParameters().get(paramName) instanceof Number num) {
                    return num.intValue();
                }
            }
            return fallback;
        }
    }

    private AbilityHelper() {
    }

    /**
     * Resolves all active/ultimate abilities currently available on the player's equipped weapon,
     * active fightstyle, and socketed runes (deduplicated by ability ID).
     */
    public static List<ResolvedAbility> resolveTriggerableAbilities(@Nullable Player player) {
        return collectPlayerAbilities(player, false, false, false);
    }

    /**
     * Resolves all abilities eligible for Combat HUD display across main-hand weapon/style,
     * multi-handed offhand equipment (such as shields), and socketed runes.
     * Includes active/ultimate abilities, abilities declaring an {@link AbilityHudComponent},
     * and passive abilities defining a positive cooldown and an icon.
     *
     * @param player The player to inspect.
     * @return Deduplicated ordered list of HUD-eligible {@link ResolvedAbility} entries.
     */
    public static List<ResolvedAbility> resolveHudAbilities(@Nullable Player player) {
        return collectPlayerAbilities(player, true, true, false);
    }

    /**
     * Resolves every equipped ability (including passive anchors without HUD icons such as {@code parry})
     * in exact declaration order across main-hand weapon, fightstyle, multi-handed offhand, and runes.
     *
     * @param player The player to inspect.
     * @return Deduplicated ordered list of all attached {@link ResolvedAbility} entries.
     */
    public static List<ResolvedAbility> resolveAllAbilitiesInOrder(@Nullable Player player) {
        return collectPlayerAbilities(player, true, true, true);
    }

    private static List<ResolvedAbility> collectPlayerAbilities(
            @Nullable Player player,
            boolean includeMultiHandedOffhand,
            boolean includeHudPassives,
            boolean includeAllPassives
    ) {
        if (player == null) {
            return List.of();
        }
        List<ResolvedAbility> resolved = new ArrayList<>();
        Set<ResourceLocation> seenIds = new HashSet<>();
        int nextAutoSlotIdx = 0;

        ItemStack mainHand = player.getMainHandItem();
        CombatItem combatItem = FightStyleHelper.resolveEffectiveMainStats(player);
        if (combatItem != null) {
            nextAutoSlotIdx = collectFromOwnerWithStyle(player, combatItem, seenIds, resolved, nextAutoSlotIdx, includeHudPassives, includeAllPassives);
        }

        if (includeMultiHandedOffhand && !SynergyHelper.hasPairedWeapon(mainHand)) {
            ItemStack offHand = player.getOffhandItem();
            if (!offHand.isEmpty()) {
                CombatItem offItem = ItemHelper.resolveScriptStats(offHand, player);
                if (offItem != null && offItem.canOffhandAttack) {
                    nextAutoSlotIdx = collectFromOwnerWithStyle(player, offItem, seenIds, resolved, nextAutoSlotIdx, includeHudPassives, includeAllPassives);
                }
            }
        }

        PlayerArtifactData artifactData = player.getData(ModDataAttachments.PLAYER_ARTIFACT_DATA);
        if (artifactData != null) {
            for (int slotIndex = 0; slotIndex < PlayerArtifactData.SLOT_COUNT; slotIndex++) {
                ItemStack artifactStack = artifactData.getArtifact(slotIndex);
                if (artifactStack.isEmpty()) {
                    continue;
                }
                ArtifactDefinition artifact = ArtifactHelper.resolveArtifact(artifactStack);
                if (artifact == null) {
                    continue;
                }
                AbilitiesComponent.AbilityEntry entry = artifact.getAbilityEntry();
                if (entry == null) {
                    continue;
                }
                Ability ability = entry.resolveActiveAbility();
                if (ability == null || ability.getType() != AbilityType.ACTIVE) {
                    continue;
                }
                if (!isEligibleForCollection(ability, includeHudPassives, includeAllPassives)) {
                    continue;
                }
                ResourceLocation id = ability.getId() != null ? ability.getId() : entry.abilityId();
                if (id == null || !seenIds.add(id)) {
                    continue;
                }
                String slotKeybind = ArtifactManager.resolveKeybindForSlot(slotIndex);
                resolved.add(new ResolvedAbility(ability, entry.parameters(), false, slotKeybind));
            }
        }

        PlayerRuneData runeData = player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
        if (runeData != null) {
            for (ItemStack runeStack : runeData.getAllRunes()) {
                if (runeStack.isEmpty()) {
                    continue;
                }
                RuneDefinition rune = RuneManager.getRuneDefinition(runeStack);
                if (rune != null && (rune.augmentType() == null || rune.augmentType().allowsAbilities())) {
                    nextAutoSlotIdx = collectFromOwner(rune, false, seenIds, resolved, nextAutoSlotIdx, includeHudPassives, includeAllPassives);
                }
            }
        }

        return resolved;
    }

    private static int collectFromOwnerWithStyle(
            Player player,
            CombatItem combatItem,
            Set<ResourceLocation> seenIds,
            List<ResolvedAbility> resolved,
            int nextAutoSlotIdx,
            boolean includeHudPassives,
            boolean includeAllPassives
    ) {
        nextAutoSlotIdx = collectFromOwner(combatItem, true, seenIds, resolved, nextAutoSlotIdx, includeHudPassives, includeAllPassives);

        ResourceLocation styleId = FightStyleManager.getRedirectedStyle(player);
        if (styleId == null && combatItem.fightstyle != null && !combatItem.fightstyle.isBlank()) {
            styleId = parseId(combatItem.fightstyle);
        }
        if (styleId != null) {
            FightStyle fightStyle = FightStyleLoader.INSTANCE.getStyle(styleId);
            if (fightStyle != null) {
                nextAutoSlotIdx = collectFromOwner(fightStyle, true, seenIds, resolved, nextAutoSlotIdx, includeHudPassives, includeAllPassives);
            }
        }
        return nextAutoSlotIdx;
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
     * Resolves the active Ultimate {@link Ability} equipped via {@code abilities} on the player's
     * weapon, fightstyle, or socketed runes.
     */
    @Nullable
    public static Ability resolveEquippedUltimate(@Nullable Player player) {
        if (player == null) {
            return null;
        }
        ResolvedAbility boundUlt = findAbilityByKeybind(player, "ultimate");
        if (boundUlt != null && boundUlt.ability() != null && boundUlt.ability().isUltimate()) {
            return boundUlt.ability();
        }
        for (ResolvedAbility candidate : resolveTriggerableAbilities(player)) {
            if (candidate != null && candidate.ability() != null && candidate.ability().isUltimate()) {
                return candidate.ability();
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
     * Timed ultimates validate their Style requirement and secondary costs upfront, deferring Style deduction to gradual tick drain.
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
        if (!CombatResourceHelper.canAffordCostSpec(player, costSpec)) {
            return false;
        }

        boolean timedUltimateDrain = ability.isUltimate() && ability.getDurationTicks() > 0 && requiredStyle > 0;
        ResourceCostSpec upfrontSpec = timedUltimateDrain ? costSpec.withoutPrimaryStyleClauses() : costSpec;
        if (!upfrontSpec.isEmpty() && !CombatResourceHelper.consumeCostSpec(player, upfrontSpec, false, false)) {
            return false;
        }

        boolean styleActive = CombatResourceRegistry.isResourceActive(VanillaResourceProviders.STYLE_ID);
        if (styleActive && !timedUltimateDrain && requiredStyle > 0 && !hasExplicitStyleClause(costSpec)) {
            StyleResourceHelper.setStylePoints(player,
                    (byte) Math.max(0, StyleResourceHelper.getStylePoints(player) - requiredStyle));
        }
        return true;
    }

    /**
     * Resolves the effective Style Points cost/requirement for {@code ability}, returning {@code 0} when Style is disabled.
     */
    public static int resolveEffectiveRequiredStyle(@Nullable Ability ability) {
        if (ability == null) {
            return 0;
        }
        return resolveEffectiveRequiredStyle(ability, ability.getCostSpec());
    }

    /**
     * Builds the parameter override map combining declared {@code param var} defaults and weapon overrides,
     * recursively merging nested parameter blocks such as {@code weaponSounds}.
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
        Map<String, Object> merged = new LinkedHashMap<>();
        if (hasDeclared) {
            deepMergeParameterMap(merged, declared);
        }
        if (hasOverrides) {
            deepMergeParameterMap(merged, entryOverrides);
        }
        return merged;
    }

    /**
     * Merges source parameter entries into {@code target}, deep-merging nested key-value blocks
     * (e.g. {@code weaponSounds { swing = [...] }}) while letting explicit lists/scalars override per key.
     */
    @SuppressWarnings("unchecked")
    public static void deepMergeParameterMap(
            Map<String, Object> target,
            @Nullable Map<?, ?> source
    ) {
        if (target == null || source == null || source.isEmpty()) {
            return;
        }
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            if (!(entry.getKey() instanceof String key)) {
                continue;
            }
            Object incoming = entry.getValue();
            Object existing = target.get(key);
            if (existing instanceof Map<?, ?> existingMap && incoming instanceof Map<?, ?> incomingMap) {
                Map<String, Object> nested = new LinkedHashMap<>();
                deepMergeParameterMap(nested, existingMap);
                deepMergeParameterMap(nested, incomingMap);
                target.put(key, nested);
            } else if (incoming instanceof Map<?, ?> incomingMap) {
                Map<String, Object> nested = new LinkedHashMap<>();
                deepMergeParameterMap(nested, incomingMap);
                target.put(key, nested);
            } else {
                target.put(key, incoming);
            }
        }
    }

    /**
     * Resolves all tooltip entries to render for a {@link CombatItem}, combining explicit
     * {@code tooltipItemAbilities} declared on the item with descriptions defined directly on
     * attached {@link Ability} scripts and the item's ultimate ability.
     * Abilities without tooltip text (or with {@code showInTooltip = false}) remain hidden.
     */
    public static List<TooltipEntry> resolveItemTooltipAbilities(@Nullable CombatItem combatItem) {
        if (combatItem == null) {
            return List.of();
        }

        List<TooltipEntry> result = new ArrayList<>();
        Set<String> manualTitles = new HashSet<>();
        if (combatItem.tooltipData != null && combatItem.tooltipData.tooltipItemAbilities != null) {
            for (TooltipEntry manual : combatItem.tooltipData.tooltipItemAbilities) {
                if (manual == null) {
                    continue;
                }
                result.add(manual);
                if (manual.title != null && !manual.title.isBlank()) {
                    manualTitles.add(manual.title.trim());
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

        return result;
    }

    public static List<TooltipEntry> resolveArtifactTooltipAbilities(@Nullable ArtifactDefinition artifact) {
        if (artifact == null) {
            return List.of();
        }
        List<TooltipEntry> result = new ArrayList<>();
        Set<String> manualTitles = new HashSet<>();
        if (artifact.tooltipData != null && artifact.tooltipData.tooltipItemAbilities != null) {
            for (TooltipEntry manual : artifact.tooltipData.tooltipItemAbilities) {
                if (manual == null) {
                    continue;
                }
                result.add(manual);
                if (manual.title != null && !manual.title.isBlank()) {
                    manualTitles.add(manual.title.trim());
                }
            }
        }
        AbilitiesComponent.AbilityEntry entry = artifact.getAbilityEntry();
        if (entry != null) {
            Ability ability = entry.resolveActiveAbility();
            if (ability != null) {
                Map<String, Object> mergedParams = mergeAbilityParameters(ability, entry.parameters());
                appendAbilityTooltipIfVisible(ability, mergedParams, manualTitles, result);
            }
        }
        return result;
    }

    private static void collectTooltipAbilitiesFromOwner(
            ScriptableObject owner,
            Set<ResourceLocation> seenAbilityIds,
            Set<String> manualTitles,
            List<TooltipEntry> out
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
            List<TooltipEntry> out
    ) {
        if (ability == null || !ability.shouldDisplayInTooltip()) {
            return;
        }
        TooltipEntry generated = ability.toTooltipEntry(mergedParams);
        if (generated == null) {
            return;
        }
        if (generated.title != null && !generated.title.isBlank()
                && manualTitles.contains(generated.title.trim())) {
            return;
        }
        out.add(generated);
    }

    private static int collectFromOwner(
            ScriptableObject owner,
            boolean weaponBound,
            Set<ResourceLocation> seenIds,
            List<ResolvedAbility> out,
            int nextAutoSlotIdx,
            boolean includeHudPassives,
            boolean includeAllPassives
    ) {
        for (AbilitiesComponent.AbilityEntry entry : AbilitiesComponent.getAttachedEntries(owner)) {
            Ability ability = entry.resolveActiveAbility();
            if (ability == null || !isEligibleForCollection(ability, includeHudPassives, includeAllPassives)) {
                continue;
            }
            if (owner instanceof RuneDefinition rune && rune.augmentType() != null && !rune.augmentType().allowsAbilityType(ability.getType())) {
                continue;
            }
            ResourceLocation id = ability.getId() != null ? ability.getId() : entry.abilityId();
            if (id == null || !seenIds.add(id)) {
                continue;
            }
            String bind = resolveEffectiveKeybind(ability, nextAutoSlotIdx);
            if (!ability.isPassive() && ability.getKeybind() == null && !ability.isUltimate()
                    && nextAutoSlotIdx < AUTO_SLOT_KEYBINDS.size()) {
                nextAutoSlotIdx++;
            }
            out.add(new ResolvedAbility(ability, entry.parameters(), weaponBound, bind));
        }
        return nextAutoSlotIdx;
    }

    private static boolean isEligibleForCollection(Ability ability, boolean includeHudPassives, boolean includeAllPassives) {
        if (ability.isActiveTriggerable() || includeAllPassives) {
            return true;
        }
        if (!includeHudPassives) {
            return false;
        }
        AbilityHudComponent hudComp = ability.getComponent(AbilityHudComponent.class);
        if (hudComp != null) {
            return hudComp.isShowInHud();
        }
        String icon = ability.getIcon();
        return ability.getCooldownTicks() > 0 && icon != null && !icon.isBlank();
    }

    @Nullable
    private static String resolveEffectiveKeybind(Ability ability, int nextAutoSlotIdx) {
        if (ability.isPassive()) {
            return null;
        }
        String bind = ability.getKeybind();
        if (bind != null && !bind.isBlank()) {
            return bind;
        }
        if (ability.isUltimate()) {
            return "ultimate";
        }
        return nextAutoSlotIdx < AUTO_SLOT_KEYBINDS.size() ? AUTO_SLOT_KEYBINDS.get(nextAutoSlotIdx) : null;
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
