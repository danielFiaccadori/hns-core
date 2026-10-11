package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;


@OnlyIn(Dist.CLIENT)
public class ClientCombatState {
    public int currentLastAttackComboTicker = 0;

    public int pressStartTick = -1;
    public int chargeAnimStartTick = -1;
    public String pendingChargeAnim = null;
    public boolean isPowerAttackCharging = false;

    public int attackSlowdownTicks = 0;
    public int maxAttackSlowdownDuration = 2;

    public boolean isNextAttackPowerAttack = false;
    public int lastChargeHoldTicks = 0;

    public String currentMoveId = null;
    public float currentAttackAnimSpeed = 1.0f;
    public float currentPowerAttackMultiplier = 1.0f;
    public net.dndats.hackersandslashers.datapacks.models.WeaponComboStep.MovespeedReductionData currentAttackMovespeedReduction = null;
    public float currentLerpedMovespeedReduction = 0.0f;
    public float energyConsumedDuringCharge = 0.0f;
    
    // Pending impulse values (applied on attack window start)
    public Float pendingDashImpulse = null;
    public Float pendingJumpImpulse = null;
    public boolean pendingImpulseRequiresForward = true;
    
    

    public float chargeBlendWeight = 0.0f; // Used for smooth leaning during charge

    public float currentWeaponReachScale = 0.0f;
    
    public float currentCameraYOffset = 0.0f;
    public float currentCameraZOffset = 0.0f;
    public float fpCameraYOffset = 0.0f;
    public int lastCameraOffsetUpdateTick = -1;

    // Root Motion Variables
    public float rootMotionStartY = -1f;
    public String currentRootMotionAnim = null;

    public float currentAnimationTimeSeconds = 0.0f;
    public java.util.Set<String> firedInstructions = new java.util.HashSet<>();

    public java.util.List<net.dndats.hackersandslashers.datapacks.models.SoundLayer> pendingAttackSounds = new java.util.ArrayList<>();

    public ItemStack lastMainHandItem = ItemStack.EMPTY;
    public ItemStack lastOffHandItem = ItemStack.EMPTY;

    // Parkour System State
    public boolean hasPerformedAirRoll = false;
    public boolean hasPerformedAirDash = false;
    public boolean isDashing = false;
    public boolean isRolling = false;
    public float vaultTiltX = 0f;
    public float vaultTiltZ = 0f;
    public int vaultAnimStartTick = -1;

    public LivingEntity grappledEntity = null;
    public int grappleTicks = 0;
    public Vec3 grappleLocalOffset = null; // offset from mob center (body space)
    public String attachedBonePath = null;
    public Vec3 boneLocalOffset = null; // offset from bone center (bone space)
    public float targetBoneRoll = 0f;
    public float targetBonePitch = 0f;
    public float lastTargetYRot = 0f;
    public int grappleBasicAttackCount = 0;
    public int grapplePowerAttackCount = 0;
    public Vec3 lastGrappleBoneWorldPos = null;
    public Vec3 currentGrappleVelocity = Vec3.ZERO;
    public org.joml.Matrix4f initialBoneMatrix = null;
    public Vec3 grappleSurfaceNormal = null;

    public int powerComboOffset = 0;
    public boolean queuedAttack = false;
    public boolean queuedPowerAttack = false;
    
    public net.minecraft.world.phys.HitResult pendingTarget = null;
    public int lastAttackTick = -1;

    public void resetCharge() {
        pressStartTick = -1;
        chargeAnimStartTick = -1;
        pendingChargeAnim = null;
        isPowerAttackCharging = false;
        energyConsumedDuringCharge = 0.0f;
        queuedAttack = false;
        queuedPowerAttack = false;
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
    }
}
