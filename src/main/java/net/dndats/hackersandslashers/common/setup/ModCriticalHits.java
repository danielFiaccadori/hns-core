package net.dndats.hackersandslashers.common.setup;

import net.dndats.api.assets.AbstractCriticalHit;
import net.dndats.api.registry.CriticalRegistries;
import net.dndats.hackersandslashers.impl.combat.critical.logic.HeadshotLogic;
import net.dndats.hackersandslashers.impl.combat.critical.logic.RiposteLogic;
import net.dndats.hackersandslashers.impl.combat.critical.logic.SneakyAttackLogic;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;

public class ModCriticalHits {

    public static final DeferredHolder<AbstractCriticalHit, RiposteLogic> RIPOSTE =
            CriticalRegistries.CRITICAL_TYPES.register("riposte", RiposteLogic::new);

    public static final DeferredHolder<AbstractCriticalHit, HeadshotLogic> HEADSHOT =
            CriticalRegistries.CRITICAL_TYPES.register("headshot", HeadshotLogic::new);

    public static final DeferredHolder<AbstractCriticalHit, SneakyAttackLogic> SNEAK_ATTACK =
            CriticalRegistries.CRITICAL_TYPES.register("sneak_attack", SneakyAttackLogic::new);

    public static void register(IEventBus eventBus) {
        CriticalRegistries.CRITICAL_TYPES.register(eventBus);
    }

}
