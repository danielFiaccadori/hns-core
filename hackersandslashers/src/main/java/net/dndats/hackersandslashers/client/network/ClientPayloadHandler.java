package net.dndats.hackersandslashers.client.network;

import net.dndats.hackersandslashers.client.effects.vfx.PlayerVfxManager;
import net.dndats.hackersandslashers.common.data.CustomResourcesData;
import net.dndats.hackersandslashers.common.data.PlayerArtifactData;
import net.dndats.hackersandslashers.common.data.PlayerRuneData;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.movement.jump.JumpOrigin;
import net.dndats.hackersandslashers.impl.combat.mechanics.movement.jump.JumpStateManager;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hackersandslashers.impl.manager.TemporaryAttributeManager;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.dndats.hackersandslashers.common.network.packets.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hnscript.scripting.reflection.HnsComponentSchema;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.impl.combat.mechanics.ability.AbilityManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.stealth.StealthPvp;
import net.dndats.hackersandslashers.impl.combat.resources.style.StyleResourceHelper;
import net.dndats.hackersandslashers.client.viewport.StealthClientManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.RemoteAttackManager;
import net.dndats.hackersandslashers.client.effects.DamageFlashManager;
import net.dndats.hackersandslashers.client.effects.afterimage.AfterimageManager;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.client.viewport.DamageIndicatorRenderer;
import net.dndats.hackersandslashers.client.viewport.HealthIndicatorRenderer;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.client.utils.ShockwaveDistortionHelper;
import net.dndats.hackersandslashers.animations.PlayerAnimator;
import net.dndats.hackersandslashers.assets.VisualEffects;
import net.dndats.hackersandslashers.assets.particles.critical.type.instance.CritGeneric;
import net.dndats.hackersandslashers.assets.particles.critical.type.providers.CritGenericProvider;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager;
import net.minecraft.world.item.ItemStack;
import net.dndats.hackersandslashers.client.animations.ClientMobAnimationManager;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;

@OnlyIn(Dist.CLIENT)
public class ClientPayloadHandler {

    // Warning, dear code inspector
    // This class is full of overloaded methods. I'm not proud of it, but it works, so... yeah

    public static void handle(S2C_PacketClientCancelAnimation message) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return;

