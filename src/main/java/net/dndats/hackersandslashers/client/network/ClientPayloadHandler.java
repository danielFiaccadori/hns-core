package net.dndats.hackersandslashers.client.network;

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

import java.lang.reflect.Type;
import java.util.Map;
import java.util.UUID;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import net.dndats.hackersandslashers.datapacks.models.TrailDefinition;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.TrailSystem;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.setup.ModDataAttachments;
import net.dndats.hackersandslashers.common.setup.ModParticles;
import net.dndats.hackersandslashers.config.ClientConfig;
import net.dndats.hackersandslashers.impl.combat.mechanics.stealth.StealthPvp;
import net.dndats.hackersandslashers.client.viewport.StealthClientManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.ultimate.UltimateManager;
import net.dndats.hackersandslashers.client.effects.HitStopManager;
import net.dndats.hackersandslashers.client.effects.ParryHitManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.RemoteAttackManager;
import net.dndats.hackersandslashers.client.effects.DamageFlashManager;
import net.dndats.hackersandslashers.client.viewport.DamageIndicatorRenderer;
import net.dndats.hackersandslashers.client.viewport.HealthIndicatorRenderer;
import net.dndats.hackersandslashers.client.viewport.CameraEffects;
import net.dndats.hackersandslashers.client.utils.ShockwaveDistortionHelper;
import net.dndats.api.animations.PlayerAnimator;
import net.dndats.api.assets.VisualEffects;
import net.dndats.hackersandslashers.assets.particles.critical.type.instance.CritGeneric;
import net.dndats.hackersandslashers.assets.particles.critical.type.providers.CritGenericProvider;
import net.dndats.hackersandslashers.assets.particles.effects.stun.instance.StaggerIndicator;
import net.dndats.hackersandslashers.assets.particles.effects.stun.providers.StaggerIndicatorProvider;
import net.dndats.hackersandslashers.datapacks.models.WeaponStatOverride;
import net.dndats.hackersandslashers.datapacks.models.WeaponTrailOverride;
import net.dndats.hackersandslashers.datapacks.loaders.WeaponStatOverrideLoader;
import net.dndats.hackersandslashers.datapacks.models.MoveDefinition;
import net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.WeaponAnalyzerCache;
import net.dndats.hackersandslashers.utils.helper.ItemHelper;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/**
 * Client-side network packet handler responsible for intercepting server packets,
 * updating client combat states, triggering animations, rendering visual effects,
 * and dispatching client-side VFX (e.g., parry flashes, trails, vignettes).
 */
