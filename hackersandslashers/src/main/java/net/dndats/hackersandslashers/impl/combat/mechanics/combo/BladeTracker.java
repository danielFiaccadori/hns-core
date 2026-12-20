package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.Gson;
import net.dndats.hackersandslashers.client.utils.ClientMovementHelper;
import net.dndats.hackersandslashers.client.utils.ClientUtils;
import net.dndats.hackersandslashers.client.utils.TrailRenderingHelper;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketBroadcastAttackTrail;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketCutCobweb;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketPerformAttack;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerSweepAttack;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerTrailImpact;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.script_classes.SoundLayer;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponTrailOverride;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.CollisionCapsuleMathHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

public class BladeTracker {

    private static final Gson GSON = new Gson();

    public static final Vector3f currentMainHandWeaponTipPosition = new Vector3f(0, 0, 0);
    public static final Vector3f currentOffhandWeaponTipPosition = new Vector3f(0, 0, 0);
    public static final Vector3f currentMainHandWeaponBasePosition = new Vector3f(0, 0, 0);
    public static final Vector3f currentMainHandWeaponActualTipPosition = new Vector3f(0, 0, 0);
    public static final Vector3f currentOffhandWeaponBasePosition = new Vector3f(0, 0, 0);
    public static final Vector3f currentOffhandWeaponActualTipPosition = new Vector3f(0, 0, 0);

    /**
     * Calculates the contact position for parry effects on the player's weapon.
     * If an attack trail/hitbox is active, returns the center of the trail on the weapon model.
     * If no trail is active, returns the position 25% below the weapon tip towards the base.
     *
     * @param isLeftHand Whether the offhand weapon was used.
     * @return The 3D world position for the parry particle, or null if untracked.
     */
    public static Vector3f getParryContactPosition(boolean isLeftHand) {
        Vector3f base = isLeftHand ? currentOffhandWeaponBasePosition : currentMainHandWeaponBasePosition;
        Vector3f tip = isLeftHand ? currentOffhandWeaponActualTipPosition : currentMainHandWeaponActualTipPosition;

        if (base.lengthSquared() > 0.001f && tip.lengthSquared() > 0.001f) {
            if (isHitboxActive) {
                return new Vector3f(base).lerp(tip, 0.5f);
            } else {
                return new Vector3f(base).lerp(tip, 0.5f);
            }
        }

        Vector3f center = isLeftHand ? currentOffhandWeaponTipPosition : currentMainHandWeaponTipPosition;
        if (center.lengthSquared() > 0.001f) {
            return new Vector3f(center);
        }

        return null;
    }

    private static Vector3f lastBaseMain = null;
    private static Vector3f lastTipMain = null;
    private static Vector3f currentBaseMain = null;
    private static Vector3f currentTipMain = null;

    private static Vector3f lastBaseOff = null;
    private static Vector3f lastTipOff = null;
    private static Vector3f currentBaseOff = null;
    private static Vector3f currentTipOff = null;

    public static boolean isHitboxActive = false;
    public static boolean isDetached = false;
    public static Vector3f lastMainHandDetachedCenter = null;
    public static Vector3f lastOffhandDetachedCenter = null;
    private static double startY;
    private static boolean hasHitGround = false;
    private static final Set<BlockPos> soundedBlocks = new HashSet<>();
    private static final Set<BlockPos> cutCobwebs = new HashSet<>();
    private static int cobwebSlowdownTicks = 0;

    private static boolean isCurrentAttackPower = false;
    private static float currentPowerAttackMultiplier = 1.0f;

    private static boolean hasTriggeredSweep = false;
    private static boolean hasSpawnedThrustTrail = false;

    private static HitType currentShape = HitType.SLASH;
    private static SwingDirection currentDirection = SwingDirection.ANY;
    private static SwingDirection lockedDirection = SwingDirection.ANY;

    private static double currentRangeMultiplier = 1.0;

    public static void cacheAttackVisuals(boolean isBothHands, WeaponTrailOverride trailParticle) {
        TrailRenderingHelper.cacheAttackVisuals(isBothHands, trailParticle);
    }

    public static boolean isCachedBothHands() {
        return TrailRenderingHelper.isCachedBothHands();
    }

    public static WeaponTrailOverride getCachedTrailParticle() {
        return TrailRenderingHelper.getCachedTrailParticle();
    }

    private static final Set<Integer> hitEntitiesMain = new HashSet<>();
    private static final Set<Integer> hitEntitiesOff = new HashSet<>();

    private record BladeHitContact(
            Entity entity,
            Vec3 hitPos,
            Vector3f lastTip,
            Vector3f currentBase,
            Vector3f currentTip
    ) {}

    private static void captureRotation(Player player) {
        if (player == null) return;
        float lockedYRot = player.getYRot();
        float lockedXRot = player.getXRot();
        Vec3 lockedLookVec = player.getViewVector(1.0f);
    }

