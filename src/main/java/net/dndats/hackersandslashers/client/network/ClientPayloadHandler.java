package net.dndats.hackersandslashers.client.network;

import net.dndats.hackersandslashers.client.assets.AssetCache;
import net.dndats.hackersandslashers.client.assets.VirtualSoundReloader;
import net.dndats.hackersandslashers.common.data.PlayerRuneData;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ActionExecutor;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ComboManager;
import net.dndats.hackersandslashers.impl.manager.RuneManager;
import net.dndats.hackersandslashers.impl.manager.TemporaryAttributeManager;
import net.dndats.hackersandslashers.scripting.sync.ScriptSyncHelper;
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

import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import net.dndats.hackersandslashers.scripting.components.AbilitiesComponent;
import net.dndats.hackersandslashers.scripting.script_classes.TrailDefinition;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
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
import net.dndats.hackersandslashers.client.effects.afterimage.AfterimageManager;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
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
import net.dndats.hackersandslashers.scripting.script_classes.CombatItem;
import net.dndats.hackersandslashers.scripting.loaders.CombatItemLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MoveDefinition;
import net.dndats.hackersandslashers.scripting.loaders.MoveDefinitionLoader;
import net.dndats.hackersandslashers.scripting.loaders.RuneDefinitionLoader;
import net.dndats.hackersandslashers.scripting.script_classes.RuneDefinition;
import net.dndats.hackersandslashers.debug.DebugManager;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager;
import net.minecraft.world.item.ItemStack;
import net.dndats.hackersandslashers.client.animations.ClientMobAnimationManager;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;


@OnlyIn(Dist.CLIENT)
public class ClientPayloadHandler {

    // ⚠ Warning, dear code inspector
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

                // Reuses the packet to start the hit-stop feature
                HitStopManager.trigger(targetEntity, 4);
                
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

