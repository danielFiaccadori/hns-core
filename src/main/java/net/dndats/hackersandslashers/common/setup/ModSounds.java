package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.impl.combat.mechanics.ai.CauseType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModSounds {

    // MOD SOUND PLAYER_ASSISTANCE REGISTERER

    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, HackersAndSlashers.MODID);

    public static final Supplier<SoundEvent> PLAYER_PARRY = registerParrySound();
    public static final Supplier<SoundEvent> PLAYER_SNEAKY_ATTACK_CRIT = registerSneakyAttackSound();
    public static final Supplier<SoundEvent> PLAYER_RIPOSTE_CRIT = registerRiposteSound();
    public static final Supplier<SoundEvent> PLAYER_HEADSHOT_CRIT = registerHeadshotSound();
    public static final Supplier<SoundEvent> ARMOR_IMPACT = registerArmorImpactSound();
    public static final Supplier<SoundEvent> SPYGLASS_ZOOM = registerSpyglassZoomSound();

    public static final Supplier<SoundEvent> MEDIUM_SWING = registerMediumSwingSound();
    public static final Supplier<SoundEvent> COMBO_FINISH = registerComboFinishSound();

    private static Supplier<SoundEvent> registerComboFinishSound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "combo_finish");
        return SOUND_EVENTS.register("combo_finish", () -> SoundEvent.createVariableRangeEvent(id));
    }


    private static Supplier<SoundEvent> registerMediumSwingSound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "medium_swing");
        return SOUND_EVENTS.register("medium_swing", () -> SoundEvent.createVariableRangeEvent(id));
    }

    private static Supplier<SoundEvent> registerParrySound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_parry");
        return SOUND_EVENTS.register("player_parry", () -> SoundEvent.createVariableRangeEvent(id));
    }

    private static Supplier<SoundEvent> registerSneakyAttackSound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_sneaky_attack_crit");
        return SOUND_EVENTS.register("player_sneaky_attack_crit", () -> SoundEvent.createVariableRangeEvent(id));
    }

    private static Supplier<SoundEvent> registerRiposteSound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_riposte_crit");
        return SOUND_EVENTS.register("player_riposte_crit", () -> SoundEvent.createVariableRangeEvent(id));
    }

    private static Supplier<SoundEvent> registerHeadshotSound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_headshot_crit");
        return SOUND_EVENTS.register("player_headshot_crit", () -> SoundEvent.createVariableRangeEvent(id));
    }

    private static Supplier<SoundEvent> registerArmorImpactSound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "armor_impact");
        return SOUND_EVENTS.register("armor_impact", () -> SoundEvent.createVariableRangeEvent(id));
    }

    private static Supplier<SoundEvent> registerSpyglassZoomSound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "spyglass_zoom");
        return SOUND_EVENTS.register("spyglass_zoom", () -> SoundEvent.createVariableRangeEvent(id));
    }
    public static void register(IEventBus eventBus) {
        SOUND_EVENTS.register(eventBus);
    }

}