    /**
     * Ticks combat mechanics such as hitstop slowdown decay.
     *
     * @param player The local client player.
     */
    public static void tick(Player player) {
        if (cobwebSlowdownTicks > 0) {
            cobwebSlowdownTicks--;
            if (cobwebSlowdownTicks == 0 && player != null) {
                ClientCombatState state = ComboManager.getState(player);
                if (state != null) {
                    float baseSpeed = state.currentAttackAnimSpeed > 0.05f ? state.currentAttackAnimSpeed : 1.0f;
                    Animator.setAttackAnimationSpeed(player, baseSpeed);
                }
            }
        }
    }

    private static int lastUpdateFrameLeft = -1;
    private static int lastUpdateFrameRight = -1;

    public static void updateBladePositions(Vector3f base, Vector3f tip, boolean isLeftHand) {
        if (!isHitboxActive) return;
        
        int currentFrame = TrailSystem.getCurrentRenderFrame();

        if (isLeftHand) {
            if (lastUpdateFrameLeft == currentFrame) return;
            lastUpdateFrameLeft = currentFrame;
            
            if (currentBaseOff != null) {
                lastBaseOff = currentBaseOff;
                lastTipOff = currentTipOff;
            } else {
                lastBaseOff = base;
                lastTipOff = tip;
            }
            currentBaseOff = base;
            currentTipOff = tip;
        } else {
            if (lastUpdateFrameRight == currentFrame) return;
            lastUpdateFrameRight = currentFrame;

            if (currentBaseMain != null) {
                lastBaseMain = currentBaseMain;
                lastTipMain = currentTipMain;
            } else {
                lastBaseMain = base;
                lastTipMain = tip;
            }
            currentBaseMain = base;
            currentTipMain = tip;
        }

        if (currentShape == HitType.THRUST) {
            Player player = ClientUtils.getClientPlayer();
            if (player != null) {
                float capsuleRadius = 0.3f;
                ItemStack weapon = SynergyHelper.getWeaponForHand(player, isLeftHand);
                var override = ItemHelper.resolveScriptStats(weapon);
                if (override != null && override.hitboxData != null && override.hitboxData.hitboxRadius != null) {
                    capsuleRadius = override.hitboxData.hitboxRadius;
                }
                if (!hasSpawnedThrustTrail) {
                    hasSpawnedThrustTrail = true;
                    WeaponTrailOverride trailOverride = TrailRenderingHelper.getActiveTrailOverride(player);
                    TrailSystem.spawnThrustTrail(player, weapon, base, tip, capsuleRadius, isLeftHand, trailOverride);
                } else {
                    TrailSystem.updateThrustTrail(player.getId(), base, tip, capsuleRadius, isLeftHand);
                }
            }
        }
    }

    /**
     * Starts an attack window, activating the hitbox and visual trails.
     */
    public static List<SoundLayer> currentImpactSounds = null;

    public static void startAttackWindow(Player player, HitType hitType, float rangeMultiplier, boolean isPowerAttack, float damageMultiplier, List<SoundLayer> impactSounds) {
        currentShape = hitType;
        if (currentShape == HitType.NONE) return;

        BladeTracker.currentRangeMultiplier = rangeMultiplier;

        isHitboxActive = true;
        hasSpawnedThrustTrail = false;
        isDetached = false;
        lastMainHandDetachedCenter = null;
        lastOffhandDetachedCenter = null;
        isCurrentAttackPower = isPowerAttack;
        currentPowerAttackMultiplier = damageMultiplier;
        currentImpactSounds = impactSounds;

        lastBaseMain = null;
        lastTipMain = null;
        currentBaseMain = null;
        currentTipMain = null;

        lastBaseOff = null;
        lastTipOff = null;
        currentBaseOff = null;
        currentTipOff = null;

        PacketDistributor.sendToServer(new C2S_PacketBroadcastAttackTrail(true, PlayerHelper.wasLastAttackLeftHanded(player), currentDirection, currentShape));

        hitEntitiesMain.clear();
        hitEntitiesOff.clear();
        hasHitGround = false;
        soundedBlocks.clear();
        cutCobwebs.clear();
        cobwebSlowdownTicks = 0;
        TrailSystem.clearSurfaceTrail();

        startY = player.getY();
        float startYaw = player.getYRot();

        currentDirection = SwingDirection.ANY; // Re-evaluated dynamically
        lockedDirection = SwingDirection.ANY;

        captureRotation(player);
    }

    /**
     * Stops the current attack window, deactivating the hitbox and visual trails.
     */
    public static void stopAttackWindow() {
        if (!isHitboxActive) return;
        isHitboxActive = false;
        hasSpawnedThrustTrail = false;
        isDetached = false;
        lastMainHandDetachedCenter = null;
        lastOffhandDetachedCenter = null;
        if (cobwebSlowdownTicks > 0) {
            cobwebSlowdownTicks = 0;
            Player p = ClientUtils.getClientPlayer();
            if (p != null) {
                ClientCombatState combatState = ComboManager.getState(p);
                if (combatState != null) {
                    float baseSpeed = combatState.currentAttackAnimSpeed > 0.05f ? combatState.currentAttackAnimSpeed : 1.0f;
                    Animator.setAttackAnimationSpeed(p, baseSpeed);
                }
            }
        }
        cutCobwebs.clear();
        if (ClientUtils.getClientPlayer() != null) {
            OnHitEffectManager.clearCollisionModifier(ClientUtils.getClientPlayer());
            ClientCombatState combatState = ComboManager.getState(ClientUtils.getClientPlayer());
            if (combatState != null) {
                combatState.activeImpulseBrakeOnHit = false;
            }
            // Seal current trails so the next attack creates a fresh, independent trail instance
            TrailSystem.sealCurrentTrails(ClientUtils.getClientPlayer().getId());
            TrailSystem.detachThrustTrails(ClientUtils.getClientPlayer().getId());
        }
        
        Player player = ClientUtils.getClientPlayer();
        if (player != null && currentShape != null && currentShape.supportsSweepingEdge()) {
            int sweepLevel = player.getMainHandItem().getEnchantmentLevel(player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SWEEPING_EDGE));
            if (sweepLevel > 0) {
                triggerSweepingEdge(player, sweepLevel);
            }
        }
        
