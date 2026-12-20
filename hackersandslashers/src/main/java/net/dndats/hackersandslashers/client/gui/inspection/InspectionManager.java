package net.dndats.hackersandslashers.client.gui.inspection;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class InspectionManager {

    private static final Map<ResourceLocation, InspectionSection> SECTIONS = new ConcurrentHashMap<>();

    private InspectionManager() {
    }

    public static void register(InspectionSection section) {
        if (section == null || section.id() == null) {
            return;
        }
        SECTIONS.put(section.id(), section);
    }

    public static void clear() {
        SECTIONS.clear();
    }

    public static List<InspectionSection> getAvailableSections(@Nullable Player player) {
        return SECTIONS.values().stream()
                .filter(section -> section.isAvailable(player))
                .sorted(Comparator.comparingInt(InspectionSection::sortOrder)
                        .thenComparing(section -> section.id().toString()))
                .toList();
    }

    public static boolean hasAvailableSections(@Nullable Player player) {
        for (InspectionSection section : SECTIONS.values()) {
            if (section.isAvailable(player)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    public static InspectionSection getPrimarySection(@Nullable Player player) {
        List<InspectionSection> available = getAvailableSections(player);
        return available.isEmpty() ? null : available.get(0);
    }

    public static boolean openPrimarySection(@Nullable Player player, @Nullable Screen sourceScreen) {
        InspectionSection primary = getPrimarySection(player);
        if (primary == null) {
            return false;
        }
        primary.open(sourceScreen);
        return true;
    }
}
