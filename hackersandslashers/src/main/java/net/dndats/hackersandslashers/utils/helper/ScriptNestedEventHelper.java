package net.dndats.hackersandslashers.utils.helper;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.dndats.hackersandslashers.HackersAndSlashers;
import net.dndats.hnscript.exception.HnsParseException;
import net.dndats.hnscript.scripting.ast.ScriptEventBlock;
import net.dndats.hnscript.scripting.events.CombatEventTrigger;
import net.dndats.hnscript.scripting.events.ScriptEventCapability;
import net.dndats.hnscript.scripting.parser.HnsExtensionParser;
import net.dndats.hnscript.scripting.parser.ScriptStatementParser;
import net.dndats.hnscript.scripting.parser.ScriptSymbolTable;
import net.dndats.hnscript.utils.helper.CombatEventParser;

import java.util.HashMap;
import java.util.Map;

public final class ScriptNestedEventHelper {

    private ScriptNestedEventHelper() {
    }

    public static void parseNestedEvents(
            JsonObject eventsObj,
            Map<String, Map<String, JsonObject>> eventsOut,
            Map<String, ScriptEventBlock> eventBlocksOut
    ) {
        if (eventsObj == null) {
            return;
        }
        for (String eventName : eventsObj.keySet()) {
            JsonElement eventElem = eventsObj.get(eventName);
            if (eventElem == null || !eventElem.isJsonObject()) {
                continue;
            }
            JsonObject eventActionsObj = eventElem.getAsJsonObject();
            Map<String, JsonObject> actions = new HashMap<>();
            String hnsSource = null;
            int hnsLine = 1;
            int hnsCol = 1;
            Map<String, String> serializedSymbols = new HashMap<>();

            for (String actionName : eventActionsObj.keySet()) {
                JsonElement actionElem = eventActionsObj.get(actionName);
                if (actionElem == null) {
                    continue;
                }
                switch (actionName) {
                    case HnsExtensionParser.HNS_EVENT_SOURCE_KEY -> {
                        if (actionElem.isJsonPrimitive()) {
                            hnsSource = actionElem.getAsString();
                        }
                    }
                    case HnsExtensionParser.HNS_EVENT_LINE_KEY -> {
                        if (actionElem.isJsonPrimitive()) {
                            hnsLine = actionElem.getAsInt();
                        }
                    }
                    case HnsExtensionParser.HNS_EVENT_COL_KEY -> {
                        if (actionElem.isJsonPrimitive()) {
                            hnsCol = actionElem.getAsInt();
                        }
                    }
                    case HnsExtensionParser.HNS_EVENT_SYMBOLS_KEY -> {
                        if (actionElem.isJsonObject()) {
                            JsonObject symObj = actionElem.getAsJsonObject();
                            for (String varName : symObj.keySet()) {
                                JsonElement kindElem = symObj.get(varName);
                                if (kindElem != null && kindElem.isJsonPrimitive()) {
                                    serializedSymbols.put(varName, kindElem.getAsString());
                                }
                            }
                        }
                    }
                    default -> {
                        if (actionElem.isJsonObject()) {
                            actions.put(actionName, actionElem.getAsJsonObject());
                        }
                    }
                }
            }

            eventsOut.put(eventName, actions);
            if (hnsSource != null) {
                try {
                    CombatEventTrigger trigger = CombatEventParser.parse(eventName);
                    ScriptSymbolTable symbolTable = ScriptSymbolTable.fromSerializedKinds(serializedSymbols);
                    ScriptEventBlock compiled = ScriptStatementParser.parseEventBlock(
                            hnsSource, hnsLine, hnsCol, trigger, ScriptEventCapability.BIDIRECTIONAL, symbolTable
                    );
                    eventBlocksOut.put(eventName, compiled);
                } catch (HnsParseException e) {
                    HackersAndSlashers.LOGGER.error("Failed to compile nested event '{}': {}", eventName, e.getMessage());
                }
            }
        }
    }
}
