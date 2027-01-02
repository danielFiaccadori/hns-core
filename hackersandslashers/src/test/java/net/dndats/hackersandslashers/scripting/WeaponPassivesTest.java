package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.events.CombatEventRegistry;
import net.dndats.hackersandslashers.scripting.loaders.AbilityLoader;
import net.dndats.hackersandslashers.scripting.script_classes.Ability;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.script_classes.TooltipEntry;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper.DamageModifierState;
import net.dndats.hnscript.scripting.events.EventPhase;
import net.dndats.hnscript.scripting.execution.HnsEventDispatcher;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.parser.ParsedHnsScript;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public class WeaponPassivesTest {

    private Map<ResourceLocation, Ability> savedAbilities;

    @BeforeEach
    public void saveAbilities() {
        this.savedAbilities = new HashMap<>(AbilityLoader.INSTANCE.abilities);
    }

    @AfterEach
    public void restoreAbilities() {
        AbilityLoader.INSTANCE.abilities.clear();
        AbilityLoader.INSTANCE.abilities.putAll(this.savedAbilities);
    }

    @Test
    @DisplayName("All 7 weapon passive scripts parse, register, resolve tooltips, and survive CombatItem.mergeWith")
    public void testAllPassivesParseAndResolveTooltips() throws IOException {
        Map<String, String> weaponToExpectedTitle = Map.of(
                "rapier", "&6Power Thrust",
                "sword", "&6Reliable Blade",
                "dagger", "&6Backstab",
                "knife", "&6Backstab",
                "axe", "&6Vindication",
                "katana", "&6Clean Cuts",
                "mace", "&6Meteor Impact",
                "battleaxe", "&6Brutal Strike"
        );

        for (String abilityName : List.of(
                "power_thrust", "reliable_blade", "backstab",
                "vindication", "clean_cuts", "meteor_impact", "brutal_strike"
        )) {
            Ability loaded = loadAbilityFromDisk(abilityName);
            AbilityLoader.INSTANCE.registerAbility(loaded);
        }

        for (Map.Entry<String, String> entry : weaponToExpectedTitle.entrySet()) {
            CombatItem weapon = loadCombatItemFromDisk(entry.getKey());
            CombatItem mergedWithEmptyFallback = weapon.mergeWith(new CombatItem());

            List<TooltipEntry> tooltips = AbilityHelper.resolveItemTooltipAbilities(mergedWithEmptyFallback);
            Assertions.assertFalse(tooltips.isEmpty(), "Expected tooltip ability on " + entry.getKey());
            Assertions.assertTrue(
                    tooltips.stream().anyMatch(t -> entry.getValue().equals(t.title)),
                    "Expected '" + entry.getValue() + "' tooltip on " + entry.getKey() + ", found: "
                            + tooltips.stream().map(t -> t.title).toList()
            );
            Assertions.assertTrue(
                    tooltips.stream().noneMatch(t -> "Parry".equals(t.title) || "Jump Attack".equals(t.title)),
                    "Hidden structural abilities should remain hidden on " + entry.getKey()
            );
        }
    }

    @Test
    @DisplayName("Power Thrust and Clean Cuts execute accurately inside DamageModifierState scopes")
    public void testPassiveExecutionOnAttackHit() throws IOException {
        Ability powerThrust = loadAbilityFromDisk("power_thrust");
        Ability cleanCuts = loadAbilityFromDisk("clean_cuts");

        CombatItem rapier = new CombatItem(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "rapier"));
        rapier.addComponent(new AbilitiesComponent(List.of(powerThrust.getId())));

        // Basic attack with Rapier (no passive penalty when basic branch is absent) -> 1.0x damage, non-crit
        DamageModifierState basicState = dispatchHitForPassive(powerThrust, false);
        Assertions.assertEquals(10.0f, basicState.applyTo(10.0f, false, 1.85f, 1.0f, 100.0f), 0.001f);
        Assertions.assertFalse(basicState.isForceCritical());

        // Power attack with Rapier -> 1.35x damage, non-crit
        DamageModifierState powerState = dispatchHitForPassive(powerThrust, true);
        Assertions.assertEquals(13.5f, powerState.applyTo(10.0f, false, 1.85f, 1.0f, 100.0f), 0.001f);
        Assertions.assertFalse(powerState.isForceCritical());

        // Power attack with Katana Clean Cuts -> 1.25x crit, stacking full 1.25 onto existing crits
        DamageModifierState cleanCutsState = dispatchHitForPassive(cleanCuts, true);
        Assertions.assertTrue(cleanCutsState.isForceCritical());
        Assertions.assertEquals(12.5f, cleanCutsState.applyTo(10.0f, false, 1.8f, 1.0f, 100.0f), 0.001f);
        Assertions.assertEquals(30.5f, cleanCutsState.applyTo(18.0f, true, 1.8f, 1.8f, 100.0f), 0.001f);
    }

    private static DamageModifierState dispatchHitForPassive(Ability ability, boolean isPowerAttack) {
        DamageModifierState state = new DamageModifierState();
        DamageModifierState prev = DamageModificationHelper.pushAttackModifierScope(state);
        try {
            Map<String, Object> params = new HashMap<>(ability.getDeclaredParameters());
            params.put("isPowerAttack", isPowerAttack);
            CombatContext context = new CombatContext(null, null, null, null, null, params);
            HnsEventDispatcher.dispatchScriptableObject(
                    null,
                    null,
                    null,
                    null,
                    context,
                    "test_" + ability.getId().getPath(),
                    ability,
                    CombatEventRegistry.ATTACK,
                    EventPhase.HIT,
                    (k, e, c) -> true,
                    ability.getDeclaredParameters()
            );
        } finally {
            DamageModificationHelper.popAttackModifierScope(prev);
        }
        return state;
    }

    private static Ability loadAbilityFromDisk(String name) throws IOException {
        Path abilitiesRoot = Path.of("src/main/resources/data/hackersandslashers/scripts/abilities");
        Path path;
        try (Stream<Path> walk = Files.walk(abilitiesRoot)) {
            path = walk.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().equals(name + ".hns"))
                    .findFirst()
                    .orElseThrow(() -> new IOException("Ability script not found: " + name + ".hns"));
        }
        String source = Files.readString(path, StandardCharsets.UTF_8);
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(source, name + ".hns");
        Assertions.assertNotNull(parsed, "Failed to parse ability script: " + path);
        Ability ability = AbilityLoader.createAbility(
                parsed.rootObject(),
                parsed,
                ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, name)
        );
        Assertions.assertNotNull(ability);
        return ability;
    }

    private static CombatItem loadCombatItemFromDisk(String name) throws IOException {
        Path path = Path.of("src/main/resources/data/hackersandslashers/scripts/combat_items/" + name + ".hns");
        String source = Files.readString(path, StandardCharsets.UTF_8);
        ParsedHnsScript parsed = HnsExtensionInterpreter.interpretScript(source, name + ".hns");
        Assertions.assertNotNull(parsed, "Failed to parse combat_item script: " + path);
        CombatItem item = HnsObjectSchema.of(CombatItem.class).fromJson(parsed.rootObject());
        item.setId(ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, name));
        item.populateFromParsedScript(parsed);
        return item;
    }
}
