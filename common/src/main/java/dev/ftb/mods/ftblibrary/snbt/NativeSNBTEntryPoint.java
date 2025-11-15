package dev.ftb.mods.ftblibrary.snbt;

import org.graalvm.nativeimage.IsolateThread;
import org.graalvm.nativeimage.c.function.CEntryPoint;
import org.graalvm.nativeimage.c.type.CCharPointer;
import org.graalvm.nativeimage.c.type.CTypeConversion;

public final class NativeSNBTEntryPoint {
    private NativeSNBTEntryPoint() {}

    private static CCharPointer toCString(String s) {
        try (CTypeConversion.CCharPointerHolder holder = CTypeConversion.toCString(s)) {
            return holder.get();
        }
    }

    @CEntryPoint(name = "snbt_canonicalize")
    public static CCharPointer snbtCanonicalize(IsolateThread thread, CCharPointer input) {
        String in = CTypeConversion.toJavaString(input);
        String resultJson = NativeSNBTApi.canonicalize(in);
        return toCString(resultJson);
    }

    @CEntryPoint(name = "snbt_to_json")
    public static CCharPointer snbtToJson(IsolateThread thread, CCharPointer input) {
        String in = CTypeConversion.toJavaString(input);
        String resultJson = NativeSNBTApi.snbtToJson(in);
        return toCString(resultJson);
    }

    @CEntryPoint(name = "json_to_snbt")
    public static CCharPointer jsonToSnbt(IsolateThread thread, CCharPointer input) {
        String in = CTypeConversion.toJavaString(input);
        String resultJson = NativeSNBTApi.jsonToSnbt(in);
        return toCString(resultJson);
    }

    @CEntryPoint(name = "snbt_free_string")
    public static void snbtFreeString(IsolateThread thread, CCharPointer ptr) {
        // no-op: pointers returned by toCString are managed by the runtime, callers should copy if needed
    }
}
