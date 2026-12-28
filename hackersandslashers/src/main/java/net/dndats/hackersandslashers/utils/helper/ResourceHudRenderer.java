package net.dndats.hackersandslashers.utils.helper;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.gui.ClientHudLayoutManager;
import net.dndats.hackersandslashers.client.gui.ClientResourceHudManager;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceRegistry;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceHudLayoutHelper;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceHudLayoutHelper.BarLayout;
import net.dndats.hackersandslashers.impl.combat.resources.ResourceHudLayoutHelper.PillsLayout;
import net.dndats.hackersandslashers.impl.combat.resources.VanillaResourceProviders;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.dndats.hnscript.api.resources.ICombatResourceProvider;
import net.dndats.hnscript.api.resources.ResourceHudStyle;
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
import java.util.Map;
import java.util.Random;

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

    public static void renderResourceOverlays(RenderGuiEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || player.isSpectator() || player.isCreative()) {
            return;
        }

        List<ICombatResourceProvider> providers = CombatResourceRegistry.getVisibleHudResources();
        if (providers.isEmpty()) {
            return;
        }

        Window window = mc.getWindow();
        double scale = window.getGuiScale();
        int width = (int) (window.getScreenWidth() / scale);
        int height = (int) (window.getScreenHeight() / scale);

        boolean hasBubbles = player.isEyeInFluid(FluidTags.WATER) || player.getAirSupply() < player.getMaxAirSupply();
        boolean isStaggered = player.hasEffect(ModMobEffects.STAGGER);
        boolean hasHunger = player.hasEffect(MobEffects.HUNGER);
        Map<ResourceLocation, int[]> savedOffsets = ClientHudLayoutManager.loadSavedOffsets();
        GuiGraphics gui = event.getGuiGraphics();

        int defaultY = ClientHudLayoutManager.DEFAULT_RESOURCE_OFFSET_Y;

        for (ICombatResourceProvider provider : providers) {
            ResourceLocation id = provider.getId();
            ResourceHudStyle style = provider.getHudStyle();
            int rowHeight = ResourceHudLayoutHelper.getHeightForStyle(style);
            if (id == null || rowHeight <= 0) {
                continue;
            }

            int[] saved = savedOffsets.get(id);
            int offsetX = saved != null ? saved[0] : ClientHudLayoutManager.DEFAULT_RESOURCE_OFFSET_X;
            int offsetY = saved != null ? saved[1] : defaultY;
            defaultY -= (rowHeight + ResourceHudLayoutHelper.HUD_ROW_GAP + 4);

            double current = CombatResourceHelper.getCurrent(player, id.toString());
            double max = CombatResourceHelper.getMax(player, id.toString());
            boolean isEnergy = VanillaResourceProviders.ENERGY_ID.equals(id);

            float alpha = ClientResourceHudManager.updateAndGetAlpha(id, current, max, isEnergy && isStaggered);
            if (alpha <= 0.001f) {
                continue;
            }

            int drawX = (width / 2) + offsetX;
            int drawY = height + offsetY;
            boolean nearVanillaBubbles = Math.abs(offsetX - 10) < 40 && offsetY > -65 && offsetY < -20;
            if (hasBubbles && nearVanillaBubbles) {
                drawY -= 10;
            }

            if (isEnergy && isStaggered) {
                int[] shake = computeStaggerShake();
                drawX += shake[0];
                drawY += shake[1];
            }

            renderProvider(gui, drawX, drawY, provider, current, max, alpha, isEnergy && isStaggered, isEnergy && hasHunger);
        }
    }

    public static void renderPreview(GuiGraphics gui, int x, int y, ICombatResourceProvider provider) {
        double max = provider.getMax(null);
        double previewValue = max > 0.0 ? max * 0.9 : 9.0;
        renderProvider(gui, x, y, provider, previewValue, max, 1.0f, false, false);
    }

    private static void renderProvider(
            GuiGraphics gui,
            int drawX,
            int drawY,
            ICombatResourceProvider provider,
            double current,
            double max,
            float alpha,
            boolean staggeredTint,
            boolean hungerTint
    ) {
        int rgb = provider.getHudColor();
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;

        if (staggeredTint) {
            r = 1.0f;
            g = 0.2f;
            b = 0.2f;
        } else if (hungerTint) {
            r = 0.6f;
            g = 0.8f;
            b = 0.6f;
        }

        switch (provider.getHudStyle()) {
            case BAR -> renderBar(gui, drawX, drawY, current, max, r, g, b, alpha, staggeredTint);
            case PILLS -> renderPills(gui, drawX, drawY, current, max, r, g, b, alpha, staggeredTint);
            case NONE -> {}
        }
    }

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

        gui.setColor(1.0f, staggeredTint ? 0.2f : 1.0f, staggeredTint ? 0.2f : 1.0f, alpha);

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

    public static void renderPills(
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
        PillsLayout layout = ResourceHudLayoutHelper.computePillsLayout(current, max);

        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);

        gui.setColor(1.0f, staggeredTint ? 0.2f : 1.0f, staggeredTint ? 0.2f : 1.0f, alpha);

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

            RenderSystem.defaultBlendFunc();
            gui.setColor(r, g, b, alpha);
            blitPillFillSegment(gui, segX, posY, fillRatio);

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
