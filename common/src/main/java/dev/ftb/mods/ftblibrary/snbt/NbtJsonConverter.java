package dev.ftb.mods.ftblibrary.snbt;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.*;

import java.util.Map;

/**
 * Convert between Minecraft NBT (CompoundTag etc.) and a JSON schema that matches ftb_snbt_lib.tag.
 */
public final class NbtJsonConverter {
    private NbtJsonConverter() {}

    public static String toJsonString(CompoundTag root) {
        JsonObject obj = toJson(root);
        return obj.toString();
    }

    public static JsonObject toJson(CompoundTag root) {
        JsonObject out = new JsonObject();
        out.addProperty("type", "compound");
        JsonObject val = new JsonObject();
        SNBTCompoundTag snbtRoot = root instanceof SNBTCompoundTag s ? s : null;
        for (String key : root.keySet()) {
            Tag t = root.get(key);
            if (snbtRoot != null) {
                var props = snbtRoot.getProperties(key);
                if (props != null && (props.valueType == SNBTTagProperties.TYPE_TRUE || props.valueType == SNBTTagProperties.TYPE_FALSE)) {
                    JsonObject obj = new JsonObject();
                    obj.addProperty("type", "bool");
                    obj.addProperty("value", props.valueType == SNBTTagProperties.TYPE_TRUE);
                    val.add(key, obj);
                    continue;
                }
            }
            val.add(key, toJsonValue(t));
        }
        out.add("value", val);
        return out;
    }

    private static JsonElement toJsonValue(Tag t) {
        if (t == null || t instanceof EndTag) {
            JsonObject o = new JsonObject();
            o.addProperty("type", "end");
            o.addProperty("value", (String) null);
            return o;
        }
        switch (t) {
            case CompoundTag c -> {
                JsonObject obj = new JsonObject();
                obj.addProperty("type", "compound");
                JsonObject val = new JsonObject();
                SNBTCompoundTag snbt = c instanceof SNBTCompoundTag s ? s : null;
                for (String key : c.keySet()) {
                    Tag sub = c.get(key);
                    if (snbt != null) {
                        var props = snbt.getProperties(key);
                        if (props != null && (props.valueType == SNBTTagProperties.TYPE_TRUE || props.valueType == SNBTTagProperties.TYPE_FALSE)) {
                            JsonObject boolObj = new JsonObject();
                            boolObj.addProperty("type", "bool");
                            boolObj.addProperty("value", props.valueType == SNBTTagProperties.TYPE_TRUE);
                            val.add(key, boolObj);
                            continue;
                        }
                    }
                    val.add(key, toJsonValue(sub));
                }
                obj.add("value", val);
                return obj;
            }
            case ListTag list -> {
                JsonObject obj = new JsonObject();
                obj.addProperty("type", "list");
                JsonArray arr = new JsonArray();
                for (Tag it : list) arr.add(toJsonValue(it));
                obj.add("value", arr);
                return obj;
            }
            case ByteArrayTag ba -> {
                JsonObject obj = new JsonObject();
                obj.addProperty("type", "byte_array");
                JsonArray arr = new JsonArray();
                for (byte b : ba.getAsByteArray()) arr.add((int)b);
                obj.add("value", arr);
                return obj;
            }
            case IntArrayTag ia -> {
                JsonObject obj = new JsonObject();
                obj.addProperty("type", "int_array");
                JsonArray arr = new JsonArray();
                for (int i : ia.getAsIntArray()) arr.add(i);
                obj.add("value", arr);
                return obj;
            }
            case LongArrayTag la -> {
                JsonObject obj = new JsonObject();
                obj.addProperty("type", "long_array");
                JsonArray arr = new JsonArray();
                for (long l : la.getAsLongArray()) arr.add(l);
                obj.add("value", arr);
                return obj;
            }
            case StringTag s -> {
                JsonObject obj = new JsonObject();
                obj.addProperty("type", "string");
                obj.addProperty("value", s.asString().orElse(""));
                return obj;
            }
            case NumericTag n -> {
                return numericToJson(n);
            }
            default -> {
                JsonObject obj = new JsonObject();
                obj.addProperty("type", "unknown");
                obj.addProperty("value", t.toString());
                return obj;
            }
        }
    }

    private static JsonElement numericToJson(NumericTag n) {
        JsonObject obj = new JsonObject();
        if (n instanceof ByteTag) {
            obj.addProperty("type", "byte");
            obj.addProperty("value", n.asByte().orElse((byte)0));
        } else if (n instanceof ShortTag) {
            obj.addProperty("type", "short");
            obj.addProperty("value", n.asShort().orElse((short)0));
        } else if (n instanceof IntTag) {
            obj.addProperty("type", "int");
            obj.addProperty("value", n.asInt().orElse(0));
        } else if (n instanceof LongTag) {
            obj.addProperty("type", "long");
            obj.addProperty("value", n.asLong().orElse(0L));
        } else if (n instanceof FloatTag) {
            obj.addProperty("type", "float");
            obj.addProperty("value", n.asFloat().orElse(0.0f));
        } else if (n instanceof DoubleTag) {
            obj.addProperty("type", "double");
            obj.addProperty("value", n.asDouble().orElse(0.0d));
        }
        return obj;
    }

