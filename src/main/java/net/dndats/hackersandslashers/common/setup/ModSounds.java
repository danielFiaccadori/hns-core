package net.dndats.hackersandslashers.common.setup;

import net.dndats.hackersandslashers.HackersAndSlashers;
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
    public static final Supplier<SoundEvent> SPYGLASS_ZOOM = registerSpyglassZoomSound();

    public static final Supplier<SoundEvent> THRUST1 = registerSound("thrust1");
    public static final Supplier<SoundEvent> THRUST2 = registerSound("thrust2");
    public static final Supplier<SoundEvent> THRUST3 = registerSound("thrust3");
    public static final Supplier<SoundEvent> METAL_LIGHT_SWING = registerSound("metal_light_swing");
    public static final Supplier<SoundEvent> METAL_MEDIUM_SWING = registerSound("metal_medium_swing");
    public static final Supplier<SoundEvent> METAL_HEAVY_SWING = registerSound("metal_heavy_swing");

    public static final Supplier<SoundEvent> WOODEN_LIGHT_SWING = registerSound("wooden_light_swing");
    public static final Supplier<SoundEvent> WOODEN_MEDIUM_SWING = registerSound("wooden_medium_swing");
    public static final Supplier<SoundEvent> WOODEN_HEAVY_SWING = registerSound("wooden_heavy_swing");
    
    public static final Supplier<SoundEvent> UNDERWATER_SWING = registerSound("underwater_swing");

    public static final Supplier<SoundEvent> GROUND_IMPACT = registerSound("ground_impact");
    public static final Supplier<SoundEvent> PLAYER_ROLL = registerSound("player_roll");
    public static final Supplier<SoundEvent> IMPACT = registerSound("impact");
    public static final Supplier<SoundEvent> MACE_IMPACT = registerSound("mace_impact");
    public static final Supplier<SoundEvent> POWER_ATTACK_CHARGING_LOOP = registerSound("charging_loop");

    public static final Supplier<SoundEvent> BASE_WHOOSH = registerSound("base_whoosh");
    public static final Supplier<SoundEvent> LIGHT_POWER_ATTACK = registerSound("light_power_attack");
    public static final Supplier<SoundEvent> MEDIUM_POWER_ATTACK = registerSound("medium_power_attack");
    public static final Supplier<SoundEvent> POWER_ATTACK_SWING = registerSound("power_attack_swing");

    public static final Supplier<SoundEvent> DAGGER_TWIRL = registerSound("dagger_twirl");

    public static final Supplier<SoundEvent> BATTLEAXE_ULTIMATE_SLASH = registerSound("battleaxe_ultimate_slash");
    public static final Supplier<SoundEvent> BATTLEAXE_ULTIMATE_BUILD_UP = registerSound("battleaxe_ultimate_build_up");
    public static final Supplier<SoundEvent> KATANA_UNSHEATHE = registerSound("katana_unsheathe");
    public static final Supplier<SoundEvent> BLADE_THROW_RECALL = registerSound("blade_throw_recall");
    public static final Supplier<SoundEvent> ZOMBIE_BITE = registerSound("zombie_bite");
    public static final Supplier<SoundEvent> CLOTH_MOVEMENT = registerSound("cloth_movement");
    public static final Supplier<SoundEvent> PUNCH_SWING = registerSound("punch_swing");
    public static final Supplier<SoundEvent> STAFF_SWING1 = registerSound("staff_swing1");
    public static final Supplier<SoundEvent> STAFF_SWING2 = registerSound("staff_swing2");
    public static final Supplier<SoundEvent> STAFF_SWING3 = registerSound("staff_swing3");
    private static Supplier<SoundEvent> registerSound(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, name);
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }

    private static Supplier<SoundEvent> registerBaseWhooshSound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "base_whoosh");
        return SOUND_EVENTS.register("base_whoosh", () -> SoundEvent.createVariableRangeEvent(id));
    }
    private static Supplier<SoundEvent> registerLightPowerAttackSound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "light_power_attack");
        return SOUND_EVENTS.register("light_power_attack", () -> SoundEvent.createVariableRangeEvent(id));
    }
    private static Supplier<SoundEvent> registerMediumPowerAttackSound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "medium_power_attack");
        return SOUND_EVENTS.register("medium_power_attack", () -> SoundEvent.createVariableRangeEvent(id));
    }
    private static Supplier<SoundEvent> registerPlayerRollSound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "player_roll");
        return SOUND_EVENTS.register("player_roll", () -> SoundEvent.createVariableRangeEvent(id));
    }

    private static Supplier<SoundEvent> registerGroundImpactSound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "ground_impact");
        return SOUND_EVENTS.register("ground_impact", () -> SoundEvent.createVariableRangeEvent(id));
    }

    private static Supplier<SoundEvent> registerImpactSound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "impact");
        return SOUND_EVENTS.register("impact", () -> SoundEvent.createVariableRangeEvent(id));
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

    private static Supplier<SoundEvent> registerSpyglassZoomSound() {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(HackersAndSlashers.MODID, "spyglass_zoom");
        return SOUND_EVENTS.register("spyglass_zoom", () -> SoundEvent.createVariableRangeEvent(id));
    }
    public static final Supplier<SoundEvent> UI_CONFIG_BUTTON_SAVE = registerSound("ui_config_button_save");
    public static final Supplier<SoundEvent> UI_CONFIG_BUTTON_CANCEL = registerSound("ui_config_button_cancel");

    public static void register(IEventBus eventBus) {
        SOUND_EVENTS.register(eventBus);
    }

}
