package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSyncCollisionModifier;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayAnimationAtPlayer;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayCameraShake;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncCollisionModifier;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketTriggerAutoAttack;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketTriggerClientScriptAction;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.mechanics.vfx.DummyVfxEntity;
import net.dndats.hackersandslashers.impl.combat.resources.CombatResourceHelper;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.impl.manager.TemporaryAttributeManager;
import net.dndats.hackersandslashers.mixin.accessor.CreeperAccessor;
import net.dndats.hackersandslashers.scripting.ast.ActionParams;
import net.dndats.hackersandslashers.scripting.ast.ScriptExecutionContext;
import net.dndats.hackersandslashers.scripting.events.ActionAudience;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.utils.helper.DamageModificationHelper;
import net.dndats.hackersandslashers.utils.helper.DefenseModificationHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.ScriptIdHelper;
import net.dndats.hackersandslashers.utils.helper.VfxDefinitionHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registry and execution coordinator for combat action callbacks.
 * Executes internal actions directly against typed {@link ActionParams} with lazy JSON
 * materialization reserved for network forwarding and legacy bridges.
 */
public class ActionExecutor {

    @FunctionalInterface
    public interface ParamsActionCallback {
        void execute(CombatContext context, ActionParams params);
    }

    @FunctionalInterface
    public interface ActionCallback {
        void execute(Player player, Entity target, JsonObject params);
    }

    @FunctionalInterface
    public interface ContextActionCallback {
        void execute(CombatContext context, JsonObject params);
    }

    private static final Map<String, ParamsActionCallback> REGISTRY = new ConcurrentHashMap<>();

    /**
     * Actions whose audiovisual output can be scoped via {@code for self} or {@code for all}.
     * Purely server-side gameplay mutations and inherently local client actions intentionally reject {@code for}.
     */
    private static final Set<String> MULTI_AUDIENCE_ACTIONS = ConcurrentHashMap.newKeySet();

    private static final Set<String> VISUAL_SAFE_ACTIONS = ConcurrentHashMap.newKeySet();

    static {
        Collections.addAll(
                MULTI_AUDIENCE_ACTIONS,
                "playSound",
                "spawnParticle",
                "spawnParticleShape",
                "spawnSingleParticle",
                "spawnVfxEntity",
                "spawnWorldVfx",
                "attachPlayerVfx",
                "attachEntityVfx",
                "playAnimation",
                "cameraShake"
        );
        Collections.addAll(
                VISUAL_SAFE_ACTIONS,
                "playSound",
                "spawnParticle",
                "spawnParticleShape",
                "spawnSingleParticle",
                "spawnVfxEntity",
                "spawnWorldVfx",
                "attachPlayerVfx",
                "attachEntityVfx",
                "applyEnvelopment",
                "applyWeaponVfx",
                "cameraShake",
                "replaceCrosshair"
        );
        registerDefaults();
    }

    /**
     * Returns whether an HnScript action is strictly audiovisual and safe inside
     * {@code VISUAL_ONLY} scripts.
     *
     * @param actionName The script action identifier.
     * @return {@code true} if the action does not mutate server combat gameplay.
     */
    public static boolean isVisualSafeAction(@Nullable String actionName) {
        return actionName != null && VISUAL_SAFE_ACTIONS.contains(actionName);
    }

    /**
     * Returns whether an HnScript action accepts an explicit {@code for self} / {@code for all} audience clause.
     *
     * @param actionName The script action identifier.
     * @return {@code true} if the action supports audience scoping.
     */
    public static boolean supportsAudience(@Nullable String actionName) {
        return actionName != null && MULTI_AUDIENCE_ACTIONS.contains(actionName);
    }

    /**
     * Returns whether an HnScript action identifier is registered in the action executor.
     *
     * @param actionName The script action identifier.
     * @return {@code true} if the action callback exists.
     */
    public static boolean isRegistered(@Nullable String actionName) {
        return actionName != null && REGISTRY.containsKey(actionName);
    }

    /**
     * Registers a combat action receiving evaluated {@link ActionParams} directly.
     *
     * @param actionName The action identifier.
     * @param callback   The typed parameter callback.
     */
    public static void register(String actionName, ParamsActionCallback callback) {
        register(actionName, callback, false, false);
    }

    /**
     * Registers a combat or bridge action with explicit audience and visual-only capability flags.
     *
     * @param actionName       The action identifier.
     * @param callback         The typed parameter callback.
     * @param supportsAudience Whether {@code for self} / {@code for all} scoping is permitted.
     * @param visualSafe       Whether this action may run inside {@code VISUAL_ONLY} VFX scripts.
     */
    public static void register(
            String actionName,
            ParamsActionCallback callback,
            boolean supportsAudience,
            boolean visualSafe
    ) {
        if (actionName == null || actionName.isBlank() || callback == null) {
            return;
        }
        REGISTRY.put(actionName, callback);
        if (supportsAudience) {
            MULTI_AUDIENCE_ACTIONS.add(actionName);
        }
        if (visualSafe) {
            VISUAL_SAFE_ACTIONS.add(actionName);
        }
    }

    /**
     * Registers a combat action using the legacy player/target JSON signature.
     *
     * @param actionName The action identifier.
     * @param callback   The action callback.
     */
    public static void register(String actionName, ActionCallback callback) {
        REGISTRY.put(actionName, (ctx, params) -> callback.execute(ctx.player(), ctx.target(), params.toJsonObject()));
    }

    /**
     * Registers a combat action receiving {@link CombatContext} and materialized {@link JsonObject} parameters.
     *
     * @param actionName The action identifier.
     * @param callback   The context-aware callback.
     */
    public static void register(String actionName, ContextActionCallback callback) {
        REGISTRY.put(actionName, (ctx, params) -> callback.execute(ctx, params.toJsonObject()));
    }

