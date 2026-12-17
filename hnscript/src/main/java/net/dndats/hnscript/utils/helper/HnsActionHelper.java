package net.dndats.hnscript.utils.helper;

import com.google.gson.JsonArray;
import net.dndats.hnscript.api.HnsActionContext;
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
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class HnsActionHelper {

    private HnsActionHelper() {
    }

    @Nullable
    public static Entity resolveActorSubject(HnsActionContext context) {
        return context != null ? context.activeEntity() : null;
    }

    @Nullable
    public static Entity resolveTargetSubject(HnsActionContext context) {
        if (context == null) {
            return null;
        }
        return context.subject() != null ? context.subject() : context.target();
    }

    @Nullable
    public static Player resolvePlayerActor(HnsActionContext context) {
        return context != null ? context.activePlayer() : null;
    }

    @Nullable
    public static Entity resolveAnchorEntity(HnsActionContext context, @Nullable ActionParams params) {
        if (context == null) {
            return null;
        }
        if (params != null && params.has("_anchorEntityId") && context.level() != null) {
            Entity resolved = context.level().getEntity(params.getInt("_anchorEntityId", -1));
            if (resolved != null) {
                return resolved;
            }
        }
        return resolveActorSubject(context);
    }

    @Nullable
    public static ServerPlayer resolveSelfRecipient(HnsActionContext context, @Nullable Entity anchor) {
        if (context != null && context.player() instanceof ServerPlayer sp) {
            return sp;
        }
        return anchor instanceof ServerPlayer sp ? sp : null;
    }

    public static ActionAudience resolveAudience(@Nullable ActionParams params) {
        if (params == null || !params.has("audience")) {
            return ActionAudience.ALL;
        }
        return ActionAudience.fromString(params.getString("audience", ActionAudience.ALL.id()));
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

    public static double findGroundY(@Nullable Level level, double x, double y, double z) {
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
}
