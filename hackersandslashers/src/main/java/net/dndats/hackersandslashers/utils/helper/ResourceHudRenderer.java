package net.dndats.hackersandslashers.utils.helper;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.gui.ClientResourceHudManager;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry.HudResourceEntry;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceHudLayoutHelper;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceHudLayoutHelper.BarLayout;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceHudLayoutHelper.PillsLayout;
import net.dndats.hackersandslashers.impl.combat.resources.VanillaResourceProviders;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.dndats.hackersandslashers.scripting.components.ResourceHudConfig;
import net.dndats.hackersandslashers.scripting.enums.ResourceHudType;
import net.dndats.hackersandslashers.scripting.script_classes.CombatResourceDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.List;
import java.util.Random;

/**
 * Stateless client rendering helper drawing all visible data-driven resource HUD bars
 * ({@link ResourceHudType#BAR} and {@link ResourceHudType#PILLS}) stacked vertically above the hotbar.
 */
@OnlyIn(Dist.CLIENT)
public final class ResourceHudRenderer {

    public static final ResourceLocation BAR_BACKGROUND = ResourceLocation.fromNamespaceAndPath(
            HackersAndSlashers.MODID, "textures/screens/combat_hud/bar_background.png");
    public static final ResourceLocation BAR_FILL = ResourceLocation.fromNamespaceAndPath(
            HackersAndSlashers.MODID, "textures/screens/combat_hud/bar_fill.png");
    public static final ResourceLocation PILL_BACKGROUND = ResourceLocation.fromNamespaceAndPath(
            HackersAndSlashers.MODID, "textures/screens/combat_hud/pill_background.png");
    public static final ResourceLocation PILL_FILL = ResourceLocation.fromNamespaceAndPath(
            HackersAndSlashers.MODID, "textures/screens/combat_hud/pill_fill.png");

    private ResourceHudRenderer() {
    }

    /**
     * Renders every active visible resource HUD bar stacked cleanly upward from the configured base offset.
     */
    public static void renderResourceOverlays(RenderGuiEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || player.isSpectator() || player.isCreative()) {
            return;
        }

        List<HudResourceEntry> entries = CombatResourceRegistry.getVisibleHudEntries();
        if (entries.isEmpty()) {
            return;
        }

        Window window = mc.getWindow();
        double scale = window.getGuiScale();
        int width = (int) (window.getScreenWidth() / scale);
        int height = (int) (window.getScreenHeight() / scale);

        int offsetX = ClientConfig.ENERGY_BAR_OFFSET_X.get();
        int offsetY = ClientConfig.ENERGY_BAR_OFFSET_Y.get();

        int startX = (width / 2) + offsetX;
        int cursorY = height + offsetY;

        boolean hasBubbles = player.isEyeInFluid(FluidTags.WATER) || player.getAirSupply() < player.getMaxAirSupply();
        boolean isNearVanillaPosition = Math.abs(offsetX - 10) < 40 && Math.abs(offsetY - (-48)) < 30;
        if (hasBubbles && isNearVanillaPosition) {
            cursorY -= 10;
        }

        boolean isStaggered = player.hasEffect(ModMobEffects.STAGGER);
        boolean hasHunger = player.hasEffect(MobEffects.HUNGER);
        GuiGraphics gui = event.getGuiGraphics();

        boolean firstVisibleRow = true;
        int topEdgeY = cursorY;

