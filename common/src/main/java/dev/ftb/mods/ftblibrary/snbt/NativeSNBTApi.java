package dev.ftb.mods.ftblibrary.snbt;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Minimal Java facade to expose SNBT parse/write via simple string-based API.
 * All functions return a JSON object string: {"ok": true, "value": ...} or {"ok": false, "error": ...}
 */
public final class NativeSNBTApi {
    static {
        // Silence Log4j2 internal status logger to avoid noisy pattern errors in native-image context
        System.setProperty("log4j2.StatusLogger.level", "OFF");
    }

    private static final Gson GSON = new Gson();

    private NativeSNBTApi() {}

    public static String canonicalize(String snbt) {
        try {
            List<String> lines = snbt.lines().toList();
            SNBTCompoundTag root = SNBT.readLines(lines);
            List<String> outLines = SNBT.writeLines(root);
            String result = String.join("\n", outLines);
            return ok(result);
        } catch (Exception e) {
            return error(e);
        }
    }

    public static String snbtToJson(String snbt) {
        try {
            List<String> lines = snbt.lines().toList();
            SNBTCompoundTag root = SNBT.readLines(lines);
            String json = NbtJsonConverter.toJsonString(root);
            return ok(json);
        } catch (Exception e) {
            return error(e);
        }
    }

    public static String jsonToSnbt(String json) {
        try {
            CompoundTag tag = NbtJsonConverter.fromJsonString(json);
            List<String> outLines = SNBT.writeLines(tag);
            String result = String.join("\n", outLines);
            return ok(result);
        } catch (Exception e) {
            return error(e);
        }
    }

    private static String ok(String value) {
        JsonObject obj = new JsonObject();
        obj.addProperty("ok", true);
        obj.addProperty("value", value);
        return obj.toString();
    }

    private static String error(Exception e) {
        JsonObject obj = new JsonObject();
        obj.addProperty("ok", false);
        obj.addProperty("error", e.toString());
        return obj.toString();
    }
}
