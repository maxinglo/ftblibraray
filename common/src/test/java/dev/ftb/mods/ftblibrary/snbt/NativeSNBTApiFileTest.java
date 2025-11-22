package dev.ftb.mods.ftblibrary.snbt;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

public class NativeSNBTApiFileTest {
    @Test
    void testNbtFileRoundTrip() throws Exception {
        // Build a simple SNBT string via existing builder
        SNBTCompoundTag tag = new SNBTCompoundTag();
        tag.putInt("a", 1);
        tag.putString("b", "text");
        String snbt = String.join("\n", SNBT.writeLines(tag));

        Path tempDir = Files.createTempDirectory("snbt_file_test");
        Path compressedOut = tempDir.resolve("test.dat"); // triggers compressed write
        Path uncompressedOut = tempDir.resolve("test.raw");

        // Write SNBT -> compressed NBT
        String res1 = NativeSNBTApi.snbtToNbtFile(snbt, compressedOut.toString());
        assertTrue(resOk(res1), () -> "snbtToNbtFile compressed ok failed: " + res1);

        // Produce JSON object string directly (not via wrapper value) for NBT writing
        String jsonObject = NbtJsonConverter.toJsonString(tag);
        String res2 = NativeSNBTApi.jsonToNbtFile(jsonObject, uncompressedOut.toString());
        assertTrue(resOk(res2), () -> "jsonToNbtFile uncompressed ok failed: " + res2 + " input=" + jsonObject);

        // Read back compressed -> SNBT
        String backSnbt = NativeSNBTApi.nbtFileToSnbt(compressedOut.toString());
        assertTrue(resOk(backSnbt), () -> "nbtFileToSnbt compressed ok failed: " + backSnbt);
        String backSnbtValue = extractValue(backSnbt);
        assertTrue(backSnbtValue.contains("a: 1"), () -> "back SNBT missing int field: " + backSnbtValue);

        // Read back uncompressed -> JSON
        String backJson = NativeSNBTApi.nbtFileToJson(uncompressedOut.toString());
        assertTrue(resOk(backJson), () -> "nbtFileToJson uncompressed ok failed: " + backJson);
        String backJsonValue = extractValue(backJson);
        JsonObject parsed = JsonParser.parseString(backJsonValue).getAsJsonObject();
        JsonObject valueObj = parsed.getAsJsonObject("value");
        JsonObject aObj = valueObj.getAsJsonObject("a");
        assertEquals("int", aObj.get("type").getAsString(), "field a type");
        assertEquals(1, aObj.get("value").getAsInt(), "field a value");
    }

    private boolean resOk(String json) {
        JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
        return obj.get("ok").getAsBoolean() && obj.has("value");
    }

    private String extractValue(String json) {
        JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
        return obj.get("value").getAsString(); // already unescaped
    }
}
