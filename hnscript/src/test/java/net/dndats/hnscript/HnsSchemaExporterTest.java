package net.dndats.hnscript;

import com.google.gson.JsonObject;
import net.dndats.hnscript.scripting.reflection.HnsSchemaExporter;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

public class HnsSchemaExporterTest {

    @Test
    @DisplayName("HnsSchemaExporter exports objects, events, actions, libraries, and builtins cleanly")
    public void testSchemaExport() throws Exception {
        JsonObject schema = HnsSchemaExporter.buildSchemaJson();
        Assertions.assertEquals("1.0", schema.get("version").getAsString());
        Assertions.assertTrue(schema.has("objects"));
        Assertions.assertTrue(schema.has("events"));
        Assertions.assertTrue(schema.has("actions"));
        Assertions.assertTrue(schema.has("libraries"));
        Assertions.assertTrue(schema.has("builtins"));

        JsonObject objects = schema.getAsJsonObject("objects");
        Assertions.assertTrue(objects.has("event_emitter"));

        Assertions.assertTrue(schema.get("actions").isJsonObject());
        JsonObject builtins = schema.getAsJsonObject("builtins");
        Assertions.assertTrue(builtins.has("clamp"));
        Assertions.assertTrue(builtins.has("min"));

        JsonObject libraries = schema.getAsJsonObject("libraries");
        Assertions.assertTrue(libraries.has("entity"));
        Assertions.assertTrue(libraries.has("time"));

        Path tempOut = Files.createTempFile("hnscript-schema-test", ".json");
        try {
            HnsSchemaExporter.exportToFile(tempOut);
            Assertions.assertTrue(Files.size(tempOut) > 100);
        } finally {
            Files.deleteIfExists(tempOut);
        }
    }
}
