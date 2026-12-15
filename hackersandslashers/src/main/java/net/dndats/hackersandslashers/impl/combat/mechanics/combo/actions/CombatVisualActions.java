package net.dndats.hackersandslashers.impl.combat.mechanics.combo.actions;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayAnimationAtPlayer;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayCameraShake;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketTriggerClientScriptAction;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.ClientScriptActionBridge;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.CombatContext;
import net.dndats.hackersandslashers.impl.combat.mechanics.vfx.DummyVfxEntity;
import net.dndats.hackersandslashers.scripting.loaders.AnimatableChannelLoader;
import net.dndats.hackersandslashers.scripting.script_classes.VfxRenderParameters;
import net.dndats.hackersandslashers.utils.helper.CombatSoundHelper;
import net.dndats.hackersandslashers.utils.helper.PlayerHelper;
import net.dndats.hackersandslashers.utils.helper.VfxDefinitionHelper;
import net.dndats.hnscript.api.annotations.HnsAction;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.events.ActionAudience;
import net.dndats.hnscript.scripting.execution.HnsSoundManager;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Declarative {@link HnsAction} definitions for audiovisual feedback: sound playback,
 * particles, Bedrock 3D world/player VFX entities, weapon envelopments, crosshairs,
 * camera shake, and animation playback.
 */
public final class CombatVisualActions {

    private CombatVisualActions() {
    }

    @HnsAction(value = "applyEnvelopment", visualSafe = true)
    public static void applyEnvelopment(CombatContext context, ActionParams params) {
        Player player = CombatActionSupport.resolvePlayerActor(context);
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
    }

    @HnsAction(value = "playSound", supportsAudience = true, visualSafe = true)
    public static void playSound(
            CombatContext context,
            ActionParams params,
            @HnsParam("sound") @Nullable String soundStr,
            @HnsParam(value = "pitch", defaultDouble = 1.0) float pitch,
            @HnsParam(value = "volume", defaultDouble = 1.0) float volume
    ) {
        CombatSoundHelper.playSoundActionWithEffectSupport(context, params, soundStr, pitch, volume);
    }

    @HnsAction(value = "spawnParticle", supportsAudience = true, visualSafe = true)
    public static void spawnParticle(
            CombatContext context,
            ActionParams params,
            @HnsParam("particle") ResourceLocation particleLoc,
            @HnsParam(value = "count", defaultInt = 5) int count,
            @HnsParam(value = "speed", defaultDouble = 0.1) double speed
    ) {
        if (context.level() == null || particleLoc == null) {
            return;
        }
        if (!(BuiltInRegistries.PARTICLE_TYPE.get(particleLoc) instanceof ParticleOptions options)) {
            return;
        }
        Entity targetSubject = CombatActionSupport.resolveTargetSubject(context);
        Entity anchor = targetSubject != null ? targetSubject : context.player();
        Vec3 explicitPos = params.getVec3("position");
        if (anchor == null && explicitPos == null) {
            return;
        }
        double x = explicitPos != null ? explicitPos.x : anchor.getX();
        double y = explicitPos != null ? explicitPos.y : anchor.getY() + anchor.getBbHeight() / 2.0;
        double z = explicitPos != null ? explicitPos.z : anchor.getZ();
        emitParticle(context.level(), context, anchor, CombatActionSupport.resolveAudience(params),
                options, x, y, z, count, 0.2, 0.2, 0.2, speed, false);
    }

