package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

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

public class BladeTracker {

    public static final Vector3f currentMainHandWeaponTipPosition = new Vector3f(0, 0, 0);
    public static final Vector3f currentOffhandWeaponTipPosition = new Vector3f(0, 0, 0);

    private static Vector3f lastBase = null;
    private static Vector3f lastTip = null;
    private static Vector3f currentBase = null;
    private static Vector3f currentTip = null;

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

    private static AttackShape currentShape = AttackShape.SWING;
    private static SwingDirection currentDirection = SwingDirection.ANY;

    private static double currentRangeMultiplier = 1.0;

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

    public static void updateBladePositions(Vector3f base, Vector3f tip) {
        if (!isHitboxActive) return;

        if (currentBase != null) {
            lastBase = currentBase;
            lastTip = currentTip;
        } else {
            // First frame
            lastBase = base;
            lastTip = tip;
        }
        currentBase = base;
        currentTip = tip;
    }

    /**
     * Starts an attack window, activating the hitbox and visual trails.
     */
    public static void startAttackWindow(LocalPlayer player, String attackName, float rangeMultiplier, boolean isPowerAttack, float damageMultiplier) {
        currentShape = AttackShape.fromAttack(attackName);
        if (currentShape == AttackShape.NONE) return;

        BladeTracker.currentRangeMultiplier = rangeMultiplier;

        isHitboxActive = true;
        isCurrentAttackPower = isPowerAttack;
        currentPowerAttackMultiplier = damageMultiplier;

        lastBase = null;
        lastTip = null;
        currentBase = null;
        currentTip = null;

        PacketDistributor.sendToServer(new C2S_PacketBroadcastAttackTrail(true, PlayerHelper.wasLastAttackLeftHanded(player), currentDirection, currentShape));

        hitEntities.clear();
        hasHitGround = false;

        startY = player.getY();
        startYaw = player.getYRot();

        String lower = attackName.toLowerCase();

        if (currentShape == AttackShape.SWING) {
            if (lower.contains("right")) {
                currentDirection = SwingDirection.RIGHT;
            } else if (lower.contains("left")) {
                currentDirection = SwingDirection.LEFT;
            } else {
                currentDirection = SwingDirection.LEFT;
            }
        } else {
            currentDirection = SwingDirection.ANY;
        }

        captureRotation(player);
    }

    /**
     * Stops the current attack window, deactivating the hitbox and visual trails.
     */
    public static void stopAttackWindow() {
        if (!isHitboxActive) return;
        isHitboxActive = false;
        
        LocalPlayer player = net.minecraft.client.Minecraft.getInstance().player;
        if (player != null && currentShape == AttackShape.SWING) {
            int sweepLevel = player.getMainHandItem().getEnchantmentLevel(player.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SWEEPING_EDGE));
            if (sweepLevel > 0) {
                triggerSweepingEdge(player, sweepLevel);
            }
        }
        
        lastBase = null;
        lastTip = null;
        currentBase = null;
        currentTip = null;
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

    public enum AttackShape {
        SWING(3.0, 1.0, 1.5, 1.0),
        THRUST(0.5, 0.5, 3.0, 2.0),
        OVERHEAD(1.0, 3.0, 2.0, 1.5),
        NONE(0, 0, 0, 0);

        public final double width;
        public final double height;
        public final double depth;
        public final double forwardOffset;

        AttackShape(double width, double height, double depth, double forwardOffset) {
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.forwardOffset = forwardOffset;
        }

        public static AttackShape fromAttack(String attackName) {
            String lower = attackName.toLowerCase();
            if (lower.contains("thrust")) return THRUST;
            if (lower.contains("swing")) return SWING;
            if (lower.contains("overhead") || lower.contains("slam")) return OVERHEAD;
            return NONE;
        }
    }

