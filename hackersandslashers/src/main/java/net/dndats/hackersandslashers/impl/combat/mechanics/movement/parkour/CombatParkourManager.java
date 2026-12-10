package net.dndats.hackersandslashers.impl.combat.mechanics.movement.parkour;

import net.dndats.hackersandslashers.animations.HnSPlayerParkourController;
import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.client.effects.RollVfxManager;
import net.dndats.hackersandslashers.client.utils.ClientMovementHelper;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketParkourHit;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetInvulnerable;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerPlayerDodge;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketDamageFlashEffect;
import net.dndats.hackersandslashers.scripting.enums.HitType;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.scripting.script_classes.StancesData;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.mixin.accessor.CreeperAccessor;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.FightStyleHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.client.utils.ClientModelHelper;
import net.dndats.hackersandslashers.client.utils.ClientUtils;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketGrappleState;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.List;

public class CombatParkourManager {

    private static int parkourCooldown = 0;
    private static int dodgeCooldown = 0;

    public static int getParkourCooldown() {
        return parkourCooldown;
    }

    public static void setParkourCooldown(int cooldown) {
        parkourCooldown = cooldown;
    }

    public static int getDodgeCooldown() {
        return dodgeCooldown;
    }

    public static void setDodgeCooldown(int cooldown) {
        dodgeCooldown = cooldown;
    }

    public static void tickCooldowns() {
        if (parkourCooldown > 0) {
            parkourCooldown--;
        }
        if (dodgeCooldown > 0) {
            dodgeCooldown--;
        }
    }

