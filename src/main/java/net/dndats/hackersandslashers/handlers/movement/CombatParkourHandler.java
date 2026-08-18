package net.dndats.hackersandslashers.handlers.movement;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModKeybinds;
import net.dndats.hackersandslashers.datapacks.enums.WeaponHandedness;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.BladeTracker;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientCombatState;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.movement.parkour.CombatParkourManager;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.utils.FancyLogger;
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
        private static boolean wasWDown = false;
        private static boolean wasADown = false;
        private static boolean wasSDown = false;
        private static boolean wasDDown = false;

        private static int lastWReleaseTick = -100;
        private static int lastAReleaseTick = -100;
        private static int lastSReleaseTick = -100;
        private static int lastDReleaseTick = -100;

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

            if (justPressedJump) {
                if (PlayerHelper.lastComboStep(player) != null && BladeTracker.isCurrentAttackPower()) {
                    var override = ItemHelper.resolvePresetStats(player.getMainHandItem());
                    WeaponComboStep powerStep = null;
                    if (override != null && override.moveset != null && override.moveset.onPowerAttack != null) {
                        boolean sameStyle = ItemHelper.isSameStyle(player.getMainHandItem(), player.getOffhandItem());
                        if (sameStyle && !override.moveset.onPowerAttack.dualHanded.isEmpty()) powerStep = override.moveset.onPowerAttack.dualHanded.get(0);
                        else if (!override.moveset.onPowerAttack.oneHanded.isEmpty()) powerStep = override.moveset.onPowerAttack.oneHanded.get(0);
                    }
                    if (powerStep != null && powerStep.jumpImpulseStrength != null && powerStep.jumpImpulseStrength > 0.0f) {
                        net.minecraft.world.phys.Vec3 vel = player.getDeltaMovement();
                        player.setDeltaMovement(vel.add(0, powerStep.jumpImpulseStrength, 0));
                    }
                }
            }

            boolean isTwoHanded = ItemHelper.getHandedness(player.getMainHandItem()) == WeaponHandedness.TWO_HANDED;
            boolean hasShield = player.getOffhandItem().getItem() instanceof net.minecraft.world.item.ShieldItem;
            ClientCombatState state = ComboManager.getState(player);

            // Grapple Start
            if (!player.onGround() && justPressedJump && CombatParkourManager.getParkourCooldown() == 0 && !player.isBlocking() && !PlayerHelper.isParrying(player)) {
                AABB searchBox = player.getBoundingBox().inflate(1.25);
                List<LivingEntity> entities = player.level().getEntitiesOfClass(LivingEntity.class, searchBox, e -> e != player && e.isAlive());

                if (!entities.isEmpty()) {
                    LivingEntity target = entities.get(0);
                    if (!isTwoHanded && !hasShield) {
                        state.grappledEntity = target;
                        state.grappleTicks = 0;
                        PlayerHelper.setComboIndex(player, 0);
                        state.currentLastAttackComboTicker = 0;
                        state.grappleBasicAttackCount = 0;
                        state.grapplePowerAttackCount = 0;
                        net.minecraft.world.phys.Vec3 diff = player.position().subtract(target.position());
                        double distance = diff.horizontalDistance();
                        double minDistance = (player.getBbWidth() + target.getBbWidth()) / 2.0;
                        double maxDistance = minDistance + 0.5;
                        
                        if (distance < minDistance || distance == 0) {
                            if (distance == 0) diff = new net.minecraft.world.phys.Vec3(1, diff.y, 0); // fallback
                            diff = new net.minecraft.world.phys.Vec3(diff.x, 0, diff.z).normalize().scale(minDistance).add(0, diff.y, 0);
                        } else if (distance > maxDistance) {
                            diff = new net.minecraft.world.phys.Vec3(diff.x, 0, diff.z).normalize().scale(maxDistance).add(0, diff.y, 0);
                        }
                        
                        state.grappleOffset = diff;
                        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketGrappleState(target.getId(), true));
                    }
                }
            }

            // Dead entity check
            if (state.grappledEntity != null && !state.grappledEntity.isAlive()) {
                state.grappledEntity = null;
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketGrappleState(0, false));
            }

            // Grapple Tick
            if (isJumping && state.grappledEntity != null) {
                if (state.grappledEntity.distanceToSqr(player) > 16.0) {
                    // Target got too far, break grapple
                    state.grappledEntity = null;
                    net.neoforged.neoforge.network.PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketGrappleState(0, false));
                } else {
                    CombatParkourManager.tickGrapple(player, state.grappledEntity);
                    state.grappleTicks++;
                }
            }

            // Grapple Release (Vault / Kick-off)
            if (justReleasedJump && state.grappledEntity != null) {
                boolean isMoveBackwardDown = Minecraft.getInstance().options.keyDown.isDown();
                
                if (isMoveBackwardDown) {
                    if (EnergyHelper.tryConsume(player, net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts.KICK_OFF)) {
                        CombatParkourManager.performKickOff(player, state.grappledEntity);
                        CombatParkourManager.setParkourCooldown(5);
                    }
                } else {
                    if (EnergyHelper.tryConsume(player, net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts.VAULT)) {
                        CombatParkourManager.performVault(player, state.grappledEntity);
                        CombatParkourManager.setParkourCooldown(5);
                    }
                }
                
                state.grappledEntity = null;
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new net.dndats.hackersandslashers.common.network.packets.C2S_PacketGrappleState(0, false));
            }

            // -- Dodge Logic (Alt = Roll) --
            if (ModKeybinds.DODGE.consumeClick()) {
                tryTriggerRoll(player);
            }

            // -- Dash Logic (Double Tap W, A, S, D) --
            int currentTick = player.tickCount;
            boolean isWDown = Minecraft.getInstance().options.keyUp.isDown();
            boolean isADown = Minecraft.getInstance().options.keyLeft.isDown();
            boolean isSDown = Minecraft.getInstance().options.keyDown.isDown();
            boolean isDDown = Minecraft.getInstance().options.keyRight.isDown();

            if (!isWDown && wasWDown) {
                lastWReleaseTick = currentTick;
            }
            if (isWDown && !wasWDown) {
                if (currentTick - lastWReleaseTick <= 4) {
                    tryTriggerDash(player);
                    lastWReleaseTick = -100; // Consume the double tap
                }
            }

            if (!isADown && wasADown) {
                lastAReleaseTick = currentTick;
            }
            if (isADown && !wasADown) {
                if (currentTick - lastAReleaseTick <= 4) {
                    tryTriggerDash(player);
                    lastAReleaseTick = -100;
                }
            }

            if (!isSDown && wasSDown) {
                lastSReleaseTick = currentTick;
            }
            if (isSDown && !wasSDown) {
                if (currentTick - lastSReleaseTick <= 4) {
                    tryTriggerDash(player);
                    lastSReleaseTick = -100;
                }
            }

            if (!isDDown && wasDDown) {
                lastDReleaseTick = currentTick;
            }
            if (isDDown && !wasDDown) {
                if (currentTick - lastDReleaseTick <= 4) {
                    tryTriggerDash(player);
                    lastDReleaseTick = -100;
                }
            }

            wasWDown = isWDown;
            wasADown = isADown;
            wasSDown = isSDown;
            wasDDown = isDDown;
        }

        @SubscribeEvent
        public static void onMovementInput(MovementInputUpdateEvent event) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) return;

            ClientCombatState state = ComboManager.getState(player);

            // Reset aerial action charges when landing
            if (player.onGround() || player.isInWater()) {
                state.hasPerformedAirRoll = false;
                state.hasPerformedAirDash = false;
            }
        }

        private static void tryTriggerRoll(LocalPlayer player) {
            if (CombatParkourManager.getDodgeCooldown() == 0 && CombatParkourManager.canRoll(player)) {
                if (EnergyHelper.tryConsume(player, net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts.ROLL)) {
                    CombatParkourManager.setDodgeCooldown(10);
                    CombatParkourManager.triggerRoll(player);
                }
            }
        }

        private static void tryTriggerDash(LocalPlayer player) {
            if (player.isCrouching()) return;
            if (CombatParkourManager.getDodgeCooldown() == 0 && CombatParkourManager.canDash(player)) {
                if (EnergyHelper.tryConsume(player, net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyCosts.DASH)) {
                    CombatParkourManager.setDodgeCooldown(10);
                    CombatParkourManager.triggerDash(player);
                }
            }
        }
    }
}