@OnlyIn(Dist.CLIENT)
public class ClientPayloadHandler {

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
            net.dndats.hackersandslashers.client.animations.ClientMobAnimationManager.getAttackState(living).stop();
        }
    }

    public static void handlePlayMobAnimation(net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayMobAnimation message) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return;

        Entity entity = level.getEntity(message.entityId());
        if (entity instanceof LivingEntity living) {
            net.dndats.hackersandslashers.client.animations.ClientMobAnimationManager.startAttackAnimation(living, message.animationId(), message.haste());
        }
    }

    public static void handle(S2C_PacketDamageFlashEffect message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Entity targetEntity = mc.level.getEntity(message.targetEntityId());
        if (targetEntity != null) {
            int finalColor;

            if (message.isCritical()) {
                finalColor = ClientConfig.DAMAGE_FLASH_CRITICAL_HIT.get();

                // Reuses the packet to start the hit-stop feature
                HitStopManager.trigger(targetEntity, 4);
                
            } else if (message.damageTag().contains("fire")) {
                finalColor = ClientConfig.DAMAGE_FLASH_FIRE.get();
            } else if (message.damageTag().contains("magic")) {
                finalColor = ClientConfig.DAMAGE_FLASH_MAGIC.get();
            } else {
                finalColor = ClientConfig.DAMAGE_FLASH_DEFAULT.get();
            }

            DamageFlashManager.setFlash(targetEntity, finalColor, message.hitType(), message.squashRatio(), message.isLethal(), message.moveDirX(), message.moveDirY(), message.moveDirZ());
        }
    }

    public static void handle(S2C_PacketPlayAnimationAtPlayer message) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;

        Entity entity = level.getEntity(message.entityId());
        if (!(entity instanceof AbstractClientPlayer clientPlayer)) return;

        PlayerAnimator.playAnimation(clientPlayer.level(), clientPlayer, message.animationName(), message.speed(), message.shouldMirror());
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

    public static void handle(S2C_PacketSpawnAttackParticle message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        if (ClientConfig.ENABLE_ATTACK_PARTICLES.get()) {
            ParticleOptions particleOptions = message.isCritical() ? ModParticles.ATTACK_SPARK_CRIT_GENERIC.get() : ModParticles.ATTACK_SPARK.get();

            Entity entity = level.getEntity(message.entityId());
            if (entity != null) {

                double dX = message.dirX();
                double dY = message.dirY();
                double dZ = message.dirZ();

                if (entity instanceof LivingEntity) {
                    for (int i = 0; i < Math.clamp(message.damageAmount(), 3, 8); i++) {
                        double spawnX = message.hasExactHitPos() ? message.hitX() : entity.getX();
                        double spawnY = message.hasExactHitPos() ? message.hitY() : entity.getY() + entity.getBbHeight() / 2 + 0.25;
                        double spawnZ = message.hasExactHitPos() ? message.hitZ() : entity.getZ();
                        
                        level.addParticle(
                                particleOptions,
                                spawnX,
                                spawnY,
                                spawnZ,
                                dX, dY, dZ
                        );
                    }
                } else if (entity instanceof Projectile projectile) {
                    for (int i = 0; i < 15; i++) {
                        level.addParticle(
                                particleOptions,
                                projectile.getX(), projectile.getY(), projectile.getZ(),
                                dX, dY, dZ
                        );
                    }
                }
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

        // Spawn heavy sparks exploding outwards in a flat ring (upside-down hat)
        for (int i = 0; i < 10; i++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0;
            // Scale the speed based on the shockwave radius so they fly up to a maximum of 50% of the shockwave
            double lateralSpeed = (radius * 0.15) + (level.random.nextDouble() * 0.15); 
            
            double dirX = Math.cos(angle) * lateralSpeed;
            double dirZ = Math.sin(angle) * lateralSpeed;
            double dirY = level.random.nextDouble() * 0.15 + 0.05; // Barely goes up

            level.addParticle(ModParticles.HEAVY_ATTACK_SPARK.get(), x, y, z, dirX, dirY, dirZ);
        }

        // Spawn filled ground blast distortion field extending past the particle ring
        ShockwaveDistortionHelper.spawn(x, y, z, radius);
    }

    public static void handle(S2C_PacketSpawnStaggerParticle message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        Entity entity = level.getEntity(message.entityId());
        if (entity instanceof LivingEntity livingEntity) {
            livingEntity.addEffect(new MobEffectInstance(net.dndats.hackersandslashers.common.setup.ModMobEffects.STAGGER, message.duration(), 0, false, false));
            VisualEffects.spawnParticles(
                    entity,
                    (thisLevel, ent) -> new StaggerIndicator(
                            thisLevel,
                            ent.getX(), ent.getY(), ent.getZ(),
                            0, 0, 0,
                            StaggerIndicatorProvider.SPRITE_SET,
                            ent
                    )
            );
        }
    }

    public static void handle(S2C_PacketStyleSync message) {
        Player player = Minecraft.getInstance().player;
        byte oldPoints = player != null ? UltimateManager.getStylePoints(player) : 0;

        UltimateManager.setClientStylePoints(message.stylePoints());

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

    public static void handle(S2C_PacketSyncCombatData message) {
        try {
            Gson gson = new Gson();

            Type weaponMapType = new TypeToken<Map<String, WeaponStatOverride>>(){}.getType();
            Map<String, WeaponStatOverride> rawWeapons = gson.fromJson(message.weaponsJson(), weaponMapType);

            WeaponStatOverrideLoader.INSTANCE.overrides.clear();
            if (rawWeapons != null) {
                rawWeapons.forEach((k, v) -> WeaponStatOverrideLoader.INSTANCE.overrides.put(ResourceLocation.parse(k), v));
            }

            Type moveMapType = new TypeToken<Map<String, MoveDefinition>>(){}.getType();
            Map<String, MoveDefinition> rawMoves = gson.fromJson(message.movesJson(), moveMapType);

            MoveDefinitionLoader.INSTANCE.moves.clear();
            if (rawMoves != null) {
                rawMoves.forEach((k, v) -> MoveDefinitionLoader.INSTANCE.moves.put(ResourceLocation.parse(k), v));
            }

            int syncedTrailsCount = 0;
            if (message.trailsJson() != null && !message.trailsJson().isBlank()) {
                TrailSystem.CLIENT_TRAILS.clear();
                JsonObject trailsObj = JsonParser.parseString(message.trailsJson()).getAsJsonObject();
                for (Map.Entry<String, JsonElement> entry : trailsObj.entrySet()) {
                    try {
                        ResourceLocation id = ResourceLocation.parse(entry.getKey());
                        TrailDefinition def = TrailDefinition.fromJson(entry.getValue().getAsJsonObject());
                        TrailSystem.CLIENT_TRAILS.put(id, def);
                        syncedTrailsCount++;
                    } catch (Exception e) {
                        HackersAndSlashers.LOGGER.error("Failed to parse synced trail {}: {}", entry.getKey(), e.getMessage());
                    }
                }
            }

            HackersAndSlashers.LOGGER.info("Successfully Synced Combat Data! Weapons: {} | Moves: {} | Trails: {}",
                    rawWeapons != null ? rawWeapons.size() : 0,
                    rawMoves != null ? rawMoves.size() : 0,
                    syncedTrailsCount);

        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Failed to Sync Combat Data!", e);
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
                // Atualiza a vida instantaneamente, corrigindo a lerdeza do PvP Vanilla!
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
            net.dndats.hackersandslashers.impl.combat.mechanics.ultimate.UltimateManager.setUltimateState(player, message.isActive());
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

    /**
     * Handles parry VFX spawn packet on the client, rendering weapon parry particles
     * and activating local camera FOV effects.
     *
     * @param message The server packet with the parrying entity's ID.
     */
    public static void handle(S2C_PacketSpawnParryVFX message) {
        LocalPlayer localPlayer = Minecraft.getInstance().player;
        if (localPlayer != null && localPlayer.getId() == message.entityId()) {
            CameraEffects.triggerParryFov();
        }

        Level level = Minecraft.getInstance().level;
        if (level == null) return;

        Entity entity = level.getEntity(message.entityId());
        if (entity instanceof LivingEntity living) {
            if (living instanceof Player player) {
                ParryHitManager.onParrySuccess(player, message.attackerId());
            }

            ItemStack weapon = living.getMainHandItem();
            boolean isLeftHand = false;
            if (weapon.isEmpty() && !living.getOffhandItem().isEmpty()) {
                weapon = living.getOffhandItem();
                isLeftHand = true;
            }

            // Always spawn centered on the crosshair / eye look direction
            Vector3f hitPos = new Vector3f((float) living.getX(), (float) living.getEyeY(), (float) living.getZ())
                    .add(living.getViewVector(1.0f).toVector3f().mul(1.15f));

            Vector3f moveDir = living.getViewVector(1.0f).toVector3f();
            if (moveDir.lengthSquared() < 0.0001f) {
                moveDir.set(0, 0, 1);
            } else {
                moveDir.normalize();
            }

            WeaponTrailOverride trailOverride = null;
            WeaponStatOverride preset = ItemHelper.resolvePresetStats(weapon);
            if (preset != null && preset.parryParticle != null) {
                trailOverride = preset.parryParticle;
            }
            if (trailOverride == null || trailOverride.base_trail == null) {
                trailOverride = new WeaponTrailOverride();
                trailOverride.base_trail = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "trail_parry");
            }

            int color = (weapon != null && !weapon.isEmpty()) ? WeaponAnalyzerCache.getAnalysis(weapon).color : 0xFFFFFF;

            TrailSystem.spawnParryParticle(living, weapon, hitPos, moveDir, 1.5f, color, false, isLeftHand, trailOverride);
        }
    }

    public static void handle(S2C_PacketDamageVignette message) {
        CameraEffects.triggerDamageVignette(message.damage(), message.maxHealth());
    }
}
