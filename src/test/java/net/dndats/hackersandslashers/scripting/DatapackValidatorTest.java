package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.enums.AbilityType;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;
import net.dndats.hackersandslashers.scripting.loaders.FightStyleLoader;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.TrailDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.FightStyle;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.MovesetActionData;
import net.dndats.hackersandslashers.scripting.script_classes.MovesetData;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponTrailOverride;
import net.dndats.hackersandslashers.utils.helper.DatapackValidatorHelper;
import net.dndats.hnscript.scripting.loaders.EventEmitterLoader;
import net.dndats.hnscript.scripting.script_classes.EventEmitterDefinition;
import net.dndats.hnscript.utils.FancyLogger;
import net.dndats.hnscript.utils.FancyLogger.DatapackIssue;
import net.dndats.hnscript.utils.FancyLogger.IssueSeverity;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Unit tests for {@link DatapackValidatorHelper} covering ability, ultimate, fightstyle,
 * moveset, and weapon_vfx reference validation across presets, fight styles, augments, and emitters.
 */
public class DatapackValidatorTest {

    private Map<ResourceLocation, CombatItem> savedItems;
    private Map<ResourceLocation, FightStyle> savedStyles;
    private Map<ResourceLocation, Ability> savedAbilities;
    private Map<ResourceLocation, RuneDefinition> savedRunes;
    private Map<ResourceLocation, EventEmitterDefinition> savedEmitters;
    private Map<ResourceLocation, MoveDefinition> savedMoves;
    private Map<ResourceLocation, TrailDefinition> savedTrails;

    @BeforeEach
    public void saveLoaderState() {
        this.savedItems = new HashMap<>(CombatItemLoader.INSTANCE.overrides);
        this.savedStyles = new HashMap<>(FightStyleLoader.INSTANCE.fightStyles);
        this.savedAbilities = new HashMap<>(AbilityLoader.INSTANCE.abilities);
        this.savedRunes = new HashMap<>(RuneDefinitionLoader.INSTANCE.runes);
        this.savedEmitters = new HashMap<>(EventEmitterLoader.INSTANCE.getAllEmitters());
        this.savedMoves = new HashMap<>(MoveDefinitionLoader.INSTANCE.moves);
        this.savedTrails = new HashMap<>(TrailDefinitionLoader.INSTANCE.trails);

        CombatItemLoader.INSTANCE.overrides.clear();
        FightStyleLoader.INSTANCE.fightStyles.clear();
        AbilityLoader.INSTANCE.abilities.clear();
        RuneDefinitionLoader.INSTANCE.runes.clear();
        EventEmitterLoader.INSTANCE.replaceAll(Collections.emptyMap());
        MoveDefinitionLoader.INSTANCE.moves.clear();
        TrailDefinitionLoader.INSTANCE.trails.clear();
        FancyLogger.flushDatapackDiagnostics(null);
    }

    @AfterEach
    public void restoreLoaderState() {
        FancyLogger.flushDatapackDiagnostics(null);
        CombatItemLoader.INSTANCE.overrides.clear();
        CombatItemLoader.INSTANCE.overrides.putAll(this.savedItems);
        FightStyleLoader.INSTANCE.fightStyles.clear();
        FightStyleLoader.INSTANCE.fightStyles.putAll(this.savedStyles);
        AbilityLoader.INSTANCE.abilities.clear();
        AbilityLoader.INSTANCE.abilities.putAll(this.savedAbilities);
        RuneDefinitionLoader.INSTANCE.runes.clear();
        RuneDefinitionLoader.INSTANCE.runes.putAll(this.savedRunes);
        EventEmitterLoader.INSTANCE.replaceAll(this.savedEmitters);
        MoveDefinitionLoader.INSTANCE.moves.clear();
        MoveDefinitionLoader.INSTANCE.moves.putAll(this.savedMoves);
        TrailDefinitionLoader.INSTANCE.trails.clear();
        TrailDefinitionLoader.INSTANCE.trails.putAll(this.savedTrails);
    }

    @Test
    @DisplayName("Validator detects missing abilities, missing/non-ultimate ultimates, missing fightstyles, and fightstyle step moves")
    public void testReportsBrokenCrossReferences() {
        ResourceLocation passiveId = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "passive_probe");
        AbilityLoader.INSTANCE.registerAbility(new Ability(passiveId, AbilityType.PASSIVE));

