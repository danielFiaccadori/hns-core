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

    private static boolean isHitboxActive = false;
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

        hasTriggeredSweep = false;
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
            
            for (int i = 0; i <= steps; i++) {
                float t = i / (float)steps;
                Vector3f baseInterp = new Vector3f(lastBase).lerp(currentBase, t);
                Vector3f tipInterp = new Vector3f(lastTip).lerp(currentTip, t);
                
                Optional<Vec3> clip = targetBox.clip(new Vec3(baseInterp.x, baseInterp.y, baseInterp.z), new Vec3(tipInterp.x, tipInterp.y, tipInterp.z));
                if (clip.isPresent()) {
                    hit = true;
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
                        break;
                    }
                }
            }

            if (hit) {
                hitEntities.add(candidate.getId());                
                PacketDistributor.sendToServer(new C2S_PacketPerformAttack(candidate.getId(), isCurrentAttackPower, currentPowerAttackMultiplier));
            }
        }

        if (!hasTriggeredSweep && currentShape == AttackShape.SWING) {
            checkForSweepTrigger(player);
        }
    }

    /**
     * Thrust-specific hit detection using an OBB (Oriented Bounding Box) aligned to the weapon axis.
     * Derives orientation from the actual base→tip positions of the rendered weapon model,
     * so the hitbox follows the exact direction of the stab animation.
     */
    private static void updateThrust(LocalPlayer player) {
        // Build the weapon axis from base → tip
        Vector3f weaponAxis = new Vector3f(currentTip).sub(currentBase);
        float weaponLength = weaponAxis.length();
        if (weaponLength < 0.001f) return;
        weaponAxis.normalize();

        // OBB dimensions from AttackShape.THRUST, scaled by range multiplier
        float obbWidth  = (float) (currentShape.width  * currentRangeMultiplier);
        float obbHeight = (float) (currentShape.height  * currentRangeMultiplier);
        float obbDepth  = (float) (currentShape.depth  * currentRangeMultiplier);
        float forwardOffset = (float) (currentShape.forwardOffset * currentRangeMultiplier);

        // Center: midpoint of the weapon, so the OBB envelops the weapon instead of starting at the tip
        Vector3f obbCenter = new Vector3f(currentBase).lerp(currentTip, 0.5f);

        // Build orientation matrix: forward = weapon axis, up ≈ world Y, right = cross
        Vector3f forward = new Vector3f(weaponAxis);
        Vector3f worldUp = new Vector3f(0, 1, 0);

        // Handle degenerate case where weapon points straight up/down
        if (Math.abs(forward.dot(worldUp)) > 0.99f) {
            worldUp.set(0, 0, 1);
        }

        Vector3f right = new Vector3f(worldUp).cross(forward).normalize();
        Vector3f up = new Vector3f(forward).cross(right).normalize();

        // Matrix3f columns: [right, up, forward]
        org.joml.Matrix3f obbRotation = new org.joml.Matrix3f();
        obbRotation.setColumn(0, right);
        obbRotation.setColumn(1, up);
        obbRotation.setColumn(2, forward);

        Vector3f halfSize = new Vector3f(obbWidth / 2f, obbHeight / 2f, obbDepth / 2f);
        Vec3 center = new Vec3(obbCenter.x, obbCenter.y, obbCenter.z);

        AttackBoundingBox thrustOBB = new AttackBoundingBox(center, halfSize, obbRotation);

        // Debug rendering
        DebugManager.addDebugOBB(center, halfSize, obbRotation, 2);

        // Broad-phase: AABB enclosing the OBB for entity query
        float maxExtent = Math.max(obbWidth, Math.max(obbHeight, obbDepth)) / 2f + 0.5f;
        AABB broadPhaseBox = new AABB(
                center.x - maxExtent, center.y - maxExtent, center.z - maxExtent,
                center.x + maxExtent, center.y + maxExtent, center.z + maxExtent
        );

        checkBlockCollisions(player, broadPhaseBox, currentShape);

        List<Entity> candidates = player.level().getEntities(
                player,
                broadPhaseBox,
                e -> e instanceof LivingEntity && e != player && e.isAlive() && !e.isSpectator()
        );

        for (Entity candidate : candidates) {
            if (hitEntities.contains(candidate.getId())) continue;

            AttackBoundingBox entityOBB = new AttackBoundingBox(candidate.getBoundingBox().inflate(0.15));

            if (thrustOBB.intersects(entityOBB)) {
                hitEntities.add(candidate.getId());
                PacketDistributor.sendToServer(new C2S_PacketPerformAttack(candidate.getId(), isCurrentAttackPower, currentPowerAttackMultiplier));
            }
        }
    }

    private static void checkForSweepTrigger(LocalPlayer player) {
        int sweepLevel = player.getMainHandItem().getEnchantmentLevel(player.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SWEEPING_EDGE));

        if (sweepLevel == 0) return;

        float currentYaw = player.getYRot();
        float deltaYaw = net.minecraft.util.Mth.wrapDegrees(currentYaw - startYaw);

        boolean isMovingWithAttack = false;
        float threshold = 15.0f;

        if (currentDirection == SwingDirection.RIGHT) {
            if (deltaYaw > threshold) isMovingWithAttack = true;
        } else if (currentDirection == SwingDirection.LEFT) {
            if (deltaYaw < -threshold) isMovingWithAttack = true;
        }

        if (isMovingWithAttack) {
            hasTriggeredSweep = true;
            triggerSweepingEdge(player, sweepLevel);
        }
    }

    private static void triggerSweepingEdge(LocalPlayer player, int level) {
        float damageMultiplier = level * 0.10f;
        float baseDamage = (float) player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        float sweepDamage = baseDamage * damageMultiplier;

        PacketDistributor.sendToServer(new C2S_PacketTriggerSweepAttack(sweepDamage, startYaw));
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
                    
                    boolean hitBlock = false;
                    for (int i = 0; i <= steps; i++) {
                        float t = i / (float)steps;
                        Vector3f baseInterp = new Vector3f(lastBase).lerp(currentBase, t);
                        Vector3f tipInterp = new Vector3f(lastTip).lerp(currentTip, t);
                        if (blockAABB.clip(new Vec3(baseInterp.x, baseInterp.y, baseInterp.z), new Vec3(tipInterp.x, tipInterp.y, tipInterp.z)).isPresent()) {
                            hitBlock = true;
                            break;
                        }
                    }
                    if (!hitBlock) {
                        for (int i = 0; i <= lenSteps; i++) {
                            float t = i / (float)lenSteps;
                            Vector3f lastInterp = new Vector3f(lastBase).lerp(lastTip, t);
                            Vector3f currentInterp = new Vector3f(currentBase).lerp(currentTip, t);
                            if (blockAABB.clip(new Vec3(lastInterp.x, lastInterp.y, lastInterp.z), new Vec3(currentInterp.x, currentInterp.y, currentInterp.z)).isPresent()) {
                                hitBlock = true;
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

                            if (currentShape.equals(AttackShape.OVERHEAD)) {
                                PacketDistributor.sendToServer(new C2S_PacketSpawnShockwave(shockwavePos));
                            }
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
}
