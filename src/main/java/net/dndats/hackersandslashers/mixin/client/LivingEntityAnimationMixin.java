package net.dndats.hackersandslashers.mixin.client;

import net.dndats.hackersandslashers.client.animations.ClientMobAnimationManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityAnimationMixin {

    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Z)V", at = @At("HEAD"))
    private void hns$onSwing(net.minecraft.world.InteractionHand pHand, boolean pUpdateSelf, CallbackInfo ci) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (entity.level().isClientSide()) {
            net.minecraft.resources.ResourceLocation entityId = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            net.dndats.hackersandslashers.client.animations.MobAnimationConfig config = net.dndats.hackersandslashers.client.animations.ClientMobAnimationRegistry.INSTANCE.getConfig(entityId);
            
            if (config != null && config.animations.containsKey("attack")) {
                ClientMobAnimationManager.startAttackAnimation(entity);
            }
        }
    }
}