    private static void registerDefaults() {
        register("applyImpulse", (CombatContext context, ActionParams params) -> {
            if (!(resolveActorSubject(context) instanceof LivingEntity actor)) {
                return;
            }

            if (params.getBoolean("triggerOnMovement", false)) {
                if (actor instanceof Player player && actor.level().isClientSide()) {
                    ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
                    if (bridge != null) {
                        if (bridge.shouldCancelMovementImpulse(player)) {
                            return;
                        }
                    } else if (actor.getDeltaMovement().horizontalDistanceSqr() < 0.0001) {
                        return;
                    }
                } else if (actor.getDeltaMovement().horizontalDistanceSqr() < 0.0001) {
                    return;
                }
            }

            Vec3 xyz = params.getVec3("xyz");
            float ix = xyz != null ? (float) xyz.x : 0.0f;
            float iy = xyz != null ? (float) xyz.y : 0.0f;
            float iz = xyz != null ? (float) xyz.z : 0.0f;

            boolean followCursor = params.getBoolean("followCursorDirection", false);
            boolean canPassThroughTargets = params.getBoolean("canPassThroughTargets", false);

            Vec3 dashVec;
            if (followCursor) {
                Vec3 look = actor.getLookAngle();
                double scale = Math.max(Math.max(Math.abs(ix), Math.abs(iy)), Math.abs(iz));
                if (!actor.onGround() || actor.isInWater()) {
                    dashVec = look.scale(scale);
                } else {
                    dashVec = new Vec3(look.x, 0.0, look.z).normalize().scale(scale);
                }
            } else {
                float yawRad = -actor.getYRot() * ((float) Math.PI / 180F);
                dashVec = new Vec3(ix, iy, iz).yRot(yawRad);
            }

            if (dashVec.lengthSqr() > 0.0001) {
                if (actor instanceof ServerPlayer sp) {
                    sp.setDeltaMovement(sp.getDeltaMovement().add(dashVec));
                    sp.hurtMarked = true;
                    sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
                } else if (actor.level().isClientSide() && actor instanceof Player player) {
                    ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
                    if (bridge != null) {
                        bridge.applyClientImpulseEffects(player, player.getDeltaMovement().add(dashVec), canPassThroughTargets);
                    }
                } else if (!actor.level().isClientSide()) {
                    actor.setDeltaMovement(actor.getDeltaMovement().add(dashVec));
                    actor.hasImpulse = true;
                    actor.hurtMarked = true;
                }
            }
        });

        register("applySuspendedGravity", (CombatContext context, ActionParams params) -> {
            if (!params.has("ticks")) {
                return;
            }
            int ticks = params.getInt("ticks", 0);
            if (context.hasExplicitSubject() && !params.has("target")) {
                if (context.subject() instanceof LivingEntity living) {
                    OnHitEffectManager.applySuspendedGravity(living, ticks);
                }
                return;
            }

            String targetType = params.getString("target", "BOTH").toUpperCase();
            if ((targetType.equals("PLAYER") || targetType.equals("BOTH")) && context.player() != null) {
                OnHitEffectManager.applySuspendedGravity(context.player(), ticks);
            }
            if ((targetType.equals("TARGET") || targetType.equals("BOTH")) && context.target() instanceof LivingEntity living) {
                OnHitEffectManager.applySuspendedGravity(living, ticks);
            }
        });

        register("applyCollisionModifier", (CombatContext context, ActionParams params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null) return;

            String typeStr = params.getString("type", "DEFAULT").toUpperCase();
            int ticks = params.getInt("duration", -1);

            try {
                OnHitEffectManager.CollisionModifierType modifier = OnHitEffectManager.CollisionModifierType.valueOf(typeStr);
                OnHitEffectManager.applyCollisionModifier(player, modifier, ticks);

                if (player instanceof ServerPlayer serverPlayer) {
                    PacketDistributor.sendToPlayer(serverPlayer, new S2C_PacketSyncCollisionModifier(player.getId(), typeStr, ticks));
                } else {
                    PacketDistributor.sendToServer(new C2S_PacketSyncCollisionModifier(typeStr, ticks));
                }
            } catch (IllegalArgumentException e) {
                HackersAndSlashers.LOGGER.error("Invalid CollisionModifierType: {}", typeStr);
            }
        });

        register("applyFlinch", (CombatContext context, ActionParams params) -> {
            if (resolveTargetSubject(context) instanceof LivingEntity living) {
                int duration = params.getInt("duration", 20);
                living.addEffect(new MobEffectInstance(ModMobEffects.FLINCH, duration, 0, false, false));
                living.stopUsingItem();

                if (living instanceof Creeper creeper) {
                    creeper.setSwellDir(-1);
                    ((CreeperAccessor) creeper).setSwell(0);
                }
            }
        });

