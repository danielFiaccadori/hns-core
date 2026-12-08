package net.dndats.hackersandslashers.scripting;

import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;
import net.dndats.hackersandslashers.scripting.script_classes.StancesData;
import net.dndats.hackersandslashers.utils.helper.DefenseModificationHelper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Tests for {@link DefenseModificationHelper}, decoupled {@code parry.hns} execution,
 * optional {@code parry_animation} parameterization, and removal of stance {@code onParryHit}.
 */
public class DefenseModificationTest {

    @Test
    @DisplayName("DefenseModifierState resolves energy cost, durability cost, sound suppression, and cancelDefense")
    public void testDefenseModifierStateBehavior() {
        DefenseModificationHelper.DefenseModifierState state = new DefenseModificationHelper.DefenseModifierState();
        Assertions.assertFalse(state.isModified());
        Assertions.assertEquals(8.0f, state.resolveEnergyCost(8.0f), 1.0E-4f);
        Assertions.assertEquals(8, state.resolveDurabilityCost(8.0f));
        Assertions.assertFalse(state.shouldSuppressBlockSound());
        Assertions.assertFalse(state.shouldCancelDefense());

        JsonObject json = new JsonObject();
        json.addProperty("energyCostMultiplier", 0.5);
        json.addProperty("durabilityCostMultiplier", 0.25);
        json.addProperty("suppressBlockSound", true);
        json.addProperty("cancelDefense", true);

        DefenseModificationHelper.DefenseModifierState prev = DefenseModificationHelper.pushDefenseModifierScope(state);
        try {
            Assertions.assertTrue(DefenseModificationHelper.applyModifyDefenseParams(json));
        } finally {
            DefenseModificationHelper.popDefenseModifierScope(prev);
        }

        Assertions.assertTrue(state.isModified());
        Assertions.assertEquals(4.0f, state.resolveEnergyCost(8.0f), 1.0E-4f);
        Assertions.assertEquals(2, state.resolveDurabilityCost(8.0f));
        Assertions.assertTrue(state.shouldSuppressBlockSound());
        Assertions.assertTrue(state.shouldCancelDefense());

        JsonObject overrideJson = new JsonObject();
        JsonObject costObj = new JsonObject();
        costObj.addProperty("energy", 0.0);
        overrideJson.add("cost", costObj);
        overrideJson.addProperty("durabilityCost", 0);
        DefenseModificationHelper.DefenseModifierState overrideState = new DefenseModificationHelper.DefenseModifierState();
        DefenseModificationHelper.DefenseModifierState prevOverride = DefenseModificationHelper.pushDefenseModifierScope(overrideState);
        try {
            DefenseModificationHelper.applyModifyDefenseParams(overrideJson);
        } finally {
            DefenseModificationHelper.popDefenseModifierScope(prevOverride);
        }
        Assertions.assertEquals(0.0f, overrideState.resolveEnergyCost(20.0f), 1.0E-4f);
        Assertions.assertEquals(0, overrideState.resolveDurabilityCost(20.0f));
    }