    @HnsAction(value = "spawnParticleShape", supportsAudience = true, visualSafe = true)
    public static void spawnParticleShape(
            CombatContext context,
            ActionParams params,
            @HnsParam("particle") ResourceLocation particleLoc,
            @HnsParam(value = "shape", defaultString = "line") String shapeRaw,
            @HnsParam(value = "length", defaultDouble = 8.0) double length,
            @HnsParam(value = "radius", defaultDouble = 3.0) double radius,
            @HnsParam(value = "speed", defaultDouble = 0.0) double speed,
            @HnsParam(value = "arcAngle", defaultDouble = 120.0) double arcAngle,
            @HnsParam(value = "snapToGround", defaultBoolean = true) boolean snapToGround
    ) {
        if (context.level() == null || particleLoc == null) {
            return;
        }
        if (!(BuiltInRegistries.PARTICLE_TYPE.get(particleLoc) instanceof ParticleOptions options)) {
            return;
        }
        Entity anchor = CombatActionSupport.resolveActorSubject(context);
        if (anchor == null) {
            return;
        }
        String shape = shapeRaw != null ? shapeRaw.toLowerCase() : "line";
        int count = params.has("density") ? params.getInt("density", 16) : params.getInt("count", 16);

        double[] offset = CombatActionSupport.readVectorTuple(params, "offset", 0.0, 0.1, 0.0);
        double oy = offset[1];
        float yaw = params.getFloat("yaw", anchor.getYRot());
        float yawRad = (float) Math.toRadians(-yaw);

        Vec3 localOffset = new Vec3(offset[0], oy, offset[2]).yRot(yawRad);
        double originX = anchor.getX() + localOffset.x;
        double originY = anchor.getY() + localOffset.y;
        double originZ = anchor.getZ() + localOffset.z;
        if (snapToGround) {
            originY = CombatActionSupport.findGroundY(context.level(), originX, originY, originZ) + oy;
        }

        List<Vec3> points = buildShapePoints(
                context.level(), shape, count, length, radius, arcAngle, yawRad, originX, originY, originZ, oy, snapToGround
        );
        ActionAudience audience = CombatActionSupport.resolveAudience(params);
        for (Vec3 p : points) {
            emitParticle(context.level(), context, anchor, audience, options, p.x, p.y, p.z, 1, 0, 0, 0, speed, false);
        }
    }

    @HnsAction(value = "spawnSingleParticle", supportsAudience = true, visualSafe = true)
    public static void spawnSingleParticle(
            CombatContext context,
            ActionParams params,
            @HnsParam("particle") ResourceLocation particleLoc,
            @HnsParam(value = "speed", defaultDouble = 0.0) double speed,
            @HnsParam(value = "count", defaultInt = 1) int count,
            @HnsParam(value = "snapToGround", defaultBoolean = false) boolean snapToGround
    ) {
        if (context.level() == null || particleLoc == null) {
            return;
        }
        if (!(BuiltInRegistries.PARTICLE_TYPE.get(particleLoc) instanceof ParticleOptions options)) {
            return;
        }
        Entity anchor = CombatActionSupport.resolveActorSubject(context);
        Vec3 explicitPos = params.getVec3("position");
        if (anchor == null && explicitPos == null) {
            return;
        }

        double[] offset = CombatActionSupport.readVectorTuple(params, "offset", 0.0, explicitPos != null ? 0.0 : 0.5, 0.0);
        double[] velocity = CombatActionSupport.readVectorTuple(params, "velocity", 0.0, 0.0, 0.0);
        float yaw = params.getFloat("yaw", anchor != null ? anchor.getYRot() : 0.0f);
        float yawRad = (float) Math.toRadians(-yaw);

        Vec3 localOffset = new Vec3(offset[0], offset[1], offset[2]).yRot(yawRad);
        Vec3 localVel = new Vec3(velocity[0], velocity[1], velocity[2]).yRot(yawRad);

        double px = (explicitPos != null ? explicitPos.x : anchor.getX()) + localOffset.x;
        double py = (explicitPos != null ? explicitPos.y : anchor.getY()) + localOffset.y;
        double pz = (explicitPos != null ? explicitPos.z : anchor.getZ()) + localOffset.z;
        if (snapToGround) {
            py = CombatActionSupport.findGroundY(context.level(), px, py, pz) + offset[1];
        }
        emitParticle(context.level(), context, anchor, CombatActionSupport.resolveAudience(params),
                options, px, py, pz, count, localVel.x, localVel.y, localVel.z, speed, true);
    }