        lastBaseMain = null;
        lastTipMain = null;
        currentBaseMain = null;
        currentTipMain = null;

        lastBaseOff = null;
        lastTipOff = null;
        currentBaseOff = null;
        currentTipOff = null;
        lockedDirection = SwingDirection.ANY;
        soundedBlocks.clear();
        hitEntitiesMain.clear();
        hitEntitiesOff.clear();
        TrailSystem.sealSurfaceTrail();
        DebugManager.clearCurrentCapsule();
        PacketDistributor.sendToServer(new C2S_PacketBroadcastAttackTrail(false, false, currentDirection, currentShape));
    }

    /**
     * Forces the attack to stop immediately (used when the player gets staggered or cancelled).
     */
    public static void forceStopAttack() {
        stopAttackWindow();
        isCurrentAttackPower = false;
    }

    public static boolean isHasTriggeredSweep() {
        return hasTriggeredSweep;
    }

    public static void setHasTriggeredSweep(boolean hasTriggeredSweep) {
        BladeTracker.hasTriggeredSweep = hasTriggeredSweep;
    }

    public enum SwingDirection {
        LEFT,
        RIGHT,
        ANY
    }

    /**
     * Updates swept blade collision for all active hands during the current render frame.
     *
     * @param player The local attacking player.
     * @param partialTick Frame delta partial tick.
     */
    public static void update(Player player, float partialTick) {
        if (!isHitboxActive) return;

        Map<Integer, BladeHitContact> mainHits = null;
        if (lastBaseMain != null && lastTipMain != null && currentBaseMain != null && currentTipMain != null) {
            mainHits = processBladeCollision(player, lastBaseMain, lastTipMain, currentBaseMain, currentTipMain, false);
        }

        Map<Integer, BladeHitContact> offHits = null;
        if (lastBaseOff != null && lastTipOff != null && currentBaseOff != null && currentTipOff != null) {
            offHits = processBladeCollision(player, lastBaseOff, lastTipOff, currentBaseOff, currentTipOff, true);
        }

        processFrameHits(player, mainHits, offHits);
    }

    /**
     * Detects blade capsule collisions for a specific hand against blocks and living entities.
     *
     * @param player The local attacking player.
     * @param lastBase Weapon base in the previous frame.
     * @param lastTip Weapon tip in the previous frame.
     * @param currentBase Weapon base in the current frame.
     * @param currentTip Weapon tip in the current frame.
     * @param isLeftHand Whether the offhand weapon is being evaluated.
     * @return Map of target entity IDs to their contact information.
     */
    private static Map<Integer, BladeHitContact> processBladeCollision(
            Player player,
            Vector3f lastBase,
            Vector3f lastTip,
            Vector3f currentBase,
            Vector3f currentTip,
            boolean isLeftHand
    ) {
        if (currentShape == HitType.ON_HIT) return Collections.emptyMap();

        Vector3f pivot = new Vector3f((float) player.getX(), (float) player.getY() + player.getEyeHeight() - 0.2f, (float) player.getZ());
        AABB attackBox = CollisionCapsuleMathHelper.calculateSweptBoundingBox(lastBase, lastTip, currentBase, currentTip, pivot, isDetached);
        checkBlockCollisions(player, isLeftHand, attackBox, currentShape, lastBase, lastTip, currentBase, currentTip);

        float capsuleRadius = 0.3f;
        var override = ItemHelper.resolveScriptStats(SynergyHelper.getWeaponForHand(player, isLeftHand));
        if (override != null && override.hitboxData != null && override.hitboxData.hitboxRadius != null) {
            capsuleRadius = override.hitboxData.hitboxRadius;
        }

        List<Entity> candidates = player.level().getEntities(
                player,
                attackBox.inflate(capsuleRadius + 0.2f),
                e -> e instanceof LivingEntity && e != player && e.isAlive() && !e.isSpectator() && !e.isVehicle()
        );

        if (ClientConfig.DEBUG_MOB_DETECTION.get()) {
            DebugManager.setCurrentCapsule(currentBase, currentTip, capsuleRadius, isLeftHand);
        }

        Predicate<Vector3f> losValidator = sphereCenter -> {
            BlockHitResult blockHit = player.level().clip(
                new ClipContext(
                    new Vec3(pivot.x, pivot.y, pivot.z),
                    new Vec3(sphereCenter.x, sphereCenter.y, sphereCenter.z),
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    player
                )
            );
            return blockHit.getType() != HitResult.Type.BLOCK;
        };

        Set<Integer> alreadyHit = isLeftHand ? hitEntitiesOff : hitEntitiesMain;
        Map<Integer, BladeHitContact> hits = new HashMap<>();

        for (Entity candidate : candidates) {
            if (alreadyHit.contains(candidate.getId())) continue;

            AABB targetBox = candidate.getBoundingBox();
            Optional<Vec3> hitResult = CollisionCapsuleMathHelper.sweepCapsuleAgainstAABB(
                lastBase, lastTip, currentBase, currentTip, pivot, isDetached, capsuleRadius, targetBox, losValidator
            );

            if (hitResult.isPresent()) {
                hits.put(candidate.getId(), new BladeHitContact(candidate, hitResult.get(), lastTip, currentBase, currentTip));
            }
        }

        return hits;
    }

    /**
     * Resolves detected hits across both hands, merging simultaneous dual contacts into a single packet
     * and dispatching independent packets for sequential or single-handed contacts.
     *
     * @param player The local attacking player.
     * @param mainHits Contacts detected by the main-hand weapon in this frame.
     * @param offHits Contacts detected by the offhand weapon in this frame.
     */
    private static void processFrameHits(
            Player player,
            Map<Integer, BladeHitContact> mainHits,
            Map<Integer, BladeHitContact> offHits
    ) {
        if ((mainHits == null || mainHits.isEmpty()) && (offHits == null || offHits.isEmpty())) {
            return;
        }

        Set<Integer> allTargetIds = new HashSet<>();
        if (mainHits != null) allTargetIds.addAll(mainHits.keySet());
        if (offHits != null) allTargetIds.addAll(offHits.keySet());

        for (int targetId : allTargetIds) {
            BladeHitContact mainContact = mainHits != null ? mainHits.get(targetId) : null;
            BladeHitContact offContact = offHits != null ? offHits.get(targetId) : null;

            if (mainContact != null && offContact != null) {
                hitEntitiesMain.add(targetId);
                hitEntitiesOff.add(targetId);

                Entity victim = mainContact.entity();
                victim.invulnerableTime = 0;
                Vec3 hitPos = mainContact.hitPos();

                sendEntityHitPacket(victim.getId(), isCurrentAttackPower, currentPowerAttackMultiplier,
                        hitPos, currentShape, mainContact.lastTip(), mainContact.currentBase(), mainContact.currentTip(), true, false);

                TrailRenderingHelper.renderImpactTrail(player, victim, hitPos, mainContact.lastTip(), mainContact.currentBase(), mainContact.currentTip(), false);
                TrailRenderingHelper.renderImpactTrail(player, victim, offContact.hitPos(), offContact.lastTip(), offContact.currentBase(), offContact.currentTip(), true);
            } else if (mainContact != null) {
                hitEntitiesMain.add(targetId);
                Entity victim = mainContact.entity();
                victim.invulnerableTime = 0;
                Vec3 hitPos = mainContact.hitPos();

                sendEntityHitPacket(victim.getId(), isCurrentAttackPower, currentPowerAttackMultiplier,
                        hitPos, currentShape, mainContact.lastTip(), mainContact.currentBase(), mainContact.currentTip(), false, false);

                TrailRenderingHelper.renderImpactTrail(player, victim, hitPos, mainContact.lastTip(), mainContact.currentBase(), mainContact.currentTip(), false);
            } else if (offContact != null) {
                hitEntitiesOff.add(targetId);
                Entity victim = offContact.entity();
                victim.invulnerableTime = 0;
                Vec3 hitPos = offContact.hitPos();

                sendEntityHitPacket(victim.getId(), isCurrentAttackPower, currentPowerAttackMultiplier,
                        hitPos, currentShape, offContact.lastTip(), offContact.currentBase(), offContact.currentTip(), false, true);

                TrailRenderingHelper.renderImpactTrail(player, victim, hitPos, offContact.lastTip(), offContact.currentBase(), offContact.currentTip(), true);
            }

            if (OnHitEffectManager.getCollisionModifier(player) == OnHitEffectManager.CollisionModifierType.SOLID) {
                player.setDeltaMovement(0, player.getDeltaMovement().y, 0);
                player.hasImpulse = true;
                OnHitEffectManager.clearCollisionModifier(player);
            }
        }

        if (!allTargetIds.isEmpty()) {
            ClientCombatState state = ComboManager.getState(player);
            if (state != null && state.activeImpulseBrakeOnHit) {
                state.activeImpulseBrakeOnHit = false;
                ClientMovementHelper.triggerImpulseBraking(player, state);
            }
        }
    }

    private static void triggerSweepingEdge(Player player, int level) {
        float damageMultiplier = level * 0.10f;
        float baseDamage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float sweepDamage = baseDamage * damageMultiplier;

        PacketDistributor.sendToServer(new C2S_PacketTriggerSweepAttack(sweepDamage, player.getYRot()));
    }

    /**
     * Performs an independent spatial sweep check for a flurry ghost attack.
     * Deals scaled flurry multi-hit damage to living entities within the ghost's slash area.
     * If no entities are in range, the strike misses cleanly ("o errar faz parte").
     *
     * @param player The attacking player.
     * @param ghostPos The world-space origin of the ghost afterimage.
     * @param ghostYaw The yaw rotation of the ghost.
     * @param ghostPitch The pitch rotation of the ghost.
     * @param weapon The weapon item stack.
     * @param isLeftHand Whether the offhand weapon was used.
     * @param ghostIndex The sequential ghost index.
     * @param intensity The flurry intensity (0.0 to 1.0).
     */
    public static void checkFlurryGhostHits(
            Player player,
            Vec3 ghostPos,
            float ghostYaw,
            float ghostPitch,
            ItemStack weapon,
            boolean isLeftHand,
            int ghostIndex,
            float intensity
    ) {
        if (player == null || weapon == null || weapon.isEmpty() || !player.level().isClientSide()) {
            return;
        }

        var analysis = WeaponAnalyzerCache.getAnalysis(weapon);
        float weaponLength = analysis.modelLength * analysis.modelScale;
        if (weaponLength <= 0.2f) weaponLength = 1.0f;

        float maxReach = weaponLength + 1.2f;
        Vector3f pivot = new Vector3f((float) ghostPos.x, (float) ghostPos.y + player.getEyeHeight() * 0.70f, (float) ghostPos.z);
        float yawRad = (float) Math.toRadians(ghostYaw);
        float pitchRad = (float) Math.toRadians(ghostPitch);
        Vec3 lookVec = new Vec3(
                -Mth.sin(yawRad) * Mth.cos(pitchRad),
                -Mth.sin(pitchRad),
                Mth.cos(yawRad) * Mth.cos(pitchRad)
        );

        AABB sweepBox = new AABB(
                ghostPos.x - maxReach, ghostPos.y - 1.0, ghostPos.z - maxReach,
                ghostPos.x + maxReach, ghostPos.y + 2.5, ghostPos.z + maxReach
        );
        List<Entity> candidates = player.level().getEntities(
                player,
                sweepBox,
                e -> e instanceof LivingEntity && e != player && e.isAlive() && !e.isSpectator() && !e.isVehicle()
        );

        if (candidates.isEmpty()) {
            return;
        }

        float damageMult = 0.50f + (intensity * 0.25f);
        HitType shape = getCurrentAttackShape();
        if (shape == null || shape == HitType.NONE) shape = HitType.SLASH;

        for (Entity candidate : candidates) {
            Vec3 targetCenter = candidate.getBoundingBox().getCenter();
            Vec3 toTarget = targetCenter.subtract(pivot.x, pivot.y, pivot.z);
            double distSqr = toTarget.lengthSqr();

            if (distSqr > (maxReach * maxReach) || distSqr < 0.04) {
                continue;
            }

            Vec3 toTargetNorm = toTarget.normalize();
            double dot = lookVec.dot(toTargetNorm);
            if (dot < 0.35) {
                continue;
            }

            double dy = Math.abs(targetCenter.y - pivot.y);
            if (dy > 2.0) {
                continue;
            }

            BlockHitResult blockHit = player.level().clip(new ClipContext(
                    new Vec3(pivot.x, pivot.y, pivot.z),
                    targetCenter,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    player
            ));
            if (blockHit.getType() == HitResult.Type.BLOCK) {
                continue;
            }

            candidate.invulnerableTime = 0;
            Vec3 hitPos = blockHit.getLocation().add(0, 0.1, 0);
            if (hitPos.distanceToSqr(targetCenter) > 4.0) {
                hitPos = targetCenter;
            }

            PacketDistributor.sendToServer(new C2S_PacketPerformAttack(
                    candidate.getId(),
                    false,
                    damageMult,
                    true,
                    hitPos.x,
                    hitPos.y,
                    hitPos.z,
                    shape,
                    lookVec.x,
                    lookVec.y,
                    lookVec.z,
                    currentImpactSounds,
                    false,
                    isLeftHand
            ));

            Vector3f dummyBase = new Vector3f(pivot);
            Vector3f dummyTip = new Vector3f(pivot).add(new Vector3f((float) lookVec.x, (float) lookVec.y, (float) lookVec.z).mul(weaponLength));
            TrailRenderingHelper.renderImpactTrail(player, candidate, hitPos, dummyTip, dummyBase, dummyTip, isLeftHand);
        }
    }

    /**
     * Backward-compatible overload defaulting to current player spatial state.
     */
    public static void checkFlurryGhostHits(Player player, ItemStack weapon, boolean isLeftHand, int ghostIndex, float intensity) {
        checkFlurryGhostHits(player, player.position(), player.getYRot(), player.getXRot(), weapon, isLeftHand, ghostIndex, intensity);
    }

    /**
     * Checks swept-capsule collision for an animated flurry ghost blade between two consecutive render frames.
     * Hits living entities in the swept volume, dispatches the attack packet, and marks entities to avoid duplicate hits.
     *
     * @param player the local attacking player
     * @param ghostPos the world position of the ghost
     * @param lastBase blade base position in previous frame
     * @param lastTip blade tip position in previous frame
     * @param currentBase blade base position in current frame
     * @param currentTip blade tip position in current frame
     * @param weapon the weapon item stack
     * @param isLeftHand whether the strike was made with the offhand weapon
     * @param alreadyHitEntities set of entity IDs already struck by this ghost instance
     * @param intensity the flurry intensity factor (0.0 to 1.0)
     */
    public static void checkFlurryBladeCollision(
            Player player,
            Vec3 ghostPos,
            Vector3f lastBase,
            Vector3f lastTip,
            Vector3f currentBase,
            Vector3f currentTip,
            ItemStack weapon,
            boolean isLeftHand,
            Set<Integer> alreadyHitEntities,
            float intensity
    ) {
        if (player == null || weapon == null || weapon.isEmpty() || !player.level().isClientSide()) {
            return;
        }
        if (lastBase == null || lastTip == null || currentBase == null || currentTip == null) {
            return;
        }

        var analysis = WeaponAnalyzerCache.getAnalysis(weapon);
        float weaponLength = analysis.modelLength * analysis.modelScale;
        if (weaponLength <= 0.2f) weaponLength = 1.0f;

        float maxReach = weaponLength + 1.2f;
        Vector3f pivot = new Vector3f((float) ghostPos.x, (float) ghostPos.y + player.getEyeHeight() * 0.70f, (float) ghostPos.z);

        AABB sweepBox = new AABB(
                ghostPos.x - maxReach, ghostPos.y - 1.0, ghostPos.z - maxReach,
                ghostPos.x + maxReach, ghostPos.y + 2.5, ghostPos.z + maxReach
        );
        List<Entity> candidates = player.level().getEntities(
                player,
                sweepBox,
                e -> e instanceof LivingEntity && e != player && e.isAlive() && !e.isSpectator() && !e.isVehicle()
        );

        if (candidates.isEmpty()) {
            return;
        }

        float capsuleRadius = resolveCapsuleRadius(weapon);

        Predicate<Vector3f> losValidator = (hitVec) -> {
            BlockHitResult blockHit = player.level().clip(
                    new ClipContext(new Vec3(pivot.x, pivot.y, pivot.z), new Vec3(hitVec.x, hitVec.y, hitVec.z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)
            );
            return blockHit.getType() != HitResult.Type.BLOCK;
        };

        float damageMult = 0.40f + (intensity * 0.20f);
        HitType shape = getCurrentAttackShape();
        if (shape == null || shape == HitType.NONE) shape = HitType.SLASH;

        float yawRad = (float) Math.toRadians(player.getYRot());
        float pitchRad = (float) Math.toRadians(player.getXRot());
        Vec3 lookVec = new Vec3(
                -Mth.sin(yawRad) * Mth.cos(pitchRad),
                -Mth.sin(pitchRad),
                Mth.cos(yawRad) * Mth.cos(pitchRad)
        );

        for (Entity candidate : candidates) {
            if (alreadyHitEntities.contains(candidate.getId())) continue;

            AABB targetBox = candidate.getBoundingBox();
            Optional<Vec3> hitResult = CollisionCapsuleMathHelper.sweepCapsuleAgainstAABB(
                    lastBase, lastTip, currentBase, currentTip, pivot, false, capsuleRadius, targetBox, losValidator
            );

            if (hitResult.isPresent()) {
                alreadyHitEntities.add(candidate.getId());
                candidate.invulnerableTime = 0;
                Vec3 hitPos = hitResult.get();

                PacketDistributor.sendToServer(new C2S_PacketPerformAttack(
                        candidate.getId(),
                        false,
                        damageMult,
                        true,
                        hitPos.x,
                        hitPos.y,
                        hitPos.z,
                        shape,
                        lookVec.x,
                        lookVec.y,
                        lookVec.z,
                        currentImpactSounds,
                        false,
                        isLeftHand,
                        true,
                        currentTip.x,
                        currentTip.y,
                        currentTip.z,
                        currentBase.x,
                        currentBase.y,
                        currentBase.z
                ));

                TrailRenderingHelper.renderImpactTrail(player, candidate, hitPos, lastTip, currentBase, currentTip, isLeftHand);
            }
        }
    }

    /**
     * Checks swept blade collision against terrain blocks, playing impact sounds,
     * triggering ground slams / shockwaves, and dispatching terrain slice visuals.
     */
    private static void checkBlockCollisions(
            Player player,
            boolean isLeftHand,
            AABB attackBox,
            HitType currentShape,
            Vector3f lastBase,
            Vector3f lastTip,
            Vector3f currentBase,
            Vector3f currentTip
    ) {
        Level level = player.level();
        Vec3 center = attackBox.getCenter();

        int minX = Mth.floor(attackBox.minX);
        int maxX = Mth.ceil(attackBox.maxX);
        int minY = Mth.floor(attackBox.minY);
        int maxY = Mth.ceil(attackBox.maxY);
        int minZ = Mth.floor(attackBox.minZ);
        int maxZ = Mth.ceil(attackBox.maxZ);

        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
        Vector3f pivot = new Vector3f((float) player.getX(), (float) player.getY() + player.getEyeHeight() - 0.2f, (float) player.getZ());

        List<TrailRenderingHelper.TerrainSliceHit> frameHits = new ArrayList<>();
        boolean playedTerrainSound = false;
        boolean hasNewSliceHits = false;

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    mutablePos.set(x, y, z);
                    BlockState state = level.getBlockState(mutablePos);

                    if (state.isAir()) continue;

                    boolean isCobweb = state.is(Blocks.COBWEB);
                    if (isCobweb) {
                        AABB webBox = new AABB(x, y, z, x + 1.0, y + 1.0, z + 1.0);
                        Optional<Vec3> hit = CollisionCapsuleMathHelper.sweepCapsuleAgainstAABB(
                            lastBase, lastTip, currentBase, currentTip, pivot, isDetached, 0.3f, webBox, null
                        );
                        if (hit.isPresent()) {
                            BlockPos immutablePos = mutablePos.immutable();
                            if (!cutCobwebs.contains(immutablePos)) {
                                cutCobwebs.add(immutablePos);
                                level.destroyBlock(immutablePos, false);
                                PacketDistributor.sendToServer(new C2S_PacketCutCobweb(immutablePos, isLeftHand));

                                cobwebSlowdownTicks = 4;
                                ClientCombatState combatState = ComboManager.getState(player);
                                float baseSpeed = (combatState != null && combatState.currentAttackAnimSpeed > 0.05f) ? combatState.currentAttackAnimSpeed : 1.0f;
                                Animator.setAttackAnimationSpeed(player, baseSpeed * 0.20f);
                            }
                        }
                        continue;
                    }

                    if (state.getCollisionShape(level, mutablePos).isEmpty()) continue;

                    AABB blockAABB = state.getCollisionShape(level, mutablePos).bounds().move(x, y, z);
                    Optional<Vec3> clip = CollisionCapsuleMathHelper.sweepSegmentClipAABB(
                        lastBase, lastTip, currentBase, currentTip, pivot, isDetached, blockAABB
                    );

                    if (clip.isPresent()) {
                        Vec3 exactHitPos = clip.get();
                        if (TrailRenderingHelper.tryCollectTerrainSliceHit(level, mutablePos, exactHitPos, blockAABB, frameHits)) {
                            hasNewSliceHits = true;
                        }

                        if (!soundedBlocks.contains(mutablePos)) {
                            soundedBlocks.add(mutablePos.immutable());
                            if (!playedTerrainSound) {
                                playedTerrainSound = true;
                                SoundType soundType = state.getSoundType();
                                level.playLocalSound(
                                        exactHitPos.x,
                                        exactHitPos.y,
                                        exactHitPos.z,
                                        soundType.getHitSound(),
                                        SoundSource.BLOCKS,
                                        (soundType.getVolume() + 1.0f) / 8.0f,
                                        soundType.getPitch() * 0.5f,
                                        false
                                );
                            }
                        }

                        if (!hasHitGround) {
                            hasHitGround = true;

                            ClientCombatState combatState = ComboManager.getState(player);
                            boolean isJumpAttack = combatState != null && combatState.isJumpAttack;
                            double dropHeight = Math.max((double) player.fallDistance, Math.max(0.0, startY - player.getY()));

                            if (currentShape == HitType.SLAM || isJumpAttack) {
                                player.setDeltaMovement(player.getDeltaMovement().x, 0.1, player.getDeltaMovement().z);
                            }

                            dispatchTerrainImpact(
                                    player, isLeftHand, currentShape, exactHitPos, blockAABB,
                                    lastTip, currentBase, currentTip, dropHeight, isJumpAttack
                            );
                            break;
                        }
                    }
                }
            }
        }

        if (hasNewSliceHits && !frameHits.isEmpty()) {
            Vector3f[] sweepQuad = new Vector3f[]{lastBase, lastTip, currentTip, currentBase};
            TrailRenderingHelper.spawnTerrainSlice(player, isLeftHand, frameHits, sweepQuad);
        }
    }

    private static void sendEntityHitPacket(
            int targetId,
            boolean isPowerAttack,
            float damageMultiplier,
            Vec3 hitPos,
            HitType shape,
            Vector3f lastTip,
            Vector3f currentBase,
            Vector3f currentTip,
            boolean isDualHit,
            boolean isOffhand
    ) {
        Vector3f moveDir = computeSwingMoveDir(lastTip, currentBase, currentTip);
        PacketDistributor.sendToServer(new C2S_PacketPerformAttack(
                targetId,
                isPowerAttack,
                damageMultiplier,
                true,
                hitPos.x,
                hitPos.y,
                hitPos.z,
                shape,
                moveDir.x,
                moveDir.y,
                moveDir.z,
                currentImpactSounds,
                isDualHit,
                isOffhand,
                true,
                currentTip.x,
                currentTip.y,
                currentTip.z,
                currentBase.x,
                currentBase.y,
                currentBase.z
        ));
    }

    private static void dispatchTerrainImpact(
            Player player,
            boolean isLeftHand,
            HitType shape,
            Vec3 exactHitPos,
            AABB blockAABB,
            Vector3f lastTip,
            Vector3f currentBase,
            Vector3f currentTip,
            double dropHeight,
            boolean isJumpAttack
    ) {
        Vector3f moveDir = computeSwingMoveDir(lastTip, currentBase, currentTip);
        Direction hitFace = TrailRenderingHelper.determineFace(exactHitPos, blockAABB);
        double normalX = hitFace != null ? hitFace.getStepX() : 0.0;
        double normalY = hitFace != null ? hitFace.getStepY() : 1.0;
        double normalZ = hitFace != null ? hitFace.getStepZ() : 0.0;

        ItemStack weapon = SynergyHelper.getWeaponForHand(player, isLeftHand);
        float capsuleRadius = resolveCapsuleRadius(weapon);

        WeaponTrailOverride trailOverride = TrailRenderingHelper.getActiveTrailOverride(player);
        ResourceLocation trailId = trailOverride != null ? trailOverride.base_vfx : null;
        String trailParamsJson = (trailOverride != null
                && trailOverride.paramOverrides != null
                && !trailOverride.paramOverrides.isEmpty())
                ? GSON.toJson(trailOverride.paramOverrides)
                : null;

        PacketDistributor.sendToServer(new C2S_PacketTriggerTrailImpact(
                exactHitPos.x,
                exactHitPos.y,
                exactHitPos.z,
                currentTip.x,
                currentTip.y,
                currentTip.z,
                currentBase.x,
                currentBase.y,
                currentBase.z,
                moveDir.x,
                moveDir.y,
                moveDir.z,
                normalX,
                normalY,
                normalZ,
                shape,
                dropHeight,
                isJumpAttack,
                isLeftHand,
                trailId,
                trailParamsJson,
                capsuleRadius
        ));
    }

    private static float resolveCapsuleRadius(ItemStack weapon) {
        if (weapon == null || weapon.isEmpty()) {
            return 0.35f;
        }
        var override = ItemHelper.resolveScriptStats(weapon);
        if (override != null && override.hitboxData != null && override.hitboxData.hitboxRadius != null) {
            return override.hitboxData.hitboxRadius;
        }
        return 0.35f;
    }

    private static Vector3f computeSwingMoveDir(Vector3f lastTip, Vector3f currentBase, Vector3f currentTip) {
        Vector3f dir = new Vector3f(currentTip).sub(lastTip);
        if (dir.lengthSquared() < 0.0001f) {
            dir = new Vector3f(currentTip).sub(currentBase);
        }
        if (dir.lengthSquared() < 0.0001f) {
            return new Vector3f(0.0f, 0.0f, 1.0f);
        }
        return dir.normalize();
    }

    /**
     * @return True if the blade has collided with the ground during the current attack.
     */
    public static boolean hasHitGround() {
        return hasHitGround;
    }

    /**
     * @return True if the current attack is configured as a power attack.
     */
    public static boolean isCurrentAttackPower() {
        return isCurrentAttackPower;
    }

    /**
     * @return True if an attack hitbox window is currently active.
     */
    public static boolean isEffectivelyAttacking() {
        return isHitboxActive;
    }

    /**
     * Determines the swing direction of the blade relative to player view angle.
     *
     * @return The evaluated {@link SwingDirection}.
     */
    public static SwingDirection getCurrentSwingDirection() {
        if (lockedDirection != SwingDirection.ANY) return lockedDirection;

        Vector3f tLastTip = null;
        Vector3f tCurrentTip = null;

        if (lastTipMain != null && currentTipMain != null) {
            tLastTip = lastTipMain;
            tCurrentTip = currentTipMain;
        } else if (lastTipOff != null && currentTipOff != null) {
            tLastTip = lastTipOff;
            tCurrentTip = currentTipOff;
        }

        if (tLastTip == null) return SwingDirection.ANY;
        Player player = ClientUtils.getClientPlayer();
        if (player == null) return SwingDirection.ANY;

        Vec3 lookVec = player.getViewVector(1.0f);
        Vec3 rightVec = new Vec3(-lookVec.z, 0, lookVec.x).normalize();

        Vector3f moveDir = new Vector3f(tCurrentTip).sub(tLastTip);
        float dot = (float) (moveDir.x * rightVec.x + moveDir.z * rightVec.z);

        if (Math.abs(dot) < 0.05f) return SwingDirection.ANY;

        lockedDirection = dot > 0 ? SwingDirection.RIGHT : SwingDirection.LEFT;
        return lockedDirection;
    }

    /**
     * @return Current weapon reach multiplier.
     */
    public static double getCurrentRangeMultiplier() {
        return currentRangeMultiplier;
    }

    /**
     * @return Current attack shape definition.
     */
    public static HitType getCurrentAttackShape() {
        return currentShape;
    }

    /**
     * Spherical linear interpolation between two points around a central pivot.
     * Delegates to {@link CollisionCapsuleMathHelper#slerp}.
     */
    public static Vector3f slerp(Vector3f start, Vector3f end, Vector3f pivot, float t) {
        return CollisionCapsuleMathHelper.slerp(start, end, pivot, t);
    }
}