    public static void handle(S2C_PacketSpawnStaggerParticle message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;

        Entity entity = level.getEntity(message.entityId());
        if (entity instanceof LivingEntity livingEntity) {
            livingEntity.addEffect(new MobEffectInstance(ModMobEffects.STAGGER, message.duration(), 0, false, false));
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

            Type weaponMapType = new TypeToken<Map<String, CombatItem>>(){}.getType();
            Map<String, CombatItem> rawWeapons = gson.fromJson(message.weaponsJson(), weaponMapType);

            boolean isSingleplayer = Minecraft.getInstance().isSingleplayer();

            if (!isSingleplayer) {
                CombatItemLoader.INSTANCE.overrides.clear();
            }
            if (rawWeapons != null) {
                rawWeapons.forEach((k, v) -> {
                    ResourceLocation id = ResourceLocation.parse(k);
                    v.rebuildComponents();
                    CombatItem existing = CombatItemLoader.INSTANCE.overrides.get(id);
                    if (existing != null && existing.hasEventBlocks()) {
                        CombatItemLoader.INSTANCE.overrides.put(id, existing.mergeWith(v));
                    } else {
                        CombatItemLoader.INSTANCE.overrides.put(id, v);
                    }
                });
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

            int syncedRunesCount = 0;
            if (message.runesJson() != null && !message.runesJson().isBlank()) {
                if (!isSingleplayer) {
                    RuneDefinitionLoader.INSTANCE.runes.clear();
                }
                JsonObject runesObj = JsonParser.parseString(message.runesJson()).getAsJsonObject();
                for (Map.Entry<String, JsonElement> entry : runesObj.entrySet()) {
                    try {
                        ResourceLocation id = ResourceLocation.parse(entry.getKey());
                        RuneDefinition def = RuneDefinition.fromJson(id, entry.getValue().getAsJsonObject());
                        RuneDefinition existing = RuneDefinitionLoader.INSTANCE.runes.get(id);
                        if (existing != null && existing.hasEventBlocks()) {
                            // Preserve compiled eventBlocks and script AST on shared JVM in singleplayer/LAN host
                            existing.setName(def.name());
                            existing.setColorModifier(def.colorModifier());
                            existing.setItemTexture(def.itemTexture());
                            existing.setRuneTooltipNameDecorator(def.runeTooltipNameDecorator());
                            existing.setAugmentType(def.augmentType());
                            existing.tooltipData = def.tooltipData;
                            existing.attributes = def.attributes;
                            AbilitiesComponent syncedAbilities = def.getComponent(AbilitiesComponent.class);
                            if (syncedAbilities != null) {
                                existing.addComponent(syncedAbilities);
                            } else {
                                existing.removeComponent(AbilitiesComponent.class);
                            }
                            if (def.events() != null && !def.events().isEmpty()) {
                                existing.events().putAll(def.events());
                            }
                        } else {
                            RuneDefinitionLoader.INSTANCE.runes.put(id, def);
                        }
                        syncedRunesCount++;
                    } catch (Exception e) {
                        HackersAndSlashers.LOGGER.error("Failed to parse synced rune {}: {}", entry.getKey(), e.getMessage());
                    }
                }
            }

            HackersAndSlashers.LOGGER.info("Successfully Synced Combat Data! Weapons: {} | Moves: {} | Trails: {} | Runes: {}",
                    rawWeapons != null ? rawWeapons.size() : 0,
                    rawMoves != null ? rawMoves.size() : 0,
                    syncedTrailsCount,
                    syncedRunesCount);

            if (Minecraft.getInstance().player != null) {
                RuneManager.refreshPlayerRuneAttributes(Minecraft.getInstance().player);
            }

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
            UltimateManager.setUltimateState(player, message.isActive());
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
        if (entity instanceof Player player) {
            ParryHitManager.onParrySuccess(player, message.attackerId());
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
                    WeaponComboStep step = WeaponComboStep.fromJson(obj);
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
            if (true) {
            }
        }
    }

    private static final Map<ResourceLocation, byte[]> STAGED_SOUNDS = new HashMap<>();
    private static final Map<ResourceLocation, byte[]> STAGED_TEXTURES = new HashMap<>();

    public static void handle(S2C_PacketSyncAssets message) {
        if (message == null) {
            return;
        }
        if (message.batchIndex() <= 0) {
            STAGED_SOUNDS.clear();
            STAGED_TEXTURES.clear();
        }
        if (message.sounds() != null) {
            STAGED_SOUNDS.putAll(message.sounds());
        }
        if (message.textures() != null) {
            STAGED_TEXTURES.putAll(message.textures());
        }
        if (message.batchIndex() >= Math.max(0, message.totalBatches() - 1)) {
            int totalSounds = STAGED_SOUNDS.size();
            int totalTextures = STAGED_TEXTURES.size();
            AssetCache.INSTANCE.populate(STAGED_SOUNDS, STAGED_TEXTURES);
            VirtualSoundReloader.refreshSounds();
            STAGED_SOUNDS.clear();
            STAGED_TEXTURES.clear();
            HackersAndSlashers.LOGGER.info("Synchronized {} dynamic sounds and {} dynamic textures to AssetCache (batches: {})",
                    totalSounds, totalTextures, message.totalBatches());
        }
    }

    public static void handle(S2C_PacketSyncHnsScripts message) {
        if (message == null || Minecraft.getInstance().isSingleplayer()) {
            return;
        }
        try {
            ScriptSyncHelper.SyncBundle bundle = ScriptSyncHelper.decompressBundle(message.compressedBundle());
            ScriptSyncHelper.applySyncedBundle(bundle);
            if (Minecraft.getInstance().player != null) {
                RuneManager.refreshPlayerRuneAttributes(Minecraft.getInstance().player);
            }
            HackersAndSlashers.LOGGER.info("Synchronized HnS script bundles from server ({} categories)",
                    bundle.categories != null ? bundle.categories.size() : 0);
        } catch (Exception e) {
            HackersAndSlashers.LOGGER.error("Failed to apply synchronized HnS scripts", e);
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
}
