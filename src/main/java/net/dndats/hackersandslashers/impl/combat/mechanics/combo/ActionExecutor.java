package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.utils.ClientMovementHelper;
import net.dndats.hackersandslashers.client.utils.ClientUtils;
import net.dndats.hackersandslashers.client.viewport.CrosshairClientManager;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSyncCollisionModifier;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayAnimationAtPlayer;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncCollisionModifier;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketTriggerAutoAttack;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.mechanics.vfx.DummyVfxEntity;
import net.dndats.hackersandslashers.impl.manager.FightStyleManager;
import net.dndats.hackersandslashers.impl.manager.TemporaryAttributeManager;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

    static {
        registerDefaults();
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
            Player player = context.player();
            if (player == null) return;

            boolean triggerOnMovement = params.has("triggerOnMovement") && params.get("triggerOnMovement").getAsBoolean();
            if (triggerOnMovement) {
                if (player.level().isClientSide()) {
                    if (player == ClientUtils.getClientPlayer()) {
                        if (ClientUtils.getForwardImpulse() == 0 && ClientUtils.getLeftImpulse() == 0) {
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
                    ClientMovementHelper.applyDashEffects(player, player.getDeltaMovement().add(dashVec), false, 0, true);
                    ClientCombatState state = ComboManager.getState(player);
                    if (state != null) {
                        state.canPassThroughTargets = canPassThroughTargets;
                        state.activeImpulseBrakeOnHit = !canPassThroughTargets;
                        state.impulseBrakingTicks = 0;
                    }
                }
            }
        });

        register("applySuspendedGravity", (context, params) -> {
            if (params.has("ticks")) {
                int ticks = params.get("ticks").getAsInt();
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
            Player player = context.player();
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
            if (context.target() instanceof LivingEntity living) {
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
            Player player = context.player();
            if (player != null && player.level().isClientSide()) {
                EnvelopmentManager.triggerEnvelopment(player, params);
            }
        });

        register("playSound", (context, params) -> {
            Player player = context.player();
            if (player == null || !params.has("sound")) return;

            String soundStr = params.get("sound").getAsString();
            float pitch = params.has("pitch") ? params.get("pitch").getAsFloat() : 1.0f;
            float volume = params.has("volume") ? params.get("volume").getAsFloat() : 1.0f;

            PlayerHelper.playSoundById(player, soundStr, volume, pitch);
        });

        register("igniteTarget", (context, params) -> {
            if (context.target() != null) {
                int seconds = params.has("duration") ? params.get("duration").getAsInt() : 3;
                context.target().igniteForSeconds(seconds);
            }
        });

        register("knockback", (context, params) -> {
            Entity target = context.target();
            if (!(target instanceof LivingEntity livingTarget)) return;

            Player attacker = context.player();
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

        register("healPlayer", (context, params) -> {
            if (context.player() != null) {
                float amount = params.has("amount") ? params.get("amount").getAsFloat() : 2.0f;
                context.player().heal(amount);
            }
        });

        register("applyEffect", (context, params) -> {
            if (!params.has("effect")) return;

            ResourceLocation effectLoc = ResourceLocation.parse(params.get("effect").getAsString());
            Holder<MobEffect> effectHolder = BuiltInRegistries.MOB_EFFECT.getHolder(effectLoc).orElse(null);
            if (effectHolder != null) {
                int duration = params.has("duration") ? params.get("duration").getAsInt() : 60;
                int amplifier = params.has("amplifier") ? params.get("amplifier").getAsInt() : 0;
                String targetType = params.has("target") ? params.get("target").getAsString().toUpperCase() : "TARGET";

                if ((targetType.equals("TARGET") || targetType.equals("BOTH")) && context.target() instanceof LivingEntity living) {
                    living.addEffect(new MobEffectInstance(effectHolder, duration, amplifier));
                }
                if ((targetType.equals("PLAYER") || targetType.equals("BOTH")) && context.player() != null) {
                    context.player().addEffect(new MobEffectInstance(effectHolder, duration, amplifier));
                }
            }
        });

        register("spawnParticle", (context, params) -> {
            if (context.level() == null || !params.has("particle")) return;

            ResourceLocation particleLoc = ResourceLocation.parse(params.get("particle").getAsString());
            var particleType = BuiltInRegistries.PARTICLE_TYPE.get(particleLoc);
            if (particleType instanceof ParticleOptions options) {
                Entity anchor = context.target() != null ? context.target() : context.player();
                if (anchor != null) {
                    double x = anchor.getX();
                    double y = anchor.getY() + anchor.getBbHeight() / 2.0;
                    double z = anchor.getZ();
                    int count = params.has("count") ? params.get("count").getAsInt() : 5;
                    double speed = params.has("speed") ? params.get("speed").getAsDouble() : 0.1;

                    if (context.level() instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(options, x, y, z, count, 0.2, 0.2, 0.2, speed);
                    } else if (context.level().isClientSide()) {
                        for (int i = 0; i < count; i++) {
                            context.level().addParticle(options, x, y, z, 0, speed, 0);
                        }
                    }
                }
            }
        });

        register("replaceCrosshair", (context, params) -> {
            Player player = context.player();
            if (player == null || !player.level().isClientSide()) return;

            String texture = params.has("texture") ? params.get("texture").getAsString() : null;
            String track = params.has("track") ? params.get("track").getAsString() : null;
            if (texture != null) {
                CrosshairClientManager.setActiveProfile(texture, track);
            }
        });

        register("triggerAutoAttack", (context, params) -> {
            Player player = context.player();
            if (player == null) return;

            int count = params.has("count") ? params.get("count").getAsInt() : 1;
            boolean isPowerAttack = params.has("power") && params.get("power").getAsBoolean();
            int comboIndex = params.has("index") ? params.get("index").getAsInt() : (params.has("comboIndex") ? params.get("comboIndex").getAsInt() : -1);

            String customStepJson = "";
            if (params.has("attack") || params.has("step") || params.has("hitType") || params.has("hit_type")) {
                JsonObject stepObj = params.has("step") && params.get("step").isJsonObject()
                        ? params.getAsJsonObject("step")
                        : params;
                customStepJson = stepObj.toString();
            }

            if (player instanceof ServerPlayer sp) {
                PacketDistributor.sendToPlayer(sp, new S2C_PacketTriggerAutoAttack(count, isPowerAttack, comboIndex, customStepJson));
            } else if (player.level().isClientSide()) {
                if (!customStepJson.isEmpty()) {
                    try {
                        WeaponComboStep step = WeaponComboStep.fromJson(JsonParser.parseString(customStepJson).getAsJsonObject());
                        ComboManager.executeCustomAttackStep(player, step);
                        return;
                    } catch (Exception e) {
                        HackersAndSlashers.LOGGER.error("Failed to parse custom attack step in triggerAutoAttack: {}", e.getMessage());
                    }
                }
                if (comboIndex >= 0) {
                    PlayerHelper.setComboIndex(player, comboIndex);
                }
                ComboManager.triggerAutoAttack(player, count, isPowerAttack);
            }
        });

        register("applyAttributeModifier", (context, params) -> {
            Player player = context.player();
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

            Entity anchor = context.player() != null ? context.player() : context.target();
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

            if (context.level() instanceof ServerLevel serverLevel) {
                for (Vec3 p : points) {
                    serverLevel.sendParticles(options, p.x, p.y, p.z, 1, 0, 0, 0, speed);
                }
            } else if (context.level().isClientSide()) {
                for (Vec3 p : points) {
                    context.level().addParticle(options, p.x, p.y, p.z, 0, speed, 0);
                }
            }
        });

        register("spawnSingleParticle", (context, params) -> {
            if (context.level() == null || !params.has("particle")) return;

            ResourceLocation particleLoc = ResourceLocation.parse(params.get("particle").getAsString());
            var particleType = BuiltInRegistries.PARTICLE_TYPE.get(particleLoc);
            if (!(particleType instanceof ParticleOptions options)) return;

            Entity anchor = context.player() != null ? context.player() : context.target();
            if (anchor == null) return;

            double ox = 0, oy = 0.5, oz = 0;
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

            float yaw = params.has("yaw") ? params.get("yaw").getAsFloat() : anchor.getYRot();
            float yawRad = (float) Math.toRadians(-yaw);

            Vec3 localOffset = new Vec3(ox, oy, oz).yRot(yawRad);
            Vec3 localVel = new Vec3(vx, vy, vz).yRot(yawRad);

            double px = anchor.getX() + localOffset.x;
            double py = anchor.getY() + localOffset.y;
            double pz = anchor.getZ() + localOffset.z;

            if (params.has("snapToGround") && params.get("snapToGround").getAsBoolean()) {
                py = findGroundY(context.level(), px, py, pz) + oy;
            }

            if (context.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(options, px, py, pz, count, localVel.x, localVel.y, localVel.z, speed);
            } else if (context.level().isClientSide()) {
                for (int i = 0; i < count; i++) {
                    context.level().addParticle(options, px, py, pz, localVel.x, localVel.y, localVel.z);
                }
            }
        });

        register("spawnVfxEntity", (context, params) -> {
            Player player = context.player();
            if (player == null || player.level().isClientSide()) return;

            String model = params.has("model") ? params.get("model").getAsString() : "";
            String animation = params.has("animation") ? params.get("animation").getAsString() : "";
            int duration = params.has("duration") ? params.get("duration").getAsInt() : (params.has("lifetime") ? params.get("lifetime").getAsInt() : 40);
            float scale = params.has("scale") ? params.get("scale").getAsFloat() : 1.0f;
            float damage = params.has("damage") ? params.get("damage").getAsFloat() : 0.0f;
            float radius = params.has("radius") ? params.get("radius").getAsFloat() : 2.5f;
            double knockback = params.has("knockback") ? params.get("knockback").getAsDouble() : 0.0;
            boolean pull = params.has("pull") && params.get("pull").getAsBoolean();

            double ox = 0, oy = 0, oz = 0;
            if (params.has("offset") && params.get("offset").isJsonArray()) {
                JsonArray off = params.getAsJsonArray("offset");
                if (off.size() >= 1) ox = off.get(0).getAsDouble();
                if (off.size() >= 2) oy = off.get(1).getAsDouble();
                if (off.size() >= 3) oz = off.get(2).getAsDouble();
            }

            float yaw = params.has("yaw") ? params.get("yaw").getAsFloat() : player.getYRot();
            float yawRad = (float) Math.toRadians(-yaw);
            String orientation = params.has("orientation") ? params.get("orientation").getAsString() : "ground";
            float pitch = params.has("pitch") ? params.get("pitch").getAsFloat() : 0.0f;
            float roll = params.has("roll") ? params.get("roll").getAsFloat() : 0.0f;

            Vec3 localOffset = new Vec3(ox, oy, oz).yRot(yawRad);
            double spawnX = player.getX() + localOffset.x;
            double spawnY = player.getY() + localOffset.y;
            double spawnZ = player.getZ() + localOffset.z;

            boolean snapToGround = params.has("snapToGround")
                    ? params.get("snapToGround").getAsBoolean()
                    : "ground".equalsIgnoreCase(orientation);

            if (snapToGround) {
                spawnY = findGroundY(player.level(), spawnX, spawnY, spawnZ);
            }

            DummyVfxEntity vfx = new DummyVfxEntity(player.level(), spawnX, spawnY, spawnZ, yaw, model, animation, duration, scale);
            vfx.setOrientation(orientation);
            vfx.setVfxPitch(pitch);
            vfx.setVfxRoll(roll);
            vfx.setCombatEffects(player.getUUID(), damage, radius, knockback, pull);
            player.level().addFreshEntity(vfx);
        });

        register("playAnimation", (context, params) -> {
            Player player = context.player();
            if (player == null) return;

            String anim = params.has("animation") ? params.get("animation").getAsString() : (params.has("name") ? params.get("name").getAsString() : null);
            if (anim == null || anim.isBlank()) return;

            float speed = params.has("speed") ? params.get("speed").getAsFloat() : 1.0f;
            boolean mirror = params.has("mirror") && params.get("mirror").getAsBoolean();

            if (player instanceof ServerPlayer sp) {
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new S2C_PacketPlayAnimationAtPlayer(anim, sp.getId(), speed, mirror));
            }
        });

        register("redirectFightstyle", (context, params) -> {
            Player player = context.player();
            if (player == null || !params.has("style")) return;

            String styleStr = params.get("style").getAsString();
            ResourceLocation styleId = styleStr.contains(":") ? ResourceLocation.parse(styleStr) : ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, styleStr);

            FightStyleManager.setRedirectedStyle(player, styleId);
        });

        register("resetFightstyle", (context, params) -> {
            Player player = context.player();
            if (player != null) {
                FightStyleManager.clearRedirectedStyle(player);
            }
        });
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
