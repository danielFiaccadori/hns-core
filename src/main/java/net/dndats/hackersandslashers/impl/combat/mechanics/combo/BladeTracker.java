package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.minecraft.world.entity.player.Player;
import net.dndats.hackersandslashers.datapacks.enums.HitType;

import net.dndats.api.assets.VisualEffects;
import net.dndats.hackersandslashers.assets.particles.effects.trails.SlashTrailParticle;
import net.dndats.hackersandslashers.assets.particles.effects.trails.SlashTrailParticleProvider;
import net.dndats.hackersandslashers.client.effects.HitStopManager;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketBroadcastAttackTrail;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketPerformAttack;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSpawnShockwave;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerSweepAttack;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.SoundType;
import java.util.ArrayList;


public class BladeTracker {

    public static final Vector3f currentMainHandWeaponTipPosition = new Vector3f(0, 0, 0);
    public static final Vector3f currentOffhandWeaponTipPosition = new Vector3f(0, 0, 0);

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

    private static boolean isCurrentAttackPower = false;
    private static float currentPowerAttackMultiplier = 1.0f;

    private static boolean hasTriggeredSweep = false;
    private static float startYaw = 0f;

    private static float lockedYRot = 0f;
    private static float lockedXRot = 0f;
    private static Vec3 lockedLookVec = Vec3.ZERO;

    private static HitType currentShape = HitType.SLASH;
    private static SwingDirection currentDirection = SwingDirection.ANY;
    private static SwingDirection lockedDirection = SwingDirection.ANY;

    private static double currentRangeMultiplier = 1.0;

    private static boolean cachedIsBothHands = false;
    private static net.dndats.hackersandslashers.datapacks.models.WeaponTrailOverride cachedTrailParticle = null;

    public static void cacheAttackVisuals(boolean isBothHands, net.dndats.hackersandslashers.datapacks.models.WeaponTrailOverride trailParticle) {
        cachedIsBothHands = isBothHands;
        cachedTrailParticle = trailParticle;
    }

    public static boolean isCachedBothHands() {
        return cachedIsBothHands;
    }

    public static net.dndats.hackersandslashers.datapacks.models.WeaponTrailOverride getCachedTrailParticle() {
        return cachedTrailParticle;
    }

    private static final Set<Integer> hitEntities = new HashSet<>();

    private static void captureRotation(Player player) {
        if (player == null) return;
        lockedYRot = player.getYRot();
        lockedXRot = player.getXRot();
        lockedLookVec = player.getViewVector(1.0f);
    }

    public static void tick(Player player) {
        // Ticks are no longer used for attack duration
    }

    private static int lastUpdateFrameLeft = -1;
    private static int lastUpdateFrameRight = -1;

    public static void updateBladePositions(Vector3f base, Vector3f tip, boolean isLeftHand) {
        if (!isHitboxActive) return;
        
        int currentFrame = net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem.getCurrentRenderFrame();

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
    }

    /**
     * Starts an attack window, activating the hitbox and visual trails.
     */
    public static java.util.List<net.dndats.hackersandslashers.datapacks.models.SoundLayer> currentImpactSounds = null;

