package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.scripting.script_classes.SoundLayer;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep.MovespeedReductionData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.joml.Matrix4f;


@OnlyIn(Dist.CLIENT)
public class ClientCombatState {
    public int currentLastAttackComboTicker = 0;
    public int bashStartTick = -1;
    public int bashDurationTicks = 0;

    public int pressStartTick = -1;
    public int chargeAnimStartTick = -1;
    public String pendingChargeAnim = null;
    public String scriptedFirstPersonOverride = null;
    public ResourceLocation scriptedFirstPersonSourceLayer = null;
    public boolean isPowerAttackCharging = false;
    public final Map<String, Integer> chargingActionTimers = new HashMap<>();
    public WeaponComboStep currentChargingStep = null;

    public int attackSlowdownTicks = 0;
    public int maxAttackSlowdownDuration = 2;

    public boolean isNextAttackPowerAttack = false;
    public int lastChargeHoldTicks = 0;

    public String currentMoveId = null;
    public float currentAttackAnimSpeed = 1.0f;
    public float currentPowerAttackMultiplier = 1.0f;
    public MovespeedReductionData currentAttackMovespeedReduction = null;
    public float currentLerpedMovespeedReduction = 0.0f;
    public float holdMovespeedReduction = 0.0f;
    public float energyConsumedDuringCharge = 0.0f;

    public Float pendingDashImpulse = null;
    public Float pendingJumpImpulse = null;
    public boolean pendingImpulseRequiresForward = true;
    public boolean canPassThroughTargets = false;
    public boolean activeImpulseBrakeOnHit = false;
    public int impulseBrakingTicks = 0;

    public float chargeBlendWeight = 0.0f;

    public float currentWeaponReachScale = 0.0f;

    public float currentCameraXOffset = 0.0f;
    public float currentCameraYOffset = 0.0f;
    public float currentCameraZOffset = 0.0f;
    public float fpCameraYOffset = 0.0f;
    public int lastCameraOffsetUpdateTick = -1;
    public boolean fpCameraBoneActive = false;
    public boolean fpCameraBoneHasPosition = false;
    public float targetCameraPitchOffset = 0.0f;
    public float targetCameraYawOffset = 0.0f;
    public float targetCameraRollOffset = 0.0f;
    public int lastFpCameraBoneUpdateTick = -1;

    public double rootMotionStartX = 0.0;
    public double rootMotionStartY = 0.0;
    public double rootMotionStartZ = 0.0;
    public float rootMotionStartYaw = 0.0f;
    public float rootMotionStartPitch = 0.0f;
    public float prevRootMotionTimeSeconds = 0.0f;
    public boolean hasRootMotionLockedYaw = false;
    public HitType rootMotionHitType = HitType.SLASH;
    public String currentRootMotionAnim = null;
    public boolean rootMotionStartedGrounded = true;
    public double rootMotionInitialGroundDist = 0.0;
    public double rootMotionInitialVelY = 0.0;
    public boolean rootMotionDescentAnchored = false;
    public double rootMotionDescentBaseOffset = 0.0;
    public double rootMotionDescentDrop = 0.0;
    public double rootMotionAppliedVerticalOffset = 0.0;

    public float currentAnimationTimeSeconds = 0.0f;
    public int attackWindowStartTick = -1;
    public Set<String> firedInstructions = new HashSet<>();
    public boolean hasJumpedFromGround = false;
    public boolean isJumpAttack = false;

    public List<SoundLayer> pendingAttackSounds = new ArrayList<>();

    public ItemStack lastMainHandItem = ItemStack.EMPTY;
    public ItemStack lastOffHandItem = ItemStack.EMPTY;

    public boolean hasPerformedAirRoll = false;
    public boolean hasPerformedAirDash = false;
    public boolean isDashing = false;
    public boolean isRolling = false;
    public float vaultTiltX = 0f;
    public float vaultTiltZ = 0f;
    public int vaultAnimStartTick = -1;

    public LivingEntity grappledEntity = null;
    public int grappleTicks = 0;
    public Vec3 grappleLocalOffset = null;
    public String attachedBonePath = null;
    public Vec3 boneLocalOffset = null;
    public float targetBoneRoll = 0f;
    public float targetBonePitch = 0f;
    public float lastTargetYRot = 0f;
    public int grappleBasicAttackCount = 0;
    public int grapplePowerAttackCount = 0;
    public Vec3 lastGrappleBoneWorldPos = null;
    public Vec3 currentGrappleVelocity = Vec3.ZERO;
    public Matrix4f initialBoneMatrix = null;
    public Vec3 grappleSurfaceNormal = null;

    public int powerComboOffset = 0;
    public boolean queuedAttack = false;
    public boolean queuedPowerAttack = false;
    public int queuedAttackTicks = 0;
    public int autoAttacksRemaining = 0;
    public int rollStartTick = -1;
    public int dashStartTick = -1;
    public int bufferDebounceTicks = 0;
    public boolean isLeaningLeft = false;
    public boolean isLeaningRight = false;
    public float targetLeanX = 0.0f;

    public int proceduralDashLegTicks = 0;
    public int proceduralDashLegMaxTicks = 8;

    public HitResult pendingTarget = null;
    public int lastAttackTick = -1;
    public long lastAttackClickMs = 0L;
    public int flurryClickCount = 0;

    /**
     * Resets the charging state and grapple targets on the combat state.
     */
    public void resetCharge() {
        pressStartTick = -1;
        chargeAnimStartTick = -1;
        pendingChargeAnim = null;
        scriptedFirstPersonOverride = null;
        scriptedFirstPersonSourceLayer = null;
        isPowerAttackCharging = false;
        holdMovespeedReduction = 0.0f;
        energyConsumedDuringCharge = 0.0f;
        pendingTarget = null;
        attachedBonePath = null;
        boneLocalOffset = null;
        targetBoneRoll = 0f;
        targetBonePitch = 0f;
        lastGrappleBoneWorldPos = null;
        currentGrappleVelocity = Vec3.ZERO;
        initialBoneMatrix = null;
        grappleSurfaceNormal = null;
        chargeBlendWeight = 0.0f;
        isJumpAttack = false;
        chargingActionTimers.clear();
        currentChargingStep = null;
        activeImpulseBrakeOnHit = false;
        impulseBrakingTicks = 0;
    }

    /**
     * Clears any buffered attack intent.
     */
    public void clearAttackQueue() {
        queuedAttack = false;
        queuedPowerAttack = false;
        queuedAttackTicks = 0;
    }
}
