package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceHudLayoutHelper;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceHudLayoutHelper.BarLayout;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceHudLayoutHelper.PillsLayout;
import net.dndats.hackersandslashers.impl.combat.resources.VanillaResourceProviders;
import net.dndats.hackersandslashers.scripting.components.ResourceHudConfig;
import net.dndats.hackersandslashers.scripting.enums.ResourceHudType;
import net.dndats.hnscript.scripting.interpreter.HnsExtensionInterpreter;
import net.dndats.hnscript.scripting.reflection.HnsObjectSchema;
import net.dndats.hackersandslashers.scripting.loaders.CombatResourceDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.CombatResourceDefinition;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Tests for Phase 5 Polymorphic Resource HUD:
 * {@link ResourceHudConfig} parsing, {@code BAR} fixed-width 1px center-stretch pixel geometry,
 * {@code PILLS} modular chevron subdivisions & spacing, and stacked preview ordering.
 */
public class ResourceHudLayoutTest {

    private Map<ResourceLocation, CombatResourceDefinition> savedDefinitions;

    @BeforeEach
    public void saveState() {
        this.savedDefinitions = CombatResourceDefinitionLoader.INSTANCE.getAllDefinitions();
        CombatResourceDefinitionLoader.INSTANCE.replaceAll(Map.of());
    }

    @AfterEach
    public void restoreState() {
        CombatResourceDefinitionLoader.INSTANCE.replaceAll(this.savedDefinitions);
    }

    @Test
    @DisplayName("BAR layout maintains exact 81px fixed width and 1px chevron overlap from 1..10 segments and above 10")
    public void testBarLayoutGeometryAndFillSubdivision() {
        for (int max = 1; max <= 10; max++) {
            BarLayout layout = ResourceHudLayoutHelper.computeBarLayout(max * 0.5, max);
            Assertions.assertEquals(max, layout.segmentCount());
            Assertions.assertEquals(ResourceHudLayoutHelper.FIXED_BAR_WIDTH, layout.totalWidth());

            int lastIdx = layout.segmentCount() - 1;
            int actualSpan = layout.segmentX()[lastIdx] + layout.segmentWidths()[lastIdx];
            Assertions.assertEquals(ResourceHudLayoutHelper.FIXED_BAR_WIDTH, actualSpan,
                    "Total BAR pixel span must remain 81px for max=" + max);

            for (int i = 0; i < layout.segmentCount() - 1; i++) {
                int step = layout.segmentX()[i + 1] - layout.segmentX()[i];
                Assertions.assertEquals(layout.segmentWidths()[i] - ResourceHudLayoutHelper.BAR_OVERLAP, step,
                        "Adjacent bar segments must overlap cleanly for 1px separator");
            }
        }

        // Above 10 (e.g. 100 mana): structure locks to 10 segments with continuous proportional pixel fill
        BarLayout largeBar = ResourceHudLayoutHelper.computeBarLayout(50.0, 100.0);
        Assertions.assertEquals(10, largeBar.segmentCount());
        Assertions.assertEquals(41, largeBar.filledPixels());
    }

    @Test
    @DisplayName("PILLS layout computes modular chevron pills with 1px inter-pill gap and custom subdivisions")
    public void testPillsLayoutModularGeometry() {
        // Default HnS Energy: 5 pills x 2 segments = 17px per pill, step 16 -> exact 81px width
        PillsLayout defaultPills = ResourceHudLayoutHelper.computePillsLayout(8.0, 10.0, 5, 2);
        Assertions.assertEquals(17, defaultPills.pillWidth());
        Assertions.assertEquals(81, defaultPills.totalWidth());
        Assertions.assertEquals(10, defaultPills.segmentX().length);

        // Inter-segment step inside pill = 7; distance between pill 0 and pill 1 = pillWidth - 1 (1px diagonal gap)
        Assertions.assertEquals(7, defaultPills.segmentX()[1] - defaultPills.segmentX()[0]);
        Assertions.assertEquals(16, defaultPills.segmentX()[2] - defaultPills.segmentX()[0]);

        // Right-to-left depletion: at 2.0/10.0 only the rightmost pill (last 2 segments) is filled
        PillsLayout partial = ResourceHudLayoutHelper.computePillsLayout(2.0, 10.0, 5, 2);
        for (int i = 0; i < 8; i++) {
            Assertions.assertEquals(0.0, partial.segmentFills()[i], 0.001);
        }
        Assertions.assertEquals(1.0, partial.segmentFills()[8], 0.001);
        Assertions.assertEquals(1.0, partial.segmentFills()[9], 0.001);

        // Custom subdivision: 3 pills x 4 segments
        PillsLayout customPills = ResourceHudLayoutHelper.computePillsLayout(6.0, 12.0, 3, 4);
        Assertions.assertEquals(3, customPills.pillCount());
        Assertions.assertEquals(4, customPills.segmentsPerPill());
        Assertions.assertEquals(31, customPills.pillWidth());
        Assertions.assertEquals(12, customPills.segmentFills().length);
    }

