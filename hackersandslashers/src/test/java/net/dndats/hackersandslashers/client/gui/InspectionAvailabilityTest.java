package net.dndats.hackersandslashers.client.gui;

import net.dndats.hackersandslashers.client.gui.inspection.AugmentInspectionSection;
import net.dndats.hackersandslashers.client.gui.inspection.InspectionManager;
import net.dndats.hackersandslashers.client.gui.inspection.InspectionSection;
import net.dndats.hackersandslashers.scripting.enums.AugmentType;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

public class InspectionAvailabilityTest {

    private Map<ResourceLocation, RuneDefinition> savedRunes;

    @BeforeEach
    void saveState() {
        this.savedRunes = new HashMap<>(RuneDefinitionLoader.INSTANCE.runes);
        InspectionManager.clear();
        RuneDefinitionLoader.INSTANCE.runes.clear();
    }

    @AfterEach
    void restoreState() {
        InspectionManager.clear();
        RuneDefinitionLoader.INSTANCE.runes.clear();
        RuneDefinitionLoader.INSTANCE.runes.putAll(this.savedRunes);
    }

    @Test
    @DisplayName("InspectionManager hides screen when no augments or custom sections are available and honors extensible sections")
    void testPolymorphicInspectionAvailabilityAndNoFallback() {
        InspectionManager.register(new AugmentInspectionSection());
        Assertions.assertFalse(InspectionManager.hasAvailableSections(null),
                "Inspection must remain unavailable when no augments exist");

        ResourceLocation runeId = ResourceLocation.parse("hackersandslashers:test_rune");
        RuneDefinition rune = new RuneDefinition(
                runeId, AugmentType.RUNE, "Test Rune", 0xFFFFFF,
                null, null, List.of(), List.of(), Map.of()
        );
        RuneDefinitionLoader.INSTANCE.runes.put(runeId, rune);
        Assertions.assertTrue(InspectionManager.hasAvailableSections(null));
        Assertions.assertEquals(AugmentInspectionSection.ID, InspectionManager.getPrimarySection(null).id());

        ReloadProbeLoader probeLoader = new ReloadProbeLoader();
        probeLoader.runEmptyApply();
        Assertions.assertTrue(RuneDefinitionLoader.INSTANCE.getAllRunes().isEmpty(),
                "Empty datapack reload must leave augments empty without fallback");
        Assertions.assertFalse(InspectionManager.hasAvailableSections(null));

        ResourceLocation treeId = ResourceLocation.parse("myaddon:skill_tree");
        InspectionManager.register(new InspectionSection() {
            @Override
            public ResourceLocation id() {
                return treeId;
            }

            @Override
            public Component displayName() {
                return Component.literal("Skill Tree");
            }

            @Override
            public ItemStack icon() {
                return ItemStack.EMPTY;
            }

            @Override
            public int sortOrder() {
                return -10;
            }

            @Override
            public boolean isAvailable(@Nullable Player player) {
                return true;
            }

            @Override
            public void open(@Nullable Screen sourceScreen) {
            }
        });

        Assertions.assertTrue(InspectionManager.hasAvailableSections(null),
                "Third-party section must make inspection available even with 0 augments");
        Assertions.assertEquals(treeId, InspectionManager.getPrimarySection(null).id());
    }

    private static final class ReloadProbeLoader extends RuneDefinitionLoader {
        void runEmptyApply() {
            ResourceManager emptyRm = new ResourceManager() {
                @Override
                public Set<String> getNamespaces() {
                    return Set.of();
                }

                @Override
                public List<Resource> getResourceStack(ResourceLocation location) {
                    return List.of();
                }

                @Override
                public Map<ResourceLocation, Resource> listResources(String path, Predicate<ResourceLocation> filter) {
                    return Map.of();
                }

                @Override
                public Map<ResourceLocation, List<Resource>> listResourceStacks(String path, Predicate<ResourceLocation> filter) {
                    return Map.of();
                }

                @Override
                public Stream<PackResources> listPacks() {
                    return Stream.empty();
                }

                @Override
                public Optional<Resource> getResource(ResourceLocation location) {
                    return Optional.empty();
                }
            };
            apply(Collections.emptyMap(), emptyRm, InactiveProfiler.INSTANCE);
            RuneDefinitionLoader.INSTANCE.runes.clear();
            RuneDefinitionLoader.INSTANCE.runes.putAll(this.runes);
        }
    }
}
