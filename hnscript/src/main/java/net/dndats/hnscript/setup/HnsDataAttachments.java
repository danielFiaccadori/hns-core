package net.dndats.hnscript.setup;

import net.dndats.hnscript.HnScriptMod;
import net.dndats.hnscript.data.PlayerScriptData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class HnsDataAttachments {

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HnScriptMod.MODID);

    public static final Supplier<AttachmentType<PlayerScriptData>> PLAYER_SCRIPT_DATA =
            ATTACHMENT_TYPES.register("player_script_data", () ->
                    AttachmentType.serializable(PlayerScriptData::new).copyOnDeath().build());

    private HnsDataAttachments() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
