package net.dndats.hackersandslashers.animations.modifiers;

import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractModifier;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import net.dndats.hackersandslashers.utils.helper.AnimationMathHelper;
import net.dndats.hackersandslashers.scripting.enums.WeaponHandedness;
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.utils.helper.FightStyleHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.SynergyHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * Procedural inertia and airborne drag modifier for weapon-wielding arms in third-person.
 *
 * Utilizes JOML Quaternions to apply vertical arm lift and balance flaring in Parent Space (Torso),
 * guaranteeing that limbs lift upwards relative to the character body regardless of idle rotation.
 * The magnitude of vertical lift is dynamically scaled by weapon handling weight from .hns scripts.
 */
public class WeaponInertiaModifier extends AbstractModifier {
    private final AbstractClientPlayer player;

    private static final float FORWARD_MULTIPLIER = 0.5f;
    private static final float VERTICAL_FALL_LIFT_MULTIPLIER = 0.55f;
    private static final float DEFAULT_MAX_FALL_LIFT = 0.65f;
    private static final float TWO_HANDED_MAX_FALL_LIFT = 0.25f;
    private static final float VERTICAL_RISE_MULTIPLIER = 0.20f;
    private static final float AIR_FLARE_ROLL_MULTIPLIER = 0.28f;

    private float targetPitch = 0f;
    private float lastTargetPitch = 0f;
    private float targetRoll = 0f;
    private float lastTargetRoll = 0f;
    private int lastTickCount = -1;

    public WeaponInertiaModifier(AbstractClientPlayer player) {
        this.player = player;
    }

    @Override
    public PlayerAnimBone get3DTransform(@NotNull PlayerAnimBone bone) {
        super.get3DTransform(bone);

        String name = bone.getName();
        boolean isRightArm = name.equals("right_arm");
        boolean isLeftArm = name.equals("left_arm");

        if (!isRightArm && !isLeftArm) return bone;

        CombatItem effectiveStats = FightStyleHelper.resolveEffectiveMainStats(player);
        boolean isTwoHanded = effectiveStats != null && effectiveStats.handedness != null
                ? effectiveStats.handedness == WeaponHandedness.TWO_HANDED
                : ItemHelper.getHandedness(player.getMainHandItem()) == WeaponHandedness.TWO_HANDED;
        boolean hasMainHandMelee = ItemHelper.isMeleeWeapon(player.getMainHandItem());
        boolean hasOffHandMelee = ItemHelper.isMeleeWeapon(SynergyHelper.getEffectiveSecondaryWeapon(player));

        boolean shouldAffectRight = (hasMainHandMelee && !isTwoHanded) || isTwoHanded;
        boolean shouldAffectLeft = hasOffHandMelee || isTwoHanded;

        if (isRightArm && !shouldAffectRight) return bone;
        if (isLeftArm && !shouldAffectLeft) return bone;

        if (player.tickCount != lastTickCount) {
            lastTickCount = player.tickCount;
            this.lastTargetPitch = this.targetPitch;
            this.lastTargetRoll = this.targetRoll;

            CombatItem combatItem = effectiveStats;
            float weight = (combatItem != null && combatItem.handling != null && combatItem.handling.weight > 0.0f)
                    ? combatItem.handling.weight
                    : 1.0f;

            // Lift multiplier: lighter weapon (weight ~0.3) -> ~1.8x; heavy weapon (weight ~2.0) -> ~0.45x
            float liftMultiplier = Mth.clamp(1.0f / Math.max(0.35f, weight), 0.4f, 2.0f);

            double dx = player.getX() - player.xo;
            double dy = player.getY() - player.yo;
            double dz = player.getZ() - player.zo;

            Vec3 look = player.getLookAngle();
            double lookLength = Math.sqrt(look.x * look.x + look.z * look.z);
            double forwardSpeed = 0;

            if (lookLength > 0.001) {
                double normX = look.x / lookLength;
                double normZ = look.z / lookLength;
                forwardSpeed = (dx * normX + dz * normZ);
            }

            boolean isAirborne = !player.onGround() && !player.isPassenger();

            float pitchOffset = 0f;
            float rollOffset = 0f;

            if (isAirborne) {
                if (dy < -0.01) {
                    // Falling: arms lift up in parent space (negative pitch in Minecraft Euler)
                    float fallSpeed = (float) -dy;
                    float maxFallLift = isTwoHanded ? TWO_HANDED_MAX_FALL_LIFT : DEFAULT_MAX_FALL_LIFT;
                    pitchOffset = -Mth.clamp(fallSpeed * VERTICAL_FALL_LIFT_MULTIPLIER * liftMultiplier, 0.0f, maxFallLift);

                    // Keep two-handed hands locked on the weapon hilt instead of flaring arms apart
                    rollOffset = isTwoHanded
                            ? 0.0f
                            : Mth.clamp(fallSpeed * AIR_FLARE_ROLL_MULTIPLIER * liftMultiplier, 0.0f, 0.40f);
                } else if (dy > 0.01) {
                    // Rising (jump impulse): slight backward lag/compression
                    float riseSpeed = (float) dy;
                    pitchOffset = Mth.clamp(riseSpeed * VERTICAL_RISE_MULTIPLIER, 0.0f, 0.25f);
                    rollOffset = 0.0f;
                }
            } else {
                // Grounded: standard forward running drag
                pitchOffset = (float) (forwardSpeed * FORWARD_MULTIPLIER * (weight * 0.7f + 0.3f));
                pitchOffset = Mth.clamp(pitchOffset, -0.4f, 0.4f);
                rollOffset = 0.0f;
            }

            this.targetPitch = pitchOffset;
            this.targetRoll = rollOffset;
        }

        float partialTicks = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float interpolatedPitch = Mth.lerp(partialTicks, this.lastTargetPitch, this.targetPitch);
        float interpolatedRoll = Mth.lerp(partialTicks, this.lastTargetRoll, this.targetRoll);

        // Right arm rolls positive (outward); left arm rolls negative (outward)
        float rollForLimb = isRightArm ? interpolatedRoll : -interpolatedRoll;

        // Apply in Parent/Torso Space: guarantees limbs lift upwards relative to the torso,
        // without distorting or swinging forward/backward due to bone local rotation
        AnimationMathHelper.applyParentSpaceRotation(bone, interpolatedPitch, 0.0f, rollForLimb);

        return bone;
    }
}