    @HnsAction(value = "spawnVfxEntity", supportsAudience = true, visualSafe = true)
    public static void spawnVfxEntity(CombatContext context, ActionParams params) {
        Entity anchor = CombatActionSupport.resolveAnchorEntity(context, params);
        if (anchor == null || anchor.level() == null) {
            return;
        }
        ActionAudience audience = CombatActionSupport.resolveAudience(params);
        JsonObject rawParams = VfxDefinitionHelper.resolveWorldVfxParams(params.toJsonObject());
        if (audience == ActionAudience.SELF) {
            if (anchor.level().isClientSide()) {
                ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
                if (bridge != null) {
                    bridge.spawnClientVfxEntity(anchor, rawParams);
                }
            } else {
                ServerPlayer self = CombatActionSupport.resolveSelfRecipient(context, anchor);
                if (self != null) {
                    JsonObject clientParams = CombatActionSupport.buildClientForwardParams(anchor, rawParams);
                    PacketDistributor.sendToPlayer(self, new S2C_PacketTriggerClientScriptAction("spawnVfxEntity", clientParams.toString()));
                }
            }
            return;
        }
        if (anchor.level().isClientSide()) {
            return;
        }
        DummyVfxEntity vfx = createVfxEntity(anchor, rawParams);
        if (vfx != null) {
            anchor.level().addFreshEntity(vfx);
        }
    }