        for (HudResourceEntry entry : entries) {
            ResourceLocation id = entry.id();
            ResourceHudConfig cfg = entry.hudConfig();
            double current = CombatResourceHelper.getCurrent(player, id.toString());
            double max = CombatResourceHelper.getMax(player, id.toString());

            boolean energyLinked = isEnergyLinked(id);
            float alpha = ClientResourceHudManager.updateAndGetAlpha(
                    id, current, max, cfg, energyLinked && isStaggered
            );
            if (alpha <= 0.001f) {
                continue;
            }

            int rowHeight = ResourceHudLayoutHelper.getHeightForType(cfg.type());
            if (rowHeight <= 0) {
                continue;
            }

            int rowBaseY;
            if (firstVisibleRow) {
                rowBaseY = topEdgeY;
                firstVisibleRow = false;
            } else {
                int advance = Math.max(1, Math.round((rowHeight + ResourceHudLayoutHelper.HUD_ROW_GAP) * alpha));
                rowBaseY = topEdgeY - advance;
                topEdgeY = rowBaseY;
            }

            int shakeX = 0;
            int shakeY = 0;
            if (energyLinked && isStaggered) {
                int[] shake = computeStaggerShake();
                shakeX = shake[0];
                shakeY = shake[1];
            }

            float r = cfg.redFactor();
            float g = cfg.greenFactor();
            float b = cfg.blueFactor();
            if (energyLinked) {
                if (isStaggered) {
                    r = 1.0f;
                    g = 0.2f;
                    b = 0.2f;
                } else if (hasHunger) {
                    r = 0.6f;
                    g = 0.8f;
                    b = 0.6f;
                }
            }

            int drawX = startX + shakeX;
            int drawY = rowBaseY + shakeY;

            switch (cfg.type()) {
                case BAR -> renderBar(gui, drawX, drawY, current, max, r, g, b, alpha, energyLinked && isStaggered);
                case PILLS -> renderPills(gui, drawX, drawY, current, max, cfg, r, g, b, alpha, energyLinked && isStaggered);
                case NONE -> {
                    continue;
                }
            }
        }
    }

    /**
     * Renders a fixed-width horizontal segmented {@code BAR} element using 1px center stretching.
     */
    public static void renderBar(
            GuiGraphics gui,
            int startX,
            int posY,
            double current,
            double max,
            float r,
            float g,
            float b,
            float alpha,
            boolean staggeredTint
    ) {
        BarLayout layout = ResourceHudLayoutHelper.computeBarLayout(current, max);

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);

        if (staggeredTint) {
            gui.setColor(1.0f, 0.2f, 0.2f, alpha);
        } else {
            gui.setColor(1.0f, 1.0f, 1.0f, alpha);
        }

        // 1. Frame layer (untinted black chevron segments overlapping cleanly at 1px shared divider)
        for (int i = 0; i < layout.segmentCount(); i++) {
            CombatHudHelper.drawThreeSlice(
                    gui,
                    BAR_BACKGROUND,
                    startX + layout.segmentX()[i],
                    posY,
                    layout.segmentWidths()[i],
                    ResourceHudLayoutHelper.BAR_HEIGHT,
                    ResourceHudLayoutHelper.BAR_TEX_WIDTH,
                    ResourceHudLayoutHelper.BAR_HEIGHT,
                    ResourceHudLayoutHelper.BAR_LEFT_CAP,
                    ResourceHudLayoutHelper.BAR_RIGHT_CAP
            );
        }

        // 2. Colored fill layer clipped proportionally from right to left
        if (layout.filledPixels() > 0) {
            int barRight = startX + layout.totalWidth();
            int fillLeft = barRight - layout.filledPixels();

            gui.enableScissor(fillLeft, posY, barRight, posY + ResourceHudLayoutHelper.BAR_HEIGHT);
            try {
                gui.setColor(r, g, b, alpha);
                for (int i = 0; i < layout.segmentCount(); i++) {
                    CombatHudHelper.drawThreeSlice(
                            gui,
                            BAR_FILL,
                            startX + layout.segmentX()[i],
                            posY,
                            layout.segmentWidths()[i],
                            ResourceHudLayoutHelper.BAR_HEIGHT,
                            ResourceHudLayoutHelper.BAR_TEX_WIDTH,
                            ResourceHudLayoutHelper.BAR_HEIGHT,
                            ResourceHudLayoutHelper.BAR_LEFT_CAP,
                            ResourceHudLayoutHelper.BAR_RIGHT_CAP
                    );
                }
            } finally {
                gui.disableScissor();
            }
        }

        gui.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    /**
     * Renders a modular {@code PILLS} element with configurable pill count and internal sub-segments.
     */
    public static void renderPills(
            GuiGraphics gui,
            int startX,
            int posY,
            double current,
            double max,
            ResourceHudConfig cfg,
            float r,
            float g,
            float b,
            float alpha,
            boolean staggeredTint
    ) {
        PillsLayout layout = ResourceHudLayoutHelper.computePillsLayout(
                current, max, cfg.pills(), cfg.segmentsPerPill()
        );

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);

        if (staggeredTint) {
            gui.setColor(1.0f, 0.2f, 0.2f, alpha);
        } else {
            gui.setColor(1.0f, 1.0f, 1.0f, alpha);
        }

        int totalSegs = layout.segmentX().length;
        for (int idx = 0; idx < totalSegs; idx++) {
            gui.blit(
                    PILL_BACKGROUND,
                    startX + layout.segmentX()[idx],
                    posY,
                    0, 0,
                    ResourceHudLayoutHelper.PILL_TEX_WIDTH,
                    ResourceHudLayoutHelper.PILL_HEIGHT,
                    ResourceHudLayoutHelper.PILL_TEX_WIDTH,
                    ResourceHudLayoutHelper.PILL_HEIGHT
            );
        }

        for (int idx = 0; idx < totalSegs; idx++) {
            double fillRatio = layout.segmentFills()[idx];
            if (fillRatio <= 0.001) {
                continue;
            }
            int segX = startX + layout.segmentX()[idx];

            // Color fill pass
            RenderSystem.defaultBlendFunc();
            gui.setColor(r, g, b, alpha);
            blitPillFillSegment(gui, segX, posY, fillRatio);

            // Subtle left-to-right gradient glow matching original HnS energy aesthetic
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            int pillIdx = idx / layout.segmentsPerPill();
            float glowAlpha = Math.max(0.15f, 0.65f - (pillIdx * 0.10f));
            gui.setColor(1.0f, 1.0f, 1.0f, alpha * glowAlpha);
            blitPillFillSegment(gui, segX, posY, fillRatio);
        }

        gui.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    private static void blitPillFillSegment(GuiGraphics gui, int segX, int posY, double fillRatio) {
        if (fillRatio >= 0.999) {
            gui.blit(
                    PILL_FILL,
                    segX, posY,
                    0, 0,
                    ResourceHudLayoutHelper.PILL_TEX_WIDTH,
                    ResourceHudLayoutHelper.PILL_HEIGHT,
                    ResourceHudLayoutHelper.PILL_TEX_WIDTH,
                    ResourceHudLayoutHelper.PILL_HEIGHT
            );
            return;
        }
        int visibleW = Math.max(1, (int) Math.round(fillRatio * ResourceHudLayoutHelper.PILL_TEX_WIDTH));
        int leftClip = segX + (ResourceHudLayoutHelper.PILL_TEX_WIDTH - visibleW);
        gui.enableScissor(leftClip, posY, segX + ResourceHudLayoutHelper.PILL_TEX_WIDTH, posY + ResourceHudLayoutHelper.PILL_HEIGHT);
        try {
            gui.blit(
                    PILL_FILL,
                    segX, posY,
                    0, 0,
                    ResourceHudLayoutHelper.PILL_TEX_WIDTH,
                    ResourceHudLayoutHelper.PILL_HEIGHT,
                    ResourceHudLayoutHelper.PILL_TEX_WIDTH,
                    ResourceHudLayoutHelper.PILL_HEIGHT
            );
        } finally {
            gui.disableScissor();
        }
    }

    private static boolean isEnergyLinked(ResourceLocation id) {
        if (VanillaResourceProviders.ENERGY_ID.equals(id)) {
            return true;
        }
        CombatResourceDefinition def = CombatResourceRegistry.getDatapackDefinition(id);
        return def != null && def.getMirrorOf() != null
                && (def.getMirrorOf().equalsIgnoreCase("energy")
                || def.getMirrorOf().equalsIgnoreCase("stamina")
                || def.getMirrorOf().equalsIgnoreCase(VanillaResourceProviders.ENERGY_ID.toString()));
    }

    private static int[] computeStaggerShake() {
        long now = System.currentTimeMillis();
        long timeSinceStart = now - EnergyManager.getStaggerStartTime();
        if (timeSinceStart >= 1000L) {
            return new int[]{0, 0};
        }
        Random random = new Random(now / 50L);
        int intensity = 2;
        return new int[]{
                random.nextInt((intensity * 2) + 1) - intensity,
                random.nextInt((intensity * 2) + 1) - intensity
        };
    }
}
