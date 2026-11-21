package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSyncCollisionModifier;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayAnimationAtPlayer;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayCameraShake;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncCollisionModifier;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketTriggerAutoAttack;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketTriggerClientScriptAction;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.mechanics.vfx.DummyVfxEntity;
import net.dndats.hackersandslashers.impl.combat.resources.energy.EnergyHelper;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.impl.manager.TemporaryAttributeManager;
import net.dndats.hackersandslashers.scripting.events.ActionAudience;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.mixin.accessor.CreeperAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Registry and execution coordinator for combat action callbacks.
 */
public class ActionExecutor {

    public interface ActionCallback {
        void execute(Player player, Entity target, JsonObject params);
    }

    public interface ContextActionCallback {
        void execute(CombatContext context, JsonObject params);
    }

    private static final Map<String, ContextActionCallback> REGISTRY = new HashMap<>();

    /**
     * Actions whose audiovisual output can be scoped via {@code for self} or {@code for all}.
     * Purely server-side gameplay mutations and inherently local client actions intentionally reject {@code for}.
     */
    private static final Set<String> MULTI_AUDIENCE_ACTIONS = Set.of(
            "playSound",
            "spawnParticle",
            "spawnParticleShape",
            "spawnSingleParticle",
            "spawnVfxEntity",
            "attachPlayerVfx",
            "playAnimation",
            "cameraShake"
    );

    private static final Set<String> VISUAL_SAFE_ACTIONS = Set.of(
            "playSound",
            "spawnParticle",
            "spawnParticleShape",
            "spawnSingleParticle",
            "spawnVfxEntity",
            "attachPlayerVfx",
            "applyEnvelopment",
            "cameraShake",
            "replaceCrosshair"
    );