        CombatItem brokenWeapon = new CombatItem(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "broken_blade"));
        brokenWeapon.fightstyle = "hackersandslashers:ghost_style";
        brokenWeapon.ultimateId = passiveId; // Non-ultimate type warning
        brokenWeapon.addComponent(new AbilitiesComponent(List.of(
                ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "missing_passive")
        )));
        CombatItemLoader.INSTANCE.overrides.put(brokenWeapon.getId(), brokenWeapon);

        FightStyle brokenStyle = new FightStyle();
        brokenStyle.setId(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "broken_style"));
        brokenStyle.ultimateId = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "missing_ult");
        brokenStyle.addComponent(new AbilitiesComponent(List.of(
                ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "missing_style_ability")
        )));
        WeaponComboStep brokenStep = new WeaponComboStep();
        brokenStep.moveId = ""; // Missing 'attack' property in fightstyle step
        brokenStep.weaponVfx = new WeaponTrailOverride();
        brokenStep.weaponVfx.base_vfx = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "missing_vfx");
        TrailDefinitionLoader.INSTANCE.trails.put(
                ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "dummy_trail"),
                new TrailDefinition(List.of(), List.of(), List.of(), List.of())
        );
        MovesetActionData actionData = new MovesetActionData();
        actionData.oneHanded = List.of(brokenStep);
        brokenStyle.moveset = new MovesetData();
        brokenStyle.moveset.actions.put("primary", actionData);
        FightStyleLoader.INSTANCE.fightStyles.put(brokenStyle.getId(), brokenStyle);

        RuneDefinition brokenRune = new RuneDefinition(
                ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "broken_rune"), "Broken Rune", 0);
        brokenRune.addComponent(new AbilitiesComponent(List.of(
                ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "missing_rune_ability")
        )));
        RuneDefinitionLoader.INSTANCE.runes.put(brokenRune.getId(), brokenRune);

        EventEmitterDefinition brokenEmitter = new EventEmitterDefinition(
                ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "broken_emitter"));
        brokenEmitter.addComponent(new AbilitiesComponent(List.of(
                ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "missing_emitter_ability")
        )));
        EventEmitterLoader.INSTANCE.registerEmitter(brokenEmitter);

        DatapackValidatorHelper.validateAll(null, null);
        List<DatapackIssue> issues = FancyLogger.getLastReportedIssues();

        Assertions.assertTrue(hasIssue(issues, IssueSeverity.ERROR, "PRESET", "missing fightstyle: hackersandslashers:ghost_style"));
        Assertions.assertTrue(hasIssue(issues, IssueSeverity.WARN, "PRESET", "instead of 'ultimate'"));
        Assertions.assertTrue(hasIssue(issues, IssueSeverity.ERROR, "PRESET", "missing ability: hackersandslashers:missing_passive"));
        Assertions.assertTrue(hasIssue(issues, IssueSeverity.ERROR, "FIGHT_STYLE", "missing ultimate ability: hackersandslashers:missing_ult"));
        Assertions.assertTrue(hasIssue(issues, IssueSeverity.ERROR, "FIGHT_STYLE", "missing ability: hackersandslashers:missing_style_ability"));
        Assertions.assertTrue(hasIssue(issues, IssueSeverity.ERROR, "FIGHT_STYLE", "has no 'attack' property defined"));
        Assertions.assertTrue(hasIssue(issues, IssueSeverity.WARN, "FIGHT_STYLE", "unregistered weapon_vfx: hackersandslashers:missing_vfx"));
        Assertions.assertTrue(hasIssue(issues, IssueSeverity.ERROR, "AUGMENT", "missing ability: hackersandslashers:missing_rune_ability"));
        Assertions.assertTrue(hasIssue(issues, IssueSeverity.ERROR, "EVENT_EMITTER", "missing ability: hackersandslashers:missing_emitter_ability"));
    }

    @Test
    @DisplayName("Validator emits zero issues when abilities (with fallbacks), ultimates, fightstyles, moves, and trails resolve")
    public void testValidCrossReferencesPassCleanly() {
        ResourceLocation validPassive = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "valid_passive");
        ResourceLocation missingPrimary = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "optional_mod_ability");
        ResourceLocation validUlt = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "valid_ult");
        ResourceLocation validStyleId = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "valid_style");
        ResourceLocation validMoveId = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "valid_move");
        ResourceLocation validTrailId = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "trail_valid");

        AbilityLoader.INSTANCE.registerAbility(new Ability(validPassive, AbilityType.PASSIVE));
        AbilityLoader.INSTANCE.registerAbility(new Ability(validUlt, AbilityType.ULTIMATE));

        MoveDefinition move = new MoveDefinition();
        move.animation = "hackersandslashers:hnsattack_test";
        MoveDefinitionLoader.INSTANCE.moves.put(validMoveId, move);

        TrailDefinition trail = new TrailDefinition(List.of(), List.of(), List.of(), List.of());
        trail.setId(validTrailId);
        TrailDefinitionLoader.INSTANCE.trails.put(validTrailId, trail);

        FightStyle style = new FightStyle();
        style.setId(validStyleId);
        style.ultimateId = validUlt;
        WeaponComboStep validStep = new WeaponComboStep();
        validStep.moveId = validMoveId.toString();
        validStep.weaponVfx = new WeaponTrailOverride();
        validStep.weaponVfx.base_vfx = validTrailId;
        MovesetActionData actionData = new MovesetActionData();
        actionData.oneHanded = List.of(validStep);
        style.moveset = new MovesetData();
        style.moveset.actions.put("primary", actionData);
        FightStyleLoader.INSTANCE.fightStyles.put(validStyleId, style);

        CombatItem weapon = new CombatItem(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "valid_blade"));
        weapon.fightstyle = "valid_style";
        weapon.ultimateId = validUlt;
        // Fallback chain: first ID absent, second ID present -> must validate cleanly
        weapon.addComponent(AbilitiesComponent.ofEntries(List.of(
                new AbilitiesComponent.AbilityEntry(missingPrimary, List.of(missingPrimary, validPassive), Map.of())
        )));
        CombatItemLoader.INSTANCE.overrides.put(weapon.getId(), weapon);

        DatapackValidatorHelper.validateAll(null, null);
        Assertions.assertTrue(FancyLogger.getLastReportedIssues().isEmpty(),
                "Expected no issues, found: " + FancyLogger.getLastReportedIssues());
    }

    private static boolean hasIssue(List<DatapackIssue> issues, IssueSeverity severity, String category, String snippet) {
        return issues.stream().anyMatch(issue ->
                issue.severity() == severity
                        && category.equals(issue.category())
                        && issue.message() != null
                        && issue.message().contains(snippet));
    }
}
