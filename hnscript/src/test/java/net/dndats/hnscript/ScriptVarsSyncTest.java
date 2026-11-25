package net.dndats.hnscript;

import io.netty.buffer.Unpooled;
import net.dndats.hnscript.data.PlayerScriptData;
import net.dndats.hnscript.network.S2C_PacketSyncScriptVars;
import net.dndats.hnscript.network.S2C_PacketSyncScriptVars.VarEntry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

/**
 * Unit tests for automatic server-to-client variable synchronization ({@link S2C_PacketSyncScriptVars}
 * and {@link PlayerScriptData#applySync(boolean, List)}).
 */
public class ScriptVarsSyncTest {

    @Test
    @DisplayName("S2C_PacketSyncScriptVars StreamCodec round-trips typed snapshot and null-removal delta entries")
    public void testCodecRoundTrip() {
        S2C_PacketSyncScriptVars original = new S2C_PacketSyncScriptVars(
                true,
                List.of(
                        new VarEntry("weapon:combo_count", false, 3.0),
                        new VarEntry("weapon:total_hits", true, 42L),
                        new VarEntry("weapon:armed", false, true),
                        new VarEntry("weapon:mode", true, "crimson"),
                        new VarEntry("weapon:expired", false, null)
                )
        );

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            S2C_PacketSyncScriptVars.STREAM_CODEC.encode(buf, original);
            S2C_PacketSyncScriptVars decoded = S2C_PacketSyncScriptVars.STREAM_CODEC.decode(buf);

            Assertions.assertTrue(decoded.fullSnapshot());
            Assertions.assertEquals(5, decoded.entries().size());
            Assertions.assertEquals(3.0, (Double) decoded.entries().get(0).value(), 0.0001);
            Assertions.assertEquals(42L, decoded.entries().get(1).value());
            Assertions.assertEquals(Boolean.TRUE, decoded.entries().get(2).value());
            Assertions.assertEquals("crimson", decoded.entries().get(3).value());
            Assertions.assertNull(decoded.entries().get(4).value());
        } finally {
            buf.release();
        }
    }

    @Test
    @DisplayName("PlayerScriptData applies full snapshots and incremental deltas accurately")
    public void testSnapshotAndDeltaSyncApplication() {
        PlayerScriptData serverData = new PlayerScriptData();
        serverData.setTransientVariable("katana", "stacks", 4.0);
        serverData.setPersistentVariable("katana", "unlocked", true);

        PlayerScriptData clientData = new PlayerScriptData();
        clientData.setTransientVariable("old_scope", "stale", 99.0);

        // Full login/respawn snapshot clears stale client state and mirrors server state
        S2C_PacketSyncScriptVars snapshot = S2C_PacketSyncScriptVars.snapshotFrom(serverData);
        clientData.applySync(snapshot.fullSnapshot(), snapshot.entries());

        Assertions.assertNull(clientData.getVariable("old_scope", "stale"));
        Assertions.assertEquals(4.0, (Double) clientData.getVariable("katana", "stacks"), 0.0001);
        Assertions.assertEquals(Boolean.TRUE, clientData.getVariable("katana", "unlocked"));

        // Incremental delta updates changed entries and removes nulled keys without touching unchanged data
        S2C_PacketSyncScriptVars delta = S2C_PacketSyncScriptVars.delta(List.of(
                new VarEntry("katana:stacks", false, null),
                new VarEntry("katana:combo", false, "finisher")
        ));
        clientData.applySync(delta.fullSnapshot(), delta.entries());

        Assertions.assertNull(clientData.getVariable("katana", "stacks"));
        Assertions.assertEquals("finisher", clientData.getVariable("katana", "combo"));
        Assertions.assertEquals(Boolean.TRUE, clientData.getVariable("katana", "unlocked"));
    }
}
