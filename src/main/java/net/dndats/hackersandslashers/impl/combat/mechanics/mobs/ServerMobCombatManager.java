package net.dndats.hackersandslashers.impl.combat.mechanics.mobs;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

@EventBusSubscriber
public class ServerMobCombatManager {

    private static final List<DelayedAttack> DELAYED_ATTACKS = new ArrayList<>();
    private static final ThreadLocal<Boolean> IS_EXECUTING_DELAYED = ThreadLocal.withInitial(() -> false);
    
    // Armazena em qual passo do combo o mob está
    private static final java.util.Map<Mob, Integer> MOB_COMBO_STEPS = new java.util.WeakHashMap<>();
    private static final java.util.Map<Mob, Long> MOB_LAST_ATTACK_TIME = new java.util.WeakHashMap<>();
    private static final java.util.Map<Mob, Long> MOB_COOLDOWN_EXPIRY = new java.util.WeakHashMap<>();

    public static boolean isBusy(Mob attacker) {
        return attacker.level().getGameTime() < MOB_COOLDOWN_EXPIRY.getOrDefault(attacker, 0L);
    }

    public static void scheduleAttack(Mob attacker, Entity target, net.dndats.hackersandslashers.datapacks.models.WeaponComboStep step, float defaultAttackRange) {
        
        long currentTime = attacker.level().getGameTime();
        int currentStepIndex = MOB_COMBO_STEPS.getOrDefault(attacker, 0);
        long lastAttackTime = MOB_LAST_ATTACK_TIME.getOrDefault(attacker, 0L);
        
        // Reseta o combo se demorou muito desde o último ataque (ex: 2 segundos)
        if (currentTime - lastAttackTime > 40) {
            currentStepIndex = 0;
        }
        
        // Pega as informações do MoveDefinition
        net.dndats.hackersandslashers.datapacks.models.MoveDefinition moveDef = net.dndats.hackersandslashers.datapacks.loaders.MoveDefinitionLoader.INSTANCE.getMove(step.moveId);
        
        float windupSeconds = 0.5f; // Padrão
        float durationSeconds = 1.0f;
        float attackRange = defaultAttackRange;
        float haste = step.haste != null ? step.haste : 1.0f;
        
        if (moveDef != null) {
            // Tenta pegar os timings da definição ou da timeline original
            if (moveDef.attackWindowStart != null) {
                windupSeconds = moveDef.attackWindowStart;
            } else if (moveDef.animation != null) {
                if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                    windupSeconds = ClientAnimationReader.getWindupFromAnimation(moveDef.animation, windupSeconds);
                } else {
                    net.dndats.hackersandslashers.HackersAndSlashers.LOGGER.warn("Dedicated Server cannot read animation instructions for {}. Please define 'attack_window_start' in the datapack move JSON!", moveDef.animation);
                }
            }

            if (moveDef.durationSeconds != null) {
                durationSeconds = moveDef.durationSeconds;
            } else if (moveDef.animation != null) {
                if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                    durationSeconds = ClientAnimationReader.getAnimationLength(moveDef.animation);
                } else {
                    net.dndats.hackersandslashers.HackersAndSlashers.LOGGER.warn("Dedicated Server cannot read animation length for {}. Please define 'durationSeconds' in the datapack move JSON!", moveDef.animation);
                }
            }
        }
        
        // Aplica haste ao windup real
        int windupTicks = (int) Math.max(1, (windupSeconds * 20.0f) / haste);
        int durationTicks = (int) Math.max(1, (durationSeconds * 20.0f) / haste);
        
        DELAYED_ATTACKS.add(new DelayedAttack(attacker, target, windupTicks, attackRange, step.damageMultiplier != null ? step.damageMultiplier : 1.0f));
        
        // Toca a animação no cliente
        net.minecraft.resources.ResourceLocation animId = moveDef != null ? net.minecraft.resources.ResourceLocation.parse(step.moveId) : null;
        if (animId != null) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(
                attacker,
                new net.dndats.hackersandslashers.common.network.packets.S2C_PacketPlayMobAnimation(attacker.getId(), animId, haste)
            );
        }
        
        // Avança o combo
        MOB_LAST_ATTACK_TIME.put(attacker, currentTime);
        MOB_COOLDOWN_EXPIRY.put(attacker, currentTime + durationTicks);
        // O próximo ataque precisará incrementar isso (fará no MobAttackMixin para saber o size)
    }
    
    public static void scheduleAttack(Mob attacker, Entity target, int windupTicks, float attackRange) {
        DELAYED_ATTACKS.add(new DelayedAttack(attacker, target, windupTicks, attackRange, 1.0f));
        long currentTime = attacker.level().getGameTime();
        MOB_LAST_ATTACK_TIME.put(attacker, currentTime);
        MOB_COOLDOWN_EXPIRY.put(attacker, currentTime + windupTicks + 10);
    }
    
    public static int getAndIncrementComboStep(Mob attacker, int maxComboSize) {
        long currentTime = attacker.level().getGameTime();
        long lastAttackTime = MOB_LAST_ATTACK_TIME.getOrDefault(attacker, 0L);
        int currentStep = MOB_COMBO_STEPS.getOrDefault(attacker, 0);
        
        if (currentTime - lastAttackTime > 40) {
            currentStep = 0;
        }
        
        int nextStep = (currentStep + 1) % maxComboSize;
        MOB_COMBO_STEPS.put(attacker, nextStep);
        return currentStep;
    }

    public static boolean isExecutingDelayed() {
        return IS_EXECUTING_DELAYED.get();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (DELAYED_ATTACKS.isEmpty()) return;

        Iterator<DelayedAttack> iterator = DELAYED_ATTACKS.iterator();
        while (iterator.hasNext()) {
            DelayedAttack attack = iterator.next();
            attack.ticksLeft--;

            if (attack.ticksLeft <= 0) {
                iterator.remove();

                if (attack.attacker != null && attack.attacker.isAlive() &&
                    attack.target != null && attack.target.isAlive() &&
                    attack.attacker.level() == attack.target.level()) {
                    
                    if (net.dndats.hackersandslashers.utils.helper.EntityHelper.isStunned(attack.attacker)) {
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(
                                attack.attacker, 
                                new net.dndats.hackersandslashers.common.network.packets.S2C_PacketCancelMobAnimation(attack.attacker.getId())
                        );
                        continue;
                    }

                    double maxDist = attack.attackRange + attack.attacker.getBbWidth() + attack.target.getBbWidth();
                    if (attack.attacker.distanceToSqr(attack.target) <= (maxDist * maxDist)) {
                        IS_EXECUTING_DELAYED.set(true);
                        try {
                            // Salva o dano antigo
                            double oldBaseDamage = attack.attacker.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                            
                            // Aplica o multiplicador de dano no atributo base
                            net.minecraft.world.entity.ai.attributes.AttributeInstance attr = attack.attacker.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                            if (attr != null) attr.setBaseValue(oldBaseDamage * attack.damageMultiplier);
                            
                            attack.attacker.doHurtTarget(attack.target);
                            
                            // Restaura o dano
                            if (attr != null) attr.setBaseValue(oldBaseDamage);
                        } finally {
                            IS_EXECUTING_DELAYED.set(false);
                        }
                    }
                }
            }
        }
    }

    private static class DelayedAttack {
        public final Mob attacker;
        public final Entity target;
        public int ticksLeft;
        public final float attackRange;
        public final float damageMultiplier;

        public DelayedAttack(Mob attacker, Entity target, int windupTicks, float attackRange, float damageMultiplier) {
            this.attacker = attacker;
            this.target = target;
            this.ticksLeft = windupTicks;
            this.attackRange = attackRange;
            this.damageMultiplier = damageMultiplier;
        }
    }

    private static class ClientAnimationReader {
        @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
        public static float getWindupFromAnimation(String animationId, float defaultWindup) {
            String animFileName = animationId.replace("hackersandslashers:", "");
            var timeline = net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache.getTimeline(animFileName);
            if (timeline != null) {
                for (var entry : timeline.entrySet()) {
                    if ("attack_window_start".equals(entry.getValue())) {
                        return entry.getKey();
                    }
                }
            }
            return defaultWindup;
        }

        @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
        public static float getAnimationLength(String animationId) {
            String animFileName = animationId.replace("hackersandslashers:", "");
            return net.dndats.hackersandslashers.impl.combat.mechanics.combo.AnimationTimelineCache.getAnimationLength(animFileName);
        }
    }
}