    @Test
    @DisplayName("parry.hns executes modifyDefense cleanly and respects optional parryAnimation param var")
    public void testParryAbilityExecutionAndSwordOverride() throws Exception {
        String parrySource = Files.readString(Path.of("src/main/resources/data/hackersandslashers/scripts/abilities/parry.hns"));
        ParsedHnsScript parsedParry = HnsExtensionParser.parseScript(parrySource, "parry.hns");
        Assertions.assertNotNull(parsedParry);
        Assertions.assertEquals("", parsedParry.abilityParameters().get("parryAnimation"));
        Assertions.assertEquals(10, ((Number) parsedParry.staticVariables().get("parry_window_ticks")).intValue());

        ScriptEventBlock onDefenseHit = parsedParry.eventBlocks().get("onDefenseHit");
        Assertions.assertNotNull(onDefenseHit);

        // Within parry window with melee attacker and empty parry_animation
        Map<String, Object> hitEvent = Map.of(
                "isMelee", true,
                "defenseElapsedTicks", 4,
                "attacker", "mock_attacker"
        );
        Map<String, Object> staticsWithNoAnim = new LinkedHashMap<>(parsedParry.staticVariables());
        staticsWithNoAnim.putAll(parsedParry.abilityParameters());

        DefenseModificationHelper.DefenseModifierState parryState = new DefenseModificationHelper.DefenseModifierState();
        DefenseModificationHelper.DefenseModifierState prev = DefenseModificationHelper.pushDefenseModifierScope(parryState);
        try {
            CombatContext combatCtx = new CombatContext(null, null, null, null, null, hitEvent);
            ScriptExecutionContext execCtx = new ScriptExecutionContext(
                    null, null, null, null, combatCtx, "parry", hitEvent, staticsWithNoAnim, Set.of()
            );
            onDefenseHit.execute(execCtx);
        } finally {
            DefenseModificationHelper.popDefenseModifierScope(prev);
        }

        Assertions.assertTrue(parryState.isModified());
        Assertions.assertEquals(0.0f, parryState.resolveEnergyCost(12.0f), 1.0E-4f);
        Assertions.assertEquals(0, parryState.resolveDurabilityCost(12.0f));
        Assertions.assertTrue(parryState.shouldSuppressBlockSound());
        Assertions.assertTrue(parryState.shouldCancelDefense());

        // Outside parry window (normal block): modifyDefense must NOT trigger
        Map<String, Object> lateBlockEvent = Map.of(
                "isMelee", true,
                "defenseElapsedTicks", 15,
                "attacker", "mock_attacker"
        );
        DefenseModificationHelper.DefenseModifierState blockState = new DefenseModificationHelper.DefenseModifierState();
        DefenseModificationHelper.DefenseModifierState prevBlock = DefenseModificationHelper.pushDefenseModifierScope(blockState);
        try {
            CombatContext combatCtx = new CombatContext(null, null, null, null, null, lateBlockEvent);
            ScriptExecutionContext execCtx = new ScriptExecutionContext(
                    null, null, null, null, combatCtx, "parry", lateBlockEvent, staticsWithNoAnim, Set.of()
            );
            onDefenseHit.execute(execCtx);
        } finally {
            DefenseModificationHelper.popDefenseModifierScope(prevBlock);
        }

        Assertions.assertFalse(blockState.isModified());
        Assertions.assertEquals(12.0f, blockState.resolveEnergyCost(12.0f), 1.0E-4f);
        Assertions.assertFalse(blockState.shouldCancelDefense());

        // Sword combat_item overrides parry_animation; sword fightstyle has no onParryHit stance field
        String swordItemSource = Files.readString(Path.of("src/main/resources/data/hackersandslashers/scripts/combat_items/sword.hns"));
        ParsedHnsScript parsedSwordItem = HnsExtensionParser.parseScript(swordItemSource, "sword.hns");
        AbilitiesComponent swordAbilities = HnsComponentSchema.of(AbilitiesComponent.class)
                .instantiateFromElement(parsedSwordItem.rootObject().get("abilities"), null, null);
        Assertions.assertNotNull(swordAbilities);
        AbilitiesComponent.AbilityEntry parryEntry = swordAbilities.getEntries().stream()
                .filter(e -> "hackersandslashers:parry".equals(e.abilityId().toString()))
                .findFirst()
                .orElse(null);
        Assertions.assertNotNull(parryEntry);
        Assertions.assertEquals("hackersandslashers:hns_one_handed_sword_parry_hit", parryEntry.parameters().get("parryAnimation"));

        String swordStyleSource = Files.readString(Path.of("src/main/resources/data/hackersandslashers/scripts/fightstyles/sword.hns"));
        ParsedHnsScript parsedSwordStyle = HnsExtensionParser.parseScript(swordStyleSource, "fightstyle_sword.hns");
        var stancesJson = parsedSwordStyle.rootObject().getAsJsonObject("setup").getAsJsonObject("stances");
        Assertions.assertFalse(stancesJson.has("onParryHit"));
        StancesData stances = HnsComponentSchema.of(StancesData.class).instantiateAndPopulate(stancesJson, null);
        Assertions.assertNotNull(stances.onDefense);
    }
}

