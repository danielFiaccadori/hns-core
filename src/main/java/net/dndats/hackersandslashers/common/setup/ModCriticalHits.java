package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.assets.AbstractCriticalHit;
import net.dndats.hackersandslashers.registry.CriticalRegistries;
import net.dndats.hackersandslashers.impl.combat.critical.logic.HeadshotLogic;
import net.dndats.hackersandslashers.impl.combat.critical.logic.RiposteLogic;
import net.dndats.hackersandslashers.impl.combat.critical.logic.SneakAttackLogic;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModCriticalHits {

    public static final DeferredHolder<AbstractCriticalHit, RiposteLogic> RIPOSTE =
            CriticalRegistries.CRITICAL_TYPES.register("riposte", RiposteLogic::new);

    public static final DeferredHolder<AbstractCriticalHit, HeadshotLogic> HEADSHOT =
            CriticalRegistries.CRITICAL_TYPES.register("headshot", HeadshotLogic::new);

    public static final DeferredHolder<AbstractCriticalHit, SneakAttackLogic> SNEAK_ATTACK =
            CriticalRegistries.CRITICAL_TYPES.register("sneak_attack", SneakAttackLogic::new);

    public static void register(IEventBus eventBus) {
        CriticalRegistries.CRITICAL_TYPES.register(eventBus);
    }

}
