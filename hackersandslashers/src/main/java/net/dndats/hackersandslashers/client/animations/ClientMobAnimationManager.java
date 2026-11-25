package net.dndats.hackersandslashers.client.animations;

import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
public class ClientMobAnimationManager {

    public static class MobAnimationInfo {
        public final AnimationState state = new AnimationState();
        public ResourceLocation animationId;
        public float speed = 1.0f;
        public boolean hasSpawnedImpact = false;
    }

    private static final Map<LivingEntity, MobAnimationInfo> ATTACK_STATES = new WeakHashMap<>();

    public static MobAnimationInfo getAttackInfo(LivingEntity entity) {
        return ATTACK_STATES.computeIfAbsent(entity, e -> new MobAnimationInfo());
    }

    public static AnimationState getAttackState(LivingEntity entity) {
        return getAttackInfo(entity).state;
    }

    public static void startAttackAnimation(LivingEntity entity, ResourceLocation animationId, float speed) {
        MobAnimationInfo info = getAttackInfo(entity);
        info.state.stop();
        info.animationId = animationId;
        info.speed = speed;
        info.hasSpawnedImpact = false;
        info.state.start(entity.tickCount);
    }

    public static void startAttackAnimation(LivingEntity entity) {
        startAttackAnimation(entity, null, 1.0f);
    }
}