    public static CompoundTag fromJsonString(String json) {
        JsonElement el = JsonParser.parseString(json);
        if (!el.isJsonObject()) throw new IllegalArgumentException("Root must be object");
        return fromJsonObject(el.getAsJsonObject());
    }

    private static CompoundTag fromJsonObject(JsonObject obj) {
        String type = obj.getAsJsonPrimitive("type").getAsString();
        if (!"compound".equals(type)) {
            throw new IllegalArgumentException("Root must be compound type");
        }
        JsonObject val = obj.getAsJsonObject("value");
        SNBTCompoundTag root = new SNBTCompoundTag();
        for (Map.Entry<String, JsonElement> e : val.entrySet()) {
            Tag t = fromJsonValue(e.getValue());
            // preserve bool semantics by setting properties on SNBTCompoundTag
            JsonObject vobj = e.getValue().getAsJsonObject();
            String vtype = vobj.getAsJsonPrimitive("type").getAsString();
            if ("bool".equals(vtype)) {
                boolean b = vobj.get("value").getAsBoolean();
                root.getOrCreateProperties(e.getKey()).valueType = b ? SNBTTagProperties.TYPE_TRUE : SNBTTagProperties.TYPE_FALSE;
                t = b ? ByteTag.valueOf((byte)1) : ByteTag.valueOf((byte)0);
            }
            root.put(e.getKey(), t);
        }
        return root;
    }

    private static Tag fromJsonValue(JsonElement el) {
        JsonObject obj = el.getAsJsonObject();
        String type = obj.getAsJsonPrimitive("type").getAsString();
        JsonElement v = obj.get("value");
        switch (type) {
            case "compound" -> {
                JsonObject m = v.getAsJsonObject();
                SNBTCompoundTag tag = new SNBTCompoundTag();
                for (Map.Entry<String, JsonElement> e : m.entrySet()) {
                    Tag sub = fromJsonValue(e.getValue());
                    JsonObject vobj = e.getValue().getAsJsonObject();
                    String vtype = vobj.getAsJsonPrimitive("type").getAsString();
                    if ("bool".equals(vtype)) {
                        boolean b = vobj.get("value").getAsBoolean();
                        tag.getOrCreateProperties(e.getKey()).valueType = b ? SNBTTagProperties.TYPE_TRUE : SNBTTagProperties.TYPE_FALSE;
                        sub = b ? ByteTag.valueOf((byte)1) : ByteTag.valueOf((byte)0);
                    }
                    tag.put(e.getKey(), sub);
                }
                return tag;
            }
            case "list" -> {
                ListTag list = new ListTag();
                for (JsonElement it : v.getAsJsonArray()) {
                    list.add(fromJsonValue(it));
                }
                return list;
            }
            case "byte_array" -> {
                JsonArray arr = v.getAsJsonArray();
                byte[] bytes = new byte[arr.size()];
                for (int i = 0; i < arr.size(); i++) bytes[i] = (byte) arr.get(i).getAsInt();
                return new ByteArrayTag(bytes);
            }
            case "int_array" -> {
                JsonArray arr = v.getAsJsonArray();
                int[] ints = new int[arr.size()];
                for (int i = 0; i < arr.size(); i++) ints[i] = arr.get(i).getAsInt();
                return new IntArrayTag(ints);
            }
            case "long_array" -> {
                JsonArray arr = v.getAsJsonArray();
                long[] longs = new long[arr.size()];
                for (int i = 0; i < arr.size(); i++) longs[i] = arr.get(i).getAsLong();
                return new LongArrayTag(longs);
            }
            case "string" -> {
                return StringTag.valueOf(v.getAsString());
            }
            case "byte" -> {
                return ByteTag.valueOf((byte) v.getAsInt());
            }
            case "short" -> {
                return ShortTag.valueOf((short) v.getAsInt());
            }
            case "int" -> {
                return IntTag.valueOf(v.getAsInt());
            }
            case "long" -> {
                return LongTag.valueOf(v.getAsLong());
            }
            case "float" -> {
                return FloatTag.valueOf(v.getAsFloat());
            }
            case "double" -> {
                return DoubleTag.valueOf(v.getAsDouble());
            }
            case "bool" -> {
                boolean b = v.getAsBoolean();
                return b ? ByteTag.valueOf((byte)1) : ByteTag.valueOf((byte)0);
            }
            case "end" -> {
                return EndTag.INSTANCE;
            }
            default -> throw new IllegalArgumentException("Unsupported type: " + type);
        }
    }
}
