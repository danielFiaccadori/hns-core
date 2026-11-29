package net.dndats.hackersandslashers.impl.combat.mechanics.combo.actions;

import com.google.gson.JsonArray;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.network.packets.C2S_PacketSyncCollisionModifier;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketSyncCollisionModifier;
import net.dndats.hackersandslashers.common.setup.ModMobEffects;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientScriptActionBridge;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.OnHitEffectManager;
import net.dndats.hackersandslashers.mixin.accessor.CreeperAccessor;
import net.dndats.hnscript.api.annotations.HnsAction;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Declarative {@link HnsAction} definitions governing entity velocity impulses, gravity suspension,
 * collision modifiers, flinch stagger, and directional knockback.
 */
public final class CombatMovementActions {

    private CombatMovementActions() {
    }

    @HnsAction(value = "setHoldSlowdown", aliases = {"holdSlowdown"})
    public static void setHoldSlowdown(
            CombatContext context,
            @HnsParam(value = "reduction", aliases = {"slowdown", "amount"}, defaultDouble = 0.0) float reduction
    ) {
        Player player = CombatActionSupport.resolvePlayerActor(context);
        if (player != null && player.level().isClientSide()) {
            ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
            if (bridge != null) {
                bridge.setHoldSlowdown(player, reduction);
            }
        }
    }

    @HnsAction("applyImpulse")
    public static void applyImpulse(
            CombatContext context,
            ActionParams params,
            @HnsParam(value = "triggerOnMovement", defaultBoolean = false) boolean triggerOnMovement,
            @HnsParam(value = "followCursorDirection", defaultBoolean = false) boolean followCursor,
            @HnsParam(value = "canPassThroughTargets", defaultBoolean = false) boolean canPassThroughTargets
    ) {
        if (!(CombatActionSupport.resolveActorSubject(context) instanceof LivingEntity actor)) {
            return;
        }
        if (triggerOnMovement && shouldCancelMovementImpulse(actor)) {
            return;
        }

        Vec3 xyz = params.getVec3("xyz");
        float ix = xyz != null ? (float) xyz.x : 0.0f;
        float iy = xyz != null ? (float) xyz.y : 0.0f;
        float iz = xyz != null ? (float) xyz.z : 0.0f;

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

        if (dashVec.lengthSqr() <= 0.0001) {
            return;
        }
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

    private static boolean shouldCancelMovementImpulse(LivingEntity actor) {
        if (actor instanceof Player player && actor.level().isClientSide()) {
            ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
            if (bridge != null) {
                return bridge.shouldCancelMovementImpulse(player);
            }
        }
        return actor.getDeltaMovement().horizontalDistanceSqr() < 0.0001;
    }

    @HnsAction("applySuspendedGravity")
    public static void applySuspendedGravity(
            CombatContext context,
            ActionParams params,
            @HnsParam(value = "ticks", defaultInt = 0) int ticks,
            @HnsParam(value = "target", defaultString = "BOTH") String target
    ) {
        if (!params.has("ticks")) {
            return;
        }
        if (context.hasExplicitSubject() && !params.has("target")) {
            if (context.subject() instanceof LivingEntity living) {
                OnHitEffectManager.applySuspendedGravity(living, ticks);
            }
            return;
        }

        String targetType = target != null ? target.toUpperCase() : "BOTH";
        if ((targetType.equals("PLAYER") || targetType.equals("BOTH")) && context.player() != null) {
            OnHitEffectManager.applySuspendedGravity(context.player(), ticks);
        }
        if ((targetType.equals("TARGET") || targetType.equals("BOTH")) && context.target() instanceof LivingEntity living) {
            OnHitEffectManager.applySuspendedGravity(living, ticks);
        }
    }

    @HnsAction("applyCollisionModifier")
    public static void applyCollisionModifier(
            CombatContext context,
            @HnsParam(value = "type", defaultString = "DEFAULT") String type,
            @HnsParam(value = "duration", defaultInt = -1) int ticks
    ) {
        Player player = CombatActionSupport.resolvePlayerActor(context);
        if (player == null) {
            return;
        }
        String typeStr = type != null ? type.toUpperCase() : "DEFAULT";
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
    }

    @HnsAction("applyFlinch")
    public static void applyFlinch(
            CombatContext context,
            @HnsParam(value = "duration", defaultInt = 20) int duration
    ) {
        if (!(CombatActionSupport.resolveTargetSubject(context) instanceof LivingEntity living)) {
            return;
        }
        living.addEffect(new MobEffectInstance(ModMobEffects.FLINCH, duration, 0, false, false));
        living.stopUsingItem();
        if (living instanceof Creeper creeper) {
            creeper.setSwellDir(-1);
            ((CreeperAccessor) creeper).setSwell(0);
        }
    }

    @HnsAction("knockback")
    public static void knockback(
            CombatContext context,
            ActionParams params,
            @HnsParam(value = "ignoreResistance", defaultBoolean = false) boolean ignoreResistance
    ) {
        Entity target = CombatActionSupport.resolveTargetSubject(context);
        if (!(target instanceof LivingEntity livingTarget)) {
            return;
        }
        Entity attacker = CombatActionSupport.resolveKnockbackSource(context, target);
        if (attacker == null) {
            return;
        }

        double localX = 0.0;
        double localY = 0.0;
        double localZ = 0.0;
        Object strengthRaw = params.getRaw("strength");
        if (strengthRaw instanceof List<?> || strengthRaw instanceof JsonArray) {
            double[] vec = CombatActionSupport.readVectorTuple(params, "strength", 0.0, 0.0, 0.0);
            localX = vec[0];
            localY = vec[1];
            localZ = vec[2];
        } else if (strengthRaw instanceof Number n) {
            localZ = n.doubleValue();
            localY = 0.1;
        } else if (params.has("vector")) {
            double[] vec = CombatActionSupport.readVectorTuple(params, "vector", 0.0, 0.0, 0.0);
            localX = vec[0];
            localY = vec[1];
            localZ = vec[2];
        }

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
    }
}
