package net.dndats.hnscript.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registers network payloads owned by the standalone HnScript core runtime.
 */
public final class HnsNetworkHandler {

    private static final String PROTOCOL_VERSION = "1";

    private HnsNetworkHandler() {
    }

    /**
     * Registers HnScript's server-to-client script synchronization payload on the mod event bus.
     */
    public static void registerPayloads(final RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToClient(
                S2C_PacketSyncHnsScripts.TYPE,
                S2C_PacketSyncHnsScripts.STREAM_CODEC,
                S2C_PacketSyncHnsScripts::handleData
        );
        registrar.playToClient(
                S2C_PacketSyncAssets.TYPE,
                S2C_PacketSyncAssets.STREAM_CODEC,
                S2C_PacketSyncAssets::handleData
        );
        registrar.playToClient(
                S2C_PacketSyncScriptVars.TYPE,
                S2C_PacketSyncScriptVars.STREAM_CODEC,
                S2C_PacketSyncScriptVars::handleData
        );
        registrar.playToClient(
                S2C_PacketFancyLoggerToast.TYPE,
                S2C_PacketFancyLoggerToast.STREAM_CODEC,
                S2C_PacketFancyLoggerToast::handleData
        );
        registrar.playToServer(
                C2S_PacketPlaySound.TYPE,
                C2S_PacketPlaySound.STREAM_CODEC,
                C2S_PacketPlaySound::handleData
        );
        registrar.playToClient(
                S2C_PacketPlaySound.TYPE,
                S2C_PacketPlaySound.STREAM_CODEC,
                S2C_PacketPlaySound::handleData
        );
    }
}
