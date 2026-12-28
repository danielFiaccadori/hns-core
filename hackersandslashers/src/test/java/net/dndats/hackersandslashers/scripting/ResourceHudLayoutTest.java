package net.dndats.hackersandslashers.scripting;

import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceHudLayoutHelper;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceHudLayoutHelper.BarLayout;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceHudLayoutHelper.PillsLayout;
import net.dndats.hackersandslashers.impl.combat.resources.VanillaResourceProviders;
import net.dndats.hnscript.api.annotations.HnsResource;
import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hnscript.api.resources.ResourceHudStyle;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

public class ResourceHudLayoutTest {

    private static final ResourceLocation CUSTOM_BAR_ID = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "custom_bar_test");

    @AfterEach
    public void cleanup() {
        CombatResourceRegistry.unregisterProvider(CUSTOM_BAR_ID);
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

        BarLayout largeBar = ResourceHudLayoutHelper.computeBarLayout(50.0, 100.0);
        Assertions.assertEquals(10, largeBar.segmentCount());
        Assertions.assertEquals(41, largeBar.filledPixels());
    }

    @Test
    @DisplayName("PILLS layout computes modular chevron pills with 1px inter-pill gap and derives pill count from maxValue")
    public void testPillsLayoutModularGeometry() {
        PillsLayout defaultPills = ResourceHudLayoutHelper.computePillsLayout(8.0, 10.0);
        Assertions.assertEquals(5, defaultPills.pillCount());
        Assertions.assertEquals(17, defaultPills.pillWidth());
        Assertions.assertEquals(81, defaultPills.totalWidth());
        Assertions.assertEquals(10, defaultPills.segmentX().length);

        Assertions.assertEquals(7, defaultPills.segmentX()[1] - defaultPills.segmentX()[0]);
        Assertions.assertEquals(16, defaultPills.segmentX()[2] - defaultPills.segmentX()[0]);

        PillsLayout partial = ResourceHudLayoutHelper.computePillsLayout(2.0, 10.0, 5, 2);
        for (int i = 0; i < 8; i++) {
            Assertions.assertEquals(0.0, partial.segmentFills()[i], 0.001);
        }
        Assertions.assertEquals(1.0, partial.segmentFills()[8], 0.001);
        Assertions.assertEquals(1.0, partial.segmentFills()[9], 0.001);

        PillsLayout customPills = ResourceHudLayoutHelper.computePillsLayout(6.0, 12.0, 3, 4);
        Assertions.assertEquals(3, customPills.pillCount());
        Assertions.assertEquals(4, customPills.segmentsPerPill());
        Assertions.assertEquals(31, customPills.pillWidth());
        Assertions.assertEquals(12, customPills.segmentFills().length);
    }

    @Test
    @DisplayName("Visible @HnsResource HUD providers include energy (PILLS) and custom bars (BAR) while hiding style (NONE)")
    public void testVisibleAnnotatedHudOrderingAndDimensions() {
        CombatResourceRegistry.registerProvider(new PreviewBarResource());

        List<ICombatResourceProvider> visible = CombatResourceRegistry.getVisibleHudResources();
        Assertions.assertEquals(2, visible.size());
        Assertions.assertEquals(VanillaResourceProviders.ENERGY_ID, visible.get(0).getId());
        Assertions.assertEquals(ResourceHudStyle.PILLS, visible.get(0).getHudStyle());
        Assertions.assertEquals(0xB21AFF, visible.get(0).getHudColor());

        Assertions.assertEquals(CUSTOM_BAR_ID, visible.get(1).getId());
        Assertions.assertEquals(ResourceHudStyle.BAR, visible.get(1).getHudStyle());
        Assertions.assertEquals(0xFFD700, visible.get(1).getHudColor());
        Assertions.assertEquals(ResourceHudLayoutHelper.FIXED_BAR_WIDTH,
                ResourceHudLayoutHelper.getWidthForStyle(visible.get(1).getHudStyle(), visible.get(1).getMax(null)));
        Assertions.assertEquals(ResourceHudLayoutHelper.BAR_HEIGHT,
                ResourceHudLayoutHelper.getHeightForStyle(visible.get(1).getHudStyle()));
    }

    @HnsResource(
            id = "hackersandslashers:custom_bar_test",
            maxValue = 50.0,
            color = "#FFD700",
            hud = ResourceHudStyle.BAR
    )
    private static final class PreviewBarResource implements ICombatResourceProvider {
        @Override
        public double getCurrent(LivingEntity entity) {
            return 25.0;
        }

        @Override
        public boolean tryConsume(LivingEntity entity, double amount, boolean simulate) {
            return false;
        }

        @Override
        public double restore(LivingEntity entity, double amount) {
            return 0.0;
        }

        @Override
        public void set(LivingEntity entity, double value) {
        }
    }
}