    public static void update(LocalPlayer player, float partialTick) {
        if (!isHitboxActive) return;
        if (lastBase == null || lastTip == null || currentBase == null || currentTip == null) return;

        if (currentShape == AttackShape.THRUST) {
            updateThrust(player);
            return;
        }

        double minX = Math.min(Math.min(lastBase.x, lastTip.x), Math.min(currentBase.x, currentTip.x));
        double minY = Math.min(Math.min(lastBase.y, lastTip.y), Math.min(currentBase.y, currentTip.y));
        double minZ = Math.min(Math.min(lastBase.z, lastTip.z), Math.min(currentBase.z, currentTip.z));
        double maxX = Math.max(Math.max(lastBase.x, lastTip.x), Math.max(currentBase.x, currentTip.x));
        double maxY = Math.max(Math.max(lastBase.y, lastTip.y), Math.max(currentBase.y, currentTip.y));
        double maxZ = Math.max(Math.max(lastBase.z, lastTip.z), Math.max(currentBase.z, currentTip.z));

        AABB attackBox = new AABB(minX, minY, minZ, maxX, maxY, maxZ);

        DebugManager.addDebugQuad(lastBase, lastTip, currentTip, currentBase, 2);

        checkBlockCollisions(player, attackBox, currentShape);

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

            // Expanded Hitbox: Check the volume between the player's eyes and the blade sweep
            if (!hit) {
                Vec3 eye = new Vec3(player.getX(), player.getY() + player.getEyeHeight(), player.getZ());
                for (int i = 0; i <= steps; i++) {
                    float t = i / (float)steps;
                    Vector3f baseInterp = slerp(lastBase, currentBase, pivot, t);
                    Vector3f tipInterp = slerp(lastTip, currentTip, pivot, t);
                    
                    Vec3 vBase = new Vec3(baseInterp.x, baseInterp.y, baseInterp.z);
                    Vec3 vTip = new Vec3(tipInterp.x, tipInterp.y, tipInterp.z);
                    Vec3 vMid = vBase.lerp(vTip, 0.5);

                    Optional<Vec3> clipBase = targetBox.clip(eye, vBase);
                    Optional<Vec3> clipTip = targetBox.clip(eye, vTip);
                    Optional<Vec3> clipMid = targetBox.clip(eye, vMid);

                    if (clipBase.isPresent()) {
                        hit = true; exactHitPos = clipBase.get(); break;
                    } else if (clipTip.isPresent()) {
                        hit = true; exactHitPos = clipTip.get(); break;
                    } else if (clipMid.isPresent()) {
                        hit = true; exactHitPos = clipMid.get(); break;
                    }

                    net.dndats.hackersandslashers.debug.DebugManager.addDebugLine(
                            new Vector3f((float)eye.x, (float)eye.y, (float)eye.z), baseInterp, 2);
                    net.dndats.hackersandslashers.debug.DebugManager.addDebugLine(
                            new Vector3f((float)eye.x, (float)eye.y, (float)eye.z), tipInterp, 2);
                }
            }

            if (hit) {
                hitEntities.add(candidate.getId());
                if (exactHitPos != null) {
                    PacketDistributor.sendToServer(new C2S_PacketPerformAttack(candidate.getId(), isCurrentAttackPower, currentPowerAttackMultiplier, true, exactHitPos.x, exactHitPos.y, exactHitPos.z));
                } else {
                    PacketDistributor.sendToServer(new C2S_PacketPerformAttack(candidate.getId(), isCurrentAttackPower, currentPowerAttackMultiplier, false, 0, 0, 0));
                }
            }
        }
    }

    /**
     * Thrust-specific hit detection using an OBB (Oriented Bounding Box) aligned to the weapon axis.
     * Derives orientation from the actual base→tip positions of the rendered weapon model,
     * so the hitbox follows the exact direction of the stab animation.
     */
    private static void updateThrust(LocalPlayer player) {
        float obbWidth  = (float) (currentShape.width  * currentRangeMultiplier);
        float obbHeight = (float) (currentShape.height  * currentRangeMultiplier);
        float obbDepth  = (float) (currentShape.depth  * currentRangeMultiplier);

        Vector3f halfSize = new Vector3f(obbWidth / 2f, obbHeight / 2f, obbDepth / 2f);
        
        Vector3f lastCenter = new Vector3f(lastBase).lerp(lastTip, 0.5f);
        Vector3f currentCenter = new Vector3f(currentBase).lerp(currentTip, 0.5f);

        float maxExtent = Math.max(obbWidth, Math.max(obbHeight, obbDepth)) / 2f + 0.5f;
        
        double minX = Math.min(lastCenter.x, currentCenter.x) - maxExtent;
        double minY = Math.min(lastCenter.y, currentCenter.y) - maxExtent;
        double minZ = Math.min(lastCenter.z, currentCenter.z) - maxExtent;
        double maxX = Math.max(lastCenter.x, currentCenter.x) + maxExtent;
        double maxY = Math.max(lastCenter.y, currentCenter.y) + maxExtent;
        double maxZ = Math.max(lastCenter.z, currentCenter.z) + maxExtent;

        AABB broadPhaseBox = new AABB(minX, minY, minZ, maxX, maxY, maxZ);

        checkBlockCollisions(player, broadPhaseBox, currentShape);

        List<Entity> candidates = player.level().getEntities(
                player,
                broadPhaseBox,
                e -> e instanceof LivingEntity && e != player && e.isAlive() && !e.isSpectator()
        );

        float distance = lastCenter.distance(currentCenter);
        int steps = Math.max(1, (int) (distance / 0.15f));

        for (Entity candidate : candidates) {
            if (hitEntities.contains(candidate.getId())) continue;

            AttackBoundingBox entityOBB = new AttackBoundingBox(candidate.getBoundingBox().inflate(0.15));

            boolean hit = false;

            for (int i = 0; i <= steps; i++) {
                float t = i / (float)steps;
                Vector3f baseInterp = new Vector3f(lastBase).lerp(currentBase, t);
                Vector3f tipInterp = new Vector3f(lastTip).lerp(currentTip, t);

                Vector3f weaponAxis = new Vector3f(tipInterp).sub(baseInterp);
                float weaponLength = weaponAxis.length();
                if (weaponLength < 0.001f) continue;
                weaponAxis.normalize();

                Vector3f obbCenter = new Vector3f(baseInterp).lerp(tipInterp, 0.5f);
                Vector3f forward = new Vector3f(weaponAxis);
                Vector3f worldUp = new Vector3f(0, 1, 0);

                if (Math.abs(forward.dot(worldUp)) > 0.99f) {
                    worldUp.set(0, 0, 1);
                }

                Vector3f right = new Vector3f(worldUp).cross(forward).normalize();
                Vector3f up = new Vector3f(forward).cross(right).normalize();

                org.joml.Matrix3f obbRotation = new org.joml.Matrix3f();
                obbRotation.setColumn(0, right);
                obbRotation.setColumn(1, up);
                obbRotation.setColumn(2, forward);

                Vec3 center = new Vec3(obbCenter.x, obbCenter.y, obbCenter.z);
                AttackBoundingBox thrustOBB = new AttackBoundingBox(center, halfSize, obbRotation);

                if (i == steps) {
                    DebugManager.addDebugOBB(center, halfSize, obbRotation, 2);
                }

                if (thrustOBB.intersects(entityOBB)) {
                    hit = true;
                    break;
                }
            }

            if (hit) {
                hitEntities.add(candidate.getId());
                Vec3 entCenter = candidate.getBoundingBox().getCenter();
                PacketDistributor.sendToServer(new C2S_PacketPerformAttack(candidate.getId(), isCurrentAttackPower, currentPowerAttackMultiplier, true, entCenter.x, entCenter.y, entCenter.z));
            }
        }
    }



    private static void triggerSweepingEdge(LocalPlayer player, int level) {
        float damageMultiplier = level * 0.10f;
        float baseDamage = (float) player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        float sweepDamage = baseDamage * damageMultiplier;

        PacketDistributor.sendToServer(new C2S_PacketTriggerSweepAttack(sweepDamage, player.getYRot()));
    }

    private static void checkBlockCollisions(LocalPlayer player, AABB attackBox, AttackShape currentShape) {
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

                            if (currentShape.equals(AttackShape.OVERHEAD)) {
                                // Reset fall speed here, exactly when the shockwave spawns
                                player.setDeltaMovement(player.getDeltaMovement().x, 0.1, player.getDeltaMovement().z);

                                double dropHeight = Math.max(0, startY - player.getY());
                                float radius = 1.5f + (float) dropHeight * 0.5f;

                                PacketDistributor.sendToServer(new C2S_PacketSpawnShockwave(finalX, finalY, finalZ, radius));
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

    public static boolean isEffectivelyAttacking() {
        return isHitboxActive;
    }

    public static SwingDirection getCurrentSwingDirection() {
        return currentDirection;
    }

    public static double getCurrentRangeMultiplier() {
        return currentRangeMultiplier;
    }

    public static AttackShape getCurrentAttackShape() {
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
