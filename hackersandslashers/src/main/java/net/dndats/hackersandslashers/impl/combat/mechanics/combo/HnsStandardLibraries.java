package net.dndats.hackersandslashers.impl.combat.mechanics.combo;

import net.dndats.hackersandslashers.impl.combat.mechanics.defense.DefenseManager;
import net.dndats.hackersandslashers.utils.helper.CombatHelper;
import net.dndats.hnscript.api.annotations.HnsContext;
import net.dndats.hnscript.api.annotations.HnsFunction;
import net.dndats.hnscript.api.annotations.HnsLibrary;
import net.dndats.hnscript.api.annotations.HnsParam;
import net.dndats.hnscript.scripting.execution.HnsAnnotationManager;
import net.dndats.hnscript.scripting.execution.HnsCoreLibraries;
import net.dndats.hnscript.scripting.loaders.ScriptLibraryLoader;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * Registers Hackers 'n Slashers' immutable {@code combat} standard library alongside
 * HnScript's built-in {@code entity} and {@code time} core libraries.
 */
public final class HnsStandardLibraries {

    public static final double DEFAULT_DIRECTIONAL_CONE_DEGREES = HnsCoreLibraries.DEFAULT_DIRECTIONAL_CONE_DEGREES;
    public static final int DEFAULT_STAGGER_TICKS = 40;
    public static final int DEFAULT_SHIELD_COOLDOWN_TICKS = 100;
    public static final double DEFAULT_WIND_BURST_RADIUS = 3.5;
    public static final double DEFAULT_WIND_BURST_LAUNCH = 0.85;

    private HnsStandardLibraries() {
    }

    /**
     * Registers both core HnScript standard libraries ({@code entity}, {@code time})
     * and Hackers 'n Slashers' built-in {@code combat} library onto {@code loader}.
     */
    public static void registerCoreLibraries(ScriptLibraryLoader loader) {
        if (loader == null) {
            return;
        }
        HnsCoreLibraries.registerCoreLibraries(loader);
        registerCombatLibrary(loader);
    }

    /**
     * Registers only Hackers 'n Slashers' protected {@code combat} library onto {@code loader}.
     */
    public static void registerCombatLibrary(ScriptLibraryLoader loader) {
        if (loader == null) {
            return;
        }
        HnsAnnotationManager.registerLibraryClass(loader, CombatLibrary.class);
    }

    @HnsLibrary(value = "combat", core = true)
    public static final class CombatLibrary {

        private CombatLibrary() {
        }

        @HnsFunction
        public static boolean breakGuard(
                @HnsParam(value = "target", contextFallback = "target") @Nullable Entity target,
                @HnsContext("actor") @Nullable Player breaker,
                @HnsParam(value = "staggerTicks", defaultInt = DEFAULT_STAGGER_TICKS) int staggerTicks,
                @HnsParam(value = "cooldownTicks", defaultInt = DEFAULT_SHIELD_COOLDOWN_TICKS) int cooldownTicks
        ) {
            if (!(target instanceof LivingEntity livingTarget)) {
                return false;
            }
            return DefenseManager.breakGuard(
                    livingTarget,
                    breaker,
                    Math.max(0, staggerTicks),
                    Math.max(0, cooldownTicks)
            );
        }

        @HnsFunction
        public static void resetFallDistance(
                @HnsParam(value = "entity", contextFallback = "subject") @Nullable Entity entity
        ) {
            CombatHelper.resetFallDistance(entity);
        }

        @HnsFunction
        public static void windBurst(
                @HnsContext("subject") @Nullable Entity subject,
                @HnsContext("actor") @Nullable Entity actor,
                @HnsParam(value = "radius", defaultDouble = DEFAULT_WIND_BURST_RADIUS) double radius,
                @HnsParam(value = "launchStrength", defaultDouble = DEFAULT_WIND_BURST_LAUNCH) double launchStrength,
                @HnsParam(value = "level", defaultInt = 1) int level
        ) {
            LivingEntity attacker = subject instanceof LivingEntity livingSubject
                    ? livingSubject
                    : (actor instanceof LivingEntity livingActor ? livingActor : null);
            CombatHelper.triggerWindBurst(attacker, radius, launchStrength, Math.max(1, level));
        }

        @HnsFunction
        public static void markSneakAttack(
                @HnsParam(value = "target", contextFallback = "target") @Nullable Entity target
        ) {
            if (target instanceof LivingEntity living && living.level() != null) {
                living.getPersistentData().putLong("last_sneak_attack_time", living.level().getGameTime());
            }
        }
    }
}
