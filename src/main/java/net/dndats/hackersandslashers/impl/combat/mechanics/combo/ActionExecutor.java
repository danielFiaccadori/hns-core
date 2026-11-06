package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.client.utils.ClientMovementHelper;
import net.dndats.hackersandslashers.client.utils.ClientUtils;
import net.dndats.hackersandslashers.client.viewport.CrosshairClientManager;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSyncCollisionModifier;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncCollisionModifier;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketTriggerAutoAttack;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.manager.TemporaryAttributeManager;
import net.dndats.hackersandslashers.scripting.script_classes.ItemScriptableObject;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.mixin.accessor.CreeperAccessor;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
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
            if (player == null || !player.level().isClientSide()) return;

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
                ClientMovementHelper.applyDashEffects(player, player.getDeltaMovement().add(dashVec), false, 0, true);
                ClientCombatState state = ComboManager.getState(player);
                if (state != null) {
                    state.canPassThroughTargets = canPassThroughTargets;
                    state.activeImpulseBrakeOnHit = !canPassThroughTargets;
                    state.impulseBrakingTicks = 0;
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

            if (player instanceof ServerPlayer sp) {
                PacketDistributor.sendToPlayer(sp, new S2C_PacketTriggerAutoAttack(count, isPowerAttack));
            } else if (player.level().isClientSide()) {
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
}
