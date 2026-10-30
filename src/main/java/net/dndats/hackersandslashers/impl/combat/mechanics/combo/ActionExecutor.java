package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.datapacks.models.WeaponComboStep;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.utils.ClientMovementHelper;
import net.dndats.hackersandslashers.client.utils.ClientUtils;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSyncCollisionModifier;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncCollisionModifier;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.mixin.accessor.CreeperAccessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.monster.Creeper;

public class ActionExecutor {

    public interface ActionCallback {
        void execute(Player player, Entity target, JsonObject params);
    }

    private static final Map<String, ActionCallback> REGISTRY = new HashMap<>();

    static {
        registerDefaults();
    }

    private static void registerDefaults() {
        REGISTRY.put("applyImpulse", (player, target, params) -> {
            if (player == null || player.level().isClientSide() == false) return;
            
            boolean triggerOnMovement = params.has("triggerOnMovement") && params.get("triggerOnMovement").getAsBoolean();
            if (triggerOnMovement) {
                if (player == ClientUtils.getClientPlayer()) {
                    if (ClientUtils.getForwardImpulse() == 0 && ClientUtils.getLeftImpulse() == 0) {
                        return;
                    }
                } else if (player.getDeltaMovement().horizontalDistanceSqr() < 0.0001) {
                    return;
                }
            }
            
            float ix = 0, iy = 0, iz = 0;
            if (params.has("xyz")) {
                JsonArray arr = params.getAsJsonArray("xyz");
                if (arr.size() >= 3) {
                    ix = arr.get(0).getAsFloat();
                    iy = arr.get(1).getAsFloat();
                    iz = arr.get(2).getAsFloat();
                }
            }
            
            boolean followCursor = params.has("followCursorDirection") && params.get("followCursorDirection").getAsBoolean();
            
            Vec3 dashVec;
            if (followCursor) {
                Vec3 look = player.getLookAngle();
                if (!player.onGround() || player.isInWater()) {
                    dashVec = look.scale(Math.max(Math.max(Math.abs(ix), Math.abs(iy)), Math.abs(iz)));
                } else {
                    dashVec = new Vec3(look.x, 0.0, look.z).normalize().scale(Math.max(Math.max(Math.abs(ix), Math.abs(iy)), Math.abs(iz)));
                }
            } else {
                float yawRad = -player.getYRot() * ((float)Math.PI / 180F);
                dashVec = new Vec3(ix, iy, iz).yRot(yawRad);
            }
            
            if (dashVec.lengthSqr() > 0.0001) {
                if (player instanceof Player localPlayer) {
                    ClientMovementHelper.applyDashEffects(localPlayer, player.getDeltaMovement().add(dashVec), false, 0, true);
                } else {
                    player.setDeltaMovement(player.getDeltaMovement().add(dashVec));
                    player.hasImpulse = true;
                }
            }
        });

        REGISTRY.put("applySuspendedGravity", (player, target, params) -> {
            if (params.has("ticks")) {
                int ticks = params.get("ticks").getAsInt();
                String targetType = params.has("target") ? params.get("target").getAsString().toUpperCase() : "BOTH";
                
                if (targetType.equals("PLAYER") || targetType.equals("BOTH")) {
                    OnHitEffectManager.applySuspendedGravity(player, ticks);
                }
                if (targetType.equals("TARGET") || targetType.equals("BOTH")) {
                    if (target instanceof LivingEntity living) {
                        OnHitEffectManager.applySuspendedGravity(living, ticks);
                    }
                }
            }
        });

        REGISTRY.put("applyCollisionModifier", (player, target, params) -> {
            String typeStr = params.has("type") ? params.get("type").getAsString().toUpperCase() : "DEFAULT";
            int ticks = params.has("duration") ? params.get("duration").getAsInt() : -1;
            
            try {
                OnHitEffectManager.CollisionModifierType modifier = OnHitEffectManager.CollisionModifierType.valueOf(typeStr);
                OnHitEffectManager.applyCollisionModifier(player, modifier, ticks);
                
                if (player instanceof ServerPlayer serverPlayer) {
                    PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketSyncCollisionModifier(player.getId(), typeStr, ticks));
                } else if (player instanceof Player) {
                    PacketDistributor.sendToServer(new C2S_PacketSyncCollisionModifier(typeStr, ticks));
                }
            } catch (IllegalArgumentException e) {
                HackersAndSlashers.LOGGER.error("Invalid CollisionModifierType: {}", typeStr);
            }
        });

        REGISTRY.put("applyFlinch", (player, target, params) -> {
            if (target instanceof LivingEntity living) {
                int duration = params.has("duration") ? params.get("duration").getAsInt() : 20;
                living.addEffect(new MobEffectInstance(ModMobEffects.FLINCH, duration, 0, false, false));
                living.stopUsingItem();
                
                if (living instanceof Creeper creeper) {
                    creeper.setSwellDir(-1);
                    ((CreeperAccessor) creeper).setSwell(0);
                }
            }
        });

        REGISTRY.put("applyEnvelopment", (player, target, params) -> {
            if (player != null && player.level().isClientSide()) {
                EnvelopmentManager.triggerEnvelopment(player, params);
            }
        });

        REGISTRY.put("playSound", (player, target, params) -> {
            if (player == null || !params.has("sound")) return;
            ResourceLocation soundLoc = ResourceLocation.parse(params.get("sound").getAsString());
            float pitch = params.has("pitch") ? params.get("pitch").getAsFloat() : 1.0f;
            float volume = params.has("volume") ? params.get("volume").getAsFloat() : 1.0f;
            SoundEvent soundEvent = BuiltInRegistries.SOUND_EVENT.get(soundLoc);
            if (soundEvent != null) {
                if (player.level().isClientSide()) {
                    player.level().playLocalSound(player.getX(), player.getY(), player.getZ(), soundEvent, SoundSource.PLAYERS, volume, pitch, false);
                } else {
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(), soundEvent, SoundSource.PLAYERS, volume, pitch);
                }
            }
        });
    }

    /**
     * Executes a single registered action by name with given parameters.
     */
    public static void executeAction(Player player, Entity target, String actionName, JsonObject params) {
        if (actionName == null || params == null) return;
        ActionCallback callback = REGISTRY.get(actionName);
        if (callback != null) {
            try {
                callback.execute(player, target, params);
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.error("Failed to execute action {}: {}", actionName, e.getMessage());
            }
        }
    }

    /**
     * Executes all actions configured for a specific event on a weapon combo step.
     */
    public static void executeEvent(Player player, Entity target, WeaponComboStep step, String eventName) {
        if (step == null || step.attackEvents == null) return;

        Map<String, JsonObject> actions = step.attackEvents.get(eventName);
        if (actions != null) {
            for (Map.Entry<String, JsonObject> entry : actions.entrySet()) {
                executeAction(player, target, entry.getKey(), entry.getValue());
            }
        }
    }

    /**
     * Resolves the cycle duration/interval in ticks for a charging action.
     * Checks intervalTicks -> durationTicks -> ticks -> duration -> default 20.
     */
    public static int resolveActionInterval(JsonObject params) {
        if (params == null) return 20;
        if (params.has("intervalTicks")) {
            return Math.max(1, params.get("intervalTicks").getAsInt());
        }
        if (params.has("durationTicks")) {
            return Math.max(1, params.get("durationTicks").getAsInt());
        }
        if (params.has("ticks")) {
            return Math.max(1, params.get("ticks").getAsInt());
        }
        if (params.has("duration")) {
            return Math.max(1, params.get("duration").getAsInt());
        }
        return 20;
    }
}
