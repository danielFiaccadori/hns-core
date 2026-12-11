package net.dndats.hackersandslashers.impl.combat.mechanics.combo.actions;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.ast.ScriptExecutionContext;
import net.dndats.hnscript.scripting.events.ActionAudience;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Shared context, vector, audience, and terrain helper utilities for annotated combat actions.
 */
public final class CombatActionSupport {

    private CombatActionSupport() {
    }

    @Nullable
    public static Entity resolveActorSubject(CombatContext context) {
        if (context.subject() != null) {
            return context.subject();
        }
        return context.player() != null ? context.player() : context.target();
    }

    @Nullable
    public static Entity resolveTargetSubject(CombatContext context) {
        return context.subject() != null ? context.subject() : context.target();
    }

    @Nullable
    public static Player resolvePlayerActor(CombatContext context) {
        return context.activePlayer();
    }

    @Nullable
    public static Entity resolveAnchorEntity(CombatContext context, ActionParams params) {
        if (params != null && params.has("_anchorEntityId") && context.level() != null) {
            Entity resolved = context.level().getEntity(params.getInt("_anchorEntityId", -1));
            if (resolved != null) {
                return resolved;
            }
        }
        return resolveActorSubject(context);
    }

    @Nullable
    public static ServerPlayer resolveSelfRecipient(CombatContext context, Entity anchor) {
        if (context.player() instanceof ServerPlayer sp) {
            return sp;
        }
        return anchor instanceof ServerPlayer sp ? sp : null;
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
        if (params == null || !params.has("audience")) {
            return ActionAudience.ALL;
        }
        return ActionAudience.fromString(params.getString("audience", ActionAudience.ALL.id()));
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

    /**
     * Raycasts vertically downward up to 4 blocks to find the highest solid block surface.
     */
    public static double findGroundY(Level level, double x, double y, double z) {
        if (level == null) {
            return y;
        }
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

    /**
     * Computes a world-space impulse vector supporting cursor tracking, directional WASD movement
     * projection (defaulting forward when stationary), or static entity-yaw-relative {@code xyz} offsets.
     *
     * @param yawDegrees          Entity yaw rotation in degrees.
     * @param moveForward         Normalized forward/backward input in {@code [-1, 1]}.
     * @param moveStrafe          Normalized left/right strafe input in {@code [-1, 1]}.
     * @param ix                  Configured lateral impulse magnitude.
     * @param iy                  Configured vertical impulse magnitude.
     * @param iz                  Configured forward impulse magnitude.
     * @param followMovementInput Whether to project the impulse along the player's WASD direction.
     * @param followCursor        Whether to project along the entity's look vector.
     * @param lookAngle           Normalized look vector of the actor.
     * @param use3dLook           Whether cursor tracking may include pitch (airborne/in water).
     * @return Computed world-space impulse vector.
     */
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
}
