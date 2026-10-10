package net.dndats.hackersandslashers.impl.combat.mechanics.movement.parkour;

import net.dndats.api.animations.PlayerAnimator;
import net.dndats.hackersandslashers.client.utils.ClientMovementHelper;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketParkourHit;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSetInvulnerable;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketTriggerPlayerDodge;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.mixin.accessor.CreeperAccessor;
import net.dndats.hackersandslashers.utils.helper.Animator;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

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

    public static void tickState(Player player) {
        ClientCombatState state = ComboManager.getState(player);
        if (state != null && state.isDashing) {
            AABB searchBox = player.getBoundingBox().inflate(0.1);
            List<LivingEntity> entities = player.level().getEntitiesOfClass(LivingEntity.class, searchBox, e -> e != player && e.isAlive());
            if (!entities.isEmpty()) {
                // Stop momentum completely on enemy collision
                player.setDeltaMovement(0, player.getDeltaMovement().y, 0);
                state.isDashing = false; // Reset so it doesn't trigger repeatedly
            }
        }
        
        // Ensure isDashing and isRolling are cleared when dash/roll ends
        if (!PlayerHelper.isDodging(player)) {
            if (state != null) {
                state.isDashing = false;
                state.isRolling = false;
            }
        } else if (state != null && state.isRolling) {
            boolean animPlaying = false;
            var parkourLayer = net.dndats.hackersandslashers.client.utils.ClientUtils.getPlayerAnimationLayer(player, PlayerAnimator.PARKOUR_LAYER);
            if (parkourLayer instanceof net.dndats.api.animations.HnSPlayerParkourController pkCtrl) {
                if (pkCtrl.isActive() && pkCtrl.currentAnim != null && pkCtrl.currentAnim.getPath().contains("dodge")) {
                    animPlaying = true;
                }
            }
            
            if (!animPlaying && player.onGround() && player.getDeltaMovement().horizontalDistanceSqr() < 0.05) {
                state.isRolling = false;
                var playerData = player.getData(ModDataAttachments.IS_DODGING);
                if (playerData.getIsDodging()) {
                    playerData.setDodging(false);
                    PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerDodge(playerData, 0, 0, 0, 0));
                }
            }
        }
    }

    public static void tickGrapple(Player player, LivingEntity target) {
        if (player == null || target == null) return;
        
        // Cancel vertical/horizontal velocity to stick to target
        player.setDeltaMovement(0, 0, 0);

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
            float forward = net.dndats.hackersandslashers.client.utils.ClientUtils.getForwardImpulse();
            float left = net.dndats.hackersandslashers.client.utils.ClientUtils.getLeftImpulse();

            if (forward != 0 || left != 0) {
                player.setSprinting(false);
                double moveSpeed = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) * 1.5; // ~0.15 blocks/tick
                
                if (forward != 0) {
                    double newY = state.grappleLocalOffset.y + (forward * moveSpeed);
                    newY = Math.clamp(newY, 0.0, target.getBbHeight());
                    state.grappleLocalOffset = new Vec3(state.grappleLocalOffset.x, newY, state.grappleLocalOffset.z);
                }
                
                if (left != 0) {
                    double radius = Math.max(0.1, state.grappleLocalOffset.horizontalDistance());
                    double angleDelta = (left * moveSpeed) / radius;
                    state.grappleLocalOffset = state.grappleLocalOffset.yRot((float)-angleDelta);
                    
                    // Atualiza flag if isBehind para backstabs
                    Vec3 mobLook = Vec3.directionFromRotation(0, target.yBodyRot).normalize();
                    Vec3 mobToPlayer = new Vec3(state.grappleLocalOffset.x, 0, state.grappleLocalOffset.z).normalize();
                    boolean isBehind = mobToPlayer.dot(mobLook) < 0.0;
                    net.neoforged.neoforge.network.PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketGrappleState(target.getId(), true, isBehind));
                }
            }
        }

        // Convert local offset back to world offset based on target's CURRENT rotation
        float currentRads = -target.getYRot() * (float)Math.PI / 180F;
        Vec3 worldOffset = state.grappleLocalOffset.yRot(currentRads);
        
        Vec3 targetPos = target.position().add(worldOffset);
        player.setPos(targetPos.x, targetPos.y, targetPos.z);
        
        state.lastTargetYRot = target.getYRot();
    }

    public static void dodgeBehavior(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        
        // Check for dodge / invulnerability frames
        if ((PlayerHelper.isDodging(player) || PlayerHelper.isInvulnerable(player)) && shouldDodgeDamage(event.getSource())) {
            event.setCanceled(true);
            return;
        }
        
        // Check for Grapple backstab immunity
        if (event.getSource().getEntity() != null) {
            var data = player.getData(net.dndats.hackersandslashers.common.setup.ModDataAttachments.PLAYER_COMBO_DATA);
            if (data.isGrappling() && data.isGrappledToBack() && event.getSource().getEntity().getId() == data.getGrappledTargetId()) {
                event.setCanceled(true);
            }
        }
    }

    public static void triggerDash(Player player) {
        if (player == null) return;
        if (player instanceof Player localPlayer) {
            Vec3 impulse = calculateDodgeVector(localPlayer, true);
            Animator.playDashAnimation(player);

            // Dash is fast and has no i-frames
            ClientMovementHelper.applyDashEffects(localPlayer, impulse, false, 0, true);
            cancelAttack(player);

            ClientCombatState state = ComboManager.getState(player);
            if (state != null) {
                state.isDashing = true;
                state.isRolling = false;
                if (!player.onGround()) {
                    state.hasPerformedAirDash = true;
                }
            }

            var playerData = localPlayer.getData(ModDataAttachments.IS_DODGING);
            playerData.setDodging(true);
            PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerDodge(playerData, 0, impulse.x, impulse.y, impulse.z));
        }
    }

    public static void triggerRoll(Player player) {
        if (player == null) return;
        if (player instanceof Player localPlayer) {
            Vec3 impulse = calculateDodgeVector(localPlayer, false);
            boolean isGoingBackwards = net.dndats.hackersandslashers.client.utils.ClientUtils.getForwardImpulse() < 0;
            Animator.playDodgeAnimation(player, isGoingBackwards);

            // Roll applies 5 ticks of invulnerability
            ClientMovementHelper.applyDashEffects(localPlayer, impulse, false, 0, true);
            cancelAttack(player);

            ClientCombatState state = ComboManager.getState(player);
            if (state != null) {
                state.isRolling = true;
                state.isDashing = false;
                if (!player.onGround()) {
                    state.hasPerformedAirRoll = true;
                }
            }

            var playerData = localPlayer.getData(ModDataAttachments.IS_DODGING);
            playerData.setDodging(true);
            PacketDistributor.sendToServer(new C2S_PacketTriggerPlayerDodge(playerData, 20, impulse.x, impulse.y, impulse.z));
        }
    }

    private static void cancelAttack(Player player) {
        ClientCombatState state = ComboManager.getState(player);
        if (state != null && (state.currentMoveId != null || state.attackSlowdownTicks > 0)) {
            Animator.cancelAnimation(player, PlayerAnimator.ATTACK_LAYER);
            BladeTracker.forceStopAttack();
            state.currentMoveId = null;
            state.attackSlowdownTicks = 0;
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
        boolean up = net.dndats.hackersandslashers.client.utils.ClientUtils.getOptions().keyUp.isDown();
        boolean down = net.dndats.hackersandslashers.client.utils.ClientUtils.getOptions().keyDown.isDown();
        boolean left = net.dndats.hackersandslashers.client.utils.ClientUtils.getOptions().keyLeft.isDown();
        boolean right = net.dndats.hackersandslashers.client.utils.ClientUtils.getOptions().keyRight.isDown();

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

    public static boolean canDash(Player player) {
        net.dndats.hackersandslashers.datapacks.models.StancesData stances = ItemHelper.getStances(player.getMainHandItem());
        if (stances == null) return false;
        if (!player.onGround()) {
            if (stances.getOnAirDash(player) == null) return false;
        } else {
            if (stances.getOnDash(player) == null) return false;
        }

        if (player.level().isClientSide()) {
            ClientCombatState state = ComboManager.getState(player);
            if (state != null) {
                if (state.pressStartTick != -1) {
                    return false;
                }
                // Prevents dash during weapon swing before attack_window ends
                if (state.currentMoveId != null && !state.firedInstructions.contains("attack_window_end")) {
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
                && !player.hasEffect(ModMobEffects.STAGGER);
    }

    public static boolean canRoll(Player player) {
        net.dndats.hackersandslashers.datapacks.models.StancesData stances = ItemHelper.getStances(player.getMainHandItem());
        if (stances == null) return false;
        if (!player.onGround()) {
            if (stances.getOnAirRoll(player) == null) return false;
        } else {
            if (stances.getOnRoll(player) == null) return false;
        }
        
        if (player.level().isClientSide()) {
            ClientCombatState state = ComboManager.getState(player);
            if (state != null) {
                if (state.pressStartTick != -1) {
                    return false;
                }
                if (state.currentMoveId != null && !state.firedInstructions.contains("attack_window_end")) {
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
                && !player.hasEffect(ModMobEffects.STAGGER);
    }

    public static void performKickOff(Player player, LivingEntity target) {
        // Makes player invulnerable to prevent knockback
        var invData = player.getData(ModDataAttachments.IS_INVULNERABLE);
        invData.setInvulnerable(true);
        PacketDistributor.sendToServer(new C2S_PacketSetInvulnerable(invData, 5));

        // Uses enemy as a trampoline to jump backwards
        Vec3 toTarget = target.position().subtract(player.position()).normalize();
        
        // Jump backwards and upwards
        Vec3 jumpBack = toTarget.scale(-0.6).add(0, 0.4, 0);
        player.setDeltaMovement(jumpBack);

        // Animation and Effects
        net.dndats.hackersandslashers.datapacks.models.StancesData stances = net.dndats.hackersandslashers.utils.helper.ItemHelper.getStances(player.getMainHandItem());
        String anim = (stances != null && stances.getOnKickOff(player) != null) ? stances.getOnKickOff(player) : "kick_off";
        Animator.playAnimation(player, anim, 1, false);

        Vec3 targetPush = toTarget.scale(0.5).add(0, 0.2, 0);
        PacketDistributor.sendToServer(new C2S_PacketParkourHit(target.getId(), targetPush.x, targetPush.y, targetPush.z, net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts.KICK_OFF));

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
        }
    }

    public static void performVault(Player player, LivingEntity target) {
        // Determine direction based on WASD input
        float left = net.dndats.hackersandslashers.client.utils.ClientUtils.getLeftImpulse();
        float forward = net.dndats.hackersandslashers.client.utils.ClientUtils.getForwardImpulse();

        String anim = "roll_front";
        float tiltX = 0; // Sideways tilt (left/right)
        float tiltZ = 0; // Forward tilt
        
        if (Math.abs(left) > Math.abs(forward)) {
            if (left > 0) {
                tiltX = 1f; // Tilted left
            } else {
                tiltX = -1f; // Tilted right
            }
        } else {
            tiltZ = 1f; // Tilted forward
        }

        // Apply momentum based on direction relative to camera
        float f = player.getYRot() * ((float) Math.PI / 180F);
        float ax = (float) -Math.sin(f);
        float az = (float) Math.cos(f);
        float sx = (float) Math.cos(f);
        float sz = (float) Math.sin(f);

        // If no input, default to forward
        if (left == 0 && forward == 0) {
            forward = 1.0f;
            tiltZ = 1f;
        }

        double impulseX = (forward * ax) + (left * sx);
        double impulseZ = (forward * az) + (left * sz);

        Vec3 vaultDir = new Vec3(impulseX, 0, impulseZ).normalize();
        Vec3 vaultJump = vaultDir.scale(0.8).add(0, 0.4, 0);
        player.setDeltaMovement(vaultJump);

        net.dndats.hackersandslashers.datapacks.models.StancesData stances = net.dndats.hackersandslashers.utils.helper.ItemHelper.getStances(player.getMainHandItem());
        if (stances != null && stances.getOnVault(player) != null) {
            anim = stances.getOnVault(player);
        }

        Animator.playAnimation(player, anim, 1, false);

        Vec3 toTarget = target.position().subtract(player.position()).normalize();
        Vec3 targetPush = toTarget.scale(0.5).add(0, 0.2, 0);
        PacketDistributor.sendToServer(new C2S_PacketParkourHit(target.getId(), targetPush.x, targetPush.y, targetPush.z, net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts.VAULT));

        if (player.isInWater()) {
            player.playSound(SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, 1.0f, 1.5f);
        } else {
            player.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0f, 1.5f);
        }
        
        ClientCombatState state = ComboManager.getState(player);
        if (state != null) {
            state.hasPerformedAirRoll = false;
            state.hasPerformedAirDash = false;
            state.vaultTiltX = tiltX;
            state.vaultTiltZ = tiltZ;
            state.vaultAnimStartTick = player.tickCount;
        }
    }
}
