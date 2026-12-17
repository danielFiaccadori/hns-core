package net.dndats.hnscript.scripting.execution;

import net.dndats.hnscript.api.HnsActionContext;
import net.dndats.hnscript.api.annotations.HnsAction;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.dndats.hnscript.scripting.ast.ActionParams;
import net.dndats.hnscript.scripting.events.ActionAudience;
import net.dndats.hnscript.utils.helper.HnsActionHelper;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class HnsCoreActions {

    private HnsCoreActions() {
    }

    @HnsAction("igniteTarget")
    public static void igniteTarget(
            HnsActionContext context,
            @HnsParam(value = "duration", defaultInt = 3) int duration
    ) {
        Entity target = HnsActionHelper.resolveTargetSubject(context);
        if (target != null) {
            target.igniteForSeconds(duration);
        }
    }

    @HnsAction("heal")
    public static void heal(
            HnsActionContext context,
            @HnsParam(value = "amount", defaultDouble = 2.0) float amount
    ) {
        if (HnsActionHelper.resolveActorSubject(context) instanceof LivingEntity living) {
            living.heal(amount);
        }
    }

    @HnsAction("applyEffect")
    public static void applyEffect(
            HnsActionContext context,
            ActionParams params,
            @HnsParam("effect") @Nullable ResourceLocation effectLoc,
            @HnsParam(value = "target", defaultString = "TARGET") String target,
            @HnsParam(value = "duration", defaultInt = 60) int duration,
            @HnsParam(value = "amplifier", defaultInt = 0) int amplifier,
            @HnsParam(value = "ambient", defaultBoolean = false) boolean ambient,
            @HnsParam(value = "visible", defaultBoolean = true) boolean visible,
            @HnsParam(value = "showIcon", defaultBoolean = true) boolean showIcon
    ) {
        if (context == null || effectLoc == null) {
            return;
        }
        Holder<MobEffect> effectHolder = BuiltInRegistries.MOB_EFFECT.getHolder(effectLoc).orElse(null);
        if (effectHolder == null) {
            return;
        }
        boolean effectiveShowIcon = params.has("showIcon") ? showIcon : visible;

        if (context.hasExplicitSubject() && !params.has("target")) {
            if (context.subject() instanceof LivingEntity living) {
                living.addEffect(new MobEffectInstance(effectHolder, duration, amplifier, ambient, visible, effectiveShowIcon));
            }
            return;
        }
        String targetType = target != null ? target.toUpperCase(Locale.ROOT) : "TARGET";
        if ((targetType.equals("TARGET") || targetType.equals("BOTH")) && context.target() instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(effectHolder, duration, amplifier, ambient, visible, effectiveShowIcon));
        }
        if ((targetType.equals("PLAYER") || targetType.equals("BOTH")) && context.player() != null) {
            context.player().addEffect(new MobEffectInstance(effectHolder, duration, amplifier, ambient, visible, effectiveShowIcon));
        }
    }

    @HnsAction(value = "spawnParticle", supportsAudience = true, visualSafe = true)
    public static void spawnParticle(
            HnsActionContext context,
            ActionParams params,
            @HnsParam("particle") @Nullable ResourceLocation particleLoc,
            @HnsParam(value = "count", defaultInt = 5) int count,
            @HnsParam(value = "speed", defaultDouble = 0.1) double speed
    ) {
        if (context == null || context.level() == null || particleLoc == null) {
            return;
        }
        if (!(BuiltInRegistries.PARTICLE_TYPE.get(particleLoc) instanceof ParticleOptions options)) {
            return;
        }
        Entity targetSubject = HnsActionHelper.resolveTargetSubject(context);
        Entity anchor = targetSubject != null ? targetSubject : context.player();
        Vec3 explicitPos = params.getVec3("position");
        if (anchor == null && explicitPos == null) {
            return;
        }
        double x = explicitPos != null ? explicitPos.x : anchor.getX();
        double y = explicitPos != null ? explicitPos.y : anchor.getY() + anchor.getBbHeight() / 2.0;
        double z = explicitPos != null ? explicitPos.z : anchor.getZ();
        emitParticle(context.level(), context, anchor, HnsActionHelper.resolveAudience(params),
                options, x, y, z, count, 0.2, 0.2, 0.2, speed, false);
    }

    @HnsAction(value = "spawnParticleShape", supportsAudience = true, visualSafe = true)
    public static void spawnParticleShape(
            HnsActionContext context,
            ActionParams params,
            @HnsParam("particle") @Nullable ResourceLocation particleLoc,
            @HnsParam(value = "shape", defaultString = "line") String shapeRaw,
            @HnsParam(value = "length", defaultDouble = 8.0) double length,
            @HnsParam(value = "radius", defaultDouble = 3.0) double radius,
            @HnsParam(value = "speed", defaultDouble = 0.0) double speed,
            @HnsParam(value = "arcAngle", defaultDouble = 120.0) double arcAngle,
            @HnsParam(value = "snapToGround", defaultBoolean = true) boolean snapToGround
    ) {
        if (context == null || context.level() == null || particleLoc == null) {
            return;
        }
        if (!(BuiltInRegistries.PARTICLE_TYPE.get(particleLoc) instanceof ParticleOptions options)) {
            return;
        }
        Entity anchor = HnsActionHelper.resolveActorSubject(context);
        if (anchor == null) {
            return;
        }
        String shape = shapeRaw != null ? shapeRaw.toLowerCase(Locale.ROOT) : "line";
        int count = params.has("density") ? params.getInt("density", 16) : params.getInt("count", 16);

        double[] offset = HnsActionHelper.readVectorTuple(params, "offset", 0.0, 0.1, 0.0);
        double oy = offset[1];
        float yaw = params.getFloat("yaw", anchor.getYRot());
        float yawRad = (float) Math.toRadians(-yaw);

        Vec3 localOffset = new Vec3(offset[0], oy, offset[2]).yRot(yawRad);
        double originX = anchor.getX() + localOffset.x;
        double originY = anchor.getY() + localOffset.y;
        double originZ = anchor.getZ() + localOffset.z;
        if (snapToGround) {
            originY = HnsActionHelper.findGroundY(context.level(), originX, originY, originZ) + oy;
        }

        List<Vec3> points = buildShapePoints(
                context.level(), shape, count, length, radius, arcAngle, yawRad, originX, originY, originZ, oy, snapToGround
        );
        ActionAudience audience = HnsActionHelper.resolveAudience(params);
        for (Vec3 p : points) {
            emitParticle(context.level(), context, anchor, audience, options, p.x, p.y, p.z, 1, 0, 0, 0, speed, false);
        }
    }

    @HnsAction(value = "spawnSingleParticle", supportsAudience = true, visualSafe = true)
    public static void spawnSingleParticle(
            HnsActionContext context,
            ActionParams params,
            @HnsParam("particle") @Nullable ResourceLocation particleLoc,
            @HnsParam(value = "speed", defaultDouble = 0.0) double speed,
            @HnsParam(value = "count", defaultInt = 1) int count,
            @HnsParam(value = "snapToGround", defaultBoolean = false) boolean snapToGround
    ) {
        if (context == null || context.level() == null || particleLoc == null) {
            return;
        }
        if (!(BuiltInRegistries.PARTICLE_TYPE.get(particleLoc) instanceof ParticleOptions options)) {
            return;
        }
        Entity anchor = HnsActionHelper.resolveActorSubject(context);
        Vec3 explicitPos = params.getVec3("position");
        if (anchor == null && explicitPos == null) {
            return;
        }

        double[] offset = HnsActionHelper.readVectorTuple(params, "offset", 0.0, explicitPos != null ? 0.0 : 0.5, 0.0);
        double[] velocity = HnsActionHelper.readVectorTuple(params, "velocity", 0.0, 0.0, 0.0);
        float yaw = params.getFloat("yaw", anchor != null ? anchor.getYRot() : 0.0f);
        float yawRad = (float) Math.toRadians(-yaw);

        Vec3 localOffset = new Vec3(offset[0], offset[1], offset[2]).yRot(yawRad);
        Vec3 localVel = new Vec3(velocity[0], velocity[1], velocity[2]).yRot(yawRad);

        double px = (explicitPos != null ? explicitPos.x : anchor.getX()) + localOffset.x;
        double py = (explicitPos != null ? explicitPos.y : anchor.getY()) + localOffset.y;
        double pz = (explicitPos != null ? explicitPos.z : anchor.getZ()) + localOffset.z;
        if (snapToGround) {
            py = HnsActionHelper.findGroundY(context.level(), px, py, pz) + offset[1];
        }
        emitParticle(context.level(), context, anchor, HnsActionHelper.resolveAudience(params),
                options, px, py, pz, count, localVel.x, localVel.y, localVel.z, speed, true);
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
                    double py = snapToGround ? HnsActionHelper.findGroundY(level, px, originY, pz) + oy : originY;
                    points.add(new Vec3(px, py, pz));
                }
            }
            case "circle", "ring" -> {
                for (int i = 0; i < count; i++) {
                    double angle = (2.0 * Math.PI * i) / count;
                    double px = originX + radius * Math.cos(angle);
                    double pz = originZ + radius * Math.sin(angle);
                    double py = snapToGround ? HnsActionHelper.findGroundY(level, px, originY, pz) + oy : originY;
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
                    double py = snapToGround ? HnsActionHelper.findGroundY(level, px, originY, pz) + oy : originY;
                    points.add(new Vec3(px, py, pz));
                }
            }
            case "burst" -> {
                for (int i = 0; i < count; i++) {
                    double angle = (2.0 * Math.PI * i) / count;
                    double spread = (i % 2 == 0 ? 0.8 : 1.2) * radius;
                    double px = originX + spread * Math.cos(angle);
                    double pz = originZ + spread * Math.sin(angle);
                    double py = snapToGround ? HnsActionHelper.findGroundY(level, px, originY, pz) + oy : originY;
                    points.add(new Vec3(px, py, pz));
                }
            }
            default -> points.add(new Vec3(originX, originY, originZ));
        }
        return points;
    }

    private static void emitParticle(
            Level level,
            HnsActionContext context,
            @Nullable Entity anchor,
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
                ServerPlayer self = HnsActionHelper.resolveSelfRecipient(context, anchor);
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