        ParamsActionCallback envelopmentHandler = (CombatContext context, ActionParams params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null) {
                return;
            }
            if (player instanceof ServerPlayer sp) {
                PacketDistributor.sendToPlayer(sp, new S2C_PacketTriggerClientScriptAction("applyEnvelopment", params.toJsonString()));
            } else if (player.level().isClientSide()) {
                ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
                if (bridge != null) {
                    bridge.triggerEnvelopment(player, params.toJsonObject());
                }
            }
        };
        register("applyEnvelopment", envelopmentHandler);
        register("applyWeaponVfx", envelopmentHandler);

        register("playSound", (CombatContext context, ActionParams params) -> {
            Entity anchor = resolveAnchorEntity(context, params);
            String soundStr = params.getString("sound", null);
            if (anchor == null || soundStr == null) return;

            float pitch = params.getFloat("pitch", 1.0f);
            float volume = params.getFloat("volume", 1.0f);
            ActionAudience audience = resolveAudience(params);

            if (audience == ActionAudience.SELF) {
                if (anchor.level().isClientSide()) {
                    PlayerHelper.playLocalSoundOnly(anchor, soundStr, volume, pitch);
                } else {
                    ServerPlayer self = resolveSelfRecipient(context, anchor);
                    if (self != null) {
                        JsonObject clientParams = buildClientForwardParams(anchor, params.toJsonObject());
                        PacketDistributor.sendToPlayer(self, new S2C_PacketTriggerClientScriptAction("playSound", clientParams.toString()));
                    }
                }
            } else {
                PlayerHelper.playSoundById(anchor, soundStr, volume, pitch);
            }
        });

        register("igniteTarget", (CombatContext context, ActionParams params) -> {
            Entity target = resolveTargetSubject(context);
            if (target != null) {
                target.igniteForSeconds(params.getInt("duration", 3));
            }
        });

        register("knockback", (CombatContext context, ActionParams params) -> {
            Entity target = resolveTargetSubject(context);
            if (!(target instanceof LivingEntity livingTarget)) return;

            Entity attacker = resolveKnockbackSource(context, target);
            if (attacker == null) return;

            double localX = 0.0;
            double localY = 0.0;
            double localZ = 0.0;

            Object strengthRaw = params.getRaw("strength");
            if (strengthRaw instanceof List<?> || strengthRaw instanceof JsonArray) {
                double[] vec = readVectorTuple(params, "strength", 0.0, 0.0, 0.0);
                localX = vec[0];
                localY = vec[1];
                localZ = vec[2];
            } else if (strengthRaw instanceof Number n) {
                localZ = n.doubleValue();
                localY = 0.1;
            } else if (params.has("vector")) {
                double[] vec = readVectorTuple(params, "vector", 0.0, 0.0, 0.0);
                localX = vec[0];
                localY = vec[1];
                localZ = vec[2];
            }

            boolean ignoreResistance = params.getBoolean("ignoreResistance", false);
            double resistance = ignoreResistance ? 1.0 : Math.max(0.0, 1.0 - livingTarget.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));

            float yawRad = attacker.getYRot() * ((float) Math.PI / 180F);
            double sin = Math.sin(yawRad);
            double cos = Math.cos(yawRad);

            double worldX = (-localZ * sin - localX * cos) * resistance;
            double worldY = localY * (ignoreResistance ? 1.0 : (livingTarget.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 1.0 ? 0.0 : 1.0));
            double worldZ = (localZ * cos - localX * sin) * resistance;

            Vec3 current = livingTarget.getDeltaMovement();
            livingTarget.setDeltaMovement(
                    current.x * 0.2 + worldX,
                    worldY != 0 ? (current.y * 0.2 + worldY) : current.y,
                    current.z * 0.2 + worldZ
            );
            livingTarget.hasImpulse = true;
            livingTarget.hurtMarked = true;

            if (livingTarget instanceof ServerPlayer serverTarget) {
                serverTarget.connection.send(new ClientboundSetEntityMotionPacket(serverTarget));
            }
        });

        ParamsActionCallback healAction = (CombatContext context, ActionParams params) -> {
            if (resolveActorSubject(context) instanceof LivingEntity living) {
                living.heal(params.getFloat("amount", 2.0f));
            }
        };
        register("heal", healAction);
        register("healPlayer", healAction);

        register("modifyDamage", (CombatContext context, ActionParams params) ->
                DamageModificationHelper.applyModifyDamageParams(params));

        register("modifyDefense", (CombatContext context, ActionParams params) ->
                DefenseModificationHelper.applyModifyDefenseParams(params));

        register("dealDamage", (CombatContext context, ActionParams params) -> {
            if (!(context.level() instanceof ServerLevel serverLevel)) {
                return;
            }
            if (resolveTargetSubject(context) instanceof LivingEntity livingTarget) {
                DamageModificationHelper.executeDealDamage(serverLevel, resolvePlayerActor(context), livingTarget, params);
            }
        });

        register("restoreEnergy", (CombatContext context, ActionParams params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null || player.level().isClientSide()) return;

            float amount = params.getFloat("amount", 1.0f);
            if (amount > 0.0f) {
                CombatResourceHelper.restore(player, "hackersandslashers:energy", amount);
            }
        });

        register("consumeEnergy", (CombatContext context, ActionParams params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null || player.level().isClientSide()) return;

            boolean ignoreCreative = params.getBoolean("ignoreCreative", false);
            if (!ignoreCreative && player.isCreative()) return;

            float amount = params.getFloat("amount", 1.0f);
            if (amount > 0.0f) {
                CombatResourceHelper.tryConsume(player, "hackersandslashers:energy", amount, false);
            }
        });

        register("consumeResource", (CombatContext context, ActionParams params) -> {
            if (!(resolveActorSubject(context) instanceof LivingEntity living)) return;
            if (living.level() != null && living.level().isClientSide()) return;

            boolean ignoreCreative = params.getBoolean("ignoreCreative", false);
            if (!ignoreCreative && living instanceof Player player && player.isCreative()) return;

            String resource = params.getFirstString(null, "resource", "id");
            double amount = params.getDouble("amount", 1.0);
            boolean simulate = params.getBoolean("simulate", false);
            boolean requireResource = params.getBoolean("requireResource", false);
            if (resource != null && amount > 0.0) {
                CombatResourceHelper.tryConsume(living, resource, amount, simulate, requireResource);
            }
        });

        register("restoreResource", (CombatContext context, ActionParams params) -> {
            if (!(resolveActorSubject(context) instanceof LivingEntity living)) return;
            if (living.level() != null && living.level().isClientSide()) return;

            String resource = params.getFirstString(null, "resource", "id");
            double amount = params.getDouble("amount", 1.0);
            if (resource != null && amount > 0.0) {
                CombatResourceHelper.restore(living, resource, amount);
            }
        });

        register("setResource", (CombatContext context, ActionParams params) -> {
            if (!(resolveActorSubject(context) instanceof LivingEntity living)) return;
            if (living.level() != null && living.level().isClientSide()) return;

            String resource = params.getFirstString(null, "resource", "id");
            double value = params.has("value") ? params.getDouble("value", 0.0) : params.getDouble("amount", 0.0);
            if (resource != null) {
                CombatResourceHelper.set(living, resource, value);
            }
        });

        register("applyEffect", (CombatContext context, ActionParams params) -> {
            String effectStr = params.getString("effect", null);
            if (effectStr == null) return;

            ResourceLocation effectLoc = ResourceLocation.parse(effectStr);
            Holder<MobEffect> effectHolder = BuiltInRegistries.MOB_EFFECT.getHolder(effectLoc).orElse(null);
            if (effectHolder == null) return;

            if (context.hasExplicitSubject() && !params.has("target")) {
                if (context.subject() instanceof LivingEntity living) {
                    living.addEffect(createEffectInstance(effectHolder, params));
                }
                return;
            }

            String targetType = params.getString("target", "TARGET").toUpperCase();
            if ((targetType.equals("TARGET") || targetType.equals("BOTH")) && context.target() instanceof LivingEntity living) {
                living.addEffect(createEffectInstance(effectHolder, params));
            }
            if ((targetType.equals("PLAYER") || targetType.equals("BOTH")) && context.player() != null) {
                context.player().addEffect(createEffectInstance(effectHolder, params));
            }
        });

        register("spawnParticle", (CombatContext context, ActionParams params) -> {
            String particleStr = params.getString("particle", null);
            if (context.level() == null || particleStr == null) return;

            ResourceLocation particleLoc = ResourceLocation.parse(particleStr);
            var particleType = BuiltInRegistries.PARTICLE_TYPE.get(particleLoc);
            if (particleType instanceof ParticleOptions options) {
                Entity targetSubject = resolveTargetSubject(context);
                Entity anchor = targetSubject != null ? targetSubject : context.player();
                Vec3 explicitPos = params.getVec3("position");
                if (anchor != null || explicitPos != null) {
                    double x = explicitPos != null ? explicitPos.x : anchor.getX();
                    double y = explicitPos != null ? explicitPos.y : anchor.getY() + anchor.getBbHeight() / 2.0;
                    double z = explicitPos != null ? explicitPos.z : anchor.getZ();
                    int count = params.getInt("count", 5);
                    double speed = params.getDouble("speed", 0.1);

                    emitParticle(context.level(), context, anchor, resolveAudience(params),
                            options, x, y, z, count, 0.2, 0.2, 0.2, speed, false);
                }
            }
        });

        register("replaceCrosshair", (CombatContext context, ActionParams params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null) return;

            String texture = params.getString("texture", null);
            String track = params.getString("track", null);
            if (texture == null) {
                return;
            }

            if (player instanceof ServerPlayer sp) {
                PacketDistributor.sendToPlayer(sp, new S2C_PacketTriggerClientScriptAction("replaceCrosshair", params.toJsonString()));
            } else if (player.level().isClientSide()) {
                ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
                if (bridge != null) {
                    bridge.replaceCrosshair(texture, track);
                }
            }
        });

        register("triggerAutoAttack", (CombatContext context, ActionParams params) ->
                executeCustomAttackOrTrigger(context, params, false));

        register("performAttack", (CombatContext context, ActionParams params) ->
                executeCustomAttackOrTrigger(context, params, true));

        register("applyAttributeModifier", (CombatContext context, ActionParams params) -> {
            if (!(resolveActorSubject(context) instanceof LivingEntity actor)) {
                return;
            }
            String attrStr = params.getString("attribute", null);
            if (attrStr == null || !params.has("amount")) return;

            ResourceLocation attrId = ResourceLocation.parse(attrStr);
            double amount = params.getDouble("amount", 0.0);

            AttributeModifier.Operation operation = AttributeModifier.Operation.ADD_VALUE;
            Object opRaw = params.getRaw("operation");
            if (opRaw instanceof Number n) {
                int opInt = n.intValue();
                if (opInt == 1) operation = AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
                else if (opInt == 2) operation = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
            } else if (opRaw != null) {
                operation = ItemScriptableObject.ScriptAttributeModifier.parseOperation(String.valueOf(opRaw));
            }

            int charges = params.getInt("charges", 0);
            int duration = params.getInt("duration", 0);

            ResourceLocation customId = null;
            String idStr = params.getString("id", null);
            if (idStr != null) {
                customId = idStr.contains(":")
                        ? ResourceLocation.parse(idStr)
                        : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, idStr);
            }

            TemporaryAttributeManager.applyModifier(actor, attrId, amount, operation, charges, duration, customId);
        });

        register("spawnParticleShape", (CombatContext context, ActionParams params) -> {
            String particleStr = params.getString("particle", null);
            if (context.level() == null || particleStr == null) return;

            ResourceLocation particleLoc = ResourceLocation.parse(particleStr);
            var particleType = BuiltInRegistries.PARTICLE_TYPE.get(particleLoc);
            if (!(particleType instanceof ParticleOptions options)) return;

            Entity anchor = resolveActorSubject(context);
            if (anchor == null) return;

            String shape = params.getString("shape", "line").toLowerCase();
            int count = params.has("density") ? params.getInt("density", 16) : params.getInt("count", 16);
            double length = params.getDouble("length", 8.0);
            double radius = params.getDouble("radius", 3.0);
            double speed = params.getDouble("speed", 0.0);
            double arcAngle = params.getDouble("arcAngle", 120.0);

            double[] offset = readVectorTuple(params, "offset", 0.0, 0.1, 0.0);
            double ox = offset[0];
            double oy = offset[1];
            double oz = offset[2];

            float yaw = params.getFloat("yaw", anchor.getYRot());
            float yawRad = (float) Math.toRadians(-yaw);

            Vec3 localOffset = new Vec3(ox, oy, oz).yRot(yawRad);
            double originX = anchor.getX() + localOffset.x;
            double originY = anchor.getY() + localOffset.y;
            double originZ = anchor.getZ() + localOffset.z;

            boolean snapToGround = params.getBoolean("snapToGround", true);
            if (snapToGround) {
                originY = findGroundY(context.level(), originX, originY, originZ) + oy;
            }

            List<Vec3> points = new ArrayList<>();
            switch (shape) {
                case "line" -> {
                    Vec3 dir = new Vec3(Math.sin(yawRad), 0, Math.cos(yawRad)).normalize();
                    for (int i = 0; i <= count; i++) {
                        double dist = ((double) i / Math.max(1, count)) * length;
                        double px = originX + dir.x * dist;
                        double pz = originZ + dir.z * dist;
                        double py = snapToGround ? findGroundY(context.level(), px, originY, pz) + oy : originY;
                        points.add(new Vec3(px, py, pz));
                    }
                }
                case "circle", "ring" -> {
                    for (int i = 0; i < count; i++) {
                        double angle = (2.0 * Math.PI * i) / count;
                        double px = originX + radius * Math.cos(angle);
                        double pz = originZ + radius * Math.sin(angle);
                        double py = snapToGround ? findGroundY(context.level(), px, originY, pz) + oy : originY;
                        points.add(new Vec3(px, py, pz));
                    }
                }
                case "arc" -> {
                    double halfArc = Math.toRadians(arcAngle / 2.0);
                    for (int i = 0; i <= count; i++) {
                        double fraction = (double) i / Math.max(1, count);
                        double angle = yawRad - halfArc + (fraction * 2.0 * halfArc);
                        double px = originX + radius * Math.sin(angle);
                        double pz = originZ + radius * Math.cos(angle);
                        double py = snapToGround ? findGroundY(context.level(), px, originY, pz) + oy : originY;
                        points.add(new Vec3(px, py, pz));
                    }
                }
                case "burst" -> {
                    for (int i = 0; i < count; i++) {
                        double angle = (2.0 * Math.PI * i) / count;
                        double spread = (i % 2 == 0 ? 0.8 : 1.2) * radius;
                        double px = originX + spread * Math.cos(angle);
                        double pz = originZ + spread * Math.sin(angle);
                        double py = snapToGround ? findGroundY(context.level(), px, originY, pz) + oy : originY;
                        points.add(new Vec3(px, py, pz));
                    }
                }
                default -> points.add(new Vec3(originX, originY, originZ));
            }

            ActionAudience audience = resolveAudience(params);
            for (Vec3 p : points) {
                emitParticle(context.level(), context, anchor, audience, options, p.x, p.y, p.z, 1, 0, 0, 0, speed, false);
            }
        });

        register("spawnSingleParticle", (CombatContext context, ActionParams params) -> {
            String particleStr = params.getString("particle", null);
            if (context.level() == null || particleStr == null) return;

            ResourceLocation particleLoc = ResourceLocation.parse(particleStr);
            var particleType = BuiltInRegistries.PARTICLE_TYPE.get(particleLoc);
            if (!(particleType instanceof ParticleOptions options)) return;

            Entity anchor = resolveActorSubject(context);
            Vec3 explicitPos = params.getVec3("position");
            if (anchor == null && explicitPos == null) return;

            double[] offset = readVectorTuple(params, "offset", 0.0, explicitPos != null ? 0.0 : 0.5, 0.0);
            double[] velocity = readVectorTuple(params, "velocity", 0.0, 0.0, 0.0);

            double speed = params.getDouble("speed", 0.0);
            int count = params.getInt("count", 1);

            float yaw = params.getFloat("yaw", anchor != null ? anchor.getYRot() : 0.0f);
            float yawRad = (float) Math.toRadians(-yaw);

            Vec3 localOffset = new Vec3(offset[0], offset[1], offset[2]).yRot(yawRad);
            Vec3 localVel = new Vec3(velocity[0], velocity[1], velocity[2]).yRot(yawRad);

            double baseX = explicitPos != null ? explicitPos.x : anchor.getX();
            double baseY = explicitPos != null ? explicitPos.y : anchor.getY();
            double baseZ = explicitPos != null ? explicitPos.z : anchor.getZ();

            double px = baseX + localOffset.x;
            double py = baseY + localOffset.y;
            double pz = baseZ + localOffset.z;

            if (params.getBoolean("snapToGround", false)) {
                py = findGroundY(context.level(), px, py, pz) + offset[1];
            }

            emitParticle(context.level(), context, anchor, resolveAudience(params),
                    options, px, py, pz, count, localVel.x, localVel.y, localVel.z, speed, true);
        });

        ParamsActionCallback worldVfxHandler = (CombatContext context, ActionParams params) -> {
            Entity anchor = resolveAnchorEntity(context, params);
            if (anchor == null || anchor.level() == null) return;

            ActionAudience audience = resolveAudience(params);
            JsonObject rawParams = VfxDefinitionHelper.resolveWorldVfxParams(params.toJsonObject());
            if (audience == ActionAudience.SELF) {
                if (anchor.level().isClientSide()) {
                    ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
                    if (bridge != null) {
                        bridge.spawnClientVfxEntity(anchor, rawParams);
                    }
                } else {
                    ServerPlayer self = resolveSelfRecipient(context, anchor);
                    if (self != null) {
                        JsonObject clientParams = buildClientForwardParams(anchor, rawParams);
                        PacketDistributor.sendToPlayer(self, new S2C_PacketTriggerClientScriptAction("spawnVfxEntity", clientParams.toString()));
                    }
                }
                return;
            }

            if (anchor.level().isClientSide()) return;
            DummyVfxEntity vfx = createVfxEntity(anchor, rawParams);
            if (vfx != null) {
                anchor.level().addFreshEntity(vfx);
            }
        };
        register("spawnVfxEntity", worldVfxHandler);
        register("spawnWorldVfx", worldVfxHandler);

        register("playAnimation", (CombatContext context, ActionParams params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null) return;

            String anim = params.getFirstString(null, "animation", "name");
            if (anim == null || anim.isBlank()) return;

            float speed = params.getFloat("speed", 1.0f);
            boolean mirror = params.getBoolean("mirror", false);
            String layer = params.getString("layer", "");
            ActionAudience audience = resolveAudience(params);

            if (player instanceof ServerPlayer sp) {
                S2C_PacketPlayAnimationAtPlayer packet = new S2C_PacketPlayAnimationAtPlayer(anim, sp.getId(), speed, mirror, layer);
                if (audience == ActionAudience.SELF) {
                    PacketDistributor.sendToPlayer(sp, packet);
                } else {
                    PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, packet);
                }
            }
        });

        ParamsActionCallback attachEntityVfxHandler = (CombatContext context, ActionParams params) -> {
            Entity anchor = resolveAnchorEntity(context, params);
            if (anchor == null || anchor.level() == null) return;

            JsonObject rawParams = VfxDefinitionHelper.resolvePlayerVfxParams(params.toJsonObject());
            if (anchor.level().isClientSide()) {
                ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
                if (bridge != null) {
                    bridge.attachPlayerVfx(anchor, rawParams);
                }
                return;
            }

            ActionAudience audience = resolveAudience(params);
            JsonObject clientParams = buildClientForwardParams(anchor, rawParams);
            S2C_PacketTriggerClientScriptAction packet = new S2C_PacketTriggerClientScriptAction(
                    "attachPlayerVfx", clientParams.toString()
            );
            if (audience == ActionAudience.SELF) {
                ServerPlayer self = resolveSelfRecipient(context, anchor);
                if (self != null) {
                    PacketDistributor.sendToPlayer(self, packet);
                }
            } else {
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(anchor, packet);
            }
        };
        register("attachPlayerVfx", attachEntityVfxHandler);
        register("attachEntityVfx", attachEntityVfxHandler);

        register("redirectFightstyle", (CombatContext context, ActionParams params) -> {
            Player player = resolvePlayerActor(context);
            String styleStr = params.getFirstString(null, "style", "fightstyle");
            if (player == null || styleStr == null) return;

            ResourceLocation styleId = ScriptIdHelper.resolveScriptId(styleStr);
            if (styleId != null) {
                FightStyleManager.setRedirectedStyle(player, styleId);
            }
        });

        register("resetFightstyle", (CombatContext context, ActionParams params) -> {
            Player player = resolvePlayerActor(context);
            if (player != null) {
                FightStyleManager.clearRedirectedStyle(player);
            }
        });

        register("cameraShake", (CombatContext context, ActionParams params) -> {
            Entity anchor = resolveActorSubject(context);
            if (anchor == null || anchor.level() == null) return;

            int duration = Math.max(1, params.getInt("duration", 10));
            float intensity = params.getFloat("intensity", 1.0f);
            ActionAudience audience = params.has("audience") ? resolveAudience(params) : ActionAudience.SELF;

            if (anchor.level().isClientSide()) {
                ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
                if (bridge != null) {
                    bridge.playCameraShake(duration, intensity);
                }
                return;
            }

            S2C_PacketPlayCameraShake packet = new S2C_PacketPlayCameraShake(duration, intensity);
            if (audience == ActionAudience.SELF) {
                ServerPlayer self = resolveSelfRecipient(context, anchor);
                if (self != null) {
                    PacketDistributor.sendToPlayer(self, packet);
                }
            } else {
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(anchor, packet);
            }
        });
    }

    private static double[] readVectorTuple(
            ActionParams params,
            String key,
            double defX,
            double defY,
            double defZ
    ) {
        Object raw = params.getRaw(key);
        if (raw instanceof List<?> list) {
            double x = !list.isEmpty() ? ScriptExecutionContext.toDouble(list.get(0)) : defX;
            double y = list.size() >= 2 ? ScriptExecutionContext.toDouble(list.get(1)) : defY;
            double z = list.size() >= 3 ? ScriptExecutionContext.toDouble(list.get(2)) : defZ;
            return new double[]{x, y, z};
        }
        if (raw instanceof JsonArray arr) {
            double x = !arr.isEmpty() ? arr.get(0).getAsDouble() : defX;
            double y = arr.size() >= 2 ? arr.get(1).getAsDouble() : defY;
            double z = arr.size() >= 3 ? arr.get(2).getAsDouble() : defZ;
            return new double[]{x, y, z};
        }
        return new double[]{defX, defY, defZ};
    }

    @Nullable
    private static Vec3 parseVector3Param(JsonObject params, String key) {
        if (params == null || !params.has(key) || !params.get(key).isJsonArray()) {
            return null;
        }
        JsonArray arr = params.getAsJsonArray(key);
        if (arr.size() < 3) {
            return null;
        }
        return new Vec3(arr.get(0).getAsDouble(), arr.get(1).getAsDouble(), arr.get(2).getAsDouble());
    }

    /**
     * Constructs a {@link DummyVfxEntity} anchored at the given entity using standard VFX script parameters.
     * Shared by both server-side {@code for all} spawning and client-local {@code for self} spawning.
     *
     * @param anchor Anchor entity whose position and default yaw seed the VFX.
     * @param params Script parameters ({@code model}, {@code animation}, {@code duration}, {@code scale}, {@code offset}, {@code yaw}, {@code orientation}, {@code pitch}, {@code roll}, {@code snapToGround}).
     * @return The configured VFX entity, or {@code null} if {@code anchor} or its level is missing.
     */
    @Nullable
    public static DummyVfxEntity createVfxEntity(Entity anchor, JsonObject params) {
        JsonObject resolved = VfxDefinitionHelper.resolveWorldVfxParams(params);
        if (anchor == null || anchor.level() == null || resolved == null) {
            return null;
        }
        params = resolved;

        String model = params.has("model") ? params.get("model").getAsString() : "";
        String animation = params.has("animation") ? params.get("animation").getAsString() : "";
        int duration = params.has("duration") ? params.get("duration").getAsInt() : (params.has("lifetime") ? params.get("lifetime").getAsInt() : 40);
        float scale = params.has("scale") ? params.get("scale").getAsFloat() : 1.0f;

        double ox = 0, oy = 0, oz = 0;
        if (params.has("offset") && params.get("offset").isJsonArray()) {
            JsonArray off = params.getAsJsonArray("offset");
            if (!off.isEmpty()) ox = off.get(0).getAsDouble();
            if (off.size() >= 2) oy = off.get(1).getAsDouble();
            if (off.size() >= 3) oz = off.get(2).getAsDouble();
        }

        float yaw = params.has("yaw") ? params.get("yaw").getAsFloat() : anchor.getYRot();
        float yawRad = (float) Math.toRadians(-yaw);
        String orientation = params.has("orientation") ? params.get("orientation").getAsString() : "ground";
        float pitch = params.has("pitch") ? params.get("pitch").getAsFloat() : 0.0f;
        float roll = params.has("roll") ? params.get("roll").getAsFloat() : 0.0f;

        Vec3 explicitPos = parseVector3Param(params, "position");
        Vec3 localOffset = new Vec3(ox, oy, oz).yRot(yawRad);
        double baseX = explicitPos != null ? explicitPos.x : anchor.getX();
        double baseY = explicitPos != null ? explicitPos.y : anchor.getY();
        double baseZ = explicitPos != null ? explicitPos.z : anchor.getZ();
        double spawnX = baseX + localOffset.x;
        double spawnY = baseY + localOffset.y;
        double spawnZ = baseZ + localOffset.z;

        boolean snapToGround = params.has("snapToGround")
                ? params.get("snapToGround").getAsBoolean()
                : (explicitPos == null && "ground".equalsIgnoreCase(orientation));

        if (snapToGround) {
            spawnY = findGroundY(anchor.level(), spawnX, spawnY, spawnZ);
        }

        DummyVfxEntity vfx = new DummyVfxEntity(anchor.level(), spawnX, spawnY, spawnZ, yaw, model, animation, duration, scale);
        if (params.has("texture")) {
            vfx.setTextureId(params.get("texture").getAsString());
        }
        if (params.has("animationName")) {
            vfx.setAnimationName(params.get("animationName").getAsString());
        }
        if (params.has("animSpeed")) {
            vfx.setAnimSpeed(params.get("animSpeed").getAsFloat());
        }
        String rootBone = params.has("rootBone")
                ? params.get("rootBone").getAsString()
                : (params.has("folder") ? params.get("folder").getAsString() : (params.has("bone") ? params.get("bone").getAsString() : ""));
        if (!rootBone.isBlank()) {
            vfx.setRootBone(rootBone);
        }
        vfx.setOrientation(orientation);
        vfx.setVfxPitch(pitch);
        vfx.setVfxRoll(roll);
        vfx.setRenderParameters(VfxRenderParameters.fromContainerJson(params, AnimatableChannelLoader.DEFAULT_LINEAR_FADE_OUT_ID));
        return vfx;
    }

    private static ActionAudience resolveAudience(ActionParams params) {
        if (params == null || !params.has("audience")) {
            return ActionAudience.ALL;
        }
        return ActionAudience.fromString(params.getString("audience", ActionAudience.ALL.id()));
    }

    private static MobEffectInstance createEffectInstance(Holder<MobEffect> effectHolder, ActionParams params) {
        int duration = params.getInt("duration", 60);
        int amplifier = params.getInt("amplifier", 0);
        boolean ambient = params.getBoolean("ambient", false);
        boolean visible = params.getBoolean("visible", true);
        boolean showIcon = params.has("showIcon") ? params.getBoolean("showIcon", visible) : visible;
        return new MobEffectInstance(effectHolder, duration, amplifier, ambient, visible, showIcon);
    }

    @Nullable
    private static Entity resolveActorSubject(CombatContext context) {
        if (context.subject() != null) {
            return context.subject();
        }
        return context.player() != null ? context.player() : context.target();
    }

    @Nullable
    private static Entity resolveTargetSubject(CombatContext context) {
        return context.subject() != null ? context.subject() : context.target();
    }

    @Nullable
    private static Player resolvePlayerActor(CombatContext context) {
        return context.activePlayer();
    }

    @Nullable
    private static Entity resolveAnchorEntity(CombatContext context, ActionParams params) {
        if (params != null && params.has("_anchorEntityId") && context.level() != null) {
            Entity resolved = context.level().getEntity(params.getInt("_anchorEntityId", -1));
            if (resolved != null) {
                return resolved;
            }
        }
        return resolveActorSubject(context);
    }

    @Nullable
    private static ServerPlayer resolveSelfRecipient(CombatContext context, Entity anchor) {
        if (context.player() instanceof ServerPlayer sp) {
            return sp;
        }
        return anchor instanceof ServerPlayer sp ? sp : null;
    }

    @Nullable
    private static Entity resolveKnockbackSource(CombatContext context, Entity target) {
        if (!context.hasExplicitSubject()) {
            return context.player();
        }
        for (String key : new String[]{"attacker", "defender", "player", "target"}) {
            if (context.getParameter(key) instanceof Entity candidate && candidate != target) {
                return candidate;
            }
        }
        return context.player() != null ? context.player() : target;
    }

    private static JsonObject buildClientForwardParams(Entity anchor, JsonObject params) {
        JsonObject copy = params.deepCopy();
        copy.addProperty("audience", ActionAudience.SELF.id());
        if (anchor != null) {
            copy.addProperty("_anchorEntityId", anchor.getId());
        }
        return copy;
    }

    private static void emitParticle(
            Level level,
            CombatContext context,
            Entity anchor,
            ActionAudience audience,
            ParticleOptions options,
            double x,
            double y,
            double z,
            int count,
            double dx,
            double dy,
            double dz,
            double speed,
            boolean directionalVelocity
    ) {
        if (level instanceof ServerLevel serverLevel) {
            if (audience == ActionAudience.SELF) {
                ServerPlayer self = resolveSelfRecipient(context, anchor);
                if (self != null) {
                    serverLevel.sendParticles(self, options, true, x, y, z, count, dx, dy, dz, speed);
                }
            } else {
                serverLevel.sendParticles(options, x, y, z, count, dx, dy, dz, speed);
            }
        } else if (level.isClientSide()) {
            double cx = directionalVelocity ? dx : 0.0;
            double cy = directionalVelocity ? dy : speed;
            double cz = directionalVelocity ? dz : 0.0;
            for (int i = 0; i < count; i++) {
                level.addParticle(options, x, y, z, cx, cy, cz);
            }
        }
    }

    /**
     * Executes a single registered action using direct {@link ActionParams} without requiring JSON allocation.
     *
     * @param context    The combat context.
     * @param actionName The action identifier.
     * @param params     Evaluated parameters for the action.
     */
    public static void executeAction(CombatContext context, String actionName, ActionParams params) {
        if (actionName == null || params == null || context == null) return;
        ParamsActionCallback callback = REGISTRY.get(actionName);
        if (callback != null) {
            try {
                callback.execute(context, params);
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.error("Failed to execute action {}: {}", actionName, e.getMessage());
            }
        }
    }

    /**
     * Executes a single registered action from a JSON payload (client packets or legacy scripts).
     *
     * @param context    The combat context.
     * @param actionName The action identifier.
     * @param params     Parameters for the action.
     */
    public static void executeAction(CombatContext context, String actionName, JsonObject params) {
        if (actionName == null || params == null || context == null) return;
        executeAction(context, actionName, ActionParams.fromJson(params));
    }

    /**
     * Executes a single registered action by name with given parameters.
     *
     * @param player     The player performing the action.
     * @param target     The target entity.
     * @param actionName The action identifier.
     * @param params     The action parameters.
     */
    public static void executeAction(Player player, Entity target, String actionName, JsonObject params) {
        executeAction(new CombatContext(player, target), actionName, params);
    }

    /**
     * Executes all actions configured for a specific event on a weapon combo step and attached rune.
     *
     * @param player    The acting player.
     * @param target    The target entity.
     * @param step      The weapon combo step containing attack events.
     * @param eventName The event identifier.
     */
    public static void executeEvent(Player player, Entity target, WeaponComboStep step, String eventName) {
        if (eventName == null) return;
        CombatEventDispatcher.dispatch(player, target, step, eventName);
    }

    /**
     * Resolves the cycle duration/interval in ticks for a charging action directly from {@link ActionParams}.
     */
    public static int resolveActionInterval(@Nullable ActionParams params) {
        if (params == null) return 20;
        if (params.has("intervalTicks")) {
            return Math.max(1, params.getInt("intervalTicks", 20));
        }
        if (params.has("durationTicks")) {
            return Math.max(1, params.getInt("durationTicks", 20));
        }
        if (params.has("ticks")) {
            return Math.max(1, params.getInt("ticks", 20));
        }
        if (params.has("duration")) {
            return Math.max(1, params.getInt("duration", 20));
        }
        return 20;
    }

    /**
     * Resolves the cycle duration/interval in ticks for a legacy JSON charging action.
     */
    public static int resolveActionInterval(@Nullable JsonObject params) {
        if (params == null) return 20;
        return resolveActionInterval(ActionParams.fromJson(params));
    }

    private static void executeCustomAttackOrTrigger(CombatContext context, ActionParams params, boolean consumeInputOnSuccess) {
        Player player = resolvePlayerActor(context);
        if (player == null) {
            return;
        }

        int count = params.getInt("count", 1);
        boolean isPowerAttack = params.getBoolean("power", false);
        int comboIndex = params.has("index") ? params.getInt("index", -1) : params.getInt("comboIndex", -1);

        JsonObject stepObj = null;
        if (params.has("attack") || params.has("step") || params.has("hitType") || params.has("hit_type")) {
            ActionParams nestedStep = params.getObject("step");
            JsonObject rawStep = nestedStep != null ? nestedStep.toJsonObject() : params.toJsonObject();
            stepObj = rawStep.deepCopy();
            if (consumeInputOnSuccess && !stepObj.has("respectCooldown") && !stepObj.has("respect_cooldown")) {
                stepObj.addProperty("respectCooldown", true);
            }
        }

        String customStepJson = stepObj != null ? stepObj.toString() : "";

        if (player instanceof ServerPlayer sp) {
            PacketDistributor.sendToPlayer(sp, new S2C_PacketTriggerAutoAttack(count, isPowerAttack, comboIndex, customStepJson));
        } else if (player.level().isClientSide()) {
            ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
            if (bridge == null) {
                return;
            }
            if (stepObj != null) {
                boolean started = bridge.triggerCustomAttackStep(player, stepObj);
                if (started && consumeInputOnSuccess) {
                    CombatEventDispatcher.consumeCurrentAttackInput();
                }
                return;
            }
            bridge.triggerComboAutoAttack(player, count, isPowerAttack, comboIndex);
            if (consumeInputOnSuccess) {
                CombatEventDispatcher.consumeCurrentAttackInput();
            }
        }
    }

    /**
     * Raycasts vertically downward up to 4 blocks from the given coordinate to detect the highest solid block surface.
     *
     * @param level World level.
     * @param x     X world coordinate.
     * @param y     Starting Y coordinate.
     * @param z     Z world coordinate.
     * @return The ground surface Y coordinate, or the original y if no solid surface is detected.
     */
    public static double findGroundY(Level level, double x, double y, double z) {
        if (level == null) return y;
        BlockPos base = BlockPos.containing(x, y + 0.5, z);
        for (int dy = 0; dy <= 4; dy++) {
            BlockPos check = base.below(dy);
            BlockState state = level.getBlockState(check);
            if (!state.isAir() && !state.liquid()) {
                VoxelShape shape = state.getCollisionShape(level, check);
                double top = shape.isEmpty() ? 1.0 : shape.max(Direction.Axis.Y);
                return check.getY() + top;
            }
        }
        return y;
    }
}
