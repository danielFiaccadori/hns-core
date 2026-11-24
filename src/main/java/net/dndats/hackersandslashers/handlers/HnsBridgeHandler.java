package net.dndats.hackersandslashers.handlers;

import net.dndats.api.scripting.HnsScriptingRegisterEvent;
import net.dndats.hackersandslashers.impl.combat.mechanics.combo.HnsInterModBridgeManager;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Event handler delegating external mod script/bridge lifecycle events
 * ({@link HnsScriptingRegisterEvent} and {@link InterModProcessEvent}) to {@link HnsInterModBridgeManager}.
 */
public final class HnsBridgeHandler {

    private HnsBridgeHandler() {
    }

    /**
     * Fires the typed {@link HnsScriptingRegisterEvent} on the NeoForge event bus during common setup.
     */
    public static void dispatchTypedRegistrationEvent() {
        NeoForge.EVENT_BUS.post(new HnsScriptingRegisterEvent());
    }

    /**
     * Handles incoming {@link InterModProcessEvent} messages sent by external mods without hard dependencies.
     *
     * @param event The NeoForge IMC processing event.
     */
    public static void onInterModProcess(final InterModProcessEvent event) {
        if (event == null) {
            return;
        }
        HnsInterModBridgeManager.processMessages(event.getIMCStream());
    }
}
