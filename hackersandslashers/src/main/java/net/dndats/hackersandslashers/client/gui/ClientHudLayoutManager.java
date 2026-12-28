package net.dndats.hackersandslashers.client.gui;

import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceHudLayoutHelper;
import net.dndats.hackersandslashers.utils.helper.CombatHudHelper;
import net.dndats.hackersandslashers.utils.helper.ResourceHudRenderer;
import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hnscript.api.resources.ResourceHudStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@OnlyIn(Dist.CLIENT)
public final class ClientHudLayoutManager {

    public static final ResourceLocation COMBAT_HUD_ID = ResourceLocation.fromNamespaceAndPath("hackersandslashers", "combat_hud");

    public static final int DEFAULT_COMBAT_HUD_OFFSET_X = 98;
    public static final int DEFAULT_COMBAT_HUD_OFFSET_Y = -20;
    public static final int DEFAULT_RESOURCE_OFFSET_X = 10;
    public static final int DEFAULT_RESOURCE_OFFSET_Y = -48;

    private static final int COMBAT_HUD_BOX_WIDTH = 65;
    private static final int COMBAT_HUD_BOX_HEIGHT = 22;

    @FunctionalInterface
    public interface HudPreviewRenderer {
        void render(GuiGraphics gui, int x, int y);
    }

    public record HudLayoutElement(
            ResourceLocation id,
            Component label,
            int width,
            int height,
            int defaultX,
            int defaultY,
            HudPreviewRenderer previewRenderer
    ) {
    }

    private ClientHudLayoutManager() {
    }

    public static Map<ResourceLocation, int[]> loadSavedOffsets() {
        Map<ResourceLocation, int[]> parsed = new HashMap<>();
        List<? extends String> rawEntries = ClientConfig.HUD_ELEMENT_OFFSETS.get();
        if (rawEntries == null) {
            return parsed;
        }
        for (String entry : rawEntries) {
            int eq = entry.indexOf('=');
            int comma = entry.indexOf(',', eq + 1);
            if (eq <= 0 || comma <= eq + 1) {
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(entry.substring(0, eq).trim());
            if (id == null) {
                continue;
            }
            try {
                int x = Integer.parseInt(entry.substring(eq + 1, comma).trim());
                int y = Integer.parseInt(entry.substring(comma + 1).trim());
                parsed.put(id, new int[]{x, y});
            } catch (NumberFormatException ignored) {
            }
        }
        return parsed;
    }

    public static int[] getOffset(ResourceLocation id, int defaultX, int defaultY) {
        int[] saved = loadSavedOffsets().get(id);
        return saved != null ? new int[]{saved[0], saved[1]} : new int[]{defaultX, defaultY};
    }

    public static void saveOffsets(Map<ResourceLocation, int[]> offsets) {
        List<String> serialized = offsets.entrySet().stream()
                .filter(e -> e.getKey() != null && e.getValue() != null && e.getValue().length >= 2)
                .sorted(Comparator.comparing(e -> e.getKey().toString()))
                .map(e -> e.getKey() + "=" + e.getValue()[0] + "," + e.getValue()[1])
                .toList();
        ClientConfig.HUD_ELEMENT_OFFSETS.set(serialized);
        ClientConfig.SPEC.save();
    }

    public static List<HudLayoutElement> buildEditableElements() {
        List<HudLayoutElement> elements = new ArrayList<>();
        elements.add(new HudLayoutElement(
                COMBAT_HUD_ID,
                Component.literal("COMBAT HUD"),
                COMBAT_HUD_BOX_WIDTH,
                COMBAT_HUD_BOX_HEIGHT,
                DEFAULT_COMBAT_HUD_OFFSET_X,
                DEFAULT_COMBAT_HUD_OFFSET_Y,
                CombatHudHelper::renderPreview
        ));

        int nextDefaultY = DEFAULT_RESOURCE_OFFSET_Y;
        for (ICombatResourceProvider provider : CombatResourceRegistry.getVisibleHudResources()) {
            ResourceLocation id = provider.getId();
            ResourceHudStyle style = provider.getHudStyle();
            if (id == null || style == ResourceHudStyle.NONE) {
                continue;
            }
            double max = provider.getMax(null);
            int width = ResourceHudLayoutHelper.getWidthForStyle(style, max);
            int height = ResourceHudLayoutHelper.getHeightForStyle(style);
            int rowDefaultY = nextDefaultY;
            nextDefaultY -= (height + ResourceHudLayoutHelper.HUD_ROW_GAP + 4);

            elements.add(new HudLayoutElement(
                    id,
                    Component.literal(formatLabel(id)),
                    Math.max(16, width),
                    Math.max(8, height),
                    DEFAULT_RESOURCE_OFFSET_X,
                    rowDefaultY,
                    (gui, x, y) -> ResourceHudRenderer.renderPreview(gui, x, y, provider)
            ));
        }
        return elements;
    }

    private static String formatLabel(ResourceLocation id) {
        return id.getPath().replace('_', ' ').toUpperCase(Locale.ROOT);
    }
}
