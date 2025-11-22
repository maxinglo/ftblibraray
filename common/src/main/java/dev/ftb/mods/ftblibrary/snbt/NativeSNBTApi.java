package dev.ftb.mods.ftblibrary.snbt;

import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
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

    // New file-based conversion APIs
    public static String nbtFileToSnbt(String filePath) {
        try {
            CompoundTag tag = readNbtAutoCompressed(Path.of(filePath));
            List<String> outLines = SNBT.writeLines(tag);
            return ok(String.join("\n", outLines));
        } catch (Exception e) {
            return error(e);
        }
    }

    public static String nbtFileToJson(String filePath) {
        try {
            CompoundTag tag = readNbtAutoCompressed(Path.of(filePath));
            String json = NbtJsonConverter.toJsonString(tag);
            return ok(json);
        } catch (Exception e) {
            return error(e);
        }
    }

    public static String snbtToNbtFile(String snbt, String outFilePath) {
        try {
            List<String> lines = snbt.lines().toList();
            SNBTCompoundTag root = SNBT.readLines(lines);
            writeNbtAutoCompressed(root, Path.of(outFilePath));
            return ok(outFilePath);
        } catch (Exception e) {
            return error(e);
        }
    }

    public static String jsonToNbtFile(String json, String outFilePath) {
        try {
            CompoundTag tag = NbtJsonConverter.fromJsonString(json);
            writeNbtAutoCompressed(tag, Path.of(outFilePath));
            return ok(outFilePath);
        } catch (Exception e) {
            return error(e);
        }
    }

    private static CompoundTag readNbtAutoCompressed(Path path) throws IOException {
        // Detect gzip by magic bytes 0x1F 0x8B
        boolean compressed;
        try (InputStream is = Files.newInputStream(path)) {
            int b1 = is.read();
            int b2 = is.read();
            compressed = b1 == 0x1F && b2 == 0x8B;
        }
        if (compressed) {
            try (InputStream is = Files.newInputStream(path)) {
                return NbtIo.readCompressed(is, NbtAccounter.unlimitedHeap());
            }
        } else {
            return NbtIo.read(path);
        }
    }

    private static void writeNbtAutoCompressed(CompoundTag tag, Path path) throws IOException {
        boolean compressed = hasCompressedExtension(path.getFileName().toString());
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        if (compressed) {
            try (OutputStream os = Files.newOutputStream(path)) {
                NbtIo.writeCompressed(tag, os);
            }
        } else {
            NbtIo.write(tag, path);
        }
    }

    private static boolean hasCompressedExtension(String name) {
        String lower = name.toLowerCase();
        return lower.endsWith(".nbt") || lower.endsWith(".dat") || lower.endsWith(".gz");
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