    @Test
    @DisplayName("Purple energy.hns (PILLS) and yellow energy_bar_test.hns (BAR) load and stack cleanly in order")
    public void testDualPreviewResourcesLoadAndOrder() throws Exception {
        CombatResourceDefinition energyDef = HnsObjectSchema.of(CombatResourceDefinition.class).fromParsedScript(
                HnsExtensionInterpreter.interpretScript(
                        Files.readString(Path.of("src/main/resources/data/hackersandslashers/scripts/resources/energy.hns")),
                        "energy.hns"
                ),
                VanillaResourceProviders.ENERGY_ID
        );
        String barPreviewScript = """
                resource {
                    setup {
                        id = "hackersandslashers:energy_bar_test"
                        enabled = true
                        mirrorOf = "hackersandslashers:energy"
                    }
                    hud {
                        type = "BAR"
                        color = "#FFD700"
                        order = 1
                    }
                }
                """;
        CombatResourceDefinition barPreviewDef = HnsObjectSchema.of(CombatResourceDefinition.class).fromParsedScript(
                HnsExtensionInterpreter.interpretScript(barPreviewScript, "energy_bar_test.hns"),
                ResourceLocation.fromNamespaceAndPath("hackersandslashers", "energy_bar_test")
        );
        CombatResourceDefinition styleDef = HnsObjectSchema.of(CombatResourceDefinition.class).fromParsedScript(
                HnsExtensionInterpreter.interpretScript(
                        Files.readString(Path.of("src/main/resources/data/hackersandslashers/scripts/resources/style.hns")),
                        "style.hns"
                ),
                VanillaResourceProviders.STYLE_ID
        );

        Assertions.assertNotNull(barPreviewDef);
        Assertions.assertEquals("hackersandslashers:energy", barPreviewDef.getMirrorOf());
        Assertions.assertEquals(ResourceHudType.BAR, barPreviewDef.getHudSpec().type());
        Assertions.assertEquals(0xFFD700, barPreviewDef.getHudSpec().colorRgb());
        Assertions.assertEquals(1, barPreviewDef.getHudSpec().order());

        CombatResourceDefinitionLoader.INSTANCE.replaceAll(Map.of(
                energyDef.getId(), energyDef,
                barPreviewDef.getId(), barPreviewDef,
                styleDef.getId(), styleDef
        ));

        List<CombatResourceRegistry.HudResourceEntry> visible = CombatResourceRegistry.getVisibleHudEntries();
        Assertions.assertEquals(2, visible.size());
        Assertions.assertEquals(VanillaResourceProviders.ENERGY_ID, visible.get(0).id());
        Assertions.assertEquals(ResourceHudType.PILLS, visible.get(0).hudConfig().type());
        Assertions.assertEquals(barPreviewDef.getId(), visible.get(1).id());
        Assertions.assertEquals(ResourceHudType.BAR, visible.get(1).hudConfig().type());

        // Regression guard: ensure CombatResourceDefinitionLoader expects canonical root type "resource"
        String expectedRoot = CombatResourceDefinitionLoader.INSTANCE.getExpectedRootType();
        Assertions.assertEquals("resource", expectedRoot);
        Assertions.assertTrue(HnsExtensionInterpreter.interpretScript(barPreviewScript, "energy_bar_test.hns").isType(expectedRoot));
    }
}
