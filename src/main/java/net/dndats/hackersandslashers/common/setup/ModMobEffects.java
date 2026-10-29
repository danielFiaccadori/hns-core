package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.assets.effects.instance.Stagger;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.dndats.hackersandslashers.assets.effects.instance.Flinch;

public class ModMobEffects {

    // MOD MOB PLAYER_ASSISTANCE REGISTERER

    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, HackersAndSlashers.MODID);

    public static final DeferredHolder<MobEffect, MobEffect> STAGGER = MOB_EFFECTS.register("stagger", Stagger::new);
    public static final DeferredHolder<MobEffect, MobEffect> FLINCH = MOB_EFFECTS.register("flinch", Flinch::new);

    public static void register(IEventBus eventBus) {
        MOB_EFFECTS.register(eventBus);
    }

}