        Entity entity = level.getEntity(message.entityId());
        if (entity instanceof Player player) {
            if (message.animationId() != null) {
                PlayerAnimator.cancelAnimation(level, player, message.animationId());
            } else {
                PlayerAnimator.cancelAnimation(level, player, null);
            }
        }
    }

    public static void handleMobAnimationCancel(S2C_PacketCancelMobAnimation message) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return;

        Entity entity = level.getEntity(message.entityId());
        if (entity instanceof LivingEntity living) {
            ClientMobAnimationManager.getAttackState(living).stop();
        }
    }

    public static void handlePlayMobAnimation(S2C_PacketPlayMobAnimation message) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return;

        Entity entity = level.getEntity(message.entityId());
        if (entity instanceof LivingEntity living) {
            ClientMobAnimationManager.startAttackAnimation(living, message.animationId(), message.haste());
        }
    }

    public static void handle(S2C_PacketDamageFlashEffect message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Entity targetEntity = mc.level.getEntity(message.targetEntityId());
        if (targetEntity != null) {
            boolean isEvaded = message.damageTag().toLowerCase().startsWith("evaded");
            boolean isZeroDamage = "zero_damage".equalsIgnoreCase(message.damageTag());
            int finalColor;
            long durationMs = 50L;

            if (isZeroDamage || isEvaded) {
                finalColor = 0xFFFFFF;
                durationMs = 250L;
            } else if (message.isCritical()) {
                finalColor = ClientConfig.DAMAGE_FLASH_CRITICAL_HIT.get();
            } else if (message.damageTag().contains("fire")) {
                finalColor = ClientConfig.DAMAGE_FLASH_FIRE.get();
            } else if (message.damageTag().contains("magic")) {
                finalColor = ClientConfig.DAMAGE_FLASH_MAGIC.get();
            } else {
                finalColor = ClientConfig.DAMAGE_FLASH_DEFAULT.get();
            }

            DamageFlashManager.setFlash(targetEntity, finalColor, durationMs, message.hitType(), message.squashRatio(), message.isLethal(), message.moveDirX(), message.moveDirY(), message.moveDirZ());

            if (isEvaded && targetEntity instanceof Player player) {
                AfterimageManager.trigger(player, 10, finalColor);
            }
        }
    }

    public static void handle(S2C_PacketPlayAnimationAtPlayer message) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        Entity entity = level.getEntity(message.entityId());
        if (!(entity instanceof AbstractClientPlayer clientPlayer)) return;

        ResourceLocation explicitLayer = resolveAnimationLayer(message.layer());
        PlayerAnimator.playAnimation(clientPlayer.level(), clientPlayer, message.animationName(), message.speed(), message.shouldMirror(), explicitLayer);
    }

    private static ResourceLocation resolveAnimationLayer(String layer) {
        if (layer == null || layer.isBlank()) {
            return null;
        }
        return switch (layer.trim().toUpperCase(Locale.ROOT)) {
            case "ATTACK" -> PlayerAnimator.ATTACK_LAYER;
            case "ACTION" -> PlayerAnimator.ACTION_LAYER;
            case "DEFENSE" -> PlayerAnimator.DEFENSE_LAYER;
            case "DODGE" -> PlayerAnimator.DODGE_LAYER;
            case "POSE", "POSE_ACTION" -> PlayerAnimator.POSE_ACTION_LAYER;
            default -> ResourceLocation.tryParse(layer.trim());
        };
    }

    public static void handle(S2C_PacketPlayCameraShake message) {
        if (ClientConfig.ENABLE_CRITICAL_BURST.get()) {
            CameraEffects.triggerCameraShake(message.duration(), message.intensity());
        }
    }

    public static void handle(S2C_PacketPutShadowFormTimeout message) {
        var client = Minecraft.getInstance();
        if (client.level != null) {
            Player attacker = client.level.getPlayerByUUID(message.attackerUUID());
            LocalPlayer observer = client.player;
            if (attacker != null && observer != null) {
                StealthPvp.putOnShadowFormTimeoutForObserver(observer, attacker);
            }
        }
    }

    public static void handle(S2C_PacketSpawnCritParticle message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        Entity entity = level.getEntity(message.entityId());
        if (entity != null) {

            VisualEffects.spawnParticles(
                    entity,
                    (thisLevel, ent) -> new CritGeneric(
                            thisLevel,
                            ent.getX(), ent.getY(), ent.getZ(),
                            0, 0, 0,
                            CritGenericProvider.SPRITE_SET,
                            ent
                    )
            );
        }
    }

    public static void handle(S2C_PacketSpawnDamageNumber message) {
        DamageIndicatorRenderer.addIndicator(
                message.damage(),
                message.isCrit(),
                new Vec3(message.x(), message.y(), message.z())
        );
    }

    public static void handle(S2C_PacketSpawnDetectionIndicatorParticle message) {
        StealthClientManager.addEffect(message.entityId(), 10);
    }

    public static void handle(S2C_PacketSpawnShockwaveParticle message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        double x = message.x();
        double y = message.y();
        double z = message.z();
        float radius = message.radius();

        // Spawn the main shockwave ring
        level.addParticle(ModParticles.SHOCKWAVE.get(), x, y, z, radius, 0, 0);

        for (int i = 0; i < 10; i++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0;
            double lateralSpeed = (radius * 0.15) + (level.random.nextDouble() * 0.15); 
            
            double dirX = Math.cos(angle) * lateralSpeed;
            double dirZ = Math.sin(angle) * lateralSpeed;
            double dirY = level.random.nextDouble() * 0.15 + 0.05; 

            level.addParticle(ModParticles.HEAVY_ATTACK_SPARK.get(), x, y, z, dirX, dirY, dirZ);
        }

        // Spawn filled ground blast distortion field extending past the particle ring
        ShockwaveDistortionHelper.spawn(x, y, z, radius);
    }

    public static void handle(S2C_PacketStyleSync message) {
        Player player = Minecraft.getInstance().player;
        byte oldPoints = player != null ? StyleResourceHelper.getStylePoints(player) : 0;

        StyleResourceHelper.setClientStylePoints(message.stylePoints());

        if (player != null) {
            player.setData(ModDataAttachments.STYLE_POINTS, message.stylePoints());
            
            if (message.stylePoints() >= 100 && oldPoints < 100) {
                player.playSound(SoundEvents.AMETHYST_BLOCK_FALL, 2.0f, 0.5f);
            }
        }
    }

    public static void handle(final S2C_PacketSyncAttackVisuals message) {
        Level level = Minecraft.getInstance().level;
        if (level != null) {
            Entity entity = level.getEntity(message.attackerId());
            if (entity instanceof LivingEntity living) {
                if (message.isActive()) {
                    RemoteAttackManager.startAttack(
                            message.attackerId(),
                            message.isOffhand(),
                            message.attackShape(),
                            message.swingDirection()
                    );
                } else {
                    RemoteAttackManager.stopAttack(message.attackerId());
                }
            }
        }
    }

    public static void handle(S2C_PacketSyncHealthIndicatorEffects message) {
        HealthIndicatorRenderer.updateSyncedEffects(message.entityId(), message.effects());
    }

    public static void handle(S2C_PacketSyncHealthIndicatorInfo message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) {
            Entity entity = level.getEntity(message.entityId());
            if (entity instanceof LivingEntity living) {

                living.setHealth(message.health());
                living.setAbsorptionAmount(message.absorption());
            }
        }
    }

    public static void handle(S2C_PacketSyncMobSightLevel message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Entity entity = mc.level.getEntity(message.entityId());
        if (entity instanceof Mob mob) {
            var neuralData = mob.getData(ModDataAttachments.MOB_DATA);
            // double value mapped from 0 to 100
            neuralData.getSightedPlayers().put(message.playerUUID(), (double) message.sightLevel());
        }
    }

    public static void handle(S2C_PacketUltimateStateSync message) {
        Player player = Minecraft.getInstance().player;
        if (player != null) {
            AbilityManager.setUltimateState(player, message.isActive());
        }
    }

    public static void handle(S2C_PacketUpdateClientTargetData message) {
        DebugManager.updateMobTargets(message.mobId(), message.targetIds());
    }

    public static void handle(S2C_PacketGrappleSync message) {
        if (Minecraft.getInstance().level != null) {
            Entity grappler = Minecraft.getInstance().level.getEntity(message.grapplerId());
            if (grappler instanceof Player player) {
                var data = player.getData(ModDataAttachments.PLAYER_COMBO_DATA);
                data.setGrappling(message.isGrappling());
                data.setGrappledTargetId(message.targetId());
            }
        }
    }

    public static void handle(S2C_PacketSyncCollisionModifier message) {
        Player player = Minecraft.getInstance().player;
        if (player != null && player.level() != null) {
            Entity entity = player.level().getEntity(message.targetId());
            if (entity instanceof LivingEntity living) {
                try {
                    OnHitEffectManager.CollisionModifierType modifier = OnHitEffectManager.CollisionModifierType.valueOf(message.modifierType());
                    OnHitEffectManager.applyCollisionModifier(living, modifier, message.ticks());
                } catch (IllegalArgumentException e) {
                    // Invalid type, ignore
                }
            }
        }
    }

    public static void handle(S2C_PacketDamageVignette message) {
        CameraEffects.triggerDamageVignette(message.damage(), message.maxHealth());
    }

    public static void handle(S2C_PacketTriggerAutoAttack message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            if (message.customStepJson() != null && !message.customStepJson().isBlank()) {
                try {
                    JsonObject obj = JsonParser.parseString(message.customStepJson()).getAsJsonObject();
                    WeaponComboStep step = HnsComponentSchema.of(WeaponComboStep.class).instantiateAndPopulate(obj, null);
                    ComboManager.executeCustomAttackStep(player, step);
                    return;
                } catch (Exception e) {
                    HackersAndSlashers.LOGGER.error("Failed to parse custom attack step in auto attack packet: {}", e.getMessage());
                }
            }

            if (message.comboIndexOverride() >= 0) {
                PlayerHelper.setComboIndex(player, message.comboIndexOverride());
            }

            ComboManager.triggerAutoAttack(player, message.count(), message.isPowerAttack());
        }
    }

    public static void handle(S2C_PacketApplyAttributeModifier message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            AttributeModifier.Operation[] ops = AttributeModifier.Operation.values();
            AttributeModifier.Operation op = (message.operationOrdinal() >= 0 && message.operationOrdinal() < ops.length)
                    ? ops[message.operationOrdinal()]
                    : AttributeModifier.Operation.ADD_VALUE;
            TemporaryAttributeManager.applyModifierLocally(
                    player,
                    message.modifierId(),
                    message.attributeId(),
                    message.amount(),
                    op,
                    message.charges(),
                    message.durationTicks()
            );
        }
    }

    public static void handle(S2C_PacketSyncPlayerRunes message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && message.runes() != null) {
            PlayerRuneData runeData = player.getData(ModDataAttachments.PLAYER_RUNE_DATA);
            for (int i = 0; i < message.runes().size(); i++) {
                runeData.setRune(i, message.runes().get(i));
            }
            RuneManager.refreshPlayerRuneAttributes(player);
        }
    }

    public static void handle(S2C_PacketSyncPlayerArtifacts message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && message.artifacts() != null) {
            PlayerArtifactData artifactData = player.getData(ModDataAttachments.PLAYER_ARTIFACT_DATA);
            for (int i = 0; i < message.artifacts().size(); i++) {
                artifactData.setArtifact(i, message.artifacts().get(i));
            }
        }
    }

    public static void handle(S2C_PacketTriggerClientScriptAction message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || message == null || message.actionName() == null || message.actionName().isBlank()) {
            return;
        }
        try {
            JsonObject params = (message.paramsJson() != null && !message.paramsJson().isBlank())
                    ? JsonParser.parseString(message.paramsJson()).getAsJsonObject()
                    : new JsonObject();
            ActionExecutor.executeAction(player, null, message.actionName(), params);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Failed to execute server-forwarded client script action {}: {}",
                    message.actionName(), e.getMessage());
        }
    }

    public static void handle(S2C_PacketSyncCombatResource message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || message == null || message.resources() == null) {
            return;
        }
        CustomResourcesData data = player.getData(ModDataAttachments.CUSTOM_RESOURCES);
        data.replaceAllValues(message.resources());
    }

    public static void handle(S2C_PacketSyncRedirectedStyle message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && message != null) {
            FightStyleManager.applyClientSync(player, message.styleId());
        }
    }

    public static void handle(S2C_PacketSyncJumpState message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && message != null) {
            JumpStateManager.applySyncedOrigin(player, JumpOrigin.fromOrdinal(message.originOrdinal()));
        }
    }

    public static void handle(S2C_PacketSyncAbilityCooldown message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && message != null) {
            AbilityManager.applySyncedCooldown(player, message.abilityId(), message.remainingTicks());
        }
    }

    public static void handle(S2C_PacketSyncActiveAbilities message) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && message != null) {
            AbilityManager.applySyncedActiveAbilities(player, message.activeAbilityIds());
        }
    }
}
