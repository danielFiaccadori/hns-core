package net.dndats.hackersandslashers.impl.combat.mechanics.ai.goals;

import net.dndats.hackersandslashers.impl.combat.mechanics.ai.AlertState;
import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceLocation;

import java.util.EnumSet;
import java.util.TreeMap;
import net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayMobAnimation;
import net.dndats.hackersandslashers.scripting.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache;
import net.dndats.hackersandslashers.utils.helper.StealthHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.network.PacketDistributor;

public class LookForTarget extends Goal {

    private final Mob mob;

    private int duration;
    private int ticksPassed;
    private int searchAngle;

    private boolean hasAnimation = false;
    private TreeMap<Integer, AnimationTimelineCache.RootMotionData> rootMotion;
    private float rootMotionStartYaw;
    private float rootMotionStartHeadYaw;
    private float rootMotionStartHeadPitch;

    public LookForTarget(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.LOOK, Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return EntityHelper.getIsSearching(mob)
                && DatapackHelper.canMobLookAround(mob);
    }

    @Override
    public void start() {
        this.ticksPassed = 0;
        this.hasAnimation = false;

        ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(mobId);

        if (override != null && override.stances.containsKey("onLookAround")) {
            String animId = override.stances.get("onLookAround");
            float animLen = AnimationTimelineCache.getAnimationLength(animId);
            if (animLen > 0) {
                this.duration = (int) (animLen * 20);
                this.hasAnimation = true;
                
                String animFileName = animId.replace("hackersandslashers:", "");
                this.rootMotion = AnimationTimelineCache.getRootMotion(animFileName);
                
                this.rootMotionStartYaw = mob.getYRot();
                this.rootMotionStartHeadYaw = mob.getYHeadRot();
                this.rootMotionStartHeadPitch = mob.getXRot();
                
                mob.getPersistentData().putBoolean("HnS_RootRotating", true);

                PacketDistributor.sendToPlayersTrackingEntity(
                        mob,
                        new S2C_PacketPlayMobAnimation(mob.getId(), ResourceLocation.parse(animId), 1.0f)
                );
            }
        }

        if (!hasAnimation) {
            this.duration = mob.getRandom().nextInt(100);
            
            if (StealthHelper.isAbsoluteStealthPlayerNearby(mob, 5.0)) {
                this.searchAngle = mob.getRandom().nextInt(20, 50); // Confused: narrow look angle, won't turn around
            } else {
                this.searchAngle = mob.getRandom().nextInt(0, 180);
            }
        }
    }

    @Override
    public boolean canContinueToUse() {
        return ticksPassed < duration
                && EntityHelper.getIsSearching(mob)
                && mob.getTarget() == null
                && !EntityHelper.hasSuspicionEntries(mob);
    }

    @Override
    public void tick() {
        ticksPassed++;

        if (hasAnimation) {
            if (this.rootMotion != null && !this.rootMotion.isEmpty()) {
                Integer prevTick = this.rootMotion.floorKey(this.ticksPassed);
                Integer nextTick = this.rootMotion.ceilingKey(this.ticksPassed);
                
                float interpolatedRootYaw = 0f;
                float interpolatedHeadYaw = 0f;
                float interpolatedHeadPitch = 0f;
                
                boolean hasRootYaw = false, hasHeadYaw = false, hasHeadPitch = false;

                if (prevTick != null && nextTick != null) {
                    var prevD = this.rootMotion.get(prevTick);
                    var nextD = this.rootMotion.get(nextTick);
                    
                    if (prevTick.equals(nextTick)) {
                        if (prevD.rootYaw != null) { interpolatedRootYaw = prevD.rootYaw; hasRootYaw = true; }
                        if (prevD.headYaw != null) { interpolatedHeadYaw = prevD.headYaw; hasHeadYaw = true; }
                        if (prevD.headPitch != null) { interpolatedHeadPitch = prevD.headPitch; hasHeadPitch = true; }
                    } else {
                        float fraction = (float)(this.ticksPassed - prevTick) / (nextTick - prevTick);
                        if (prevD.rootYaw != null && nextD.rootYaw != null) {
                            interpolatedRootYaw = prevD.rootYaw + (nextD.rootYaw - prevD.rootYaw) * fraction;
                            hasRootYaw = true;
                        }
                        if (prevD.headYaw != null && nextD.headYaw != null) {
                            interpolatedHeadYaw = prevD.headYaw + (nextD.headYaw - prevD.headYaw) * fraction;
                            hasHeadYaw = true;
                        }
                        if (prevD.headPitch != null && nextD.headPitch != null) {
                            interpolatedHeadPitch = prevD.headPitch + (nextD.headPitch - prevD.headPitch) * fraction;
                            hasHeadPitch = true;
                        }
                    }
                } else if (prevTick != null) {
                    var d = this.rootMotion.get(prevTick);
                    if (d.rootYaw != null) { interpolatedRootYaw = d.rootYaw; hasRootYaw = true; }
                    if (d.headYaw != null) { interpolatedHeadYaw = d.headYaw; hasHeadYaw = true; }
                    if (d.headPitch != null) { interpolatedHeadPitch = d.headPitch; hasHeadPitch = true; }
                } else if (nextTick != null) {
                    var d = this.rootMotion.get(nextTick);
                    if (d.rootYaw != null) { interpolatedRootYaw = d.rootYaw; hasRootYaw = true; }
                    if (d.headYaw != null) { interpolatedHeadYaw = d.headYaw; hasHeadYaw = true; }
                    if (d.headPitch != null) { interpolatedHeadPitch = d.headPitch; hasHeadPitch = true; }
                }

                if (hasRootYaw) {
                    float targetYaw = this.rootMotionStartYaw - interpolatedRootYaw;
                    this.mob.setYRot(targetYaw);
                    this.mob.setYBodyRot(targetYaw);
                }
                
                if (hasHeadYaw) {
                    float targetHeadYaw = this.rootMotionStartHeadYaw - interpolatedHeadYaw;
                    this.mob.setYHeadRot(targetHeadYaw);
                }
                
                if (hasHeadPitch) {
                    float targetHeadPitch = this.rootMotionStartHeadPitch + interpolatedHeadPitch;
                    this.mob.setXRot(targetHeadPitch);
                }
            }
        } else {
            int phase = (ticksPassed / 20) % 2;

            float lookOffset = phase == 0 ? searchAngle : -searchAngle;
            float targetYaw = mob.getYRot() + lookOffset;

            double radius = 5.0;
            double radians = Math.toRadians(targetYaw);

            Vec3 start = mob.position().add(0, mob.getEyeHeight(), 0);

            double targetX = start.x + radius * Math.cos(radians);
            double targetZ = start.z + radius * Math.sin(radians);
            Vec3 end = new Vec3(targetX, start.y, targetZ);

            ClipContext context = new ClipContext(
                    start,
                    end,
                    ClipContext.Block.VISUAL,
                    ClipContext.Fluid.NONE,
                    mob
            );

            BlockHitResult hitResult = mob.level().clip(context);

            boolean canSee = hitResult.getType() == HitResult.Type.MISS;

            if (canSee) {
                mob.setYHeadRot(Mth.approachDegrees(mob.getYHeadRot(), targetYaw, 10.0F));
                mob.yBodyRot = mob.getYHeadRot();
            }
        }
    }

    @Override
    public void stop() {
        EntityHelper.setAlertState(mob, AlertState.IDLING);
        mob.getPersistentData().remove("HnS_RootRotating");
    }

    @Override
    public boolean isInterruptable() {
        return true;
    }

}