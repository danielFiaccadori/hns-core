package net.dndats.hackersandslashers.handlers.movement;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.client.utils.SpamTracker;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketGrappleState;
import net.dndats.hackersandslashers.datapacks.models.StancesData;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.movement.parkour.CombatParkourManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyManager;
import net.dndats.hackersandslashers.utils.FancyLogger;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;


@EventBusSubscriber(modid = HackersAndSlashers.MODID)
public class CombatParkourHandler {

    @SubscribeEvent
    public static void handleDodgeBehavior(LivingIncomingDamageEvent event) {
        try {
            CombatParkourManager.dodgeBehavior(event);
        } catch (Exception e) {
            FancyLogger.log(e);
        }
    }

    @EventBusSubscriber(modid = HackersAndSlashers.MODID, value = Dist.CLIENT)
    public static class Client {

        private static boolean wasJumping = false;
        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Pre event) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) return;

            // Tick cooldowns and states in Manager
            CombatParkourManager.tickCooldowns();
            CombatParkourManager.tickState(player);

            // -- Parkour Logic (Vault / Kick-off) --
            boolean isJumping = Minecraft.getInstance().options.keyJump.isDown();
            boolean justPressedJump = isJumping && !wasJumping;
            boolean justReleasedJump = !isJumping && wasJumping;
            wasJumping = isJumping;

            if (justPressedJump && !player.isPassenger() && !PlayerHelper.isFlying(player)) {
                if (PlayerHelper.lastComboStep(player) != null && BladeTracker.isCurrentAttackPower()) {
                    var override = ItemHelper.resolvePresetStats(player.getMainHandItem());
                    WeaponComboStep powerStep = null;
                    if (override != null && override.moveset != null) {
                        var attackAction = override.moveset.actions.get("hackersandslashers:hns_weapon_attack_event");
                        if (attackAction != null) {
                            int comboIndex = PlayerHelper.getComboIndex(player);
                            boolean sameStyle = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
                            java.util.List<WeaponComboStep> attackList = sameStyle && !attackAction.dualHanded.isEmpty() ? attackAction.dualHanded : attackAction.oneHanded;
                        if (!attackList.isEmpty()) {
                            WeaponComboStep currentStep = attackList.get(comboIndex % attackList.size());
                            if (currentStep != null && currentStep.onPowerAttack != null) {
                                powerStep = currentStep.onPowerAttack;
                            }
                        }
                    }
                    }
                    if (powerStep != null && powerStep.jumpImpulseStrength != null && powerStep.jumpImpulseStrength > 0.0f) {
                        Vec3 vel = player.getDeltaMovement();
                        player.setDeltaMovement(vel.add(0, powerStep.jumpImpulseStrength, 0));
                    }
                }
            }

            ClientCombatState state = ComboManager.getState(player);

            // Grapple Start
            StancesData stances = ItemHelper.getStances(player.getMainHandItem());
            boolean canGrapple = stances != null && stances.getOnGrappleHold(player) != null;

            if (canGrapple && !player.onGround() && !player.isPassenger() && !PlayerHelper.isFlying(player) && justPressedJump && CombatParkourManager.getParkourCooldown() == 0 && !player.isBlocking() && !PlayerHelper.isParrying(player)) {
                AABB searchBox = player.getBoundingBox().inflate(1.25);
                List<LivingEntity> entities = player.level().getEntitiesOfClass(LivingEntity.class, searchBox, e -> e != player && e.isAlive());

                if (!entities.isEmpty()) {
                    LivingEntity target = entities.get(0);
                    
                    // Dynamic size check: compare target height to current player height
                    double playerHeight = player.getBbHeight();
                    double targetHeight = target.getBbHeight();

                    // Tier 1: Tiny mob (< 0.5 * playerHeight) -> bypass grapple and perform parkour vault/kick-off directly
                    if (targetHeight < playerHeight * 0.5) {
                        if (CombatHelper.isInActiveHitbox(player)) {
                            return;
                        }
                        boolean isMoveBackwardDown = Minecraft.getInstance().options.keyDown.isDown();
                        if (isMoveBackwardDown) {
                            if (stances.getOnKickOff(player) != null && EnergyHelper.tryConsume(player, EnergyCosts.KICK_OFF)) {
                                ComboManager.performFeint(player);
                                CombatParkourManager.performKickOff(player, target);
                                CombatParkourManager.setParkourCooldown(5);
                            }
                        } else {
                            if (stances.getOnVault(player) != null && EnergyHelper.tryConsume(player, EnergyCosts.VAULT)) {
                                ComboManager.performFeint(player);
                                CombatParkourManager.performVault(player, target);
                                CombatParkourManager.setParkourCooldown(5);
                            }
                        }
                        return;
                    }

                    if (true) {
                        state.grappledEntity = target;
                        state.grappleTicks = 0;
                        PlayerHelper.setComboIndex(player, 0);
                        state.currentLastAttackComboTicker = 0;
                        state.grappleBasicAttackCount = 0;
                        state.grapplePowerAttackCount = 0;
                        state.initialBoneMatrix = null;
                        state.grappleSurfaceNormal = null;
                        player.setNoGravity(true);
                        player.setDeltaMovement(Vec3.ZERO);
                        Vec3 diff = player.position().subtract(target.position());
                        double distance = diff.horizontalDistance();
                        double minDistance = (player.getBbWidth() + target.getBbWidth()) / 2.0;
                        double maxDistance = minDistance + 0.5;
                        
                        if (distance < minDistance || distance == 0) {
                            if (distance == 0) diff = new Vec3(1, diff.y, 0); // fallback
                            diff = new Vec3(diff.x, 0, diff.z).normalize().scale(minDistance).add(0, diff.y, 0);
                        } else if (distance > maxDistance) {
                            diff = new Vec3(diff.x, 0, diff.z).normalize().scale(maxDistance).add(0, diff.y, 0);
                        }
                        
                        // Store the offset in local space relative to the target's body rotation
                        float rads = target.yBodyRot * (float)Math.PI / 180F;
                        state.grappleLocalOffset = diff.yRot(rads);
                        state.lastTargetYRot = target.yBodyRot;
                        state.attachedBonePath = null;
                        state.boneLocalOffset = null;
                        
                        // Check if player is behind the mob (in local space: Z+ is front, Z- is back)
                        boolean isBehind = state.grappleLocalOffset.z < 0;
                        
                        PacketDistributor.sendToServer(new C2S_PacketGrappleState(target.getId(), true, isBehind));
                    }
                }
            }

            // Dead entity or flying check
            if (state.grappledEntity != null && (!state.grappledEntity.isAlive() || PlayerHelper.isFlying(player))) {
                CombatParkourManager.endGrapple(player, state);
            }

            // Grapple Tick
            if (isJumping && state.grappledEntity != null) {
                double maxDist = state.grappledEntity.getBbHeight() + state.grappledEntity.getBbWidth() + 4.0;
                if (state.grappledEntity.distanceToSqr(player) > maxDist * maxDist) {
                    // Target got too far, break grapple normally
                    CombatParkourManager.endGrapple(player, state);
                } else if (EnergyManager.getCurrentEnergy() <= 0) {
                    // Energy depleted, LAUNCH the player!
                    Vec3 launchVector = state.currentGrappleVelocity;
                    if (launchVector != null && launchVector.lengthSqr() > 0.001) {
                        double len = launchVector.length();
                        if (len > 1.5) launchVector = launchVector.normalize().scale(1.5);
                        launchVector = launchVector.add(0, 0.4, 0);
                        player.setDeltaMovement(launchVector);
                    } else {
                        player.setDeltaMovement(player.getLookAngle().scale(-0.5).add(0, 0.3, 0));
                    }
                    CombatParkourManager.endGrapple(player, state);
                } else {
                    float baseDrain = 0.05f;
                    if (state.grappledEntity.swinging) {
                        baseDrain = 0.4f;
                    } else if (state.grappledEntity.position().distanceToSqr(state.grappledEntity.xOld, state.grappledEntity.yOld, state.grappledEntity.zOld) > 0.0001) {
                        baseDrain = 0.15f;
                    }
                    
                    EnergyManager.consumeEnergy(baseDrain);
                    state.grappleTicks++;
                }
            }

            // Grapple Release (Vault / Kick-off)
            if (justReleasedJump && state.grappledEntity != null) {
                if (!PlayerHelper.isFlying(player)) {
                    boolean isMoveBackwardDown = Minecraft.getInstance().options.keyDown.isDown();
                    
                    stances = ItemHelper.getStances(player.getMainHandItem());

                    if (isMoveBackwardDown) {
                        if (stances != null && stances.getOnKickOff(player) != null && EnergyHelper.tryConsume(player, EnergyCosts.KICK_OFF)) {
                            ComboManager.performFeint(player);
                            CombatParkourManager.performKickOff(player, state.grappledEntity);
                            CombatParkourManager.setParkourCooldown(5);
                        }
                    } else {
                        if (stances != null && stances.getOnVault(player) != null && EnergyHelper.tryConsume(player, EnergyCosts.VAULT)) {
                            ComboManager.performFeint(player);
                            CombatParkourManager.performVault(player, state.grappledEntity);
                            CombatParkourManager.setParkourCooldown(5);
                        }
                    }
                }
                
                CombatParkourManager.endGrapple(player, state);
            }

            // -- Roll Logic --
            if (ModKeybinds.ROLL.consumeClick()) {
                SpamTracker.trackAction("ROLL");
                if (!player.isPassenger()) tryTriggerRoll(player);
            }

            // -- Dash Logic --
            if (ModKeybinds.DASH.consumeClick()) {
                SpamTracker.trackAction("DASH");
                if (!player.isPassenger()) tryTriggerDash(player);
            }
        }

        @SubscribeEvent
        public static void onClientTickPost(ClientTickEvent.Post event) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) return;
            ClientCombatState state = ComboManager.getState(player);
            boolean isJumping = Minecraft.getInstance().options.keyJump.isDown();
            
            if (isJumping && state.grappledEntity != null) {
                CombatParkourManager.tickGrapple(player, state.grappledEntity);
            }
        }

        /**
         * Intercepts player movement input updates to reset aerial parkour states upon landing
         * and delegates crouch leaning peeking controls to CombatParkourManager.
         *
         * @param event the movement input update event
         */
        @SubscribeEvent
        public static void onMovementInput(MovementInputUpdateEvent event) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) return;

            ClientCombatState state = ComboManager.getState(player);
            if (player.onGround() || player.isInWater() || PlayerHelper.isFlying(player)) {
                state.hasPerformedAirRoll = false;
                state.hasPerformedAirDash = false;
            }

            CombatParkourManager.handleLeanInput(player, event.getInput(), ModKeybinds.DASH.isDown());
        }

        private static void tryTriggerRoll(LocalPlayer player) {
            if (CombatParkourManager.getDodgeCooldown() == 0 && CombatParkourManager.canRoll(player)) {
                if (EnergyHelper.tryConsume(player, EnergyCosts.ROLL)) {
                    CombatParkourManager.setDodgeCooldown(10);
                    CombatParkourManager.triggerRoll(player);
                }
            }
        }

        private static void tryTriggerDash(LocalPlayer player) {
            if (player.isCrouching()) return;
            if (CombatParkourManager.getDodgeCooldown() == 0 && CombatParkourManager.canDash(player)) {
                if (EnergyHelper.tryConsume(player, EnergyCosts.DASH)) {
                    CombatParkourManager.setDodgeCooldown(10);
                    CombatParkourManager.triggerDash(player);
                }
            }
        }
    }
}
