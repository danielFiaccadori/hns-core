package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.api.assets.VisualEffects;
import net.dndats.hackersandslashers.assets.particles.effects.trails.SlashTrailParticle;
import net.dndats.hackersandslashers.assets.particles.effects.trails.SlashTrailParticleProvider;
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
import java.util.Set;

public class BladeTracker {

    public static final Vector3f currentMainHandWeaponTipPosition = new Vector3f(0, 0, 0);
    public static final Vector3f currentOffhandWeaponTipPosition = new Vector3f(0, 0, 0);

    private static boolean isAttacking = false;
    private static int attackTicksLeft = 0;
    private static int warmupTicks = 0;
    private static boolean isHitboxActive = false;
    private static boolean hasHitGround = false;

    private static int visualTrailTicks = 0;
    private static final int TRAIL_FADE_EXTENSION = 4;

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
        if (warmupTicks > 0) {
            warmupTicks--;
            if (warmupTicks == 0) {
                isHitboxActive = true;
                captureRotation(player);
            }
            return;
        }

        if (visualTrailTicks > 0) {
            visualTrailTicks--;
        }

        if (isAttacking && isHitboxActive) {
            if (attackTicksLeft > 0) {
                attackTicksLeft--;
            } else {
                isAttacking = false;
                isHitboxActive = false;
                isCurrentAttackPower = false;
            }
        }
    }

    public static void startAttack(LocalPlayer player, String attackName, int delay, int durationTicks, float rangeMultiplier, boolean isPowerAttack, float damageMultiplier) {
        currentShape = AttackShape.fromAttack(attackName);
        if (currentShape == AttackShape.NONE) return;

        BladeTracker.currentRangeMultiplier = rangeMultiplier;

        warmupTicks = delay;

        isHitboxActive = false;
        isAttacking = true;

        isCurrentAttackPower = isPowerAttack;
        currentPowerAttackMultiplier = damageMultiplier;

        attackTicksLeft = durationTicks;
        visualTrailTicks = durationTicks + TRAIL_FADE_EXTENSION;

        PacketDistributor.sendToServer(new C2S_PacketBroadcastAttackTrail(durationTicks, warmupTicks, PlayerHelper.wasLastAttackLeftHanded(player), currentDirection, currentShape));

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

        if (warmupTicks == 0) {
            isHitboxActive = true;
            captureRotation(player);
        }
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
        if (!isAttacking || !isHitboxActive) return;

        float width = (float) (currentShape.width * (currentShape == AttackShape.SWING ? currentRangeMultiplier : 1.0));
        float height = (float) currentShape.height;
        float depth = (float) (currentShape.depth * currentRangeMultiplier);

        double forwardOffset = (depth / 2.0) + 0.5;

        float usedYRot;
        float usedXRot;
        Vec3 usedLookVec;

        if (currentShape == AttackShape.SWING) {
            float currentYRot = player.getYRot();

            float deltaYaw = net.minecraft.util.Mth.wrapDegrees(currentYRot - lockedYRot);

            boolean isValidDrag = false;

            if (currentDirection == SwingDirection.RIGHT) {
                isValidDrag = deltaYaw > 0;
            } else if (currentDirection == SwingDirection.LEFT) {
                isValidDrag = deltaYaw < 0;
            }

            if (isValidDrag) {
                usedYRot = currentYRot;
                usedXRot = player.getXRot();
                usedLookVec = player.getViewVector(partialTick);
            } else {
                usedYRot = lockedYRot;
                usedXRot = lockedXRot;
                usedLookVec = lockedLookVec;
            }

        } else {
            usedYRot = lockedYRot;
            usedXRot = lockedXRot;
            usedLookVec = lockedLookVec;
        }

        Vec3 eyePos = player.getEyePosition(partialTick);
        Vec3 boxCenter = eyePos.add(usedLookVec.scale(forwardOffset));

        AttackBoundingBox attackBox = new AttackBoundingBox(
                boxCenter,
                width, height, depth,
                usedYRot,
                usedXRot
        );

        DebugManager.addDebugOBB(attackBox, 1);
        checkBlockCollisions(player, attackBox, width, height, depth, currentShape);

        double searchRadius = Math.max(width, Math.max(height, depth)) + 2.0;
        List<Entity> candidates = player.level().getEntities(
                player,
                player.getBoundingBox().inflate(searchRadius),
                e -> e instanceof LivingEntity && e != player && e.isAlive() && !e.isSpectator()
        );

        for (Entity candidate : candidates) {
            if (hitEntities.contains(candidate.getId())) continue;

            AttackBoundingBox targetBox = new AttackBoundingBox(candidate.getBoundingBox());

            if (attackBox.intersects(targetBox)) {
                hitEntities.add(candidate.getId());
                PacketDistributor.sendToServer(new C2S_PacketPerformAttack(candidate.getId(), isCurrentAttackPower, currentPowerAttackMultiplier));
            }
        }

        if (!hasTriggeredSweep && currentShape == AttackShape.SWING) {
            checkForSweepTrigger(player);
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

    private static void spawnSlashTrail(LocalPlayer player, AttackBoundingBox box, AttackShape shape) {
        Vec3 center = box.getCenter();
        double x = center.x;
        double y = center.y;
        double z = center.z;

        float size = (float) shape.width * 0.75f;
        float orientation = (shape == AttackShape.OVERHEAD) ? 1.0f : 0.0f;

        if (isHitboxActive) {
            VisualEffects.spawnParticles(
                    player,
                    (thisLevel, ent) -> new SlashTrailParticle(
                            thisLevel,
                            x, y, z,
                            size,
                            orientation,
                            0,
                            SlashTrailParticleProvider.SPRITE_SET,
                            ent
                    )
            );
        }
    }

    private static void triggerSweepingEdge(LocalPlayer player, int level) {
        float damageMultiplier = level * 0.10f;
        float baseDamage = (float) player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        float sweepDamage = baseDamage * damageMultiplier;

        PacketDistributor.sendToServer(new C2S_PacketTriggerSweepAttack(sweepDamage, startYaw));
    }

    private static void checkBlockCollisions(LocalPlayer player, AttackBoundingBox attackBox, float width, float height, float depth, AttackShape currentShape) {
        Level level = player.level();
        Vec3 center = attackBox.getCenter();

        double maxSize = Math.max(width, Math.max(height, depth));

        int minX = Mth.floor(center.x - maxSize);
        int maxX = Mth.ceil(center.x + maxSize);
        int minY = Mth.floor(center.y - maxSize);
        int maxY = Mth.ceil(center.y + maxSize);
        int minZ = Mth.floor(center.z - maxSize);
        int maxZ = Mth.ceil(center.z + maxSize);

        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();

        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    mutablePos.set(x, y, z);
                    BlockState state = level.getBlockState(mutablePos);

                    if (state.isAir() || state.getCollisionShape(level, mutablePos).isEmpty()) continue;

                    AABB blockAABB = state.getCollisionShape(level, mutablePos).bounds().move(x, y, z);
                    AttackBoundingBox blockBox = new AttackBoundingBox(blockAABB);

                    if (attackBox.intersects(blockBox)) {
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

                            BlockPos shockwavePos = new BlockPos((int) attackBox.getCenter().x, y, (int) attackBox.getCenter().z);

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
        return isHitboxActive || (visualTrailTicks > 0 && warmupTicks == 0);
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
