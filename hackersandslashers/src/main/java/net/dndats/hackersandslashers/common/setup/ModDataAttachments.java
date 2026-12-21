package net.dndats.hackersandslashers.common.setup;

import com.mojang.serialization.Codec;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hackersandslashers.common.data.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public class ModDataAttachments {

    // Players
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, HackersAndSlashers.MODID);

    public static final Supplier<AttachmentType<IsDodgingData>> IS_DODGING = ATTACHMENT_TYPES.register("is_dodging", () ->
            AttachmentType.serializable(IsDodgingData::new).build());

    public static final Supplier<AttachmentType<IsInvulnerableData>> IS_INVULNERABLE = ATTACHMENT_TYPES.register("is_invulnerable", () ->
            AttachmentType.serializable(IsInvulnerableData::new).build());

    public static final Supplier<AttachmentType<IsParryingData>> IS_PARRYING = ATTACHMENT_TYPES.register("is_parrying", () ->
            AttachmentType.serializable(IsParryingData::new).build());

    public static final Supplier<AttachmentType<PlayerComboData>> PLAYER_COMBO_DATA = ATTACHMENT_TYPES.register("player_combo_data", () ->
            AttachmentType.serializable(PlayerComboData::new).build());

    public static final Supplier<AttachmentType<PlayerRuneData>> PLAYER_RUNE_DATA = ATTACHMENT_TYPES.register("player_rune_data", () ->
            AttachmentType.serializable(PlayerRuneData::new).copyOnDeath().build());

    public static final Supplier<AttachmentType<PlayerArtifactData>> PLAYER_ARTIFACT_DATA = ATTACHMENT_TYPES.register("player_artifact_data", () ->
            AttachmentType.serializable(PlayerArtifactData::new).copyOnDeath().build());

    public static final Supplier<AttachmentType<PlayerStealthinessData>> VISIBILITY_LEVEL = ATTACHMENT_TYPES.register("visibility_level", () ->
            AttachmentType.serializable(PlayerStealthinessData::new).build());

    public static final Supplier<AttachmentType<Float>> CURRENT_ENERGY = ATTACHMENT_TYPES.register(
            "current_energy", () -> AttachmentType.builder(() -> 20.0f).serialize(Codec.FLOAT).build()
    );

    public static final Supplier<AttachmentType<Byte>> STYLE_POINTS = ATTACHMENT_TYPES.register(
            "style_points", () -> AttachmentType.builder(() -> (byte) 0).serialize(Codec.BYTE).build()
    );

    public static final Supplier<AttachmentType<Integer>> STYLE_COMBAT_TIMER = ATTACHMENT_TYPES.register(
            "style_combat_timer", () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build()
    );

    public static final Supplier<AttachmentType<Boolean>> IS_ULTIMATE_ACTIVE = ATTACHMENT_TYPES.register(
            "is_ultimate_active", () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).build()
    );

    public static final Supplier<AttachmentType<CustomResourcesData>> CUSTOM_RESOURCES = ATTACHMENT_TYPES.register("custom_resources", () ->
            AttachmentType.serializable(CustomResourcesData::new).build());

    public static final Supplier<AttachmentType<JumpStateData>> JUMP_STATE = ATTACHMENT_TYPES.register("jump_state", () ->
            AttachmentType.serializable(JumpStateData::new).build());

    // Mobs
    public static final Supplier<AttachmentType<MobNeuralController>> MOB_DATA = ATTACHMENT_TYPES.register("mob_data", () ->
            AttachmentType.serializable(MobNeuralController::new).build());

    public static void register(IEventBus eventBus) {
        ATTACHMENT_TYPES.register(eventBus);
    }

}
