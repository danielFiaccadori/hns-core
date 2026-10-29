package net.dndats.hackersandslashers.mixin;
import net.dndats.hackersandslashers.config.ServerConfig;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.mixin.accessor.LookControlAccessor;
import net.dndats.hackersandslashers.utils.helper.EntityHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.dndats.hackersandslashers.impl.combat.mechanics.mobs.ServerMobCombatManager;
import java.util.List;

@Mixin(LookControl.class)
public abstract class LookControlMixin {

    /**
     * Prevents default look control tick updates when the mob is locked by root rotation or active animation timelines.
     */
    @Inject(method = "tick()V", at = @At("HEAD"), cancellable = true)
    private void HnS$onTick(CallbackInfo ci) {
        if (ServerMobCombatManager.isMobUsingRootRotation(mob)) {
            ci.cancel();
        } else if (mob.getPersistentData().getBoolean("HnS_RootRotating")) {
            ci.cancel();
        }
    }

    @Final
    @Shadow
    protected Mob mob;

    @Inject(method = "setLookAt(Lnet/minecraft/world/entity/Entity;FF)V", at = @At(value = "HEAD"), cancellable = true)
    private void HnS$onSetLookAtWithSpeed(Entity targetEntity, float deltaYaw, float deltaPitch, CallbackInfo ci) {
        if (HnS$shouldCancelLook(targetEntity)) {
            ci.cancel();
        }
    }

    @Inject(method = "setLookAt(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void HnS$onSetLookAtSimple(Entity targetEntity, CallbackInfo ci) {
        if (HnS$shouldCancelLook(targetEntity)) {
            ci.cancel();
        }
    }

    @Inject(method = "setLookAt(DDD)V", at = @At("HEAD"), cancellable = true)
    private void HnS$onSetLookAtPos(double x, double y, double z, CallbackInfo ci) {
        Mob mob = ((LookControlAccessor) this).getMob();

        AABB searchBox = new AABB(x - 0.5, y - 1.0, z - 0.5, x + 0.5, y + 1.0, z + 0.5);
        List<Player> playersAtTargetPos = mob.level().getEntitiesOfClass(Player.class, searchBox);

        if (!playersAtTargetPos.isEmpty()) {
            Player targetPlayer = playersAtTargetPos.get(0);

            if (HnS$shouldCancelLook(targetPlayer)) {
                ci.cancel();
            }
        }
    }

    @Unique
    private boolean HnS$shouldCancelLook(Entity targetEntity) {
        if (ServerConfig.ENABLE_STEALTH_SYSTEM.get()) {
            Mob mob = ((LookControlAccessor) this).getMob();

            if (targetEntity instanceof Player player) {
                return EntityHelper.getSightLevel(player, mob) < 40;
            }
        }

        return false;
    }

}