    /**
     * Handles lean and peeking input updates when crouching.
     * Anchors the player in place when the dash key is held and updates directional lean offsets.
     *
     * @param player the player performing the action
     * @param input the player movement input
     * @param isDashDown whether the dash key is currently held
     */
    public static void handleLeanInput(Player player, Input input, boolean isDashDown) {
        ClientCombatState state = ComboManager.getState(player);
        if (state == null) {
            return;
        }

        if (player.isCrouching()) {
            if (isDashDown) {
                input.forwardImpulse = 0.0f;
                input.leftImpulse = 0.0f;
                player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);

                if (input.left && !input.right) {
                    state.isLeaningLeft = true;
                    state.isLeaningRight = false;
                    state.targetLeanX = -0.45f;
                } else if (input.right && !input.left) {
                    state.isLeaningRight = true;
                    state.isLeaningLeft = false;
                    state.targetLeanX = 0.45f;
                } else {
                    state.isLeaningLeft = false;
                    state.isLeaningRight = false;
                    state.targetLeanX = 0.0f;
                }
            } else {
                state.isLeaningLeft = false;
                state.isLeaningRight = false;
                state.targetLeanX = 0.0f;
            }
        } else {
            state.isLeaningLeft = false;
            state.isLeaningRight = false;
            state.targetLeanX = 0.0f;
        }
    }

    /**
     * Updates movement states for dashing and rolling on each client tick.
     * Halts dash momentum when colliding with an entity and synchronizes dodge completion with the server.
     *
     * @param player The target player.
     */
    public static void tickState(Player player) {
        ClientCombatState state = ComboManager.getState(player);
        if (state != null && state.isDashing) {
            AABB searchBox = player.getBoundingBox().inflate(0.1);
            List<LivingEntity> entities = player.level().getEntitiesOfClass(LivingEntity.class, searchBox, e -> e != player && e.isAlive());
            if (!entities.isEmpty()) {
                player.setDeltaMovement(0, player.getDeltaMovement().y, 0);
                state.isDashing = false;
            }
        }

        if (state != null && state.isRolling) {
            RollVfxManager.tickRoll(player);
            int elapsed = player.tickCount - state.rollStartTick;
            if (state.rollStartTick != -1 && (elapsed >= 10 || (elapsed >= 8 && player.onGround()))) {
                state.isRolling = false;
                state.rollStartTick = -1;
                RollVfxManager.endRoll();
                var playerData = player.getData(ModDataAttachments.IS_DODGING);
                if (playerData.getIsDodging()) {
                    playerData.setDodging(false);
                    PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerDodge(playerData, 0, 0, 0, 0));
                }
                Animator.cancelAnimation(player, PlayerAnimator.PARKOUR_LAYER);
            }
        } else if (state != null && state.isDashing) {
            RollVfxManager.tickRoll(player);
            int elapsed = player.tickCount - state.dashStartTick;
            if (state.dashStartTick != -1 && elapsed >= 6) {
                state.isDashing = false;
                state.dashStartTick = -1;
                RollVfxManager.endRoll();
                var playerData = player.getData(ModDataAttachments.IS_DODGING);
                if (playerData.getIsDodging()) {
                    playerData.setDodging(false);
                    PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerDodge(playerData, 0, 0, 0, 0));
                }
            }
        } else if (RollVfxManager.isActive()) {
            RollVfxManager.tickRoll(player);
        } else if (!PlayerHelper.isDodging(player) && state != null) {
            state.isDashing = false;
            if (state.isRolling) {
                RollVfxManager.endRoll();
            }
            state.isRolling = false;
        }
    }

    /**
     * Initializes a grapple connection from the player to the target entity,
     * resetting combo and combat flags, setting zero gravity, and clearing sneak.
     *
     * @param player the player initiating the grapple
     * @param target the target entity being grappled
     * @param state the combat state of the player
     */
    public static void startGrapple(Player player, LivingEntity target, ClientCombatState state) {
        if (player == null || target == null || state == null) return;

        state.grappledEntity = target;
        state.grappleTicks = 0;
        PlayerHelper.setComboIndex(player, 0);
        state.currentLastAttackComboTicker = 0;
        state.initialBoneMatrix = null;
        state.grappleSurfaceNormal = null;
        player.setShiftKeyDown(false);
        player.setNoGravity(true);
        player.setDeltaMovement(Vec3.ZERO);

        Vec3 diff = player.position().subtract(target.position());
        double distance = diff.horizontalDistance();
        double minDistance = (player.getBbWidth() + target.getBbWidth()) / 2.0;
        double maxDistance = minDistance + 0.5;

        if (distance < minDistance || distance == 0) {
            if (distance == 0) diff = new Vec3(1, diff.y, 0);
            diff = new Vec3(diff.x, 0, diff.z).normalize().scale(minDistance).add(0, diff.y, 0);
        } else if (distance > maxDistance) {
            diff = new Vec3(diff.x, 0, diff.z).normalize().scale(maxDistance).add(0, diff.y, 0);
        }

        float rads = target.yBodyRot * (float) Math.PI / 180F;
        state.grappleLocalOffset = diff.yRot(rads);
        state.lastTargetYRot = target.yBodyRot;
        state.attachedBonePath = null;
        state.boneLocalOffset = null;

        boolean isBehind = state.grappleLocalOffset.z < 0;
        PacketDistributor.sendToServer(new C2S_PacketGrappleState(target.getId(), true, isBehind));
    }

    /**
     * Handles movement input updates, resetting aerial dodge flags on landing,
     * enforcing sneak disabling while grappled, and delegating lean logic.
     *
     * @param player the local player
     * @param input the player's movement input
     * @param isDashDown whether the dash key is currently down
     */
    public static void handleMovementInput(LocalPlayer player, Input input, boolean isDashDown) {
        if (player == null || input == null) return;

        ClientCombatState state = ComboManager.getState(player);
        if (state != null && (player.onGround() || player.isInWater() || PlayerHelper.isFlying(player))) {
            state.hasPerformedAirRoll = false;
            state.hasPerformedAirDash = false;
        }

        if (PlayerHelper.isGrappling(player)) {
            input.shiftKeyDown = false;
        }

        handleLeanInput(player, input, isDashDown);
    }

    public static void endGrapple(Player player, ClientCombatState state) {
        if (state != null) {
            state.grappledEntity = null;
            state.attachedBonePath = null;
            state.boneLocalOffset = null;
            state.initialBoneMatrix = null;
            state.grappleSurfaceNormal = null;
        }
        if (player != null) {
            player.setNoGravity(false);
        }
        PacketDistributor.sendToServer(new C2S_PacketGrappleState(0, false, false));
    }

    public static void tickGrapple(Player player, LivingEntity target) {
        if (player == null || target == null) return;
        
        // Cancel vertical/horizontal velocity and client-side gravity to stick firmly to target
        player.setDeltaMovement(0, 0, 0);
        player.setNoGravity(true);
        player.hasImpulse = false;
        player.fallDistance = 0;

        ClientCombatState state = ComboManager.getState(player);
        if (state == null || state.grappleLocalOffset == null) {
            double targetY = target.getY() + (target.getBbHeight() * 0.6);
            Vec3 currentPos = player.position();
            Vec3 newPos = new Vec3(
                currentPos.x + (target.getX() - currentPos.x) * 0.5,
                currentPos.y + (targetY - currentPos.y) * 0.5,
                currentPos.z + (target.getZ() - currentPos.z) * 0.5
            );
            player.setPos(newPos.x, newPos.y, newPos.z);
            return;
        }

        if (player.level().isClientSide()) {
            ClientModelHelper.ModelGeometry geometry = ClientModelHelper.getModelGeometry(target);

            // 1. Inherit bone animation: convert bone-local offset back to mob body space
            if (state.attachedBonePath != null && state.boneLocalOffset != null) {
                Matrix4f boneMat = geometry.boneTransforms.get(state.attachedBonePath);
                if (boneMat != null) {
                    Vector4f pt = new Vector4f((float)state.boneLocalOffset.x, (float)state.boneLocalOffset.y, (float)state.boneLocalOffset.z, 1.0f);
                    boneMat.transform(pt);
                    // Apply visual scale to match the scaled body space
                    state.grappleLocalOffset = new Vec3(pt.x() * geometry.visualScale, pt.y() * geometry.visualScale, pt.z() * geometry.visualScale);
                }
            }

            float forward = ClientUtils.getForwardImpulse();
            float left = ClientUtils.getLeftImpulse();

            // Dynamic size check: vertical climbing (W/S) is only permitted on large mobs (targetHeight >= playerHeight + 1.0)
            double playerHeight = player.getBbHeight();
            double targetHeight = target.getBbHeight();
            boolean canClimbVertically = targetHeight >= playerHeight + 1.0;

            float effectiveForward = canClimbVertically ? forward : 0.0f;
            boolean hasMovementInput = (effectiveForward != 0 || left != 0);

            if (hasMovementInput) {
                player.setSprinting(false);
                double moveSpeed = player.getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.5; // ~0.15 blocks/tick
                
                if (effectiveForward != 0) {
                    double newY = state.grappleLocalOffset.y + (effectiveForward * moveSpeed);
                    newY = Math.clamp(newY, 0.0, target.getBbHeight());
                    state.grappleLocalOffset = new Vec3(state.grappleLocalOffset.x, newY, state.grappleLocalOffset.z);
                }
                
                if (left != 0) {
                    double radius = Math.max(0.1, state.grappleLocalOffset.horizontalDistance());
                    double angleDelta = (left * moveSpeed) / radius;
                    state.grappleLocalOffset = state.grappleLocalOffset.yRot((float)-angleDelta);
                    
                    // Update isBehind flag for backstabs (local space: Z+ is front, Z- is back)
                    boolean isBehind = state.grappleLocalOffset.z < 0;
                    PacketDistributor.sendToServer(new C2S_PacketGrappleState(target.getId(), true, isBehind));
                }
            }

            // 2. Raycast to find surface and bind to bone ONLY when climbing or on initial attach
            // (Prevents continuous oscillation feedback loop while stationary)
            boolean needsSurfaceBinding = hasMovementInput || state.attachedBonePath == null || state.boneLocalOffset == null;
            if (needsSurfaceBinding) {
                ClientModelHelper.SurfaceResult surface = ClientModelHelper.getSurfaceResult(target, state.grappleLocalOffset, geometry);
                
                Vec3 dir = new Vec3(state.grappleLocalOffset.x, 0, state.grappleLocalOffset.z);
                if (dir.lengthSqr() < 0.0001) dir = new Vec3(0, 0, 1);
                dir = dir.normalize();

                // Desired surface point in local space pushed outwards by player collision half-width
                Vec3 desiredPoint = surface.point.add(dir.scale(player.getBbWidth() / 2.0 + 0.15));

                state.grappleLocalOffset = new Vec3(
                    desiredPoint.x,
                    state.grappleLocalOffset.y,
                    desiredPoint.z
                );

                if (surface.normal != null && surface.normal.lengthSqr() > 0.01) {
                    state.grappleSurfaceNormal = surface.normal;
                } else {
                    state.grappleSurfaceNormal = dir;
                }

                // Update bone attachment to the newly targeted surface bone
                if (surface.attachedPath != null) {
                    state.attachedBonePath = surface.attachedPath;
                    Matrix4f boneMat = geometry.boneTransforms.get(surface.attachedPath);
                    if (boneMat != null) {
                        Matrix4f inv = new Matrix4f(boneMat).invert();
                        Vector4f pt = new Vector4f(
                            (float)(state.grappleLocalOffset.x / geometry.visualScale), 
                            (float)(state.grappleLocalOffset.y / geometry.visualScale), 
                            (float)(state.grappleLocalOffset.z / geometry.visualScale), 
                            1.0f
                        );
                        inv.transform(pt);
                        state.boneLocalOffset = new Vec3(pt.x(), pt.y(), pt.z());
                    }
                }
            }

            // 3. Orient player body towards mob surface (chest hugging the mob)
            Vec3 outwardDir = state.grappleSurfaceNormal;
            if (outwardDir == null || outwardDir.lengthSqr() < 0.0001) {
                outwardDir = new Vec3(state.grappleLocalOffset.x, 0, state.grappleLocalOffset.z).normalize();
            }
            if (outwardDir.lengthSqr() > 0.0001) {
                Vec3 worldNormal = outwardDir.yRot(-target.yBodyRot * (float)Math.PI / 180F);
                float targetBodyRot = (float)(Math.atan2(-worldNormal.x, worldNormal.z) * (180 / Math.PI)) + 180.0f;
                player.yBodyRot = targetBodyRot;
                player.yBodyRotO = targetBodyRot;
                player.yHeadRot = targetBodyRot;
                player.yHeadRotO = targetBodyRot;
            }

            // 4. Smoothly inherit mob's turning motion into camera yaw without fighting mouse input
            float deltaMobYaw = target.yBodyRot - state.lastTargetYRot;
            if (Math.abs(deltaMobYaw) > 0.001f && Math.abs(deltaMobYaw) < 90f) {
                player.setYRot(player.getYRot() + deltaMobYaw);
                player.yRotO += deltaMobYaw;
            }

            // 5. Calculate Pitch and Roll based on bone animation matrix
            if (state.attachedBonePath != null) {
                Matrix4f boneMat = geometry.boneTransforms.get(state.attachedBonePath);
                if (boneMat != null) {
                    if (state.initialBoneMatrix == null) {
                        state.initialBoneMatrix = new Matrix4f(boneMat);
                    }

                    Matrix4f invInitial = new Matrix4f(state.initialBoneMatrix).invert();
                    Matrix4f deltaMat = new Matrix4f(boneMat).mul(invInitial);

                    float bodyRad = target.yBodyRot * (float)Math.PI / 180F;
                    
                    Vector4f upVec = new Vector4f(0, 1, 0, 0);
                    deltaMat.transform(upVec);
                    Vec3 tiltedLocalUp = new Vec3(upVec.x(), upVec.y(), upVec.z()).normalize();
                    Vec3 tiltedWorldUp = tiltedLocalUp.yRot(-bodyRad);

                    float yawRad = player.getYRot() * (float)Math.PI / 180F;
                    Vec3 worldFwd = new Vec3(-Math.sin(yawRad), 0, Math.cos(yawRad));
                    Vec3 localFwd = worldFwd.yRot(bodyRad);
                    
                    Vector4f fwdVec = new Vector4f((float)localFwd.x, (float)localFwd.y, (float)localFwd.z, 0);
                    deltaMat.transform(fwdVec);
                    Vec3 tiltedLocalFwd = new Vec3(fwdVec.x(), fwdVec.y(), fwdVec.z()).normalize();
                    Vec3 tiltedWorldFwd = tiltedLocalFwd.yRot(-bodyRad);

                    state.targetBonePitch = (float) (Math.asin(tiltedWorldFwd.y) * 180.0 / Math.PI);
                    state.targetBonePitch = Mth.clamp(state.targetBonePitch, -60f, 60f);

                    float pitchRad = state.targetBonePitch * (float)Math.PI / 180F;
                    Vec3 stdUp = new Vec3(
                        -Math.sin(yawRad) * Math.sin(pitchRad),
                        Math.cos(pitchRad),
                        Math.cos(yawRad) * Math.sin(pitchRad)
                    );

                    double dot = stdUp.dot(tiltedWorldUp);
                    double det = worldFwd.dot(stdUp.cross(tiltedWorldUp));
                    state.targetBoneRoll = (float) (Math.atan2(det, dot) * 180.0 / Math.PI);
                    state.targetBoneRoll = Mth.clamp(state.targetBoneRoll, -60f, 60f);
                }
            } else {
                state.targetBonePitch = 0f;
                state.targetBoneRoll = 0f;
            }
        }

        // Convert local offset back to world offset based on target's CURRENT BODY rotation
        float currentRads = -target.yBodyRot * (float)Math.PI / 180F;
        Vec3 worldOffset = state.grappleLocalOffset.yRot(currentRads);
        
        Vec3 targetPos = target.position().add(worldOffset);
        
        if (state.lastGrappleBoneWorldPos != null) {
            state.currentGrappleVelocity = targetPos.subtract(state.lastGrappleBoneWorldPos);
        }
        state.lastGrappleBoneWorldPos = targetPos;
        
        player.setPos(targetPos.x, targetPos.y, targetPos.z);
        
        state.lastTargetYRot = target.yBodyRot;
    }

    public static void dodgeBehavior(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        
        // Check for dodge / invulnerability frames
        if ((PlayerHelper.isDodging(player) || PlayerHelper.isInvulnerable(player)) && shouldDodgeDamage(event.getSource())) {
            event.setCanceled(true);

            DamageSource source = event.getSource();
            String damageTag = "evaded";
            if (source.is(DamageTypeTags.IS_FIRE)) {
                damageTag = "evaded_fire";
            } else if (source.is(DamageTypes.MAGIC)) {
                damageTag = "evaded_magic";
            }

            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new S2C_PacketDamageFlashEffect(
                    player.getId(), damageTag, false,
                    HitType.NONE, 0f, false,
                    0f, 0f, 0f
            ));
            return;
        }
        
        // Check for Grapple backstab immunity
        if (event.getSource().getEntity() != null) {
            var data = player.getData(ModDataAttachments.PLAYER_COMBO_DATA);
            if (data.isGrappling() && data.isGrappledToBack() && event.getSource().getEntity().getId() == data.getGrappledTargetId()) {
                event.setCanceled(true);
            }
        }
    }

    /**
     * Triggers an evasive dash maneuver for the player.
     * Plays the dash animation, applies movement impulses, cancels attack startup, and registers the dash timestamp.
     *
     * @param player The player performing the dash.
     */
    public static void triggerDash(Player player) {
        if (player == null) return;
        if (player instanceof Player localPlayer) {
            Vec3 impulse = calculateDodgeVector(localPlayer, true);
            Animator.playDashAnimation(player);

            ClientMovementHelper.applyDashEffects(localPlayer, impulse, false, 0, true);
            ComboManager.performFeint(player);

            ClientCombatState state = ComboManager.getState(player);
            if (state != null) {
                state.isDashing = true;
                state.isRolling = false;
                state.dashStartTick = localPlayer.tickCount;
                if (!player.onGround()) {
                    state.hasPerformedAirDash = true;
                    state.hasJumpedFromGround = true;
                }
            }

            var playerData = localPlayer.getData(ModDataAttachments.IS_DODGING);
            playerData.setDodging(true);
            PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerDodge(playerData, 0, impulse.x, impulse.y, impulse.z));
        }
    }

    /**
     * Triggers a roll maneuver for the player.
     * Plays the roll animation, applies movement impulses, cancels attack startup, registers the roll timestamp,
     * and synchronizes a 10-tick dodge duration with the server.
     *
     * @param player The player performing the roll.
     */
    public static void triggerRoll(Player player) {
        if (player == null) return;
        if (player instanceof Player localPlayer) {
            Vec3 impulse = calculateDodgeVector(localPlayer, false);
            boolean isGoingBackwards = ClientUtils.getForwardImpulse() < 0;
            Animator.playDodgeAnimation(player, isGoingBackwards);

            ClientMovementHelper.applyDashEffects(localPlayer, impulse, true, 10, true);
            ComboManager.performFeint(player);

            ClientCombatState state = ComboManager.getState(player);
            if (state != null) {
                state.isRolling = true;
                state.isDashing = false;
                state.rollStartTick = localPlayer.tickCount;
                if (!player.onGround()) {
                    state.hasPerformedAirRoll = true;
                    state.hasJumpedFromGround = true;
                }
            }

            var playerData = localPlayer.getData(ModDataAttachments.IS_DODGING);
            playerData.setDodging(true);
            PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerDodge(playerData, 10, impulse.x, impulse.y, impulse.z));
        }
    }

    /**
     * Cancels any active attack, delegating directly to the centralized feint system.
     *
     * @param player The player whose attack is being canceled.
     */
    private static void cancelAttack(Player player) {
        ComboManager.performFeint(player);
    }

    /**
     * Interrupts any active aerial parkour maneuver (air dash, air roll, or vault),
     * synchronizing dodge cancellation with the server, clearing action layer animation,
     * and setting aerial attack eligibility.
     *
     * @param player The player canceling the aerial maneuver.
     */
    public static void interruptAerialParkour(Player player) {
        if (player == null) return;
        ClientCombatState state = ComboManager.getState(player);
        if (state != null) {
            state.isDashing = false;
            if (state.isRolling) {
                RollVfxManager.endRoll();
            }
            state.isRolling = false;
            state.dashStartTick = -1;
            state.rollStartTick = -1;
            state.vaultAnimStartTick = -1;
            state.hasJumpedFromGround = true;

            Animator.cancelAnimation(player, PlayerAnimator.ACTION_LAYER);

            var playerData = player.getData(ModDataAttachments.IS_DODGING);
            if (playerData.getIsDodging()) {
                playerData.setDodging(false);
                PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerDodge(playerData, 0, 0, 0, 0));
            }
        }
    }

    private static boolean shouldDodgeDamage(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;

        if (source.is(DamageTypeTags.BYPASSES_ARMOR) && !source.is(DamageTypes.MAGIC)) {
            if (source.is(DamageTypes.STARVE) || source.is(DamageTypes.DROWN)) return false;
        }

        return true;
    }

    private static Vec3 calculateDodgeVector(Player player, boolean isDash) {
        boolean up = ClientUtils.getOptions().keyUp.isDown();
        boolean down = ClientUtils.getOptions().keyDown.isDown();
        boolean left = ClientUtils.getOptions().keyLeft.isDown();
        boolean right = ClientUtils.getOptions().keyRight.isDown();

        float forward = up == down ? 0.0F : (up ? 1.0F : -1.0F);
        float strafe = left == right ? 0.0F : (left ? 1.0F : -1.0F);

        if (player.isCrouching()) {
            forward *= 0.3F;
            strafe *= 0.3F;
        }
        float strength = isDash ? 0.75F : 0.85F;

        if (forward == 0 && strafe == 0) {
            forward = 1.0f;
            strength = 0.6f;
        }

        if (player.isCrouching()) {
            strength *= 3.0F;
        }

        if (player.isInWater()) {
            Vec3 look = player.getLookAngle();
            Vec3 leftDir = player.getUpVector(1.0f).cross(look).normalize();
            return look.scale(forward * strength).add(leftDir.scale(-strafe * strength));
        } else {
            float f = player.getYRot() * ((float) Math.PI / 180F);
            float ax = (float) -Math.sin(f);
            float az = (float) Math.cos(f);
            float sx = (float) Math.cos(f);
            float sz = (float) Math.sin(f);

            double impulseX = (forward * ax * strength) + (strafe * sx * strength);
            double impulseZ = (forward * az * strength) + (strafe * sz * strength);

            double impulseY = player.onGround() ? 0 : 0.25F;

            return new Vec3(impulseX, impulseY, impulseZ);
        }
    }

    /**
     * Determines whether the player can initiate a dash.
     * Prevents dashing while inside an active attack damage window.
     *
     * @param player The target player.
     * @return True if the player is eligible to dash.
     */
    public static boolean canDash(Player player) {
        if (PlayerHelper.isFlying(player)) return false;
        StancesData stances = FightStyleHelper.resolveEffectiveMainStances(player);
        if (stances == null) return false;
        if (!player.onGround()) {
            if (stances.getOnAirDash(player) == null) return false;
        } else {
            if (stances.getOnDash(player) == null) return false;
        }

        if (player.level().isClientSide()) {
            ClientCombatState state = ComboManager.getState(player);
            if (state != null) {
                if (CombatHelper.isInActiveHitbox(player)) {
                    return false;
                }
                if (!player.onGround() && state.hasPerformedAirDash) {
                    return false;
                }
            }
            if (parkourCooldown > 0) {
                return false;
            }
        }
        return !PlayerHelper.isDodging(player)
                && !player.isPassenger()
                && !PlayerHelper.isFlying(player)
                && !player.hasEffect(ModMobEffects.STAGGER);
    }

    /**
     * Determines whether the player can initiate a roll.
     * Prevents rolling while inside an active attack damage window.
     *
     * @param player The target player.
     * @return True if the player is eligible to roll.
     */
    public static boolean canRoll(Player player) {
        if (PlayerHelper.isFlying(player)) return false;
        StancesData stances = FightStyleHelper.resolveEffectiveMainStances(player);
        if (stances == null) return false;
        if (!player.onGround()) {
            if (stances.getOnAirRoll(player) == null) return false;
        } else {
            if (stances.getOnRoll(player) == null) return false;
        }
        
        if (player.level().isClientSide()) {
            ClientCombatState state = ComboManager.getState(player);
            if (state != null) {
                if (CombatHelper.isInActiveHitbox(player)) {
                    return false;
                }
                if (!player.onGround() && state.hasPerformedAirRoll) {
                    return false;
                }
            }
            if (parkourCooldown > 0) {
                return false;
            }
        }

        return !PlayerHelper.isDodging(player)
                && !player.isPassenger()
                && !PlayerHelper.isFlying(player)
                && !player.hasEffect(ModMobEffects.STAGGER);
    }

    public static void performKickOff(Player player, LivingEntity target) {
        // Makes player invulnerable to prevent knockback
        PlayerHelper.setInvulnerable(player, 5);

        // Uses enemy as a trampoline to jump backwards
        Vec3 toTarget = target.position().subtract(player.position()).normalize();
        
        // Jump backwards and upwards
        Vec3 jumpBack = toTarget.scale(-0.6).add(0, 0.4, 0);
        player.setNoGravity(false);
        player.setDeltaMovement(jumpBack);

        // Animation and Effects
        StancesData stances = FightStyleHelper.resolveEffectiveMainStances(player);
        String anim = (stances != null && stances.getOnKickOff(player) != null) ? stances.getOnKickOff(player) : "kick_off";
        Animator.playAnimation(player, anim, 1, false);

        Vec3 targetPush = toTarget.scale(0.5).add(0, 0.2, 0);
        PacketDistributor.sendToServer(new C2S_PacketParkourHit(target.getId(), targetPush.x, targetPush.y, targetPush.z, EnergyCosts.KICK_OFF));

        if (player.isInWater()) {
            player.playSound(SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.0f, 1.2f);
        } else {
            player.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 1.2f);
        }

        // Interrupts Creeper explosion and resets its timer
        if (target instanceof Creeper creeper) {
            creeper.setSwellDir(-1);
            ((CreeperAccessor) creeper).setSwell(0);
        }

        ClientCombatState state = ComboManager.getState(player);
        if (state != null) {
            state.hasPerformedAirRoll = false;
            state.hasPerformedAirDash = false;
            state.hasJumpedFromGround = true;
        }
    }

    /**
     * Handles releasing from a grapple hold when the jump key is released.
     * Executes kick-off if moving backwards (S), vault in crosshair direction if moving forward (W),
     * or detaches cleanly with standard falling physics if neither W nor S is held.
     *
     * @param player the player releasing the grapple
     * @param state the client combat state
     */
    public static void handleGrappleRelease(Player player, ClientCombatState state) {
        if (player == null || state == null || state.grappledEntity == null) return;

        if (!PlayerHelper.isFlying(player)) {
            var options = ClientUtils.getOptions();
            boolean isMoveBackwardDown = options.keyDown.isDown();
            boolean isMoveForwardDown = options.keyUp.isDown();

            StancesData stances = FightStyleHelper.resolveEffectiveMainStances(player);

            if (isMoveBackwardDown) {
                if (stances != null && stances.getOnKickOff(player) != null && EnergyHelper.tryConsume(player, EnergyCosts.KICK_OFF)) {
                    ComboManager.performFeint(player);
                    performKickOff(player, state.grappledEntity);
                    setParkourCooldown(5);
                }
            } else if (isMoveForwardDown) {
                if (stances != null && stances.getOnVault(player) != null && EnergyHelper.tryConsume(player, EnergyCosts.VAULT)) {
                    ComboManager.performFeint(player);
                    performVault(player, state.grappledEntity);
                    setParkourCooldown(5);
                }
            }
        }

        endGrapple(player, state);
    }

    /**
     * Executes a parkour vault in the horizontal direction of the player's crosshair.
     * Applies horizontal impulse, animates the vault, and pushes the target entity.
     *
     * @param player the player performing the vault
     * @param target the target entity being vaulted over
     */
    public static void performVault(Player player, LivingEntity target) {
        if (player == null) return;

        Vec3 look = player.getLookAngle();
        Vec3 horizontalLook = new Vec3(look.x, 0.0, look.z);
        if (horizontalLook.lengthSqr() < 0.0001) {
            float f = player.getYRot() * ((float) Math.PI / 180F);
            horizontalLook = new Vec3(-Math.sin(f), 0.0, Math.cos(f));
        }

        Vec3 vaultDir = horizontalLook.normalize();
        Vec3 vaultJump = vaultDir.scale(0.8);
        player.setNoGravity(false);
        player.setDeltaMovement(vaultJump);

        String anim = "roll_front";
        StancesData stances = FightStyleHelper.resolveEffectiveMainStances(player);
        if (stances != null && stances.getOnVault(player) != null) {
            anim = stances.getOnVault(player);
        }

        Animator.playAnimation(player, anim, 1, false);

        if (target != null) {
            Vec3 toTarget = target.position().subtract(player.position());
            if (toTarget.lengthSqr() > 0.0001) {
                toTarget = toTarget.normalize();
                Vec3 targetPush = toTarget.scale(0.5).add(0, 0.2, 0);
                PacketDistributor.sendToServer(new C2S_PacketParkourHit(target.getId(), targetPush.x, targetPush.y, targetPush.z, EnergyCosts.VAULT));
            }
        }

        if (player.isInWater()) {
            player.playSound(SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.0f, 1.5f);
        } else {
            player.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 1.5f);
        }

        ClientCombatState state = ComboManager.getState(player);
        if (state != null) {
            state.hasPerformedAirRoll = false;
            state.hasPerformedAirDash = false;
            state.vaultTiltX = 0f;
            state.vaultTiltZ = 1f;
            state.vaultAnimStartTick = player.tickCount;
            state.hasJumpedFromGround = true;
        }
    }
}
