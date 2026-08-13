package net.dndats.hackersandslashers.client.viewport;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.datapacks.client.HealthbarConfigLoader;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.dndats.hackersandslashers.utils.helper.TargetSelectorHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
public class HealthIndicatorRenderer {

    // Texturas para o sistema de camadas
    private static final ResourceLocation BAR_BG = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/health_bar_bg.png");
    private static final ResourceLocation BAR_FILL = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/health_bar_fill.png");
    private static final ResourceLocation BAR_OVERLAY = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/health_bar_overlay.png");
    private static final ResourceLocation AGGRO_ICON = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/aggro_icon.png");
    private static final ResourceLocation BAR_OVERLAY_TOTEM = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/health_bar_overlay_totem.png");
    private static final ResourceLocation BAR_OVERLAY_INVULN = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/health_bar_overlay_invuln.png");

    // Adorno/Feature do Totem (Com folga de 3px)
    private static final ResourceLocation FEATURE_TOTEM = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "textures/vfx/health_bar_feature_totem.png");

    private static final Map<Integer, BarData> barDataMap = new ConcurrentHashMap<>();
    private static final float BAR_WIDTH = 40f;
    private static final float BAR_HEIGHT = 5f;

    private static class BarData {
        public List<ResourceLocation> syncedEffects = new ArrayList<>();
        float exactHealth;
        float ghostHealth;
        long lastHitTime;
        long lastSeenTime;
        float currentAlpha;
        float shakeAmplitude;

        // NOVO: Lembra o maior escudo que o mob teve recentemente
        float maxAbsorptionSeen;

        public BarData(float health) {
            this.exactHealth = health;
            this.ghostHealth = health;
            this.lastHitTime = 0;
            this.lastSeenTime = 0;
            this.currentAlpha = 0f;
            this.shakeAmplitude = 0;
            this.maxAbsorptionSeen = 0;
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (!net.dndats.hackersandslashers.config.ClientConfig.ENABLE_HEALTH_BAR.get()) return;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();
        Vec3 cameraPos = mc.gameRenderer.getMainCamera().getPosition();
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);

        mc.level.entitiesForRendering().forEach(e -> {
            if (e instanceof LivingEntity living && e != mc.player && shouldShowBar(living)) {
                if (cameraPos.distanceToSqr(e.position()) > 400) return; // 20 blocos

                BarData data = barDataMap.computeIfAbsent(living.getId(), k -> new BarData(living.getHealth()));
                updateBarLogic(living, data, mc);

                if (data.currentAlpha > 0.01f) {
                    renderHealthBar(poseStack, buffer, cameraPos, living, partialTick, data, mc.player);
                }
            }
        });
    }

    @SubscribeEvent
    public static void onRenderNameTag(net.neoforged.neoforge.client.event.RenderNameTagEvent event) {
        if (!net.dndats.hackersandslashers.config.ClientConfig.ENABLE_HEALTH_BAR.get()) return;
        
        if (event.getEntity() instanceof LivingEntity living && shouldShowBar(living)) {
            // Empurra a nametag Vanilla 0.35 blocos para cima, 
            // criando um espaço perfeito e harmônico entre a nametag e a nossa healthbar.
            event.getPoseStack().translate(0.0D, 0.35D, 0.0D);
        }
    }

    private static void updateBarLogic(LivingEntity entity, BarData data, Minecraft mc) {
        float health = entity.getHealth();
        float absorption = entity.getAbsorptionAmount();

        // Se perdeu o escudo todo, reseta a memória. Se ganhou escudo, lembra o maior valor.
        if (absorption <= 0) {
            data.maxAbsorptionSeen = 0;
        } else {
            data.maxAbsorptionSeen = Math.max(data.maxAbsorptionSeen, absorption);
        }

        float totalHealth = health + absorption;

        // A REGRA DE OURO: O tamanho da barra agora é fixo (Vida Máxima + Maior Escudo Recebido)
        float effectiveMax = Math.max(1f, entity.getMaxHealth() + data.maxAbsorptionSeen);

        if (mc.crosshairPickEntity == entity) data.lastSeenTime = System.currentTimeMillis();

        if (totalHealth < data.exactHealth) {
            data.lastHitTime = System.currentTimeMillis();
            if ((data.exactHealth - totalHealth) / effectiveMax >= 0.2f) data.shakeAmplitude = 2.0f;
        }
        data.exactHealth = totalHealth;

        if (Math.abs(data.ghostHealth - totalHealth) < 0.05f) {
            data.ghostHealth = totalHealth;
        } else {
            data.ghostHealth = Mth.lerp(0.1f, data.ghostHealth, totalHealth);
        }

        boolean active = (System.currentTimeMillis() - data.lastHitTime < 5000) || (System.currentTimeMillis() - data.lastSeenTime < 2000);
        data.currentAlpha = Mth.lerp(0.1f, data.currentAlpha, active ? 1.0f : 0.0f);

        if (data.shakeAmplitude > 0) data.shakeAmplitude -= 0.1f;
    }

    private static void renderHealthBar(PoseStack poseStack, MultiBufferSource buffer, Vec3 cam, LivingEntity entity, float pt, BarData data, Player localPlayer) {
        poseStack.pushPose();

        double x = Mth.lerp(pt, entity.xo, entity.getX()) - cam.x;
        double y = Mth.lerp(pt, entity.yo, entity.getY()) - cam.y;
        double z = Mth.lerp(pt, entity.zo, entity.getZ()) - cam.z;
        poseStack.translate(x, y + entity.getBbHeight() + 0.5f, z);

        poseStack.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());

        if (data.shakeAmplitude > 0) {
            poseStack.translate((entity.getRandom().nextFloat() - 0.5f) * data.shakeAmplitude * 0.02f, (entity.getRandom().nextFloat() - 0.5f) * data.shakeAmplitude * 0.02f, 0);
        }

        poseStack.scale(0.025f, -0.025f, 0.025f);
        poseStack.translate(-BAR_WIDTH / 2, 0, 0);

        Matrix4f matrix = poseStack.last().pose();
        float alpha = data.currentAlpha;

        float marginX = 1f;
        float marginY = 1f;

        float innerWidth = BAR_WIDTH - (marginX * 2);
        float innerHeight = BAR_HEIGHT - (marginY * 2);

        float health = entity.getHealth();
        float absorption = entity.getAbsorptionAmount();
        float totalHealth = health + absorption;

        float effectiveMax = Math.max(1f, entity.getMaxHealth() + data.maxAbsorptionSeen);

        // ==========================================
        // LÓGICA DE CORES (Aliado vs Inimigo)
        // ==========================================
        float hpR = 0.8f, hpG = 0.1f, hpB = 0.1f; // Vermelho Padrão (Inimigo)

        boolean isAlly = entity.isAlliedTo(localPlayer) ||
                (entity instanceof Mob mobAlly && TargetSelectorHelper.isFriendly(mobAlly, localPlayer));

        if (isAlly) {
            hpR = 0.1f; hpG = 0.6f; hpB = 0.9f; // Azulzinho estilo MOBA
        }

        // ==========================================
        // MÁQUINA DE ESTADOS (Fundo da Barra)
        // ==========================================
        ResourceLocation currentOverlay = BAR_OVERLAY;

        boolean hasTotem = entity.getMainHandItem().is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING) ||
                entity.getOffhandItem().is(net.minecraft.world.item.Items.TOTEM_OF_UNDYING);

        boolean isInvulnerable = entity.isInvulnerable() ||
                (entity.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE) &&
                        entity.getEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE).getAmplifier() >= 4);

        if (isInvulnerable) {
            currentOverlay = BAR_OVERLAY_INVULN;
        } else if (hasTotem) {
            currentOverlay = BAR_OVERLAY_TOTEM;
        }

        float healthPct = Mth.clamp(health / effectiveMax, 0, 1);
        float absPct = Mth.clamp(absorption / effectiveMax, 0, 1);
        float ghostPct = Mth.clamp(data.ghostHealth / effectiveMax, 0, 1);

        // Z = 0.00f: Draws bg
        drawLayer(buffer, matrix, BAR_BG, 0, 0, BAR_WIDTH, BAR_HEIGHT, 0.0f, 1, 1, 1, alpha);

        // Z = 0.01f: Ghost
        if (ghostPct > 0) {
            float ghostW = innerWidth * ghostPct;
            drawLayer(buffer, matrix, BAR_FILL, marginX, marginY, ghostW, innerHeight, 0.01f, 1, 1, 1, alpha);
        }

        // Z = 0.02f: Vida Vermelha / Azul
        float healthW = innerWidth * healthPct;
        if (healthW > 0) {
            drawLayer(buffer, matrix, BAR_FILL, marginX, marginY, healthW, innerHeight, 0.02f, hpR, hpG, hpB, alpha);
        }

        // Z = 0.03f: Absorção (Escudo Amarelo)
        if (absPct > 0) {
            float absW = innerWidth * absPct;
            drawLayer(buffer, matrix, BAR_FILL, marginX + healthW, marginY, absW, innerHeight, 0.03f, 1.0f, 0.8f, 0.1f, alpha);
        }

        // Z = 0.035f: Células / Gominhos
        float pixelsPerHP = innerWidth / effectiveMax;
        float stepSmall = 2f;
        float stepLarge = 20f;

        if (effectiveMax > 500f) {
            stepSmall = 100f;
            stepLarge = 500f;
        } else if (effectiveMax > 200f) {
            stepSmall = 20f;
            stepLarge = 100f;
        } else if (effectiveMax > 60f) {
            stepSmall = 10f;
            stepLarge = 50f;
        }

        for (float v = stepSmall; v < effectiveMax; v += stepSmall) {
            boolean isLarge = (v % stepLarge == 0);
            float lineAlpha = isLarge ? alpha * 1f : alpha * 1f;
            float lineW = isLarge ? 1f : 0.5f;
            float lineC = isLarge ? 0 : 0.15f;
            float lineX = marginX + (v * pixelsPerHP) - (lineW / 2f);

            if (lineX < marginX || lineX > marginX + innerWidth) continue;

            drawLayer(buffer, matrix, BAR_FILL, lineX, marginY, lineW, innerHeight, 0.035f, lineC, lineC, lineC, lineAlpha);
        }

        drawLayer(buffer, matrix, currentOverlay, 0, 0, BAR_WIDTH, BAR_HEIGHT, 0.04f, 1, 1, 1, alpha);

        //Feature do Totem Baseada no Item (Hardcoded pra itens)
        /* DESATIVADO TEMPORARIAMENTE
        if (hasTotem) {
            float featurePadding = 3f;
            float featureX = 0 - featurePadding;
            float featureY = 0 - featurePadding;
            float featureW = BAR_WIDTH + (featurePadding * 2);
            float featureH = BAR_HEIGHT + (featurePadding * 2);

            drawLayer(buffer, matrix, FEATURE_TOTEM, featureX, featureY, featureW, featureH, 0.05f, 1, 1, 1, alpha);
        }

        int buffCount = 0;
        int debuffCount = 0;
        float iconSize = 5f;
        float iconSpacing = 1f;

        for (ResourceLocation effectId : data.syncedEffects) {

            // --- CHECA AS FEATURES ---
            ResourceLocation featureTex = HealthbarConfigLoader.INSTANCE.getFeatureIcon(effectId);
            if (featureTex != null) {
                float featurePadding = 3f;
                drawLayer(buffer, matrix, featureTex, 0 - featurePadding, 0 - featurePadding, BAR_WIDTH + (featurePadding * 2), BAR_HEIGHT + (featurePadding * 2), 0.05f, 1, 1, 1, alpha);
            }

            // --- CHECA OS ÍCONES ---
            ResourceLocation iconTex = HealthbarConfigLoader.INSTANCE.getEffectIcon(effectId);

            if (iconTex != null) {
                // Recupera a instância do Efeito para checar se é Buff ou Debuff!
                net.minecraft.world.effect.MobEffect effect = BuiltInRegistries.MOB_EFFECT.get(effectId);
                boolean isBuff = effect != null && effect.getCategory() == MobEffectCategory.BENEFICIAL;

                if (isBuff) {
                    float iconX = -(iconSize + 2f) - (buffCount * (iconSize + iconSpacing));
                    drawLayer(buffer, matrix, iconTex, iconX, 0, iconSize, iconSize, 0.06f, 1, 1, 1, alpha);
                    buffCount++;
                } else {
                    float iconX = BAR_WIDTH + 2f + (debuffCount * (iconSize + iconSpacing));
                    drawLayer(buffer, matrix, iconTex, iconX, 0, iconSize, iconSize, 0.06f, 1, 1, 1, alpha);
                    debuffCount++;
                }
            }
        }
        */

        // ==========================================
        // Z = 0.07f: ÍCONE DE AGGRO (Sempre no Topo)
        // ==========================================
        java.util.List<Integer> targetIds = DebugManager.getTargetsForMob(entity.getId());
        if (!targetIds.isEmpty() && targetIds.get(0) == localPlayer.getId()) {
            float size = 8f;
            drawLayer(buffer, matrix, AGGRO_ICON, (BAR_WIDTH / 2) - (size / 2), -10f, size, size, 0.07f, 1, 1, 1, alpha);
        }

        poseStack.popPose();
    }

    private static void drawLayer(MultiBufferSource buffer, Matrix4f matrix, ResourceLocation tex, float x, float y, float w, float h, float z, float r, float g, float b, float a) {
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(tex));
        consumer.addVertex(matrix, x, y + h, z).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
        consumer.addVertex(matrix, x + w, y + h, z).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
        consumer.addVertex(matrix, x + w, y, z).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
        consumer.addVertex(matrix, x, y, z).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(0, 0, 1);
    }

    public static void updateSyncedEffects(int entityId, List<ResourceLocation> effects) {
        BarData data = barDataMap.computeIfAbsent(entityId, k -> new BarData(1f));
        data.syncedEffects = effects;
    }

    private static boolean shouldShowBar(LivingEntity entity) {
        return !(entity instanceof WitherBoss) && !(entity instanceof EnderDragon)
                && (entity instanceof Mob || entity instanceof Player);
    }

}