    public static void startAttackWindow(Player player, HitType hitType, float rangeMultiplier, boolean isPowerAttack, float damageMultiplier, java.util.List<net.dndats.hackersandslashers.datapacks.models.SoundLayer> impactSounds) {
        currentShape = hitType;
        if (currentShape == HitType.NONE) return;

        BladeTracker.currentRangeMultiplier = rangeMultiplier;

        isHitboxActive = true;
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

        hitEntities.clear();
        hasHitGround = false;
        soundedBlocks.clear();
        TrailSystem.clearSurfaceTrail();

        startY = player.getY();
        startYaw = player.getYRot();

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
        isDetached = false;
        lastMainHandDetachedCenter = null;
        lastOffhandDetachedCenter = null;
        if (net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer() != null) {
            net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager.clearCollisionModifier(net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer());
            // Seal current trails so the next attack creates a fresh, independent trail instance
            TrailSystem.sealCurrentTrails(net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer().getId());
        }
        
        Player player = net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer();
        if (player != null && currentShape == HitType.SLASH) {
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
        TrailSystem.sealSurfaceTrail();
        net.dndats.hackersandslashers.debug.DebugManager.clearCurrentCapsule();
        PacketDistributor.sendToServer(new C2S_PacketBroadcastAttackTrail(false, false, currentDirection, currentShape));
    }

    /**
     * Forces the attack to stop immediately, useful for when the player gets staggered or cancelled.
     */
    public static void forceStopAttack() {
        stopAttackWindow();
        isCurrentAttackPower = false;
    }

    public enum SwingDirection {
        LEFT,
        RIGHT,
        ANY
    }

    public static void update(Player player, float partialTick) {
        if (!isHitboxActive) return;

        if (lastBaseMain != null && lastTipMain != null && currentBaseMain != null && currentTipMain != null) {
            processBladeCollision(player, lastBaseMain, lastTipMain, currentBaseMain, currentTipMain, false);
        }

        if (lastBaseOff != null && lastTipOff != null && currentBaseOff != null && currentTipOff != null) {
            processBladeCollision(player, lastBaseOff, lastTipOff, currentBaseOff, currentTipOff, true);
        }
    }

    private static double distancePointToAABB(Vector3f p, AABB aabb) {
        double dx = Math.max(0, Math.max(aabb.minX - p.x(), p.x() - aabb.maxX));
        double dy = Math.max(0, Math.max(aabb.minY - p.y(), p.y() - aabb.maxY));
        double dz = Math.max(0, Math.max(aabb.minZ - p.z(), p.z() - aabb.maxZ));
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static void processBladeCollision(Player player, Vector3f lastBase, Vector3f lastTip, Vector3f currentBase, Vector3f currentTip, boolean isLeftHand) {
        if (currentShape == HitType.ON_HIT) return;

        double minX = Math.min(Math.min(lastBase.x, lastTip.x), Math.min(currentBase.x, currentTip.x));
        double minY = Math.min(Math.min(lastBase.y, lastTip.y), Math.min(currentBase.y, currentTip.y));
        double minZ = Math.min(Math.min(lastBase.z, lastTip.z), Math.min(currentBase.z, currentTip.z));
        double maxX = Math.max(Math.max(lastBase.x, lastTip.x), Math.max(currentBase.x, currentTip.x));
        double maxY = Math.max(Math.max(lastBase.y, lastTip.y), Math.max(currentBase.y, currentTip.y));
        double maxZ = Math.max(Math.max(lastBase.z, lastTip.z), Math.max(currentBase.z, currentTip.z));

        AABB attackBox = new AABB(minX, minY, minZ, maxX, maxY, maxZ);


        checkBlockCollisions(player, isLeftHand, attackBox, currentShape, lastBase, lastTip, currentBase, currentTip);

        float capsuleRadius = 0.3f;
        var override = net.dndats.hackersandslashers.utils.helper.ItemHelper.resolvePresetStats(isLeftHand ? player.getOffhandItem() : player.getMainHandItem());
        if (override != null && override.hitboxData != null && override.hitboxData.hitboxRadius != null) {
            capsuleRadius = override.hitboxData.hitboxRadius;
        }
        
        List<Entity> candidates = player.level().getEntities(
                player,
                attackBox.inflate(capsuleRadius + 0.2f),
                e -> e instanceof LivingEntity && e != player && e.isAlive() && !e.isSpectator() && !e.isVehicle()
        );

        float distance = lastTip.distance(currentTip);
        int steps = Math.max(3, (int) (distance / 0.15f));

        float length = currentBase.distance(currentTip);
        int lenSteps = Math.max(3, (int) (length / 0.15f));
        
        boolean isDebug = net.dndats.hackersandslashers.config.ClientConfig.DEBUG_MOB_DETECTION.get();
        
        if (isDebug) {
            net.dndats.hackersandslashers.debug.DebugManager.setCurrentCapsule(currentBase, currentTip, capsuleRadius);
        }

        for (Entity candidate : candidates) {
            if (hitEntities.contains(candidate.getId())) continue;

            // Use the base bounding box (not inflated, since capsule radius handles thickness)
            AABB targetBox = candidate.getBoundingBox();

            boolean hit = false;
            Vec3 exactHitPos = null;
            
            Vector3f pivot = new Vector3f((float)player.getX(), (float)player.getY() + player.getEyeHeight() - 0.2f, (float)player.getZ());
            
            for (int i = 0; i <= steps; i++) {
                float t = i / (float)steps;
                Vector3f baseInterp;
                Vector3f tipInterp;
                if (isDetached) {
                    baseInterp = new Vector3f(lastBase).lerp(currentBase, t);
                    tipInterp = new Vector3f(lastTip).lerp(currentTip, t);
                } else {
                    baseInterp = slerp(lastBase, currentBase, pivot, t);
                    tipInterp = slerp(lastTip, currentTip, pivot, t);
                }
                
                // Discretize the line segment into spheres for the capsule
                int sphereSteps = Math.max(2, (int) (baseInterp.distance(tipInterp) / (capsuleRadius * 0.5f)));
                for (int j = 0; j <= sphereSteps; j++) {
                    Vector3f sphereCenter = new Vector3f(baseInterp).lerp(tipInterp, j / (float)sphereSteps);
                    
                    if (!hit && distancePointToAABB(sphereCenter, targetBox) <= capsuleRadius) {
                        net.minecraft.world.phys.BlockHitResult blockHit = player.level().clip(
                            new net.minecraft.world.level.ClipContext(
                                new Vec3(pivot.x, pivot.y, pivot.z), 
                                new Vec3(sphereCenter.x, sphereCenter.y, sphereCenter.z), 
                                net.minecraft.world.level.ClipContext.Block.COLLIDER, 
                                net.minecraft.world.level.ClipContext.Fluid.NONE, 
                                player
                            )
                        );
                        
                        if (blockHit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
                            hit = true;
                            exactHitPos = new Vec3(sphereCenter.x, sphereCenter.y, sphereCenter.z);
                            // We break immediately now, because debug rendering is handled above.
                            break;
                        }
                    }
                }
                if (hit) break;
            }
            
            // If still not hit, check the horizontal swept lines just in case (fallback for extreme lag)
            if (!hit) {
                for (int i = 0; i <= lenSteps; i++) {
                    float t = i / (float)lenSteps;
                    Vector3f lastInterp = new Vector3f(lastBase).lerp(lastTip, t);
                    Vector3f currentInterp = new Vector3f(currentBase).lerp(currentTip, t);
                    
                    int sphereSteps = Math.max(2, (int) (lastInterp.distance(currentInterp) / (capsuleRadius * 0.5f)));
                    for (int j = 0; j <= sphereSteps; j++) {
                        Vector3f sphereCenter = new Vector3f(lastInterp).lerp(currentInterp, j / (float)sphereSteps);
                        
                        if (!hit && distancePointToAABB(sphereCenter, targetBox) <= capsuleRadius) {
                            net.minecraft.world.phys.BlockHitResult blockHit = player.level().clip(
                                new net.minecraft.world.level.ClipContext(
                                    new Vec3(pivot.x, pivot.y, pivot.z), 
                                    new Vec3(sphereCenter.x, sphereCenter.y, sphereCenter.z), 
                                    net.minecraft.world.level.ClipContext.Block.COLLIDER, 
                                    net.minecraft.world.level.ClipContext.Fluid.NONE, 
                                    player
                                )
                            );
                            
                            if (blockHit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
                                hit = true;
                                exactHitPos = new Vec3(sphereCenter.x, sphereCenter.y, sphereCenter.z);
                                break;
                            }
                        }
                    }
                    if (hit) break;
                }
            }


            if (hit) {
                hitEntities.add(candidate.getId());
                if (exactHitPos != null) {
                    PacketDistributor.sendToServer(new C2S_PacketPerformAttack(candidate.getId(), isCurrentAttackPower, currentPowerAttackMultiplier, true, exactHitPos.x, exactHitPos.y, exactHitPos.z, currentShape, 0, 0, 0, currentImpactSounds));
                    
                    TrailSystem.TrailInstance activeTrail = TrailSystem.cloneLastTrail(player.getId(), isLeftHand);
                    if (activeTrail != null) {
                        Vector3f moveDir = new Vector3f(currentTip).sub(lastTip);
                        float trailLength = currentBase.distance(currentTip);
                        
                        boolean isMainHand = (player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT) == isLeftHand;
                        net.minecraft.world.item.ItemStack attackItem = isMainHand ? player.getMainHandItem() : player.getOffhandItem();
                        
                        if (candidate instanceof net.minecraft.world.entity.LivingEntity livingCandidate && livingCandidate.invulnerableTime <= 10) {
                            TrailSystem.spawnImpactParticle(
                                player,
                                attackItem,
                                new Vector3f((float)exactHitPos.x, (float)exactHitPos.y, (float)exactHitPos.z),
                                moveDir,
                                trailLength,
                                activeTrail.color,
                                activeTrail.isMirrored,
                                isLeftHand,
                                activeTrail.trailOverride
                            );
                        }
                    }
                } else {
                    PacketDistributor.sendToServer(new C2S_PacketPerformAttack(candidate.getId(), isCurrentAttackPower, currentPowerAttackMultiplier, false, 0, 0, 0, currentShape, 0, 0, 0, currentImpactSounds));
                }

                if (net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager.getCollisionModifier(player) == net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager.CollisionModifierType.SOLID) {
                    player.setDeltaMovement(0, player.getDeltaMovement().y, 0);
                    player.hasImpulse = true;
                    net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager.clearCollisionModifier(player);
                }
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
     * Data class for collecting terrain slice hit information during block collision checks.
     */
    private record TerrainSliceHit(Vec3 hitPos, Direction face, BlockPos blockPos, AABB blockAABB, int blockColor) {}

    private static void checkBlockCollisions(Player player, boolean isLeftHand, AABB attackBox, HitType currentShape, Vector3f lastBase, Vector3f lastTip, Vector3f currentBase, Vector3f currentTip) {
        Level level = player.level();
        Vec3 center = attackBox.getCenter();

        int minX = Mth.floor(attackBox.minX);
        int maxX = Mth.ceil(attackBox.maxX);
        int minY = Mth.floor(attackBox.minY);
        int maxY = Mth.ceil(attackBox.maxY);
        int minZ = Mth.floor(attackBox.minZ);
        int maxZ = Mth.ceil(attackBox.maxZ);

        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();
        
        float distance = lastTip.distance(currentTip);
        int steps = Math.max(3, (int) (distance / 0.15f));

        float length = currentBase.distance(currentTip);
        int lenSteps = Math.max(3, (int) (length / 0.15f));

        List<TerrainSliceHit> frameHits = new ArrayList<>();
        boolean playedTerrainSound = false;
        boolean hasNewSliceHits = false;

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    mutablePos.set(x, y, z);
                    BlockState state = level.getBlockState(mutablePos);

                    if (state.isAir() || state.getCollisionShape(level, mutablePos).isEmpty()) continue;

                    AABB blockAABB = state.getCollisionShape(level, mutablePos).bounds().move(x, y, z);
                    
                    Vector3f pivot = new Vector3f((float)player.getX(), (float)player.getY() + player.getEyeHeight() - 0.2f, (float)player.getZ());
                    boolean hitBlock = false;
                    Vec3 exactHitPos = null;
                    for (int i = 0; i <= steps; i++) {
                        float t = i / (float)steps;
                        Vector3f baseInterp;
                        Vector3f tipInterp;
                        if (isDetached) {
                            baseInterp = new Vector3f(lastBase).lerp(currentBase, t);
                            tipInterp = new Vector3f(lastTip).lerp(currentTip, t);
                        } else {
                            baseInterp = slerp(lastBase, currentBase, pivot, t);
                            tipInterp = slerp(lastTip, currentTip, pivot, t);
                        }
                        Optional<Vec3> clip = blockAABB.clip(new Vec3(baseInterp.x, baseInterp.y, baseInterp.z), new Vec3(tipInterp.x, tipInterp.y, tipInterp.z));
                        if (clip.isPresent()) {
                            hitBlock = true;
                            exactHitPos = clip.get();
                            break;
                        }
                    }
                    if (!hitBlock) {
                        for (int i = 0; i <= lenSteps; i++) {
                            float t = i / (float)lenSteps;
                            Vector3f lastInterp = new Vector3f(lastBase).lerp(lastTip, t);
                            Vector3f currentInterp = new Vector3f(currentBase).lerp(currentTip, t);
                            Optional<Vec3> clip = blockAABB.clip(new Vec3(lastInterp.x, lastInterp.y, lastInterp.z), new Vec3(currentInterp.x, currentInterp.y, currentInterp.z));
                            if (clip.isPresent()) {
                                hitBlock = true;
                                exactHitPos = clip.get();
                                break;
                            }
                        }
                    }

                    if (hitBlock) {
                        // Collect vertical-face hits for terrain slice particle
                        if (exactHitPos != null) {
                            Direction hitFace = determineFace(exactHitPos, blockAABB);
                            if (hitFace != null && hitFace.getAxis() != Direction.Axis.Y) {
                                int mapColor = level.getBlockState(mutablePos).getMapColor(level, mutablePos).col;
                                int r = (int)(((mapColor >> 16) & 0xFF) * 0.6f);
                                int g = (int)(((mapColor >> 8) & 0xFF) * 0.6f);
                                int b = (int)((mapColor & 0xFF) * 0.6f);
                                int darkenedColor = (r << 16) | (g << 8) | b;
                                
                                frameHits.add(new TerrainSliceHit(exactHitPos, hitFace, mutablePos.immutable(), blockAABB, darkenedColor));
                                hasNewSliceHits = true;
                            }
                        }

                        if (!soundedBlocks.contains(mutablePos)) {
                            soundedBlocks.add(mutablePos.immutable());
                            if (!playedTerrainSound) {
                                playedTerrainSound = true;
                                SoundType soundType = state.getSoundType();
                                level.playLocalSound(
                                        exactHitPos != null ? exactHitPos.x : x + 0.5,
                                        exactHitPos != null ? exactHitPos.y : y + 0.5,
                                        exactHitPos != null ? exactHitPos.z : z + 0.5,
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

                            BlockPos shockwavePos = new BlockPos((int) center.x, y, (int) center.z);
                            
                            double finalX = exactHitPos != null ? exactHitPos.x : shockwavePos.getX() + 0.5;
                            double finalY = exactHitPos != null ? exactHitPos.y : shockwavePos.getY() + 1.0;
                            double finalZ = exactHitPos != null ? exactHitPos.z : shockwavePos.getZ() + 0.5;

                            if (currentShape == HitType.SMASH || currentShape == HitType.SLAM) {
                                // Reset fall speed here, exactly when the shockwave spawns
                                player.setDeltaMovement(player.getDeltaMovement().x, 0.1, player.getDeltaMovement().z);

                                double dropHeight = Math.max(0, startY - player.getY());
                                float radius = 1.5f + (float) dropHeight * 0.5f;

                                PacketDistributor.sendToServer(new C2S_PacketSpawnShockwave(finalX, finalY, finalZ, radius, currentImpactSounds));
                                PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerGroundSlam(shockwavePos));
                            }
                            
                            break;
                        }
                    }
                }
            }
        }

        // Add dynamic surface trail segments for this frame's sweep quad
        if (hasNewSliceHits && !frameHits.isEmpty()) {
            Vector3f[] sweepQuad = new Vector3f[]{lastBase, lastTip, currentTip, currentBase};
            spawnTerrainSlice(player, isLeftHand, frameHits, sweepQuad);
        }
    }

    // Helper

    public static boolean hasHitGround() {
        return hasHitGround;
    }

    public static boolean isCurrentAttackPower() {
        return isCurrentAttackPower;
    }

    public static boolean isEffectivelyAttacking() {
        return isHitboxActive;
    }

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
        
        if (tLastTip == null || tCurrentTip == null) return SwingDirection.ANY;
        Player player = net.dndats.hackersandslashers.client.utils.ClientUtils.getClientPlayer();
        if (player == null) return SwingDirection.ANY;

        Vec3 lookVec = player.getViewVector(1.0f);
        Vec3 rightVec = new Vec3(-lookVec.z, 0, lookVec.x).normalize();
        
        Vector3f moveDir = new Vector3f(tCurrentTip).sub(tLastTip);
        float dot = (float) (moveDir.x * rightVec.x + moveDir.z * rightVec.z);
        
        if (Math.abs(dot) < 0.05f) return SwingDirection.ANY;
        
        lockedDirection = dot > 0 ? SwingDirection.RIGHT : SwingDirection.LEFT;
        return lockedDirection;
    }

    public static double getCurrentRangeMultiplier() {
        return currentRangeMultiplier;
    }

    public static HitType getCurrentAttackShape() {
        return currentShape;
    }

    public static Vector3f slerp(Vector3f start, Vector3f end, Vector3f pivot, float t) {
        Vector3f startRel = new Vector3f(start).sub(pivot);
        Vector3f endRel = new Vector3f(end).sub(pivot);

        float startLen = startRel.length();
        float endLen = endRel.length();

        if (startLen < 0.001f || endLen < 0.001f) {
            return new Vector3f(start).lerp(end, t);
        }

        startRel.normalize();
        endRel.normalize();

        org.joml.Quaternionf rot = new org.joml.Quaternionf().rotationTo(startRel, endRel);
        org.joml.Quaternionf interpRot = new org.joml.Quaternionf().slerp(rot, t);

        Vector3f interpRel = new Vector3f(startRel).rotate(interpRot);

        float interpLen = startLen + (endLen - startLen) * t;
        interpRel.mul(interpLen);

        return new Vector3f(pivot).add(interpRel);
    }

    /**
     * Spawns terrain slice particles by calculating the intersection of the blade's sweep quad
     * with each block face. The resulting segments form a continuous ribbon.
     */
    private static void spawnTerrainSlice(Player player, boolean isLeftHand, List<TerrainSliceHit> hits, Vector3f[] sweepQuad) {
        if (hits.isEmpty()) return;

        net.dndats.hackersandslashers.datapacks.models.WeaponTrailOverride trailOverride = getActiveTrailOverride(player);
        if (trailOverride == null || trailOverride.base_trail == null) return;

        List<TrailSystem.SurfaceTrailSegment> segments = new ArrayList<>();
        for (TerrainSliceHit hit : hits) {
            Vector3f planeP = new Vector3f((float)hit.hitPos.x, (float)hit.hitPos.y, (float)hit.hitPos.z);
            Vector3f planeN = new Vector3f(hit.face.getStepX(), hit.face.getStepY(), hit.face.getStepZ());
            
            List<Vector3f> intersections = getQuadPlaneIntersections(sweepQuad, planeP, planeN);
            if (intersections.size() >= 2) {
                Vector3f p1 = intersections.get(0);
                Vector3f p2 = intersections.get(1);
                
                float maxDistSqr = p1.distanceSquared(p2);
                for (int i = 0; i < intersections.size(); i++) {
                    for (int j = i + 1; j < intersections.size(); j++) {
                        float distSqr = intersections.get(i).distanceSquared(intersections.get(j));
                        if (distSqr > maxDistSqr) {
                            maxDistSqr = distSqr;
                            p1 = intersections.get(i);
                            p2 = intersections.get(j);
                        }
                    }
                }
                
                Vec3[] clipped = clipLineSegmentToFace(new Vec3(p1.x, p1.y, p1.z), new Vec3(p2.x, p2.y, p2.z), hit.blockAABB, hit.face);
                if (clipped != null) {
                    Vector3f segP1 = new Vector3f((float)clipped[0].x, (float)clipped[0].y, (float)clipped[0].z);
                    Vector3f segP2 = new Vector3f((float)clipped[1].x, (float)clipped[1].y, (float)clipped[1].z);
                    segments.add(new TrailSystem.SurfaceTrailSegment(segP1, segP2, planeN, hit.blockColor));
                }
            }
        }

        float sliceThickness = 0.3f;
        boolean isMainHand = (player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT) == isLeftHand;
        net.minecraft.world.item.ItemStack attackItem = isMainHand ? player.getMainHandItem() : player.getOffhandItem();
        net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem.appendSurfaceTrailSegments(player, attackItem, segments, sliceThickness, trailOverride);
    }
    
    private static List<Vector3f> getQuadPlaneIntersections(Vector3f[] quad, Vector3f planeP, Vector3f planeN) {
        List<Vector3f> points = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Vector3f p1 = quad[i];
            Vector3f p2 = quad[(i + 1) % 4];
            Vector3f dir = new Vector3f(p2).sub(p1);
            float denom = planeN.dot(dir);
            if (Math.abs(denom) > 1e-6f) {
                Vector3f pToP1 = new Vector3f(planeP).sub(p1);
                float t = planeN.dot(pToP1) / denom;
                if (t >= 0.0f && t <= 1.0f) {
                    points.add(new Vector3f(p1).add(new Vector3f(dir).mul(t)));
                }
            }
        }
        return points;
    }

    private static Vec3[] clipLineSegmentToFace(Vec3 p1, Vec3 p2, AABB aabb, Direction face) {
        float u0, v0, u1, v1, uMin, uMax, vMin, vMax;

        if (face.getAxis() == Direction.Axis.Z) {
            u0 = (float) p1.x; v0 = (float) p1.y;
            u1 = (float) p2.x; v1 = (float) p2.y;
            uMin = (float) aabb.minX; uMax = (float) aabb.maxX;
            vMin = (float) aabb.minY; vMax = (float) aabb.maxY;
        } else if (face.getAxis() == Direction.Axis.X) {
            u0 = (float) p1.y; v0 = (float) p1.z;
            u1 = (float) p2.y; v1 = (float) p2.z;
            uMin = (float) aabb.minY; uMax = (float) aabb.maxY;
            vMin = (float) aabb.minZ; vMax = (float) aabb.maxZ;
        } else {
            return null;
        }
        
        float du = u1 - u0;
        float dv = v1 - v0;
        float t_start = 0.0f;
        float t_end = 1.0f;

        if (Math.abs(du) > 1e-5f) {
            float tA = (uMin - u0) / du;
            float tB = (uMax - u0) / du;
            t_start = Math.max(t_start, Math.min(tA, tB));
            t_end = Math.min(t_end, Math.max(tA, tB));
        } else if (u0 < uMin || u0 > uMax) {
            return null; 
        }

        if (Math.abs(dv) > 1e-5f) {
            float tA = (vMin - v0) / dv;
            float tB = (vMax - v0) / dv;
            t_start = Math.max(t_start, Math.min(tA, tB));
            t_end = Math.min(t_end, Math.max(tA, tB));
        } else if (v0 < vMin || v0 > vMax) {
            return null;
        }

        if (t_start <= t_end) {
            Vec3 out1 = p1.add((p2.x - p1.x) * t_start, (p2.y - p1.y) * t_start, (p2.z - p1.z) * t_start);
            Vec3 out2 = p1.add((p2.x - p1.x) * t_end, (p2.y - p1.y) * t_end, (p2.z - p1.z) * t_end);
            return new Vec3[]{out1, out2};
        }
        return null;
    }

    private static Direction determineFace(Vec3 exactHitPos, AABB blockAABB) {
        double x = exactHitPos.x;
        double y = exactHitPos.y;
        double z = exactHitPos.z;

        double dlx = Math.abs(x - blockAABB.minX);
        double dhx = Math.abs(x - blockAABB.maxX);
        double dly = Math.abs(y - blockAABB.minY);
        double dhy = Math.abs(y - blockAABB.maxY);
        double dlz = Math.abs(z - blockAABB.minZ);
        double dhz = Math.abs(z - blockAABB.maxZ);

        double min = Math.min(Math.min(Math.min(dlx, dhx), Math.min(dly, dhy)), Math.min(dlz, dhz));

        if (min == dly) return Direction.DOWN;
        if (min == dhy) return Direction.UP;
        if (min == dlz) return Direction.NORTH;
        if (min == dhz) return Direction.SOUTH;
        if (min == dlx) return Direction.WEST;
        if (min == dhx) return Direction.EAST;
        
        return null;
    }

    private static net.dndats.hackersandslashers.datapacks.models.WeaponTrailOverride getActiveTrailOverride(Player player) {
        return getCachedTrailParticle();
    }
}