    @HnsAction(value = "playAnimation", supportsAudience = true)
    public static void playAnimation(
            CombatContext context,
            ActionParams params,
            @HnsParam("animation") String anim,
            @HnsParam("firstPersonAnimation") String animFp,
            @HnsParam(value = "speed", defaultDouble = 1.0) float speed,
            @HnsParam(value = "mirror", defaultBoolean = false) boolean mirror,
            @HnsParam(value = "layer", defaultString = "") String layer
    ) {
        Player player = CombatActionSupport.resolvePlayerActor(context);
        if (player == null || anim == null || anim.isBlank()) {
            return;
        }
        ActionAudience audience = CombatActionSupport.resolveAudience(params);
        if (player instanceof ServerPlayer sp) {
            S2C_PacketPlayAnimationAtPlayer packet = new S2C_PacketPlayAnimationAtPlayer(anim, sp.getId(), speed, mirror, layer);
            if (audience == ActionAudience.SELF) {
                PacketDistributor.sendToPlayer(sp, packet);
            } else {
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, packet);
            }
        } else if (player.level().isClientSide()) {
            ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
            if (bridge != null) {
                String serverAnim = audience == ActionAudience.SELF ? null : anim;
                bridge.playClientAnimation(player, anim, animFp, serverAnim, speed, mirror, layer);
            }
        }
    }

    @HnsAction(value = "attachPlayerVfx", supportsAudience = true, visualSafe = true)
    public static void attachPlayerVfx(CombatContext context, ActionParams params) {
        Entity anchor = CombatActionSupport.resolveAnchorEntity(context, params);
        if (anchor == null || anchor.level() == null) {
            return;
        }
        JsonObject rawParams = VfxDefinitionHelper.resolvePlayerVfxParams(params.toJsonObject());
        forwardClientVisualAction(context, params, anchor, "attachPlayerVfx", rawParams,
                bridge -> bridge.attachPlayerVfx(anchor, rawParams));
    }

    @HnsAction(value = "distortTerrain", supportsAudience = true, visualSafe = true)
    public static void distortTerrain(CombatContext context, ActionParams params) {
        Entity anchor = CombatActionSupport.resolveAnchorEntity(context, params);
        if (anchor == null || anchor.level() == null) {
            return;
        }
        JsonObject rawParams = params.toJsonObject();
        forwardClientVisualAction(context, params, anchor, "distortTerrain", rawParams,
                bridge -> bridge.triggerTerrainDistortion(anchor, rawParams));
    }

    @HnsAction(value = "applyAfterimage", supportsAudience = true, visualSafe = true)
    public static void applyAfterimage(CombatContext context, ActionParams params) {
        Entity anchor = CombatActionSupport.resolveAnchorEntity(context, params);
        if (!(anchor instanceof Player player) || anchor.level() == null) {
            return;
        }
        JsonObject rawParams = params.toJsonObject();
        forwardClientVisualAction(context, params, player, "applyAfterimage", rawParams,
                bridge -> bridge.triggerAfterimage(player, rawParams));
    }

    private static void forwardClientVisualAction(
            CombatContext context,
            ActionParams params,
            Entity anchor,
            String actionName,
            JsonObject rawParams,
            Consumer<ClientScriptActionBridge> clientExecutor
    ) {
        if (anchor.level().isClientSide()) {
            ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
            if (bridge != null) {
                clientExecutor.accept(bridge);
            }
            return;
        }
        ActionAudience audience = CombatActionSupport.resolveAudience(params);
        JsonObject clientParams = CombatActionSupport.buildClientForwardParams(anchor, rawParams);
        S2C_PacketTriggerClientScriptAction packet = new S2C_PacketTriggerClientScriptAction(
                actionName, clientParams.toString()
        );
        if (audience == ActionAudience.SELF) {
            ServerPlayer self = CombatActionSupport.resolveSelfRecipient(context, anchor);
            if (self != null) {
                PacketDistributor.sendToPlayer(self, packet);
            }
        } else {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(anchor, packet);
        }
    }

    @HnsAction(value = "replaceCrosshair", visualSafe = true)
    public static void replaceCrosshair(
            CombatContext context,
            ActionParams params,
            @HnsParam("texture") String texture,
            @HnsParam("track") String track
    ) {
        Player player = CombatActionSupport.resolvePlayerActor(context);
        if (player == null || texture == null) {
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
    }

    @HnsAction(value = "cameraShake", supportsAudience = true, visualSafe = true)
    public static void cameraShake(
            CombatContext context,
            ActionParams params,
            @HnsParam(value = "duration", defaultInt = 10) int rawDuration,
            @HnsParam(value = "intensity", defaultDouble = 1.0) float intensity
    ) {
        Entity anchor = CombatActionSupport.resolveActorSubject(context);
        if (anchor == null || anchor.level() == null) {
            return;
        }
        int duration = Math.max(1, rawDuration);
        ActionAudience audience = params.has("audience") ? CombatActionSupport.resolveAudience(params) : ActionAudience.SELF;

        if (anchor.level().isClientSide()) {
            ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
            if (bridge != null) {
                bridge.playCameraShake(duration, intensity);
            }
            return;
        }

        S2C_PacketPlayCameraShake packet = new S2C_PacketPlayCameraShake(duration, intensity);
        if (audience == ActionAudience.SELF) {
            ServerPlayer self = CombatActionSupport.resolveSelfRecipient(context, anchor);
            if (self != null) {
                PacketDistributor.sendToPlayer(self, packet);
            }
        } else {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(anchor, packet);
        }
    }

    @HnsAction(value = "hitstop", supportsAudience = true, visualSafe = true)
    public static void hitstop(
            CombatContext context,
            ActionParams params,
            @HnsParam(value = "ticks", defaultInt = 4) int rawTicks
    ) {
        Entity anchor = CombatActionSupport.resolveActorSubject(context);
        if (anchor == null || anchor.level() == null) {
            return;
        }
        int ticks = Math.max(1, rawTicks);
        Entity targetEntity = context.target();
        int explicitTargetId = params.getInt("targetId", -1);

        if (anchor.level().isClientSide()) {
            ClientScriptActionBridge bridge = ClientScriptActionBridge.Holder.get();
            if (bridge != null) {
                Entity resolvedTarget = targetEntity;
                if (resolvedTarget == null && explicitTargetId >= 0) {
                    resolvedTarget = anchor.level().getEntity(explicitTargetId);
                }
                bridge.triggerHitStop(resolvedTarget, ticks);
            }
            return;
        }

        ActionAudience audience = params.has("audience") ? CombatActionSupport.resolveAudience(params) : ActionAudience.SELF;
        if (audience == ActionAudience.SELF) {
            ServerPlayer self = CombatActionSupport.resolveSelfRecipient(context, anchor);
            if (self != null) {
                sendHitStop(self, targetEntity, ticks);
            }
        } else if (anchor instanceof ServerPlayer sp) {
            sendHitStop(sp, targetEntity, ticks);
        }
    }

    /**
     * Dispatches the dedicated client-side hitstop visual effect to an attacking player.
     */
    public static void sendHitStop(@Nullable ServerPlayer player, @Nullable Entity target, int ticks) {
        if (player == null || player.connection == null || ticks <= 0) {
            return;
        }
        JsonObject payload = new JsonObject();
        payload.addProperty("ticks", Math.max(1, ticks));
        if (target != null) {
            payload.addProperty("targetId", target.getId());
        }
        PacketDistributor.sendToPlayer(player, new S2C_PacketTriggerClientScriptAction("hitstop", payload.toString()));
    }

    /**
     * Constructs a {@link DummyVfxEntity} anchored at the given entity using standard VFX parameters.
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

        Vec3 explicitPos = CombatActionSupport.parseVector3Param(params, "position");
        Vec3 localOffset = new Vec3(ox, oy, oz).yRot(yawRad);
        double spawnX = (explicitPos != null ? explicitPos.x : anchor.getX()) + localOffset.x;
        double spawnY = (explicitPos != null ? explicitPos.y : anchor.getY()) + localOffset.y;
        double spawnZ = (explicitPos != null ? explicitPos.z : anchor.getZ()) + localOffset.z;

        boolean snapToGround = params.has("snapToGround")
                ? params.get("snapToGround").getAsBoolean()
                : (explicitPos == null && "ground".equalsIgnoreCase(orientation));
        if (snapToGround) {
            spawnY = CombatActionSupport.findGroundY(anchor.level(), spawnX, spawnY, spawnZ);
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

    private static List<Vec3> buildShapePoints(
            Level level,
            String shape,
            int count,
            double length,
            double radius,
            double arcAngle,
            float yawRad,
            double originX,
            double originY,
            double originZ,
            double oy,
            boolean snapToGround
    ) {
        List<Vec3> points = new ArrayList<>();
        switch (shape) {
            case "line" -> {
                Vec3 dir = new Vec3(Math.sin(yawRad), 0, Math.cos(yawRad)).normalize();
                for (int i = 0; i <= count; i++) {
                    double dist = ((double) i / Math.max(1, count)) * length;
                    double px = originX + dir.x * dist;
                    double pz = originZ + dir.z * dist;
                    double py = snapToGround ? CombatActionSupport.findGroundY(level, px, originY, pz) + oy : originY;
                    points.add(new Vec3(px, py, pz));
                }
            }
            case "circle", "ring" -> {
                for (int i = 0; i < count; i++) {
                    double angle = (2.0 * Math.PI * i) / count;
                    double px = originX + radius * Math.cos(angle);
                    double pz = originZ + radius * Math.sin(angle);
                    double py = snapToGround ? CombatActionSupport.findGroundY(level, px, originY, pz) + oy : originY;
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
                    double py = snapToGround ? CombatActionSupport.findGroundY(level, px, originY, pz) + oy : originY;
                    points.add(new Vec3(px, py, pz));
                }
            }
            case "burst" -> {
                for (int i = 0; i < count; i++) {
                    double angle = (2.0 * Math.PI * i) / count;
                    double spread = (i % 2 == 0 ? 0.8 : 1.2) * radius;
                    double px = originX + spread * Math.cos(angle);
                    double pz = originZ + spread * Math.sin(angle);
                    double py = snapToGround ? CombatActionSupport.findGroundY(level, px, originY, pz) + oy : originY;
                    points.add(new Vec3(px, py, pz));
                }
            }
            default -> points.add(new Vec3(originX, originY, originZ));
        }
        return points;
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
                ServerPlayer self = CombatActionSupport.resolveSelfRecipient(context, anchor);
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
}
