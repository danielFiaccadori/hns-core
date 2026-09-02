package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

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
import net.minecraft.client.player.LocalPlayer;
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
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.enchantment.Enchantments;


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
    private static double startY;
    private static boolean hasHitGround = false;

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
    private static String cachedTrailParticle = null;

    public static void cacheAttackVisuals(boolean isBothHands, String trailParticle) {
        cachedIsBothHands = isBothHands;
        cachedTrailParticle = trailParticle;
    }

    public static boolean isCachedBothHands() {
        return cachedIsBothHands;
    }

    public static String getCachedTrailParticle() {
        return cachedTrailParticle;
    }

    private static final Set<Integer> hitEntities = new HashSet<>();

    private static void captureRotation(LocalPlayer player) {
        if (player == null) return;
        lockedYRot = player.getYRot();
        lockedXRot = player.getXRot();
        lockedLookVec = player.getViewVector(1.0f);
    }

    public static void tick(LocalPlayer player) {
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
    public static String currentImpactSound = null;

    public static void startAttackWindow(LocalPlayer player, HitType hitType, float rangeMultiplier, boolean isPowerAttack, float damageMultiplier, String impactSound) {
        currentShape = hitType;
        if (currentShape == HitType.NONE) return;

        BladeTracker.currentRangeMultiplier = rangeMultiplier;

        isHitboxActive = true;
        isCurrentAttackPower = isPowerAttack;
        currentPowerAttackMultiplier = damageMultiplier;
        currentImpactSound = impactSound;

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
        if (Minecraft.getInstance().player != null) {
            net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager.clearCollisionModifier(Minecraft.getInstance().player);
            // Seal current trails so the next attack creates a fresh, independent trail instance
            TrailSystem.sealCurrentTrails(Minecraft.getInstance().player.getId());
        }
        
        LocalPlayer player = Minecraft.getInstance().player;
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

    public static void update(LocalPlayer player, float partialTick) {
        if (!isHitboxActive) return;

        if (lastBaseMain != null && lastTipMain != null && currentBaseMain != null && currentTipMain != null) {
            if (currentShape == HitType.THRUST || currentShape == HitType.SMASH || currentShape == HitType.SLAM) {
                processFixedAABBHitbox(player, lastBaseMain, lastTipMain, currentBaseMain, currentTipMain, false);
            } else {
                processBladeCollision(player, lastBaseMain, lastTipMain, currentBaseMain, currentTipMain, false);
            }
        }

        if (lastBaseOff != null && lastTipOff != null && currentBaseOff != null && currentTipOff != null) {
            if (currentShape == HitType.THRUST || currentShape == HitType.SMASH || currentShape == HitType.SLAM) {
                processFixedAABBHitbox(player, lastBaseOff, lastTipOff, currentBaseOff, currentTipOff, true);
            } else {
                processBladeCollision(player, lastBaseOff, lastTipOff, currentBaseOff, currentTipOff, true);
            }
        }
    }

    private static void processBladeCollision(LocalPlayer player, Vector3f lastBase, Vector3f lastTip, Vector3f currentBase, Vector3f currentTip, boolean isLeftHand) {

        double minX = Math.min(Math.min(lastBase.x, lastTip.x), Math.min(currentBase.x, currentTip.x));
        double minY = Math.min(Math.min(lastBase.y, lastTip.y), Math.min(currentBase.y, currentTip.y));
        double minZ = Math.min(Math.min(lastBase.z, lastTip.z), Math.min(currentBase.z, currentTip.z));
        double maxX = Math.max(Math.max(lastBase.x, lastTip.x), Math.max(currentBase.x, currentTip.x));
        double maxY = Math.max(Math.max(lastBase.y, lastTip.y), Math.max(currentBase.y, currentTip.y));
        double maxZ = Math.max(Math.max(lastBase.z, lastTip.z), Math.max(currentBase.z, currentTip.z));

        AABB attackBox = new AABB(minX, minY, minZ, maxX, maxY, maxZ);


        checkBlockCollisions(player, attackBox, currentShape, lastBase, lastTip, currentBase, currentTip);

        List<Entity> candidates = player.level().getEntities(
                player,
                attackBox.inflate(0.5),
                e -> e instanceof LivingEntity && e != player && e.isAlive() && !e.isSpectator()
        );

        float distance = lastTip.distance(currentTip);
        int steps = Math.max(3, (int) (distance / 0.15f));

        float length = currentBase.distance(currentTip);
        int lenSteps = Math.max(3, (int) (length / 0.15f));

        for (Entity candidate : candidates) {
            if (hitEntities.contains(candidate.getId())) continue;

            AABB targetBox = candidate.getBoundingBox().inflate(0.1);

            boolean hit = false;
            Vec3 exactHitPos = null;
            
            Vector3f pivot = new Vector3f((float)player.getX(), (float)player.getY() + player.getEyeHeight() - 0.2f, (float)player.getZ());
            for (int i = 0; i <= steps; i++) {
                float t = i / (float)steps;
                Vector3f baseInterp = slerp(lastBase, currentBase, pivot, t);
                Vector3f tipInterp = slerp(lastTip, currentTip, pivot, t);
                
                Optional<Vec3> clip = targetBox.clip(new Vec3(baseInterp.x, baseInterp.y, baseInterp.z), new Vec3(tipInterp.x, tipInterp.y, tipInterp.z));
                if (clip.isPresent()) {
                    hit = true;
                    exactHitPos = clip.get();
                    break;
                }
            }
            
            if (!hit) {
                for (int i = 0; i <= lenSteps; i++) {
                    float t = i / (float)lenSteps;
                    Vector3f lastInterp = new Vector3f(lastBase).lerp(lastTip, t);
                    Vector3f currentInterp = new Vector3f(currentBase).lerp(currentTip, t);
                    Optional<Vec3> clip = targetBox.clip(new Vec3(lastInterp.x, lastInterp.y, lastInterp.z), new Vec3(currentInterp.x, currentInterp.y, currentInterp.z));
                    if (clip.isPresent()) {
                        hit = true;
                        exactHitPos = clip.get();
                        break;
                    }
                }
            }


            if (hit) {
                hitEntities.add(candidate.getId());
                if (exactHitPos != null) {
                    PacketDistributor.sendToServer(new C2S_PacketPerformAttack(candidate.getId(), isCurrentAttackPower, currentPowerAttackMultiplier, true, exactHitPos.x, exactHitPos.y, exactHitPos.z, currentShape, 0, 0, 0, currentImpactSound));
                    
                    TrailSystem.TrailInstance activeTrail = TrailSystem.cloneLastTrail(player.getId(), isLeftHand);
                    if (activeTrail != null) {
                        Vector3f moveDir = new Vector3f(currentTip).sub(lastTip);
                        float trailLength = currentBase.distance(currentTip);
                        TrailSystem.spawnImpactParticle(
                            new Vector3f((float)exactHitPos.x, (float)exactHitPos.y, (float)exactHitPos.z),
                            moveDir,
                            trailLength,
                            activeTrail.color,
                            activeTrail.isMirrored,
                            activeTrail.isLeftHand,
                            activeTrail.trailId
                        );
                    }
                } else {
                    PacketDistributor.sendToServer(new C2S_PacketPerformAttack(candidate.getId(), isCurrentAttackPower, currentPowerAttackMultiplier, false, 0, 0, 0, currentShape, 0, 0, 0, currentImpactSound));
                }

                if (net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager.getCollisionModifier(player) == net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager.CollisionModifierType.SOLID) {
                    player.setDeltaMovement(0, player.getDeltaMovement().y, 0);
                    player.hasImpulse = true;
                    net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager.clearCollisionModifier(player);
                }
            }
        }
    }

    /**
     * Fixed AABB hit detection for THRUST and SMASH.
     * Uses movement physics to determine which 'chapa' (face) hit the entity.
     */
    private static void processFixedAABBHitbox(LocalPlayer player, Vector3f lastBase, Vector3f lastTip, Vector3f currentBase, Vector3f currentTip, boolean isLeftHand) {
        Vector3f weaponAxis = new Vector3f(currentTip).sub(currentBase);
        float weaponLength = weaponAxis.length();
        if (weaponLength < 0.001f) return;
        weaponAxis.normalize();
        
        float obbWidth  = (float) (currentShape.width * currentRangeMultiplier) / 2f;
        float obbHeight = (float) (currentShape.height * currentRangeMultiplier) / 2f;
        float obbDepth  = weaponLength / 2f;
        
        Vector3f halfSize = new Vector3f(obbWidth, obbHeight, obbDepth);
        Vector3f obbCenter = new Vector3f(currentBase).lerp(currentTip, 0.5f);
        
        Vector3f forward = new Vector3f(weaponAxis);
        Vector3f worldUp = new Vector3f(0, 1, 0);
        if (Math.abs(forward.dot(worldUp)) > 0.99f) worldUp.set(0, 0, 1);
        Vector3f right = new Vector3f(worldUp).cross(forward).normalize();
        Vector3f up = new Vector3f(forward).cross(right).normalize();
        
        org.joml.Matrix3f obbRotation = new org.joml.Matrix3f();
        obbRotation.setColumn(0, right);
        obbRotation.setColumn(1, up);
        obbRotation.setColumn(2, forward);
        
        Vec3 centerVec = new Vec3(obbCenter.x, obbCenter.y, obbCenter.z);
        AttackBoundingBox bladeOBB = new AttackBoundingBox(centerVec, halfSize, obbRotation);
        
        // Show in debug mode
        if (net.dndats.hackersandslashers.config.ClientConfig.DEBUG_MOB_DETECTION.get()) {
            net.dndats.hackersandslashers.debug.DebugManager.addDebugOBB(centerVec, halfSize, obbRotation, 2);
        }
        
        float maxExtent = Math.max(obbWidth, Math.max(obbHeight, obbDepth)) + 0.5f;
        AABB broadPhaseBox = new AABB(
            obbCenter.x - maxExtent, obbCenter.y - maxExtent, obbCenter.z - maxExtent,
            obbCenter.x + maxExtent, obbCenter.y + maxExtent, obbCenter.z + maxExtent
        );
        
        checkBlockCollisions(player, broadPhaseBox, currentShape, lastBase, lastTip, currentBase, currentTip);
        
        List<Entity> candidates = player.level().getEntities(
                player,
                broadPhaseBox,
                e -> e instanceof LivingEntity && e != player && e.isAlive() && !e.isSpectator()
        );
        
        Vector3f moveDir = new Vector3f(currentTip).sub(lastTip);
        if (moveDir.lengthSquared() < 0.0001f) {
            Vec3 view = player.getViewVector(1.0f);
            moveDir = new Vector3f((float)view.x, (float)view.y, (float)view.z);
        }
        moveDir.normalize();
        
        for (Entity candidate : candidates) {
            if (hitEntities.contains(candidate.getId())) continue;
            
            AttackBoundingBox entityOBB = new AttackBoundingBox(candidate.getBoundingBox().inflate(0.15));
            if (!bladeOBB.intersects(entityOBB)) continue;
            
            Vector3f diff = new Vector3f(
                    (float)candidate.getX() - obbCenter.x,
                    (float)(candidate.getY() + candidate.getBbHeight()/2f) - obbCenter.y,
                    (float)candidate.getZ() - obbCenter.z
            );
            
            if (diff.lengthSquared() > 0.0001f) {
                diff.normalize();
            }
            
            float dot = diff.dot(moveDir);
            
            // "utilizar a mesma lógica de física do movimento... para detectar a chapa"
            // Se Math.abs(dot) for maior que ~0.5, significa que a entidade está no cone de colisão 
            // frontal/traseiro em relação à direção do movimento da espada, ignorando hits laterais
            // que apenas rasparam a lâmina.
            boolean isHitValid = Math.abs(dot) > 0.45f;
            
            if (isHitValid) {
                hitEntities.add(candidate.getId());
                Vec3 entCenter = candidate.getBoundingBox().getCenter();
                PacketDistributor.sendToServer(new C2S_PacketPerformAttack(candidate.getId(), isCurrentAttackPower, currentPowerAttackMultiplier, true, entCenter.x, entCenter.y, entCenter.z, currentShape, moveDir.x, moveDir.y, moveDir.z, currentImpactSound));
                
                TrailSystem.TrailInstance activeTrail = TrailSystem.cloneLastTrail(player.getId(), isLeftHand);
                if (activeTrail != null) {
                    float trailLength = currentBase.distance(currentTip);
                    TrailSystem.spawnImpactParticle(
                        new Vector3f((float)entCenter.x, (float)entCenter.y, (float)entCenter.z),
                        moveDir,
                        trailLength,
                        activeTrail.color,
                        activeTrail.isMirrored,
                        activeTrail.isLeftHand,
                        activeTrail.trailId
                    );
                }
                
                if (net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager.getCollisionModifier(player) == net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager.CollisionModifierType.SOLID) {
                    player.setDeltaMovement(0, player.getDeltaMovement().y, 0);
                    player.hasImpulse = true;
                    net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager.clearCollisionModifier(player);
                }
            }
        }
    }



    private static void triggerSweepingEdge(LocalPlayer player, int level) {
        float damageMultiplier = level * 0.10f;
        float baseDamage = (float) player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float sweepDamage = baseDamage * damageMultiplier;

        PacketDistributor.sendToServer(new C2S_PacketTriggerSweepAttack(sweepDamage, player.getYRot()));
    }

    private static void checkBlockCollisions(LocalPlayer player, AABB attackBox, HitType currentShape, Vector3f lastBase, Vector3f lastTip, Vector3f currentBase, Vector3f currentTip) {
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
                        Vector3f baseInterp = slerp(lastBase, currentBase, pivot, t);
                        Vector3f tipInterp = slerp(lastTip, currentTip, pivot, t);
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
                        if (player.getRandom().nextFloat() < 0.3f) {
                            level.addParticle(
                                    new BlockParticleOption(ParticleTypes.BLOCK, state),
                                    x + 0.5 + (player.getRandom().nextDouble() - 0.5) * 0.5,
                                    y + 0.5 + (player.getRandom().nextDouble() - 0.5) * 0.5,
                                    z + 0.5 + (player.getRandom().nextDouble() - 0.5) * 0.5,
                                    0, 0.25, 0
                            );

                        }

                        if (!hasHitGround) {
                            hasHitGround = true;

                            BlockPos shockwavePos = new BlockPos((int) center.x, y, (int) center.z);
                            
                            double finalX = exactHitPos != null ? exactHitPos.x : shockwavePos.getX() + 0.5;
                            double finalY = exactHitPos != null ? exactHitPos.y : shockwavePos.getY() + 1.0;
                            double finalZ = exactHitPos != null ? exactHitPos.z : shockwavePos.getZ() + 0.5;

                            if (currentShape == HitType.SMASH) {
                                // Reset fall speed here, exactly when the shockwave spawns
                                player.setDeltaMovement(player.getDeltaMovement().x, 0.1, player.getDeltaMovement().z);

                                double dropHeight = Math.max(0, startY - player.getY());
                                float radius = 1.5f + (float) dropHeight * 0.5f;

                                PacketDistributor.sendToServer(new C2S_PacketSpawnShockwave(finalX, finalY, finalZ, radius, currentImpactSound));
                                PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerGroundSlam(shockwavePos));
                            }
                            
                            break;
                        }
                    }
                }
            }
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
        LocalPlayer player = Minecraft.getInstance().player;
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
}
