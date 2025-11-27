package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.hackersandslashers.datapacks.WeaponComboStep;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public class BladeTracker {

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
        WeaponComboStep step = PlayerHelper.lastComboStep(player);
        if (step == null) return;

        AttackShape shape = AttackShape.fromAttack(step.attack);

        double rangeMultiplier = 1.0;

        float width = (float) shape.width;
        float height = (float) shape.height;
        float depth = (float) (shape.depth * rangeMultiplier);
        double forwardOffset = shape.forwardOffset * rangeMultiplier;

        Vec3 eyePos = player.getEyePosition(partialTick);
        Vec3 lookVec = player.getViewVector(partialTick);
        Vec3 boxCenter = eyePos.add(lookVec.scale(forwardOffset));

        AttackBoundingBox attackBox = new AttackBoundingBox(
                boxCenter,
                width, height, depth,
                player.getYRot(),
                player.getXRot()
        );

        DebugManager.addDebugOBB(attackBox, 1);
    }

}