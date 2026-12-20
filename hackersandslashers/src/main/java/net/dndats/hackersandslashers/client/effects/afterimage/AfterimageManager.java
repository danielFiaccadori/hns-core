package net.dndats.hackersandslashers.client.effects.afterimage;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zigythebird.playeranim.accessors.IAnimatedPlayer;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.animation.PlayerAnimManager;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.util.RenderUtil;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.animation.AnimationData;
import com.zigythebird.playeranimcore.animation.layered.modifier.MirrorModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.dndats.hackersandslashers.animations.HnSPlayerAttackController;
import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.effects.layers.ModRenderTypes;
import net.dndats.hackersandslashers.client.rendering.WeaponRenderTransformHelper;
import net.dndats.hackersandslashers.client.utils.ArmorTextureHelper;
import net.dndats.hackersandslashers.utils.helper.CombatSoundHelper;
import net.dndats.hackersandslashers.client.utils.DistortionDirectMeshHelper;
import net.dndats.hackersandslashers.client.utils.DistortionFrameBufferHelper;
import net.dndats.hackersandslashers.client.utils.TrailRenderingHelper;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;
import net.dndats.hackersandslashers.scripting.components.ResourceHudConfig;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.SoundLayer;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponHitboxData;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponTrailOverride;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ElytraModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Manager handling the lifecycle, state tracking, snapshot sampling,
 * and rendering of player afterimages during invulnerability ticks and
 * high-speed attack flurry echoes.
 * Strictly decoupled from NeoForge event listeners.
 */
public class AfterimageManager {

