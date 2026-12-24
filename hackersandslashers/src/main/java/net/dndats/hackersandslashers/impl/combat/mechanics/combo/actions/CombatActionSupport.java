package net.dndats.hackersandslashers.impl.combat.mechanics.combo.actions;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.events.ActionAudience;
import net.dndats.hnscript.utils.helper.HnsActionHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public final class CombatActionSupport {

    private CombatActionSupport() {
    }

    @Nullable
    public static Entity resolveActorSubject(CombatContext context) {
        return HnsActionHelper.resolveActorSubject(context);
    }

    @Nullable
    public static Entity resolveTargetSubject(CombatContext context) {
        return HnsActionHelper.resolveTargetSubject(context);
    }

    @Nullable
    public static Player resolvePlayerActor(CombatContext context) {
        return HnsActionHelper.resolvePlayerActor(context);
    }

    @Nullable
    public static Entity resolveAnchorEntity(CombatContext context, ActionParams params) {
        return HnsActionHelper.resolveAnchorEntity(context, params);
    }

    @Nullable
    public static ServerPlayer resolveSelfRecipient(CombatContext context, Entity anchor) {
        return HnsActionHelper.resolveSelfRecipient(context, anchor);
    }

    @Nullable
    public static Entity resolveKnockbackSource(CombatContext context, Entity target) {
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

    public static ActionAudience resolveAudience(ActionParams params) {
        return HnsActionHelper.resolveAudience(params);
    }

    public static JsonObject buildClientForwardParams(Entity anchor, JsonObject params) {
        JsonObject copy = params.deepCopy();
        copy.addProperty("audience", ActionAudience.SELF.id());
        if (anchor != null) {
            copy.addProperty("_anchorEntityId", anchor.getId());
        }
        return copy;
    }

    public static double[] readVectorTuple(
            ActionParams params,
            String key,
            double defX,
            double defY,
            double defZ
    ) {
        return HnsActionHelper.readVectorTuple(params, key, defX, defY, defZ);
    }

    @Nullable
    public static Vec3 parseVector3Param(JsonObject params, String key) {
        if (params == null || !params.has(key) || !params.get(key).isJsonArray()) {
            return null;
        }
        JsonArray arr = params.getAsJsonArray(key);
        if (arr.size() < 3) {
            return null;
        }
        return new Vec3(arr.get(0).getAsDouble(), arr.get(1).getAsDouble(), arr.get(2).getAsDouble());
    }

    public static double findGroundY(Level level, double x, double y, double z) {
        return HnsActionHelper.findGroundY(level, x, y, z);
    }

    public static Vec3 computeDirectionalImpulse(
            float yawDegrees,
            float moveForward,
            float moveStrafe,
            double ix,
            double iy,
            double iz,
            boolean followMovementInput,
            boolean followCursor,
            @Nullable Vec3 lookAngle,
            boolean use3dLook
    ) {
        if (followCursor && lookAngle != null) {
            double scale = Math.max(Math.max(Math.abs(ix), Math.abs(iy)), Math.abs(iz));
            if (use3dLook) {
                return lookAngle.scale(scale);
            }
            Vec3 horizontalLook = new Vec3(lookAngle.x, 0.0, lookAngle.z);
            return horizontalLook.lengthSqr() > 1.0E-6 ? horizontalLook.normalize().scale(scale) : Vec3.ZERO;
        }

        float yawRad = -yawDegrees * ((float) Math.PI / 180F);
        if (followMovementInput) {
            double forwardDir = Math.abs(moveForward) < 0.01 && Math.abs(moveStrafe) < 0.01 ? 1.0 : moveForward;
            double strafeDir = moveStrafe;
            double lenSq = forwardDir * forwardDir + strafeDir * strafeDir;
            double invLen = lenSq > 1.0E-6 ? 1.0 / Math.sqrt(lenSq) : 1.0;

            double forwardScale = Math.abs(iz) > 1.0E-4 ? Math.abs(iz) : Math.abs(ix);
            double sideScale = Math.abs(ix) > 1.0E-4 ? Math.abs(ix) : Math.abs(iz);
            double localX = (strafeDir * invLen) * sideScale;
            double localZ = (forwardDir * invLen) * forwardScale;
            return new Vec3(localX, iy, localZ).yRot(yawRad);
        }

        return new Vec3(ix, iy, iz).yRot(yawRad);
    }

    @Nullable
    public static ResourceLocation resolveAnimationLayerId(@Nullable String layer) {
        if (layer == null || layer.isBlank()) {
            return null;
        }
        return switch (layer.trim().toUpperCase(Locale.ROOT)) {
            case "ACTION", "ACTION_LAYER" -> ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "action_layer");
            case "ATTACK", "ATTACK_LAYER" -> ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "attack_layer");
            case "DEFENSE", "DEFENSE_LAYER" -> ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "defense_layer");
            case "DODGE", "DODGE_LAYER" -> ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "dodge_layer");
            case "POSE", "POSE_ACTION", "POSE_ACTION_LAYER" -> ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "pose_action_layer");
            default -> null;
        };
    }
}