    static {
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
     * Registers a combat action using the traditional player/target signature.
     *
     * @param actionName The action identifier.
     * @param callback   The action callback.
     */
    public static void register(String actionName, ActionCallback callback) {
        REGISTRY.put(actionName, (ctx, params) -> callback.execute(ctx.player(), ctx.target(), params));
    }

    /**
     * Registers a combat action receiving the full CombatContext.
     *
     * @param actionName The action identifier.
     * @param callback   The context-aware callback.
     */
    public static void register(String actionName, ContextActionCallback callback) {
        REGISTRY.put(actionName, callback);
    }

    private static void registerDefaults() {
        register("applyImpulse", (context, params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null) return;

            boolean triggerOnMovement = params.has("triggerOnMovement") && params.get("triggerOnMovement").getAsBoolean();
            if (triggerOnMovement) {
                if (player.level().isClientSide()) {
                    ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
                    if (bridge != null) {
                        if (bridge.shouldCancelMovementImpulse(player)) {
                            return;
                        }
                    } else if (player.getDeltaMovement().horizontalDistanceSqr() < 0.0001) {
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
            boolean canPassThroughTargets = params.has("canPassThroughTargets") && params.get("canPassThroughTargets").getAsBoolean();

            Vec3 dashVec;
            if (followCursor) {
                Vec3 look = player.getLookAngle();
                if (!player.onGround() || player.isInWater()) {
                    dashVec = look.scale(Math.max(Math.max(Math.abs(ix), Math.abs(iy)), Math.abs(iz)));
                } else {
                    dashVec = new Vec3(look.x, 0.0, look.z).normalize().scale(Math.max(Math.max(Math.abs(ix), Math.abs(iy)), Math.abs(iz)));
                }
            } else {
                float yawRad = -player.getYRot() * ((float) Math.PI / 180F);
                dashVec = new Vec3(ix, iy, iz).yRot(yawRad);
            }

            if (dashVec.lengthSqr() > 0.0001) {
                if (player instanceof ServerPlayer sp) {
                    sp.setDeltaMovement(sp.getDeltaMovement().add(dashVec));
                    sp.hurtMarked = true;
                    sp.connection.send(new ClientboundSetEntityMotionPacket(sp));
                } else if (player.level().isClientSide()) {
                    ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
                    if (bridge != null) {
                        bridge.applyClientImpulseEffects(player, player.getDeltaMovement().add(dashVec), canPassThroughTargets);
                    }
                }
            }
        });

        register("applySuspendedGravity", (context, params) -> {
            if (params.has("ticks")) {
                int ticks = params.get("ticks").getAsInt();
                if (context.hasExplicitSubject() && !params.has("target")) {
                    if (context.subject() instanceof LivingEntity living) {
                        OnHitEffectManager.applySuspendedGravity(living, ticks);
                    }
                    return;
                }

                String targetType = params.has("target") ? params.get("target").getAsString().toUpperCase() : "BOTH";

                if (targetType.equals("PLAYER") || targetType.equals("BOTH")) {
                    if (context.player() != null) {
                        OnHitEffectManager.applySuspendedGravity(context.player(), ticks);
                    }
                }
                if (targetType.equals("TARGET") || targetType.equals("BOTH")) {
                    if (context.target() instanceof LivingEntity living) {
                        OnHitEffectManager.applySuspendedGravity(living, ticks);
                    }
                }
            }
        });

        register("applyCollisionModifier", (context, params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null) return;

            String typeStr = params.has("type") ? params.get("type").getAsString().toUpperCase() : "DEFAULT";
            int ticks = params.has("duration") ? params.get("duration").getAsInt() : -1;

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

        register("applyFlinch", (context, params) -> {
            if (resolveTargetSubject(context) instanceof LivingEntity living) {
                int duration = params.has("duration") ? params.get("duration").getAsInt() : 20;
                living.addEffect(new MobEffectInstance(ModMobEffects.FLINCH, duration, 0, false, false));
                living.stopUsingItem();

                if (living instanceof Creeper creeper) {
                    creeper.setSwellDir(-1);
                    ((CreeperAccessor) creeper).setSwell(0);
                }
            }
        });

        register("applyEnvelopment", (context, params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null) {
                return;
            }
            if (player instanceof ServerPlayer sp) {
                PacketDistributor.sendToPlayer(sp, new S2C_PacketTriggerClientScriptAction("applyEnvelopment", params.toString()));
            } else if (player.level().isClientSide()) {
                ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
                if (bridge != null) {
                    bridge.triggerEnvelopment(player, params);
                }
            }
        });

        register("playSound", (context, params) -> {
            Entity anchor = resolveAnchorEntity(context, params);
            if (anchor == null || !params.has("sound")) return;

            String soundStr = params.get("sound").getAsString();
            float pitch = params.has("pitch") ? params.get("pitch").getAsFloat() : 1.0f;
            float volume = params.has("volume") ? params.get("volume").getAsFloat() : 1.0f;
            ActionAudience audience = resolveAudience(params);

            if (audience == ActionAudience.SELF) {
                if (anchor.level().isClientSide()) {
                    PlayerHelper.playLocalSoundOnly(anchor, soundStr, volume, pitch);
                } else {
                    ServerPlayer self = resolveSelfRecipient(context, anchor);
                    if (self != null) {
                        JsonObject clientParams = buildClientForwardParams(anchor, params);
                        PacketDistributor.sendToPlayer(self, new S2C_PacketTriggerClientScriptAction("playSound", clientParams.toString()));
                    }
                }
            } else {
                PlayerHelper.playSoundById(anchor, soundStr, volume, pitch);
            }
        });

        register("igniteTarget", (context, params) -> {
            Entity target = resolveTargetSubject(context);
            if (target != null) {
                int seconds = params.has("duration") ? params.get("duration").getAsInt() : 3;
                target.igniteForSeconds(seconds);
            }
        });

        register("knockback", (context, params) -> {
            Entity target = resolveTargetSubject(context);
            if (!(target instanceof LivingEntity livingTarget)) return;

            Entity attacker = resolveKnockbackSource(context, target);
            if (attacker == null) return;

            double localX = 0.0;
            double localY = 0.0;
            double localZ = 0.0;

            if (params.has("strength")) {
                JsonElement elem = params.get("strength");
                if (elem.isJsonArray()) {
                    JsonArray arr = elem.getAsJsonArray();
                    if (arr.size() >= 1) localX = arr.get(0).getAsDouble();
                    if (arr.size() >= 2) localY = arr.get(1).getAsDouble();
                    if (arr.size() >= 3) localZ = arr.get(2).getAsDouble();
                } else if (elem.isJsonPrimitive()) {
                    double s = elem.getAsDouble();
                    localZ = s;
                    localY = 0.1;
                }
            } else if (params.has("vector")) {
                JsonElement elem = params.get("vector");
                if (elem.isJsonArray()) {
                    JsonArray arr = elem.getAsJsonArray();
                    if (arr.size() >= 1) localX = arr.get(0).getAsDouble();
                    if (arr.size() >= 2) localY = arr.get(1).getAsDouble();
                    if (arr.size() >= 3) localZ = arr.get(2).getAsDouble();
                }
            }

            // Defaults to false unless explicitly specified as true
            boolean ignoreResistance = params.has("ignoreResistance") && params.get("ignoreResistance").getAsBoolean();

            double resistance = ignoreResistance ? 1.0 : Math.max(0.0, 1.0 - livingTarget.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));

            float yawRad = attacker.getYRot() * ((float) Math.PI / 180F);
            double sin = Math.sin(yawRad);
            double cos = Math.cos(yawRad);

            // Local coordinates rotated by player's yaw:
            // +Z is forward (away from attacker), -Z is backward (towards attacker)
            // +X is right, -X is left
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

        ContextActionCallback healAction = (context, params) -> {
            if (resolveActorSubject(context) instanceof LivingEntity living) {
                float amount = params.has("amount") ? params.get("amount").getAsFloat() : 2.0f;
                living.heal(amount);
            }
        };
        register("heal", healAction);
        register("healPlayer", healAction);

        register("restoreEnergy", (context, params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null || player.level().isClientSide()) return;

            float amount = params.has("amount") ? params.get("amount").getAsFloat() : 1.0f;
            if (amount > 0.0f) {
                EnergyHelper.restoreAdditionalEnergy(player, amount);
            }
        });

        register("consumeEnergy", (context, params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null || player.level().isClientSide()) return;

            boolean ignoreCreative = params.has("ignoreCreative") && params.get("ignoreCreative").getAsBoolean();
            if (!ignoreCreative && player.isCreative()) return;

            float amount = params.has("amount") ? params.get("amount").getAsFloat() : 1.0f;
            if (amount > 0.0f) {
                EnergyHelper.consumeAdditionalEnergy(player, amount);
            }
        });

        register("applyEffect", (context, params) -> {
            if (!params.has("effect")) return;

            ResourceLocation effectLoc = ResourceLocation.parse(params.get("effect").getAsString());
            Holder<MobEffect> effectHolder = BuiltInRegistries.MOB_EFFECT.getHolder(effectLoc).orElse(null);
            if (effectHolder == null) return;

            if (context.hasExplicitSubject() && !params.has("target")) {
                if (context.subject() instanceof LivingEntity living) {
                    living.addEffect(createEffectInstance(effectHolder, params));
                }
                return;
            }

            String targetType = params.has("target") ? params.get("target").getAsString().toUpperCase() : "TARGET";

            if ((targetType.equals("TARGET") || targetType.equals("BOTH")) && context.target() instanceof LivingEntity living) {
                living.addEffect(createEffectInstance(effectHolder, params));
            }
            if ((targetType.equals("PLAYER") || targetType.equals("BOTH")) && context.player() != null) {
                context.player().addEffect(createEffectInstance(effectHolder, params));
            }
        });

        register("spawnParticle", (context, params) -> {
            if (context.level() == null || !params.has("particle")) return;

            ResourceLocation particleLoc = ResourceLocation.parse(params.get("particle").getAsString());
            var particleType = BuiltInRegistries.PARTICLE_TYPE.get(particleLoc);
            if (particleType instanceof ParticleOptions options) {
                Entity targetSubject = resolveTargetSubject(context);
                Entity anchor = targetSubject != null ? targetSubject : context.player();
                Vec3 explicitPos = parseVector3Param(params, "position");
                if (anchor != null || explicitPos != null) {
                    double x = explicitPos != null ? explicitPos.x : anchor.getX();
                    double y = explicitPos != null ? explicitPos.y : anchor.getY() + anchor.getBbHeight() / 2.0;
                    double z = explicitPos != null ? explicitPos.z : anchor.getZ();
                    int count = params.has("count") ? params.get("count").getAsInt() : 5;
                    double speed = params.has("speed") ? params.get("speed").getAsDouble() : 0.1;

                    emitParticle(context.level(), context, anchor, resolveAudience(params),
                            options, x, y, z, count, 0.2, 0.2, 0.2, speed, false);
                }
            }
        });

        register("replaceCrosshair", (context, params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null) return;

            String texture = params.has("texture") ? params.get("texture").getAsString() : null;
            String track = params.has("track") ? params.get("track").getAsString() : null;
            if (texture == null) {
                return;
            }

            if (player instanceof ServerPlayer sp) {
                PacketDistributor.sendToPlayer(sp, new S2C_PacketTriggerClientScriptAction("replaceCrosshair", params.toString()));
            } else if (player.level().isClientSide()) {
                ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
                if (bridge != null) {
                    bridge.replaceCrosshair(texture, track);
                }
            }
        });

        register("triggerAutoAttack", (context, params) -> {
            executeCustomAttackOrTrigger(context, params, false);
        });

        register("performAttack", (context, params) -> {
            executeCustomAttackOrTrigger(context, params, true);
        });

        register("applyAttributeModifier", (context, params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null || !params.has("attribute") || !params.has("amount")) return;

            ResourceLocation attrId = ResourceLocation.parse(params.get("attribute").getAsString());
            double amount = params.get("amount").getAsDouble();

            AttributeModifier.Operation operation = AttributeModifier.Operation.ADD_VALUE;
            if (params.has("operation")) {
                JsonElement opElem = params.get("operation");
                if (opElem.isJsonPrimitive() && opElem.getAsJsonPrimitive().isNumber()) {
                    int opInt = opElem.getAsInt();
                    if (opInt == 1) operation = AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
                    else if (opInt == 2) operation = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
                    else operation = AttributeModifier.Operation.ADD_VALUE;
                } else {
                    operation = ItemScriptableObject.ScriptAttributeModifier.parseOperation(opElem.getAsString());
                }
            }

            int charges = params.has("charges") ? params.get("charges").getAsInt() : 0;
            int duration = params.has("duration") ? params.get("duration").getAsInt() : 0;

            ResourceLocation customId = null;
            if (params.has("id")) {
                String idStr = params.get("id").getAsString();
                customId = idStr.contains(":") ? ResourceLocation.parse(idStr) : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, idStr);
            }

            TemporaryAttributeManager.applyModifier(player, attrId, amount, operation, charges, duration, customId);
        });

