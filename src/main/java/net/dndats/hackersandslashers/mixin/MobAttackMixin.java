package net.dndats.hackersandslashers.mixin;

import java.util.List;
import net.dndats.hackersandslashers.config.ServerConfig;
import net.dndats.hackersandslashers.scripting.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.scripting.script_classes.MobModifiersOverride;
import net.dndats.hackersandslashers.scripting.script_classes.WeaponComboStep;
import net.dndats.hackersandslashers.impl.combat.mechanics.mobs.ServerMobCombatManager;
import net.dndats.hackersandslashers.utils.helper.DatapackHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
public abstract class MobAttackMixin {

    /**
     * Intercepts mob attacks to schedule windup animations and combos.
     * Bypassed when experimental mob combat is disabled in the server configuration.
     */
    @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
    private void hns$delayMobAttack(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (!ServerConfig.ENABLE_EXPERIMENTAL_MOB_COMBAT.get()) {
            return;
        }

        if (ServerMobCombatManager.isExecutingDelayed()) {
            return;
        }

        Mob attacker = (Mob) (Object) this;
        
        if (ServerMobCombatManager.isBusy(attacker)) {
            cir.setReturnValue(false);
            cir.cancel();
            return;
        }
        
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(attacker.getType());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(id);

        if (override != null && override.combat != null) {
            List<WeaponComboStep> activeMoveset = DatapackHelper.getMobMoveset(attacker);
            
            if (!activeMoveset.isEmpty()) {
                cir.setReturnValue(true);
                cir.cancel();
                
                int stepIndex = ServerMobCombatManager.getAndIncrementComboStep(attacker, activeMoveset.size());
                WeaponComboStep step = activeMoveset.get(stepIndex);
                
                float attackRange = override.combat.attackRange != null ? override.combat.attackRange : 2.5f;
                ServerMobCombatManager.scheduleAttack(attacker, target, step, attackRange);
            } 
            else if (override.combat.windupTicks != null && override.combat.windupTicks > 0) {
                cir.setReturnValue(true);
                cir.cancel();

                float attackRange = override.combat.attackRange != null ? override.combat.attackRange : 2.5f;
                ServerMobCombatManager.scheduleAttack(attacker, target, override.combat.windupTicks, attackRange);
            }
        }
    }

    /**
     * Overrides the mob melee attack reach according to active moveset or datapack configurations.
     * Bypassed when experimental mob combat is disabled in the server configuration.
     */
    @Inject(method = "isWithinMeleeAttackRange", at = @At("HEAD"), cancellable = true)
    private void hns$overrideMeleeRange(LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (!ServerConfig.ENABLE_EXPERIMENTAL_MOB_COMBAT.get()) {
            return;
        }

        Mob attacker = (Mob) (Object) this;
        
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(attacker.getType());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(id);
        
        if (override != null && override.combat != null) {
            float customRange = ServerMobCombatManager.getNextAttackRange(attacker);
            double customRangeSqr = customRange * customRange;
            double distance = attacker.distanceToSqr(target);
            
            cir.setReturnValue(distance <= customRangeSqr);
            cir.cancel();
        }
    }
}
