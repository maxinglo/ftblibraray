This package can use a native SNBT backend built from the Java SNBT implementation in FTB-Library via GraalVM Native Image.

Build steps (Linux):

1. Ensure GraalVM is installed (JDK 25):
   /home/maxing/.jdks/graalvm-jdk-25.0.1+8.1

2. Build the native shared library:
   ./gradlew :snbt-native:nativeImage

3. Copy the produced shared library to ftb_snbt_lib/lib (optional helper task can be added):
   cp snbt-native/snbt_native.so ftb_snbt_lib/lib/libsnbt_native.so

4. In Python, ftb_snbt_lib will try to load the native backend automatically; if not present it will fallback to the pure Python PLY implementation.

Notes:
- Functions exposed via C ABI are JSON-wrapped; see native_backend.py for details.
- On errors, functions return {"ok": false, "error": "..."} JSON.
- The JSON schema maps NBT types to ftb_snbt_lib.tag types.