    public static final ResourceLocation WHITE_TEXTURE = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID,
            "textures/vfx/white.png");

    private static final long AFTERIMAGE_LIFETIME_MS = 150L;
    private static final long MIN_SNAPSHOT_INTERVAL_MS = 75L;
    private static final double MIN_SNAPSHOT_DIST_SQR = 0.30D;
    private static final int FULL_BRIGHT_LIGHT = 15728880;

    private static final ConcurrentHashMap<UUID, InvulnTracker> ACTIVE_TRACKERS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<UUID, FlurryTracker> FLURRY_TRACKERS = new ConcurrentHashMap<>();
    private static final CopyOnWriteArrayList<AfterimageSnapshot> SNAPSHOTS = new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<FlurryGhostInstance> ACTIVE_FLURRY_GHOSTS = new CopyOnWriteArrayList<>();
    private static final AtomicInteger NEXT_GHOST_ID = new AtomicInteger(1);

    private static PlayerModel<AbstractClientPlayer> defaultModel;
    private static PlayerModel<AbstractClientPlayer> slimModel;
    private static HumanoidModel<AbstractClientPlayer> innerArmorModel;
    private static HumanoidModel<AbstractClientPlayer> outerArmorModel;
    private static ElytraModel<AbstractClientPlayer> elytraModel;

    /**
     * Active instance of a hyper-speed flurry ghost clone executing an attack
     * animation.
     */
    public static class FlurryGhostInstance {
        public final UUID playerId;
        public final int ghostEntityId;
        public final long spawnTime;
        public final long durationMs;
        public final Vec3 ghostPos;
        public final float ghostYRot;
        public final float ghostXRot;
        public final float ghostHeadRot;
        public final ResourceLocation skinTexture;
        public final boolean isSlim;
        public final ItemStack mainHandItem;
        public final ItemStack offhandItem;
        public final ItemStack headItem;
        public final ItemStack chestItem;
        public final ItemStack legsItem;
        public final ItemStack feetItem;
        public final boolean isElytra;
        public final boolean showCape;
        public final ResourceLocation capeTexture;
        public final ResourceLocation elytraTexture;
        public final float baseAlpha;
        public final boolean isLeftHand;
        public final int ghostIndex;
        public final float intensity;
        public final ItemStack weapon;
        public final Vector3f trailStart;
        public final Vector3f trailEnd;
        public final WeaponTrailOverride trailOverride;
        public final Float trailThickness;
        public final HitType hitType;
        public final int weaponColor;
        public final PlayerAnimationController animController;
        public final float startTick;
        public final float endTick;
        public final Vector3f boneRotOffset;
        public final Set<Integer> hitVictimIds = new HashSet<>();
        public Vector3f lastBase = null;
        public Vector3f lastTip = null;

        public FlurryGhostInstance(
                UUID playerId,
                int ghostEntityId,
                long spawnTime,
                long durationMs,
                Vec3 ghostPos,
                float ghostYRot,
                float ghostXRot,
                float ghostHeadRot,
                ResourceLocation skinTexture,
                boolean isSlim,
                ItemStack mainHandItem,
                ItemStack offhandItem,
                ItemStack headItem,
                ItemStack chestItem,
                ItemStack legsItem,
                ItemStack feetItem,
                boolean isElytra,
                boolean showCape,
                ResourceLocation capeTexture,
                ResourceLocation elytraTexture,
                float baseAlpha,
                boolean isLeftHand,
                int ghostIndex,
                float intensity,
                ItemStack weapon,
                Vector3f trailStart,
                Vector3f trailEnd,
                WeaponTrailOverride trailOverride,
                Float trailThickness,
                HitType hitType,
                int weaponColor,
                PlayerAnimationController animController,
                float startTick,
                float endTick,
                Vector3f boneRotOffset) {
            this.playerId = playerId;
            this.ghostEntityId = ghostEntityId;
            this.spawnTime = spawnTime;
            this.durationMs = durationMs;
            this.ghostPos = ghostPos;
            this.ghostYRot = ghostYRot;
            this.ghostXRot = ghostXRot;
            this.ghostHeadRot = ghostHeadRot;
            this.skinTexture = skinTexture;
            this.isSlim = isSlim;
            this.mainHandItem = mainHandItem;
            this.offhandItem = offhandItem;
            this.headItem = headItem;
            this.chestItem = chestItem;
            this.legsItem = legsItem;
            this.feetItem = feetItem;
            this.isElytra = isElytra;
            this.showCape = showCape;
            this.capeTexture = capeTexture;
            this.elytraTexture = elytraTexture;
            this.baseAlpha = baseAlpha;
            this.isLeftHand = isLeftHand;
            this.ghostIndex = ghostIndex;
            this.intensity = intensity;
            this.weapon = weapon;
            this.trailStart = trailStart;
            this.trailEnd = trailEnd;
            this.trailOverride = trailOverride;
            this.trailThickness = trailThickness;
            this.hitType = hitType;
            this.weaponColor = weaponColor;
            this.animController = animController;
            this.startTick = startTick;
            this.endTick = endTick;
            this.boneRotOffset = boneRotOffset;
        }
    }

    private static class FlurryTracker {
        final UUID playerUuid;
        final float intensity;
        int pendingSnapshots;
        long lastSpawnTime;
        int spawnedCount;

        FlurryTracker(UUID playerUuid, float intensity, int count) {
            this.playerUuid = playerUuid;
            this.intensity = intensity;
            this.pendingSnapshots = count;
            this.lastSpawnTime = 0L;
            this.spawnedCount = 0;
        }
    }

    private static class InvulnTracker {
        final UUID playerUuid;
        final long expirationTime;
        final int color;
        final AfterimageType type;
        final long intervalMs;
        final long lifetimeMs;
        final double minDistSqr;
        final float alpha;
        final boolean requireInvulnOrDodge;
        long lastSnapshotTime;
        Vec3 lastSnapshotPos;

        InvulnTracker(
                UUID playerUuid,
                long expirationTime,
                int color,
                AfterimageType type,
                long intervalMs,
                long lifetimeMs,
                double minDistSqr,
                float alpha,
                boolean requireInvulnOrDodge
        ) {
            this.playerUuid = playerUuid;
            this.expirationTime = expirationTime;
            this.color = color;
            this.type = type != null ? type : AfterimageType.DODGE;
            this.intervalMs = Math.max(10L, intervalMs);
            this.lifetimeMs = Math.max(20L, lifetimeMs);
            this.minDistSqr = Math.max(0.0D, minDistSqr);
            this.alpha = Mth.clamp(alpha, 0.01f, 8.0f);
            this.requireInvulnOrDodge = requireInvulnOrDodge;
            this.lastSnapshotTime = 0L;
            this.lastSnapshotPos = null;
        }
    }

    /**
     * Starts tracking invulnerability for the given player to generate afterimages
     * with a specific color.
     *
     * @param player        the player performing an action with inv-ticks
     * @param durationTicks the number of ticks invulnerability remains active
     * @param color         the RGB tint for the afterimage clones
     */
    public static void trigger(Player player, int durationTicks, int color) {
        trigger(
                player,
                durationTicks,
                color,
                AfterimageType.DODGE,
                MIN_SNAPSHOT_INTERVAL_MS,
                AFTERIMAGE_LIFETIME_MS,
                Math.sqrt(MIN_SNAPSHOT_DIST_SQR),
                1.0f,
                true
        );
    }

    /**
     * Starts tracking player movement to spawn parameterized afterimages.
     */
    public static void trigger(
            @Nullable Player player,
            int durationTicks,
            int color,
            @Nullable AfterimageType type,
            long intervalMs,
            long lifetimeMs,
            double minDistance,
            float alpha
    ) {
        trigger(player, durationTicks, color, type, intervalMs, lifetimeMs, minDistance, alpha, false);
    }

    private static void trigger(
            @Nullable Player player,
            int durationTicks,
            int color,
            @Nullable AfterimageType type,
            long intervalMs,
            long lifetimeMs,
            double minDistance,
            float alpha,
            boolean requireInvulnOrDodge
    ) {
        if (player == null || durationTicks <= 0) {
            return;
        }

        long now = System.currentTimeMillis();
        long expirationTime = now + (durationTicks * 50L);
        double clampedDist = Math.max(0.0D, minDistance);
        ACTIVE_TRACKERS.put(player.getUUID(), new InvulnTracker(
                player.getUUID(),
                expirationTime,
                color & 0xFFFFFF,
                type,
                intervalMs,
                lifetimeMs,
                clampedDist * clampedDist,
                alpha,
                requireInvulnOrDodge
        ));
    }

    /**
     * Triggers parameterized player afterimages from evaluated HnScript action parameters.
     */
    public static void triggerFromScript(@Nullable Player player, @Nullable JsonObject params) {
        if (player == null || params == null) {
            return;
        }
        int durationTicks = Mth.clamp(params.has("duration") ? params.get("duration").getAsInt() : 10, 1, 200);
        int color = 0xFFFFFF;
        if (params.has("color") && params.get("color").isJsonPrimitive()) {
            var prim = params.getAsJsonPrimitive("color");
            if (prim.isNumber()) {
                color = prim.getAsInt() & 0xFFFFFF;
            } else {
                color = ResourceHudConfig.parseHexColor(prim.getAsString(), 0xFFFFFF);
            }
        }
        AfterimageType type = AfterimageType.DODGE;
        if (params.has("type") && params.get("type").isJsonPrimitive()) {
            String rawType = params.get("type").getAsString().trim().toUpperCase(Locale.ROOT);
            if ("FLURRY".equals(rawType)) {
                type = AfterimageType.FLURRY;
            }
        }
        long intervalMs = params.has("intervalMs") ? Math.max(10L, params.get("intervalMs").getAsLong()) : MIN_SNAPSHOT_INTERVAL_MS;
        long lifetimeMs = params.has("lifetimeMs") ? Math.max(20L, params.get("lifetimeMs").getAsLong()) : AFTERIMAGE_LIFETIME_MS;
        double minDistance = params.has("minDistance")
                ? Math.max(0.0D, params.get("minDistance").getAsDouble())
                : Math.sqrt(MIN_SNAPSHOT_DIST_SQR);
        float alpha = params.has("alpha")
                ? Mth.clamp(params.get("alpha").getAsFloat(), 0.01f, 8.0f)
                : (params.has("opacity") ? Mth.clamp(params.get("opacity").getAsFloat(), 0.01f, 8.0f) : 1.0f);

        trigger(player, durationTicks, color, type, intervalMs, lifetimeMs, minDistance, alpha);
    }

    /**
     * Starts tracking invulnerability with default white tint.
     */
    public static void trigger(Player player, int durationTicks) {
        trigger(player, durationTicks, 0xFFFFFF);
    }

    /**
     * Triggers one or more combat flurry afterimages (ghosts) for a high-speed
     * attacking player.
     * Generates translucent ghosts preserving genuine player skin and equipment.
     *
     * @param player    The attacking player.
     * @param intensity Normalized flurry intensity (0.0 to 1.0).
     */
    public static void triggerFlurry(Player player, float intensity) {
        // Flurries are now strictly click-driven via spawnFlurryClickGhost.
    }

    /**
     * Spawns an instant flurry phantom arm clone triggered manually by a high-APS
     * player click.
     * Executes the active window of the given combo step immediately.
     */
    public static void spawnFlurryClickGhost(
            Player player,
            int ghostIdx,
            WeaponComboStep step,
            ItemStack weapon,
            boolean isLeftHand,
            float effectiveSpeed) {
        if (!(player instanceof AbstractClientPlayer clientPlayer))
            return;

        long now = System.currentTimeMillis();
        boolean isSlim = clientPlayer.getSkin().model() == PlayerSkin.Model.SLIM;

        // Zero positional displacement - phantom arm aligns directly with player
        Vec3 ghostPos = player.position();
        float ghostYRot = player.yBodyRot;
        float ghostXRot = player.getXRot();

        // Angular offset applied directly to the attacking arm bone to vary slash
        // planes without z-fighting
        Vector3f boneRotOffset;
        switch (ghostIdx % 3) {
            case 0 -> boneRotOffset = new Vector3f((float) Math.toRadians(-4.0), (float) Math.toRadians(3.0),
                    (float) Math.toRadians(8.0));
            case 1 -> boneRotOffset = new Vector3f((float) Math.toRadians(4.0), (float) Math.toRadians(-3.0),
                    (float) Math.toRadians(-8.0));
            default -> boneRotOffset = new Vector3f((float) Math.toRadians(2.0), (float) Math.toRadians(5.0),
                    (float) Math.toRadians(4.0));
        }

        float intensity = Mth.clamp((effectiveSpeed - ComboManager.FLURRY_SPEED_THRESHOLD) / 28.0f, 0.0f, 1.0f);
        float baseAlpha = 0.40f + (intensity * 0.25f);
        long durationMs = 130L;

        ItemStack attackWeapon = (weapon != null && !weapon.isEmpty()) ? weapon.copy()
                : SynergyHelper.getWeaponForHand(player, isLeftHand).copy();
        var analysis = WeaponAnalyzerCache.getAnalysis(attackWeapon);
        float weaponLength = analysis.modelLength * analysis.modelScale;
        if (weaponLength <= 0.2f)
            weaponLength = 1.0f;

        MoveDefinition move = (step != null && step.moveId != null) ? MoveDefinitionLoader.INSTANCE.getMove(step.moveId)
                : null;
        WeaponHitboxData hitboxData = move != null ? move.visuals : null;

        Vector3f trailStart = (hitboxData != null && hitboxData.getTrailStart() != null)
                ? hitboxData.getTrailStart()
                : new Vector3f(0.0f, weaponLength * analysis.bladeStartRatio, 0.0f);
        Vector3f trailEnd = (hitboxData != null && hitboxData.getTrailEnd() != null)
                ? hitboxData.getTrailEnd()
                : new Vector3f(0.0f, weaponLength * analysis.bladeEndRatio, 0.0f);

        WeaponTrailOverride trailOverride = (step != null && step.weaponVfx != null)
                ? step.weaponVfx
                : (move != null && move.weaponVfx != null ? move.weaponVfx
                        : TrailRenderingHelper.getActiveTrailOverride(player));
        Float trailThickness = hitboxData != null ? hitboxData.getTrailThickness() : null;
        HitType hitType = (step != null && step.hitType != null) ? step.hitType
                : (move != null && move.hitType != null ? move.hitType : HitType.SLASH);
        int weaponColor = analysis.color;

        String animToPlay = (move != null && move.animation != null) ? move.animation
                : (step != null ? step.moveId : null);
        ResourceLocation animRes = animToPlay != null ? ResourceLocation.parse(animToPlay) : null;

        PlayerAnimationController ghostCtrl = null;
        float startTick = 0.0f;
        float endTick = 20.0f;

        if (animRes != null && PlayerAnimResources.hasAnimation(animRes)) {
            Animation palAnim = PlayerAnimResources.getAnimation(animRes);
            if (palAnim != null) {
                ghostCtrl = new PlayerAnimationController(clientPlayer,
                        (controller, state, setter) -> PlayState.CONTINUE);
                boolean isMirrored = (ghostIdx % 2 != 0);
                if (isMirrored) {
                    ghostCtrl.addModifierLast(new MirrorModifier());
                }
                ghostCtrl.triggerAnimation(animRes);

                Float startSec = (move != null && move.attackWindowStart != null) ? move.attackWindowStart : null;
                Float endSec = (move != null && move.attackWindowEnd != null) ? move.attackWindowEnd : null;

                if (startSec == null || endSec == null) {
                    String animFileName = animRes.getPath().replace("player_animations/", "");
                    var timeline = AnimationTimelineCache.getTimeline(animFileName);
                    if (timeline != null) {
                        for (var entry : timeline.entrySet()) {
                            if (entry.getValue().contains("attack_window_start") && startSec == null) {
                                startSec = entry.getKey();
                            }
                            if (entry.getValue().contains("attack_window_end") && endSec == null) {
                                endSec = entry.getKey();
                            }
                        }
                    }
                }

                float palTotalSec = palAnim.length() / 20.0f;
                float finalStartSec = startSec != null ? startSec : 0.05f;
                float finalEndSec = endSec != null ? endSec : palTotalSec;

                startTick = Math.clamp(finalStartSec * 20.0f, 0.0f, palAnim.length());
                endTick = Math.clamp(finalEndSec * 20.0f, startTick + 1.0f, palAnim.length());
            }
        }

        int ghostEntityId = -(30000 + (NEXT_GHOST_ID.getAndIncrement() % 20000));

        ACTIVE_FLURRY_GHOSTS.add(new FlurryGhostInstance(
                player.getUUID(),
                ghostEntityId,
                now,
                durationMs,
                ghostPos,
                ghostYRot,
                ghostXRot,
                player.yHeadRot,
                clientPlayer.getSkin().texture(),
                isSlim,
                player.getMainHandItem().copy(),
                SynergyHelper.getEffectiveSecondaryWeapon(player).copy(),
                player.getItemBySlot(EquipmentSlot.HEAD).copy(),
                player.getItemBySlot(EquipmentSlot.CHEST).copy(),
                player.getItemBySlot(EquipmentSlot.LEGS).copy(),
                player.getItemBySlot(EquipmentSlot.FEET).copy(),
                player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA),
                player.isModelPartShown(PlayerModelPart.CAPE) && clientPlayer.getSkin().capeTexture() != null,
                clientPlayer.getSkin().capeTexture(),
                clientPlayer.getSkin().elytraTexture(),
                baseAlpha,
                isLeftHand,
                ghostIdx,
                intensity,
                attackWeapon,
                trailStart,
                trailEnd,
                trailOverride,
                trailThickness,
                hitType,
                weaponColor,
                ghostCtrl,
                startTick,
                endTick,
                boneRotOffset));

        // Play swing sound for this flurry slice
        List<SoundLayer> soundsToPlay = null;
        if (move != null && move.sounds != null && move.sounds.containsKey("swing")
                && !move.sounds.get("swing").isEmpty()) {
            soundsToPlay = move.sounds.get("swing");
        } else if (step != null && step.sounds != null && step.sounds.containsKey("swing")
                && !step.sounds.get("swing").isEmpty()) {
            soundsToPlay = step.sounds.get("swing");
        }
        if (soundsToPlay != null) {
            float basePitch = 1.0f + (player.getRandom().nextFloat() - 0.5f) * 0.25f;
            CombatSoundHelper.playSoundLayers(player, soundsToPlay, 0.8f, basePitch, false);
        }

        if (step != null) {
            ActionExecutor.executeEvent(player, null, step, "onAttackStart");
        }
    }

    /**
     * Regular client tick method to clean up expired trackers and afterimages.
     */
    public static void tick() {
        long now = System.currentTimeMillis();

        ACTIVE_TRACKERS.entrySet().removeIf(entry -> now >= entry.getValue().expirationTime);
        FLURRY_TRACKERS.entrySet().removeIf(entry -> entry.getValue().pendingSnapshots <= 0);
        SNAPSHOTS.removeIf(snapshot -> (now - snapshot.getSpawnTime()) >= snapshot.getLifetimeMs());
        ACTIVE_FLURRY_GHOSTS.removeIf(ghost -> {
            boolean expired = (now - ghost.spawnTime) >= ghost.durationMs;
            if (expired) {
                TrailSystem.sealCurrentTrails(ghost.ghostEntityId);
            }
            return expired;
        });
    }

    /**
     * Checks if the given player is currently being tracked for afterimage
     * generation.
     *
     * @param player the player to check
     * @return true if actively tracked
     */
    public static boolean isTracking(Player player) {
        if (player == null) {
            return false;
        }
        InvulnTracker tracker = ACTIVE_TRACKERS.get(player.getUUID());
        if (tracker == null || System.currentTimeMillis() >= tracker.expirationTime) {
            return false;
        }
        return !tracker.requireInvulnOrDodge || PlayerHelper.isInvulnerable(player) || PlayerHelper.isDodging(player);
    }

    /**
     * Spawns an animated flurry ghost instance for the player.
     */
    private static void spawnFlurryGhost(
            AbstractClientPlayer player,
            int ghostIdx,
            float intensity,
            long now,
            Vector3f fallbackBodyPos,
            Vector3f fallbackBodyRot,
            Vector3f fallbackBodyScale,
            Vector3f fallbackRightItemPos,
            Vector3f fallbackRightItemRot,
            Vector3f fallbackRightItemScale,
            Vector3f fallbackLeftItemPos,
            Vector3f fallbackLeftItemRot,
            Vector3f fallbackLeftItemScale) {
        boolean isSlim = player.getSkin().model() == PlayerSkin.Model.SLIM;

        // Zero positional displacement - phantom arm aligns directly with player
        Vec3 ghostPos = player.position();
        float ghostYRot = player.yBodyRot;
        float ghostXRot = player.getXRot();

        // Angular offset applied directly to the attacking arm bone to vary slash
        // planes without z-fighting
        Vector3f boneRotOffset;
        switch (ghostIdx % 3) {
            case 0 -> boneRotOffset = new Vector3f((float) Math.toRadians(-4.0), (float) Math.toRadians(3.0),
                    (float) Math.toRadians(8.0));
            case 1 -> boneRotOffset = new Vector3f((float) Math.toRadians(4.0), (float) Math.toRadians(-3.0),
                    (float) Math.toRadians(-8.0));
            default -> boneRotOffset = new Vector3f((float) Math.toRadians(2.0), (float) Math.toRadians(5.0),
                    (float) Math.toRadians(4.0));
        }

        float baseAlpha = 0.40f + (intensity * 0.25f);
        long durationMs = 130L;

        boolean isLeftHand = PlayerHelper.wasLastAttackLeftHanded(player);
        ItemStack weapon = SynergyHelper.getWeaponForHand(player, isLeftHand).copy();
        var analysis = WeaponAnalyzerCache.getAnalysis(weapon);
        float weaponLength = analysis.modelLength * analysis.modelScale;
        if (weaponLength <= 0.2f)
            weaponLength = 1.0f;

        ClientCombatState combatState = ComboManager.getState(player);
        MoveDefinition move = (combatState != null && combatState.currentMoveId != null)
                ? MoveDefinitionLoader.INSTANCE.getMove(combatState.currentMoveId)
                : null;

        WeaponHitboxData hitboxData = move != null ? move.visuals : null;
        Vector3f trailStart = (hitboxData != null && hitboxData.getTrailStart() != null)
                ? hitboxData.getTrailStart()
                : new Vector3f(0.0f, weaponLength * analysis.bladeStartRatio, 0.0f);
        Vector3f trailEnd = (hitboxData != null && hitboxData.getTrailEnd() != null)
                ? hitboxData.getTrailEnd()
                : new Vector3f(0.0f, weaponLength * analysis.bladeEndRatio, 0.0f);

        WeaponTrailOverride trailOverride = (move != null && move.weaponVfx != null)
                ? move.weaponVfx
                : TrailRenderingHelper.getActiveTrailOverride(player);
        Float trailThickness = hitboxData != null ? hitboxData.getTrailThickness() : null;
        HitType hitType = (move != null && move.hitType != null) ? move.hitType : HitType.SLASH;
        int weaponColor = analysis.color;

        // Resolve animation from attack controller or move definition
        ResourceLocation animRes = null;
        boolean isMirrored = false;
        var attackLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, PlayerAnimator.ATTACK_LAYER);
        if (attackLayer instanceof HnSPlayerAttackController attackCtrl && attackCtrl.currentAnim != null) {
            animRes = attackCtrl.currentAnim;
            if (attackCtrl.mirrorModifier != null && attackCtrl.mirrorModifier.enabled) {
                isMirrored = true;
            }
        }
        if (animRes == null && move != null && move.animation != null) {
            animRes = ResourceLocation.parse(move.animation);
        }

        PlayerAnimationController ghostCtrl = null;
        float startTick = 0.0f;
        float endTick = 20.0f;

        if (animRes != null && PlayerAnimResources.hasAnimation(animRes)) {
            Animation palAnim = PlayerAnimResources.getAnimation(animRes);
            if (palAnim != null) {
                ghostCtrl = new PlayerAnimationController(player, (controller, state, setter) -> PlayState.CONTINUE);
                if (isMirrored) {
                    ghostCtrl.addModifierLast(new MirrorModifier());
                }
                ghostCtrl.triggerAnimation(animRes);

                Float startSec = (move != null && move.attackWindowStart != null) ? move.attackWindowStart : null;
                Float endSec = (move != null && move.attackWindowEnd != null) ? move.attackWindowEnd : null;

                if (startSec == null || endSec == null) {
                    String animFileName = null;
                    if (animRes != null) {
                        animFileName = animRes.getPath().replace("player_animations/", "");
                    } else if (move != null && move.animation != null) {
                        animFileName = move.animation.replace("hackersandslashers:", "").replace("player_animations/",
                                "");
                    }

                    if (animFileName != null) {
                        var timeline = AnimationTimelineCache.getTimeline(animFileName);
                        if (timeline != null) {
                            for (var entry : timeline.entrySet()) {
                                if (entry.getValue().contains("attack_window_start") && startSec == null) {
                                    startSec = entry.getKey();
                                }
                                if (entry.getValue().contains("attack_window_end") && endSec == null) {
                                    endSec = entry.getKey();
                                }
                            }
                        }
                    }
                }

                float palTotalSec = palAnim.length() / 20.0f;
                float finalStartSec = startSec != null ? startSec : 0.05f;
                float finalEndSec = endSec != null ? endSec : palTotalSec;

                startTick = Math.clamp(finalStartSec * 20.0f, 0.0f, palAnim.length());
                endTick = Math.clamp(finalEndSec * 20.0f, startTick + 1.0f, palAnim.length());
            }
        }

        int ghostEntityId = -(30000 + (NEXT_GHOST_ID.getAndIncrement() % 20000));

        ACTIVE_FLURRY_GHOSTS.add(new FlurryGhostInstance(
                player.getUUID(),
                ghostEntityId,
                now,
                durationMs,
                ghostPos,
                ghostYRot,
                ghostXRot,
                player.yHeadRot,
                player.getSkin().texture(),
                isSlim,
                player.getMainHandItem().copy(),
                SynergyHelper.getEffectiveSecondaryWeapon(player).copy(),
                player.getItemBySlot(EquipmentSlot.HEAD).copy(),
                player.getItemBySlot(EquipmentSlot.CHEST).copy(),
                player.getItemBySlot(EquipmentSlot.LEGS).copy(),
                player.getItemBySlot(EquipmentSlot.FEET).copy(),
                player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA),
                player.isModelPartShown(PlayerModelPart.CAPE) && player.getSkin().capeTexture() != null,
                player.getSkin().capeTexture(),
                player.getSkin().elytraTexture(),
                baseAlpha,
                isLeftHand,
                ghostIdx,
                intensity,
                weapon,
                trailStart,
                trailEnd,
                trailOverride,
                trailThickness,
                hitType,
                weaponColor,
                ghostCtrl,
                startTick,
                endTick,
                boneRotOffset));
    }

    /**
     * Intercepted from player rendering when the animated pose is freshest.
     *
     * @param player         the client player being rendered
     * @param playerRenderer the renderer providing the current animated model
     */
    public static void onPlayerRendered(AbstractClientPlayer player, PlayerRenderer playerRenderer) {
        if (player == null || playerRenderer == null) {
            return;
        }

        long now = System.currentTimeMillis();

        // 1. Sample Player Animation Library (PAL) transforms directly from
        // PlayerAnimManager
        Vector3f bodyPos = null;
        Vector3f bodyRot = null;
        Vector3f bodyScale = null;

        Vector3f rightItemPos = null;
        Vector3f rightItemRot = null;
        Vector3f rightItemScale = null;

        Vector3f leftItemPos = null;
        Vector3f leftItemRot = null;
        Vector3f leftItemScale = null;

        if (player instanceof IAnimatedPlayer animPlayer && animPlayer.playerAnimLib$getAnimManager() != null) {
            PlayerAnimManager anim = animPlayer.playerAnimLib$getAnimManager();
            if (anim.isActive()) {
                PlayerAnimBone body = new PlayerAnimBone("body");
                body.setToInitialPose();
                anim.get3DTransform(body);
                bodyPos = new Vector3f(body.getPosX(), body.getPosY(), body.getPosZ());
                bodyRot = new Vector3f(body.getRotX(), body.getRotY(), body.getRotZ());
                bodyScale = new Vector3f(body.getScaleX(), body.getScaleY(), body.getScaleZ());

                PlayerAnimBone rItem = new PlayerAnimBone("right_item");
                rItem.setToInitialPose();
                anim.get3DTransform(rItem);
                rightItemPos = new Vector3f(rItem.getPosX(), rItem.getPosY(), rItem.getPosZ());
                rightItemRot = new Vector3f(rItem.getRotX(), rItem.getRotY(), rItem.getRotZ());
                rightItemScale = new Vector3f(rItem.getScaleX(), rItem.getScaleY(), rItem.getScaleZ());

                PlayerAnimBone lItem = new PlayerAnimBone("left_item");
                lItem.setToInitialPose();
                anim.get3DTransform(lItem);
                leftItemPos = new Vector3f(lItem.getPosX(), lItem.getPosY(), lItem.getPosZ());
                leftItemRot = new Vector3f(lItem.getRotX(), lItem.getRotY(), lItem.getRotZ());
                leftItemScale = new Vector3f(lItem.getScaleX(), lItem.getScaleY(), lItem.getScaleZ());
            }
        }

        // 3. Process Dodge / Scripted Afterimages
        InvulnTracker tracker = ACTIVE_TRACKERS.get(player.getUUID());
        if (tracker == null) {
            return;
        }

        if (tracker.requireInvulnOrDodge && !PlayerHelper.isInvulnerable(player) && !PlayerHelper.isDodging(player)) {
            ACTIVE_TRACKERS.remove(player.getUUID());
            return;
        }

        if (now >= tracker.expirationTime) {
            ACTIVE_TRACKERS.remove(player.getUUID());
            return;
        }

        Vec3 currentPos = player.position();
        long elapsedSinceLast = now - tracker.lastSnapshotTime;

        boolean timeThresholdPassed = elapsedSinceLast >= tracker.intervalMs;
        boolean distanceThresholdPassed = tracker.lastSnapshotPos == null
                || currentPos.distanceToSqr(tracker.lastSnapshotPos) >= tracker.minDistSqr;

        if (timeThresholdPassed && distanceThresholdPassed) {
            tracker.lastSnapshotTime = now;
            tracker.lastSnapshotPos = currentPos;

            boolean isSlim = player.getSkin().model() == PlayerSkin.Model.SLIM;
            PlayerModel<AbstractClientPlayer> liveModel = playerRenderer.getModel();

            AfterimageSnapshot snapshot = new AfterimageSnapshot(
                    currentPos,
                    player.yBodyRot,
                    player.getXRot(),
                    player.yHeadRot,
                    player.getSkin().texture(),
                    isSlim,
                    now,
                    tracker.lifetimeMs,
                    liveModel,
                    tracker.color,
                    player.getItemBySlot(EquipmentSlot.HEAD).copy(),
                    player.getItemBySlot(EquipmentSlot.CHEST).copy(),
                    player.getItemBySlot(EquipmentSlot.LEGS).copy(),
                    player.getItemBySlot(EquipmentSlot.FEET).copy(),
                    player.getMainHandItem().copy(),
                    SynergyHelper.getEffectiveSecondaryWeapon(player).copy(),
                    player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA),
                    player.isModelPartShown(PlayerModelPart.CAPE) && player.getSkin().capeTexture() != null,
                    player.getSkin().capeTexture(),
                    player.getSkin().elytraTexture(),
                    tracker.type,
                    tracker.alpha,
                    bodyPos,
                    bodyRot,
                    bodyScale,
                    rightItemPos,
                    rightItemRot,
                    rightItemScale,
                    leftItemPos,
                    leftItemRot,
                    leftItemScale);

            SNAPSHOTS.add(snapshot);
        }
    }

    /**
     * Renders all active afterimages in world space.
     *
     * @param poseStack   the rendering pose stack
     * @param camera      the camera containing current viewer position
     * @param partialTick delta time partial tick
     */
    public static void render(PoseStack poseStack, Camera camera, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        long now = System.currentTimeMillis();

        if (SNAPSHOTS.isEmpty() && ACTIVE_FLURRY_GHOSTS.isEmpty()) {
            return;
        }

        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        Vec3 camPos = camera.getPosition();

        if (defaultModel == null || slimModel == null) {
            EntityModelSet modelSet = mc.getEntityModels();
            defaultModel = new PlayerModel<>(modelSet.bakeLayer(ModelLayers.PLAYER), false);
            slimModel = new PlayerModel<>(modelSet.bakeLayer(ModelLayers.PLAYER_SLIM), true);
            innerArmorModel = new HumanoidModel<>(modelSet.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
            outerArmorModel = new HumanoidModel<>(modelSet.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
            elytraModel = new ElytraModel<>(modelSet.bakeLayer(ModelLayers.ELYTRA));
        }

        boolean shadersActive = DistortionFrameBufferHelper.isExternalShaderPackActive();

        // 1. Render Dodge / Invulnerability Static Snapshots
        Iterator<AfterimageSnapshot> it = SNAPSHOTS.iterator();
        while (it.hasNext()) {
            AfterimageSnapshot snapshot = it.next();
            long elapsed = now - snapshot.getSpawnTime();
            if (elapsed >= snapshot.getLifetimeMs()) {
                continue;
            }

            float remaining = 1.0f - ((float) elapsed / snapshot.getLifetimeMs());
            boolean isFlurry = snapshot.getType() == AfterimageType.FLURRY;
            float dodgeBaseAlpha = 0.125f;
            float alpha = isFlurry
                    ? (snapshot.getBaseAlpha() * remaining)
                    : (dodgeBaseAlpha * snapshot.getBaseAlpha() * remaining);

            int alphaInt = (int) (alpha * 255.0f);
            if (alphaInt <= 0) {
                continue;
            }

            int rgb = snapshot.getColor() & 0x00FFFFFF;
            int packedColor = (alphaInt << 24) | rgb;

            PlayerModel<AbstractClientPlayer> targetModel = snapshot.isSlim() ? slimModel : defaultModel;
            applyPosesToModel(targetModel, snapshot);

            poseStack.pushPose();

            double renderX = snapshot.getPosition().x - camPos.x;
            double renderY = snapshot.getPosition().y - camPos.y;
            double renderZ = snapshot.getPosition().z - camPos.z;
            poseStack.translate(renderX, renderY, renderZ);

            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - snapshot.getYRot()));

            if (snapshot.getBodyAnimScale() != null) {
                Vector3f s = snapshot.getBodyAnimScale();
                poseStack.scale(s.x, s.y, s.z);
            }
            if (snapshot.getBodyAnimPos() != null) {
                Vector3f p = snapshot.getBodyAnimPos();
                poseStack.translate(-p.x / 16.0F, p.y / 16.0F + 0.75F, p.z / 16.0F);
            }
            if (snapshot.getBodyAnimRot() != null) {
                Vector3f r = snapshot.getBodyAnimRot();
                RenderUtil.rotateZYX(poseStack.last(), r.z, -r.y, -r.x);
            }
            poseStack.translate(0.0F, -0.75F, 0.0F);

            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0D, -1.501D, 0.0D);

            // Base body
            VertexConsumer bodyConsumer = getConsumer(bufferSource, snapshot.getSkinTexture(), 1.0f, shadersActive,
                    snapshot.getType());
            targetModel.renderToBuffer(poseStack, bodyConsumer, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY,
                    packedColor);

            // Armor
            renderArmor(poseStack, bufferSource, snapshot, targetModel, packedColor, shadersActive);

            // Elytra or Cape
            if (snapshot.isWearingElytra() && elytraModel != null) {
                ResourceLocation elytraTex = snapshot.getElytraTexture() != null
                        ? snapshot.getElytraTexture()
                        : ResourceLocation.withDefaultNamespace("textures/entity/elytra.png");
                VertexConsumer elytraConsumer = getConsumer(bufferSource, elytraTex, 1.0f, shadersActive,
                        snapshot.getType());
                poseStack.pushPose();
                targetModel.body.translateAndRotate(poseStack);
                poseStack.translate(0.0D, 0.0D, 0.125D);
                elytraModel.renderToBuffer(poseStack, elytraConsumer, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY,
                        packedColor);
                poseStack.popPose();
            } else if (snapshot.hasCape() && snapshot.getCapeTexture() != null) {
                VertexConsumer capeConsumer = getConsumer(bufferSource, snapshot.getCapeTexture(), 1.0f, shadersActive,
                        snapshot.getType());
                poseStack.pushPose();
                targetModel.body.translateAndRotate(poseStack);
                poseStack.translate(0.0D, 0.0D, 0.125D);
                poseStack.mulPose(Axis.XP.rotationDegrees(6.0F));
                renderCape(poseStack, capeConsumer, packedColor);
                poseStack.popPose();
            }

            // Held items
            MultiBufferSource weaponBufferSource = rt -> {
                VertexConsumer targetConsumer = getConsumer(bufferSource, InventoryMenu.BLOCK_ATLAS, 1.0f,
                        shadersActive, snapshot.getType());
                if (isFlurry) {
                    return new TranslucentAlphaVertexConsumer(targetConsumer, alpha);
                }
                return new SilhouetteVertexConsumer(targetConsumer, packedColor);
            };

            if (!snapshot.getMainHandItem().isEmpty()) {
                renderGhostHandItem(poseStack, weaponBufferSource, snapshot.getMainHandItem(), targetModel.rightArm,
                        snapshot.getRightItemPos(), snapshot.getRightItemRot(), snapshot.getRightItemScale(), false,
                        mc);
            }
            if (!snapshot.getOffHandItem().isEmpty()) {
                renderGhostHandItem(poseStack, weaponBufferSource, snapshot.getOffHandItem(), targetModel.leftArm,
                        snapshot.getLeftItemPos(), snapshot.getLeftItemRot(), snapshot.getLeftItemScale(), true, mc);
            }

            poseStack.popPose();
        }

        // 2. Render and Advance Active Animated Flurry Ghosts
        for (FlurryGhostInstance ghost : ACTIVE_FLURRY_GHOSTS) {
            long elapsed = now - ghost.spawnTime;
            if (elapsed >= ghost.durationMs) {
                TrailSystem.sealCurrentTrails(ghost.ghostEntityId);
                ACTIVE_FLURRY_GHOSTS.remove(ghost);
                continue;
            }

            float progress = Math.clamp((float) elapsed / (float) ghost.durationMs, 0.0f, 1.0f);
            float remaining = 1.0f - progress;
            float alpha = ghost.baseAlpha * (0.6f + (remaining * 0.4f));

            int alphaInt = (int) (alpha * 255.0f);
            if (alphaInt <= 0) {
                continue;
            }

            int packedColor = (alphaInt << 24) | 0x00FFFFFF;
            PlayerModel<AbstractClientPlayer> targetModel = ghost.isSlim ? slimModel : defaultModel;

            // Render ONLY the striking arm used in the attack (Phantom Arm style)
            targetModel.setAllVisible(false);
            targetModel.young = false;
            targetModel.rightArm.resetPose();
            targetModel.leftArm.resetPose();
            if (ghost.isLeftHand) {
                targetModel.leftArm.visible = true;
            } else {
                targetModel.rightArm.visible = true;
            }

            Vector3f bodyPos = null;
            Vector3f bodyRot = null;
            Vector3f bodyScale = null;

            Vector3f rightItemPos = null;
            Vector3f rightItemRot = null;
            Vector3f rightItemScale = null;

            Vector3f leftItemPos = null;
            Vector3f leftItemRot = null;
            Vector3f leftItemScale = null;

            if (ghost.animController != null) {
                float currentTick = Mth.lerp(progress, ghost.startTick, ghost.endTick);
                ghost.animController.process(new AnimationData(0.0f, currentTick));

                PlayerAnimBone bBone = ghost.animController.getBone("body");
                PlayerAnimBone bTrans = bBone != null ? ghost.animController.get3DTransform(bBone) : null;
                if (bTrans != null) {
                    bodyPos = new Vector3f(bTrans.getPosX(), bTrans.getPosY(), bTrans.getPosZ());
                    bodyRot = new Vector3f(bTrans.getRotX(), bTrans.getRotY(), bTrans.getRotZ());
                    bodyScale = new Vector3f(bTrans.getScaleX(), bTrans.getScaleY(), bTrans.getScaleZ());
                }

                if (!ghost.isLeftHand) {
                    PlayerAnimBone raBone = ghost.animController.getBone("right_arm");
                    PlayerAnimBone raTrans = raBone != null ? ghost.animController.get3DTransform(raBone) : null;
                    if (raTrans != null) {
                        RenderUtil.translatePartToBone(targetModel.rightArm, raTrans,
                                targetModel.rightArm.getInitialPose());
                        if (ghost.boneRotOffset != null) {
                            targetModel.rightArm.xRot += ghost.boneRotOffset.x;
                            targetModel.rightArm.yRot += ghost.boneRotOffset.y;
                            targetModel.rightArm.zRot += ghost.boneRotOffset.z;
                        }
                    }

                    PlayerAnimBone riBone = ghost.animController.getBone("right_item");
                    PlayerAnimBone riTrans = riBone != null ? ghost.animController.get3DTransform(riBone) : null;
                    if (riTrans != null) {
                        rightItemPos = new Vector3f(riTrans.getPosX(), riTrans.getPosY(), riTrans.getPosZ());
                        rightItemRot = new Vector3f(riTrans.getRotX(), riTrans.getRotY(), riTrans.getRotZ());
                        rightItemScale = new Vector3f(riTrans.getScaleX(), riTrans.getScaleY(), riTrans.getScaleZ());
                    }
                } else {
                    PlayerAnimBone laBone = ghost.animController.getBone("left_arm");
                    PlayerAnimBone laTrans = laBone != null ? ghost.animController.get3DTransform(laBone) : null;
                    if (laTrans != null) {
                        RenderUtil.translatePartToBone(targetModel.leftArm, laTrans,
                                targetModel.leftArm.getInitialPose());
                        if (ghost.boneRotOffset != null) {
                            targetModel.leftArm.xRot += ghost.boneRotOffset.x;
                            targetModel.leftArm.yRot += ghost.boneRotOffset.y;
                            targetModel.leftArm.zRot += ghost.boneRotOffset.z;
                        }
                    }

                    PlayerAnimBone liBone = ghost.animController.getBone("left_item");
                    PlayerAnimBone liTrans = liBone != null ? ghost.animController.get3DTransform(liBone) : null;
                    if (liTrans != null) {
                        leftItemPos = new Vector3f(liTrans.getPosX(), liTrans.getPosY(), liTrans.getPosZ());
                        leftItemRot = new Vector3f(liTrans.getRotX(), liTrans.getRotY(), liTrans.getRotZ());
                        leftItemScale = new Vector3f(liTrans.getScaleX(), liTrans.getScaleY(), liTrans.getScaleZ());
                    }
                }
            }

            poseStack.pushPose();
            double renderX = ghost.ghostPos.x - camPos.x;
            double renderY = ghost.ghostPos.y - camPos.y;
            double renderZ = ghost.ghostPos.z - camPos.z;
            poseStack.translate(renderX, renderY, renderZ);

            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - ghost.ghostYRot));

            if (bodyScale != null) {
                poseStack.scale(bodyScale.x, bodyScale.y, bodyScale.z);
            }
            if (bodyPos != null) {
                poseStack.translate(-bodyPos.x / 16.0F, bodyPos.y / 16.0F + 0.75F, bodyPos.z / 16.0F);
            }
            if (bodyRot != null) {
                RenderUtil.rotateZYX(poseStack.last(), bodyRot.z, -bodyRot.y, -bodyRot.x);
            }
            poseStack.translate(0.0F, -0.75F, 0.0F);

            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0D, -1.501D, 0.0D);

            // 1. Ghost striking arm skin
            VertexConsumer bodyConsumer = getConsumer(bufferSource, ghost.skinTexture, 1.0f, shadersActive,
                    AfterimageType.FLURRY);
            targetModel.renderToBuffer(poseStack, bodyConsumer, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY,
                    packedColor);

            // 2. Ghost striking arm armor sleeve
            renderGhostArmor(poseStack, bufferSource, ghost, targetModel, packedColor, shadersActive);

            // 3. Held weapon rendering & matrix extraction
            MultiBufferSource weaponBufferSource = rt -> {
                VertexConsumer targetConsumer = getConsumer(bufferSource, InventoryMenu.BLOCK_ATLAS, 1.0f,
                        shadersActive, AfterimageType.FLURRY);
                return new TranslucentAlphaVertexConsumer(targetConsumer, alpha);
            };

            Matrix4f activeWeaponMatrix = null;
            if (!ghost.isLeftHand && !ghost.mainHandItem.isEmpty()) {
                activeWeaponMatrix = renderGhostHandItem(poseStack, weaponBufferSource, ghost.mainHandItem,
                        targetModel.rightArm, rightItemPos, rightItemRot, rightItemScale, false, mc);
            } else if (ghost.isLeftHand && !ghost.offhandItem.isEmpty()) {
                activeWeaponMatrix = renderGhostHandItem(poseStack, weaponBufferSource, ghost.offhandItem,
                        targetModel.leftArm, leftItemPos, leftItemRot, leftItemScale, true, mc);
            }

            poseStack.popPose();

            // 4. Matrix-Driven Trail Recording & Swept Capsule Collision
            if (activeWeaponMatrix != null && !ghost.weapon.isEmpty()) {
                Vector4f startRel = new Vector4f(ghost.trailStart, 1.0f).mul(activeWeaponMatrix);
                Vector4f endRel = new Vector4f(ghost.trailEnd, 1.0f).mul(activeWeaponMatrix);

                Vector3f worldTrailStart = new Vector3f(startRel.x + (float) camPos.x, startRel.y + (float) camPos.y,
                        startRel.z + (float) camPos.z);
                Vector3f worldTrailEnd = new Vector3f(endRel.x + (float) camPos.x, endRel.y + (float) camPos.y,
                        endRel.z + (float) camPos.z);

                TrailSystem.recordPoint(
                        ghost.ghostEntityId,
                        worldTrailStart,
                        worldTrailEnd,
                        ghost.weaponColor,
                        false,
                        ghost.isLeftHand,
                        250L,
                        ghost.trailOverride,
                        ghost.trailThickness,
                        ghost.hitType,
                        new Vector3f((float) ghost.ghostPos.x, (float) ghost.ghostPos.y, (float) ghost.ghostPos.z),
                        ghost.ghostYRot,
                        mc.player != null ? mc.player.getEyeHeight() : 1.6f);

                if (ghost.lastBase != null && ghost.lastTip != null && mc.player != null) {
                    BladeTracker.checkFlurryBladeCollision(
                            mc.player,
                            ghost.ghostPos,
                            ghost.lastBase,
                            ghost.lastTip,
                            worldTrailStart,
                            worldTrailEnd,
                            ghost.weapon,
                            ghost.isLeftHand,
                            ghost.hitVictimIds,
                            ghost.intensity);
                }

                ghost.lastBase = worldTrailStart;
                ghost.lastTip = worldTrailEnd;
            }
        }

        bufferSource.endBatch();
    }

    private static Matrix4f renderGhostHandItem(
            PoseStack poseStack,
            MultiBufferSource weaponBufferSource,
            ItemStack itemStack,
            ModelPart armPart,
            Vector3f itemPos,
            Vector3f itemRot,
            Vector3f itemScale,
            boolean isLeftHand,
            Minecraft mc) {
        poseStack.pushPose();
        poseStack.translate(armPart.x / 16.0F, armPart.y / 16.0F, armPart.z / 16.0F);
        if (armPart.xRot != 0.0F || armPart.yRot != 0.0F || armPart.zRot != 0.0F) {
            RenderUtil.rotateZYX(poseStack.last(), armPart.zRot, armPart.yRot, armPart.xRot);
        }
        poseStack.translate(0, (armPart.yScale - 1) * 0.609375F, (armPart.zScale - 1) * 0.0625F);

        if (itemPos != null) {
            poseStack.translate(itemPos.x / 16.0F, -itemPos.y / 16.0F, itemPos.z / 16.0F);
        }

        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.translate(isLeftHand ? -1.0F / 16.0F : 1.0F / 16.0F, 0.125F, -0.625F);

        if (itemRot != null) {
            if (itemRot.y != 0)
                poseStack.mulPose(Axis.ZP.rotation(-itemRot.y));
            if (itemRot.z != 0)
                poseStack.mulPose(Axis.YP.rotation(-itemRot.z));
            if (itemRot.x != 0)
                poseStack.mulPose(Axis.XP.rotation(-itemRot.x));
        }
        if (itemScale != null) {
            poseStack.scale(itemScale.x, itemScale.y, itemScale.z);
        }

        WeaponRenderTransformHelper.applyTransforms(null, itemStack, isLeftHand, poseStack, false);

        Matrix4f resultMatrix = new Matrix4f(poseStack.last().pose());

        ItemDisplayContext displayContext = isLeftHand
                ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;

        mc.getItemRenderer().renderStatic(
                null,
                itemStack,
                displayContext,
                isLeftHand,
                poseStack,
                weaponBufferSource,
                mc.level,
                FULL_BRIGHT_LIGHT,
                OverlayTexture.NO_OVERLAY,
                0);

        poseStack.popPose();
        return resultMatrix;
    }

    private static VertexConsumer getConsumer(MultiBufferSource.BufferSource bufferSource, ResourceLocation texture,
            float opacity, boolean shadersActive, AfterimageType type) {
        if (type == AfterimageType.FLURRY) {
            return bufferSource.getBuffer(ModRenderTypes.getGhostTranslucent(texture));
        }
        if (shadersActive) {
            return DistortionDirectMeshHelper.createAfterimageRecordingConsumer(texture, opacity);
        }
        return bufferSource.getBuffer(ModRenderTypes.getAfterimageGlow(texture));
    }

    private static void renderGhostArmor(
            PoseStack poseStack,
            MultiBufferSource.BufferSource bufferSource,
            FlurryGhostInstance ghost,
            PlayerModel<AbstractClientPlayer> targetModel,
            int packedColor,
            boolean shadersActive) {
        if (outerArmorModel == null)
            return;
        AfterimageType type = AfterimageType.FLURRY;

        // In Phantom Arm mode (Option 1), only render the sleeve of the attacking arm
        if (!ghost.chestItem.isEmpty() && !ghost.isElytra) {
            ResourceLocation tex = ArmorTextureHelper.getArmorTexture(ghost.chestItem, false);
            if (tex == null)
                tex = ghost.skinTexture;
            VertexConsumer c = getConsumer(bufferSource, tex, 1.0f, shadersActive, type);
            targetModel.copyPropertiesTo(outerArmorModel);
            outerArmorModel.setAllVisible(false);
            if (ghost.isLeftHand) {
                outerArmorModel.leftArm.visible = true;
            } else {
                outerArmorModel.rightArm.visible = true;
            }
            outerArmorModel.renderToBuffer(poseStack, c, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY, packedColor);
        }
    }

    private static void renderArmor(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource,
            AfterimageSnapshot snapshot, PlayerModel<AbstractClientPlayer> targetModel, int packedColor,
            boolean shadersActive) {
        if (innerArmorModel == null || outerArmorModel == null)
            return;
        AfterimageType type = snapshot.getType();

        // Helmet (Layer 1)
        if (!snapshot.getHeadItem().isEmpty()) {
            ResourceLocation tex = ArmorTextureHelper.getArmorTexture(snapshot.getHeadItem(), false);
            if (tex == null)
                tex = snapshot.getSkinTexture();
            VertexConsumer c = getConsumer(bufferSource, tex, 1.0f, shadersActive, type);
            targetModel.copyPropertiesTo(outerArmorModel);
            outerArmorModel.setAllVisible(false);
            outerArmorModel.head.visible = true;
            outerArmorModel.hat.visible = true;
            outerArmorModel.renderToBuffer(poseStack, c, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY, packedColor);
        }

        // Chestplate (Layer 1)
        if (!snapshot.getChestItem().isEmpty() && !snapshot.isWearingElytra()) {
            ResourceLocation tex = ArmorTextureHelper.getArmorTexture(snapshot.getChestItem(), false);
            if (tex == null)
                tex = snapshot.getSkinTexture();
            VertexConsumer c = getConsumer(bufferSource, tex, 1.0f, shadersActive, type);
            targetModel.copyPropertiesTo(outerArmorModel);
            outerArmorModel.setAllVisible(false);
            outerArmorModel.body.visible = true;
            outerArmorModel.rightArm.visible = true;
            outerArmorModel.leftArm.visible = true;
            outerArmorModel.renderToBuffer(poseStack, c, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY, packedColor);
        }

        // Boots (Layer 1)
        if (!snapshot.getFeetItem().isEmpty()) {
            ResourceLocation tex = ArmorTextureHelper.getArmorTexture(snapshot.getFeetItem(), false);
            if (tex == null)
                tex = snapshot.getSkinTexture();
            VertexConsumer c = getConsumer(bufferSource, tex, 1.0f, shadersActive, type);
            targetModel.copyPropertiesTo(outerArmorModel);
            outerArmorModel.setAllVisible(false);
            outerArmorModel.rightLeg.visible = true;
            outerArmorModel.leftLeg.visible = true;
            outerArmorModel.renderToBuffer(poseStack, c, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY, packedColor);
        }

        // Leggings (Layer 2)
        if (!snapshot.getLegsItem().isEmpty()) {
            ResourceLocation tex = ArmorTextureHelper.getArmorTexture(snapshot.getLegsItem(), true);
            if (tex == null)
                tex = snapshot.getSkinTexture();
            VertexConsumer c = getConsumer(bufferSource, tex, 1.0f, shadersActive, type);
            targetModel.copyPropertiesTo(innerArmorModel);
            innerArmorModel.setAllVisible(false);
            innerArmorModel.body.visible = true;
            innerArmorModel.rightLeg.visible = true;
            innerArmorModel.leftLeg.visible = true;
            innerArmorModel.renderToBuffer(poseStack, c, FULL_BRIGHT_LIGHT, OverlayTexture.NO_OVERLAY, packedColor);
        }
    }

    private static void renderCape(PoseStack poseStack, VertexConsumer vertexConsumer, int packedColor) {
        float x0 = -5.0F / 16.0F;
        float x1 = 5.0F / 16.0F;
        float y0 = 0.0F;
        float y1 = 16.0F / 16.0F;
        float z0 = 0.0F;
        Matrix4f mat = poseStack.last().pose();

        vertexConsumer.addVertex(mat, x0, y0, z0).setColor(packedColor).setUv(0, 0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, 1);
        vertexConsumer.addVertex(mat, x1, y0, z0).setColor(packedColor).setUv(1, 0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, 1);
        vertexConsumer.addVertex(mat, x1, y1, z0).setColor(packedColor).setUv(1, 1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, 1);
        vertexConsumer.addVertex(mat, x0, y1, z0).setColor(packedColor).setUv(0, 1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, 1);

        vertexConsumer.addVertex(mat, x1, y0, z0).setColor(packedColor).setUv(1, 0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, -1);
        vertexConsumer.addVertex(mat, x0, y0, z0).setColor(packedColor).setUv(0, 0)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, -1);
        vertexConsumer.addVertex(mat, x0, y1, z0).setColor(packedColor).setUv(0, 1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, -1);
        vertexConsumer.addVertex(mat, x1, y1, z0).setColor(packedColor).setUv(1, 1)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT_LIGHT).setNormal(0, 0, -1);
    }

    private static void applyPosesToModel(PlayerModel<AbstractClientPlayer> model, AfterimageSnapshot snapshot) {
        model.setAllVisible(true);
        model.young = false;

        // Hide outer skin layers to prevent duplicate shell/film translucency artifacts
        model.hat.visible = false;
        model.jacket.visible = false;
        model.leftSleeve.visible = false;
        model.rightSleeve.visible = false;
        model.leftPants.visible = false;
        model.rightPants.visible = false;

        model.head.loadPose(snapshot.getHeadPose());
        model.body.loadPose(snapshot.getBodyPose());
        model.rightArm.loadPose(snapshot.getRightArmPose());
        model.leftArm.loadPose(snapshot.getLeftArmPose());
        model.rightLeg.loadPose(snapshot.getRightLegPose());
        model.leftLeg.loadPose(snapshot.getLeftLegPose());
    }

    /**
     * Stops tracking invulnerability afterimages for the given player.
     *
     * @param player the player to stop tracking
     */
    public static void stopTracking(Player player) {
        if (player != null) {
            ACTIVE_TRACKERS.remove(player.getUUID());
            FLURRY_TRACKERS.remove(player.getUUID());
            ACTIVE_FLURRY_GHOSTS.removeIf(ghost -> {
                if (ghost.playerId.equals(player.getUUID())) {
                    TrailSystem.sealCurrentTrails(ghost.ghostEntityId);
                    return true;
                }
                return false;
            });
        }
    }

    /**
     * Clears all cached models and active afterimages on resource reload.
     */
    public static void reset() {
        SNAPSHOTS.clear();
        for (FlurryGhostInstance ghost : ACTIVE_FLURRY_GHOSTS) {
            TrailSystem.sealCurrentTrails(ghost.ghostEntityId);
        }
        ACTIVE_FLURRY_GHOSTS.clear();
        ACTIVE_TRACKERS.clear();
        FLURRY_TRACKERS.clear();
        defaultModel = null;
        slimModel = null;
        innerArmorModel = null;
        outerArmorModel = null;
        elytraModel = null;
    }
}