        register("spawnParticleShape", (context, params) -> {
            if (context.level() == null || !params.has("particle")) return;

            ResourceLocation particleLoc = ResourceLocation.parse(params.get("particle").getAsString());
            var particleType = BuiltInRegistries.PARTICLE_TYPE.get(particleLoc);
            if (!(particleType instanceof ParticleOptions options)) return;

            Entity anchor = resolveActorSubject(context);
            if (anchor == null) return;

            String shape = params.has("shape") ? params.get("shape").getAsString().toLowerCase() : "line";
            int count = params.has("density") ? params.get("density").getAsInt() : (params.has("count") ? params.get("count").getAsInt() : 16);
            double length = params.has("length") ? params.get("length").getAsDouble() : 8.0;
            double radius = params.has("radius") ? params.get("radius").getAsDouble() : 3.0;
            double speed = params.has("speed") ? params.get("speed").getAsDouble() : 0.0;
            double arcAngle = params.has("arcAngle") ? params.get("arcAngle").getAsDouble() : 120.0;

            double ox = 0, oy = 0.1, oz = 0;
            if (params.has("offset") && params.get("offset").isJsonArray()) {
                JsonArray off = params.getAsJsonArray("offset");
                if (off.size() >= 1) ox = off.get(0).getAsDouble();
                if (off.size() >= 2) oy = off.get(1).getAsDouble();
                if (off.size() >= 3) oz = off.get(2).getAsDouble();
            }

            float yaw = params.has("yaw") ? params.get("yaw").getAsFloat() : anchor.getYRot();
            float yawRad = (float) Math.toRadians(-yaw);

            Vec3 localOffset = new Vec3(ox, oy, oz).yRot(yawRad);
            double originX = anchor.getX() + localOffset.x;
            double originY = anchor.getY() + localOffset.y;
            double originZ = anchor.getZ() + localOffset.z;

            boolean snapToGround = params.has("snapToGround") ? params.get("snapToGround").getAsBoolean() : true;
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
                    double centerAngle = yawRad;
                    for (int i = 0; i <= count; i++) {
                        double fraction = (double) i / Math.max(1, count);
                        double angle = centerAngle - halfArc + (fraction * 2.0 * halfArc);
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

        register("spawnSingleParticle", (context, params) -> {
            if (context.level() == null || !params.has("particle")) return;

            ResourceLocation particleLoc = ResourceLocation.parse(params.get("particle").getAsString());
            var particleType = BuiltInRegistries.PARTICLE_TYPE.get(particleLoc);
            if (!(particleType instanceof ParticleOptions options)) return;

            Entity anchor = resolveActorSubject(context);
            Vec3 explicitPos = parseVector3Param(params, "position");
            if (anchor == null && explicitPos == null) return;

            double ox = 0, oy = explicitPos != null ? 0.0 : 0.5, oz = 0;
            if (params.has("offset") && params.get("offset").isJsonArray()) {
                JsonArray off = params.getAsJsonArray("offset");
                if (off.size() >= 1) ox = off.get(0).getAsDouble();
                if (off.size() >= 2) oy = off.get(1).getAsDouble();
                if (off.size() >= 3) oz = off.get(2).getAsDouble();
            }

            double vx = 0, vy = 0, vz = 0;
            if (params.has("velocity") && params.get("velocity").isJsonArray()) {
                JsonArray vel = params.getAsJsonArray("velocity");
                if (vel.size() >= 1) vx = vel.get(0).getAsDouble();
                if (vel.size() >= 2) vy = vel.get(1).getAsDouble();
                if (vel.size() >= 3) vz = vel.get(2).getAsDouble();
            }

            double speed = params.has("speed") ? params.get("speed").getAsDouble() : 0.0;
            int count = params.has("count") ? params.get("count").getAsInt() : 1;

            float yaw = params.has("yaw") ? params.get("yaw").getAsFloat() : (anchor != null ? anchor.getYRot() : 0.0f);
            float yawRad = (float) Math.toRadians(-yaw);

            Vec3 localOffset = new Vec3(ox, oy, oz).yRot(yawRad);
            Vec3 localVel = new Vec3(vx, vy, vz).yRot(yawRad);

            double baseX = explicitPos != null ? explicitPos.x : anchor.getX();
            double baseY = explicitPos != null ? explicitPos.y : anchor.getY();
            double baseZ = explicitPos != null ? explicitPos.z : anchor.getZ();

            double px = baseX + localOffset.x;
            double py = baseY + localOffset.y;
            double pz = baseZ + localOffset.z;

            if (params.has("snapToGround") && params.get("snapToGround").getAsBoolean()) {
                py = findGroundY(context.level(), px, py, pz) + oy;
            }

            emitParticle(context.level(), context, anchor, resolveAudience(params),
                    options, px, py, pz, count, localVel.x, localVel.y, localVel.z, speed, true);
        });

        register("spawnVfxEntity", (context, params) -> {
            Entity anchor = resolveAnchorEntity(context, params);
            if (anchor == null || anchor.level() == null) return;

            ActionAudience audience = resolveAudience(params);
            if (audience == ActionAudience.SELF) {
                if (anchor.level().isClientSide()) {
                    ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
                    if (bridge != null) {
                        bridge.spawnClientVfxEntity(anchor, params);
                    }
                } else {
                    ServerPlayer self = resolveSelfRecipient(context, anchor);
                    if (self != null) {
                        JsonObject clientParams = buildClientForwardParams(anchor, params);
                        PacketDistributor.sendToPlayer(self, new S2C_PacketTriggerClientScriptAction("spawnVfxEntity", clientParams.toString()));
                    }
                }
                return;
            }

            if (anchor.level().isClientSide()) return;
            DummyVfxEntity vfx = createVfxEntity(anchor, params);
            if (vfx != null) {
                anchor.level().addFreshEntity(vfx);
            }
        });

        register("playAnimation", (context, params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null) return;

            String anim = params.has("animation") ? params.get("animation").getAsString() : (params.has("name") ? params.get("name").getAsString() : null);
            if (anim == null || anim.isBlank()) return;

            float speed = params.has("speed") ? params.get("speed").getAsFloat() : 1.0f;
            boolean mirror = params.has("mirror") && params.get("mirror").getAsBoolean();
            ActionAudience audience = resolveAudience(params);

            if (player instanceof ServerPlayer sp) {
                S2C_PacketPlayAnimationAtPlayer packet = new S2C_PacketPlayAnimationAtPlayer(anim, sp.getId(), speed, mirror);
                if (audience == ActionAudience.SELF) {
                    PacketDistributor.sendToPlayer(sp, packet);
                } else {
                    PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, packet);
                }
            }
        });

        register("attachPlayerVfx", (context, params) -> {
            Entity anchor = resolveAnchorEntity(context, params);
            if (anchor == null || anchor.level() == null) return;

            if (anchor.level().isClientSide()) {
                ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
                if (bridge != null) {
                    bridge.attachPlayerVfx(anchor, params);
                }
                return;
            }

            ActionAudience audience = resolveAudience(params);
            JsonObject clientParams = buildClientForwardParams(anchor, params);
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
        });

        register("redirectFightstyle", (context, params) -> {
            Player player = resolvePlayerActor(context);
            if (player == null || !params.has("style")) return;

            String styleStr = params.get("style").getAsString();
            ResourceLocation styleId = styleStr.contains(":") ? ResourceLocation.parse(styleStr) : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, styleStr);

            FightStyleManager.setRedirectedStyle(player, styleId);
        });

