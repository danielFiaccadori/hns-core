package net.dndats.hackersandslashers.mixin;

import net.dndats.hackersandslashers.datapacks.loaders.MobBehaviorOverrideLoader;
import net.dndats.hackersandslashers.datapacks.models.MobModifiersOverride;
import net.dndats.hackersandslashers.impl.combat.mechanics.mobs.ServerMobCombatManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Mob.class)
public abstract class MobAttackMixin {

    @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
    private void hns$delayMobAttack(Entity target, CallbackInfoReturnable<Boolean> cir) {
        // Se a gente mesmo estiver mandando o ataque acontecer via fila de espera, deixa seguir!
        if (ServerMobCombatManager.isExecutingDelayed()) {
            return;
        }

        Mob attacker = (Mob) (Object) this;
        
        if (ServerMobCombatManager.isBusy(attacker)) {
            cir.setReturnValue(false); // Can't attack right now, will try again later
            cir.cancel();
            return;
        }
        
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(attacker.getType());
        MobModifiersOverride override = MobBehaviorOverrideLoader.INSTANCE.getOverride(id);

        if (override != null && override.combat != null) {
            java.util.List<net.dndats.hackersandslashers.datapacks.models.WeaponComboStep> activeMoveset = net.dndats.hackersandslashers.utils.helper.DatapackHelper.getMobMoveset(attacker);
            
            if (!activeMoveset.isEmpty()) {
                // Novo sistema de combo!
                cir.setReturnValue(true);
                cir.cancel();
                
                int stepIndex = ServerMobCombatManager.getAndIncrementComboStep(attacker, activeMoveset.size());
                net.dndats.hackersandslashers.datapacks.models.WeaponComboStep step = activeMoveset.get(stepIndex);
                
                float attackRange = override.combat.attackRange != null ? override.combat.attackRange : 2.5f;
                ServerMobCombatManager.scheduleAttack(attacker, target, step, attackRange);
            } 
            else if (override.combat.windupTicks != null && override.combat.windupTicks > 0) {
                // Sistema antigo de windupTicks (fallback para mobs que ainda não atualizaram pro moveset)
                cir.setReturnValue(true);
                cir.cancel();

                float attackRange = override.combat.attackRange != null ? override.combat.attackRange : 2.5f;
                ServerMobCombatManager.scheduleAttack(attacker, target, override.combat.windupTicks, attackRange);
            }
        }
    }

    @Inject(method = "isWithinMeleeAttackRange", at = @At("HEAD"), cancellable = true)
    private void hns$overrideMeleeRange(net.minecraft.world.entity.LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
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
