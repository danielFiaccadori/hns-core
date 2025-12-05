package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.hackersandslashers.common.network.packets.C2S_PacketHitboxAttack;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class BladeTracker {

    private static boolean isAttacking = false;
    private static int attackTicksLeft = 0;

    private static float lockedYRot = 0f;
    private static float lockedXRot = 0f;
    private static Vec3 lockedLookVec = Vec3.ZERO;

    private static AttackShape currentShape = AttackShape.SWING;
    private static SwingDirection currentDirection = SwingDirection.ANY;

    private static double currentRangeMultiplier = 1.0;

    private static final Set<Integer> hitEntities = new HashSet<>();

    public static void startAttack(LocalPlayer player, String attackName, int durationTicks) {
        currentShape = AttackShape.fromAttack(attackName);
        if (currentShape == AttackShape.NONE) return;

        isAttacking = true;
        attackTicksLeft = durationTicks;
        hitEntities.clear();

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

        lockedYRot = player.getYRot();
        lockedXRot = player.getXRot();
        lockedLookVec = player.getViewVector(1.0f);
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
            if (lower.contains("overhead")) return OVERHEAD;
            return NONE;
        }
    }

    public static void update(LocalPlayer player, float partialTick) {
        if (isAttacking) {
            if (attackTicksLeft-- <= 0) {
                isAttacking = false;
            }
        }

        if (!isAttacking) return;

        float width = (float) currentShape.width;
        float height = (float) currentShape.height;
        float depth = (float) (currentShape.depth * currentRangeMultiplier);
        double forwardOffset = currentShape.forwardOffset * currentRangeMultiplier;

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
                PacketDistributor.sendToServer(new C2S_PacketHitboxAttack(candidate.getId()));
            }
        }
    }

}