        register("resetFightstyle", (context, params) -> {
            Player player = resolvePlayerActor(context);
            if (player != null) {
                FightStyleManager.clearRedirectedStyle(player);
            }
        });

        register("cameraShake", (context, params) -> {
            Entity anchor = resolveActorSubject(context);
            if (anchor == null || anchor.level() == null) return;

            int duration = params.has("duration") ? Math.max(1, params.get("duration").getAsInt()) : 10;
            float intensity = params.has("intensity") ? params.get("intensity").getAsFloat() : 1.0f;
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
        if (anchor == null || anchor.level() == null || params == null) {
            return null;
        }

        String model = params.has("model") ? params.get("model").getAsString() : "";
        String animation = params.has("animation") ? params.get("animation").getAsString() : "";
        int duration = params.has("duration") ? params.get("duration").getAsInt() : (params.has("lifetime") ? params.get("lifetime").getAsInt() : 40);
        float scale = params.has("scale") ? params.get("scale").getAsFloat() : 1.0f;

        double ox = 0, oy = 0, oz = 0;
        if (params.has("offset") && params.get("offset").isJsonArray()) {
            JsonArray off = params.getAsJsonArray("offset");
            if (off.size() >= 1) ox = off.get(0).getAsDouble();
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

    private static ActionAudience resolveAudience(JsonObject params) {
        if (params == null || !params.has("audience")) {
            return ActionAudience.ALL;
        }
        return ActionAudience.fromString(params.get("audience").getAsString());
    }

    private static MobEffectInstance createEffectInstance(Holder<MobEffect> effectHolder, JsonObject params) {
        int duration = params.has("duration") ? params.get("duration").getAsInt() : 60;
        int amplifier = params.has("amplifier") ? params.get("amplifier").getAsInt() : 0;
        boolean ambient = params.has("ambient") && params.get("ambient").getAsBoolean();
        boolean visible = !params.has("visible") || params.get("visible").getAsBoolean();
        boolean showIcon = params.has("showIcon") ? params.get("showIcon").getAsBoolean() : visible;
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
    private static Entity resolveAnchorEntity(CombatContext context, JsonObject params) {
        if (params != null && params.has("_anchorEntityId") && context.level() != null) {
            Entity resolved = context.level().getEntity(params.get("_anchorEntityId").getAsInt());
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
     * Executes a single registered action with the provided combat context.
     *
     * @param context    The combat context.
     * @param actionName The action identifier.
     * @param params     Parameters for the action.
     */
    public static void executeAction(CombatContext context, String actionName, JsonObject params) {
        if (actionName == null || params == null || context == null) return;
        ContextActionCallback callback = REGISTRY.get(actionName);
        if (callback != null) {
            try {
                callback.execute(context, params);
            } catch (Exception e) {
                HackersAndSlashers.LOGGER.error("Failed to execute action {}: {}", actionName, e.getMessage());
            }
        }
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

    private static void executeCustomAttackOrTrigger(CombatContext context, JsonObject params, boolean consumeInputOnSuccess) {
        Player player = resolvePlayerActor(context);
        if (player == null) {
            return;
        }

        int count = params.has("count") ? params.get("count").getAsInt() : 1;
        boolean isPowerAttack = params.has("power") && params.get("power").getAsBoolean();
        int comboIndex = params.has("index") ? params.get("index").getAsInt()
                : (params.has("comboIndex") ? params.get("comboIndex").getAsInt() : -1);

        JsonObject stepObj = null;
        if (params.has("attack") || params.has("step") || params.has("hitType") || params.has("hit_type")) {
            JsonObject rawStep = params.has("step") && params.get("step").isJsonObject()
                    ? params.getAsJsonObject("step")
                    : params;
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
