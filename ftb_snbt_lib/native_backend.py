import ctypes
import json
import os
import atexit

from .tag import *
from .tag import ByteArray, IntArray, LongArray

# Try to locate the shared library next to this package
LIB_DIR = os.path.join(os.path.dirname(__file__), "lib")
LIB_CANDIDATES = [
    os.path.join(LIB_DIR, "libsnbt_native.so"),
    os.path.join(LIB_DIR, "snbt_native.so"),
    os.path.join(LIB_DIR, "snbt_native.dylib"),
    os.path.join(LIB_DIR, "snbt_native.dll"),
]

_lib = None
for path in LIB_CANDIDATES:
    if os.path.exists(path):
        _lib = ctypes.CDLL(path)
        break

if _lib is None:
    raise RuntimeError("Native SNBT library not found. Expected one of: " + ", ".join(LIB_CANDIDATES))

# --- Graal isolate/thread setup ---

# Load dynamic isolate API from the same library (Graal exposes these symbols)
# graal_create_isolate(graal_create_isolate_params_t*, graal_isolate_t**, graal_isolatethread_t**)
_graal_create_isolate = _lib.graal_create_isolate
_graal_create_isolate.argtypes = [ctypes.c_void_p, ctypes.POINTER(ctypes.c_void_p), ctypes.POINTER(ctypes.c_void_p)]
_graal_create_isolate.restype = ctypes.c_int

_graal_tear_down_isolate = _lib.graal_tear_down_isolate
_graal_tear_down_isolate.argtypes = [ctypes.c_void_p]
_graal_tear_down_isolate.restype = ctypes.c_int

_isolate = ctypes.c_void_p()
_isolate_thread = ctypes.c_void_p()

res = _graal_create_isolate(None, ctypes.byref(_isolate), ctypes.byref(_isolate_thread))
if res != 0:
    raise RuntimeError(f"graal_create_isolate failed with code {res}")

# Native SNBT functions use the dynamic isolate thread as first parameter
_lib.snbt_canonicalize.argtypes = [ctypes.c_void_p, ctypes.c_char_p]
_lib.snbt_canonicalize.restype = ctypes.c_void_p

_lib.snbt_to_json.argtypes = [ctypes.c_void_p, ctypes.c_char_p]
_lib.snbt_to_json.restype = ctypes.c_void_p

_lib.json_to_snbt.argtypes = [ctypes.c_void_p, ctypes.c_char_p]
_lib.json_to_snbt.restype = ctypes.c_void_p

_lib.snbt_free_string.argtypes = [ctypes.c_void_p, ctypes.c_void_p]
_lib.snbt_free_string.restype = None


def _call_and_parse(func, s: str) -> dict:
    data = s.encode("utf-8")
    res_ptr = func(_isolate_thread, data)
    if not res_ptr:
        raise RuntimeError("Null pointer from native SNBT")
    try:
        res = ctypes.cast(res_ptr, ctypes.c_char_p).value.decode("utf-8")
    finally:
        # Ensure we always free the native-allocated string
        _lib.snbt_free_string(_isolate_thread, res_ptr)
    obj = json.loads(res)
    if not obj.get("ok", False):
        raise ValueError(obj.get("error", "Unknown SNBT error"))
    return obj


def loads(s: str) -> Compound:
    obj = _call_and_parse(_lib.snbt_to_json, s)
    return json_to_tag(json.loads(obj["value"]))


def dumps(tag: Base, comma_sep: bool = False) -> str:
    # comma_sep 暂不在 Java 侧实现；可以未来扩展
    json_obj = tag_to_json(tag)
    obj = _call_and_parse(_lib.json_to_snbt, json.dumps(json_obj))
    return obj["value"] + "\n"


def json_to_tag(node) -> Base:
    t = node["type"]
    v = node.get("value")
    if t == "compound":
        return Compound({k: json_to_tag(vv) for k, vv in v.items()})
    if t == "list":
        return List([json_to_tag(x) for x in v])
    if t == "byte_array":
        return ByteArray(v)
    if t == "int_array":
        return IntArray(v)
    if t == "long_array":
        return LongArray(v)
    if t == "byte":
        return Byte(v)
    if t == "short":
        return Short(v)
    if t == "int":
        return Integer(v)
    if t == "long":
        return Long(v)
    if t == "float":
        return Float(v)
    if t == "double":
        return Double(v)
    if t == "bool":
        return Bool(v)
    if t == "string":
        return String(v)
    if t == "end":
        return Compound()  # represent end as empty? (shouldn't appear at root)
    raise ValueError(f"Unsupported type: {t}")


def tag_to_json(tag: Base):
    if isinstance(tag, Compound):
        return {
            "type": "compound",
            "value": {k: tag_to_json(v) for k, v in tag.items()},
        }
    if isinstance(tag, List):
        return {
            "type": "list",
            "value": [tag_to_json(v) for v in tag],
        }
    if isinstance(tag, ByteArray):
        return {"type": "byte_array", "value": list(map(int, tag))}
    if isinstance(tag, IntArray):
        return {"type": "int_array", "value": list(map(int, tag))}
    if isinstance(tag, LongArray):
        return {"type": "long_array", "value": list(map(int, tag))}
    if isinstance(tag, Byte):
        return {"type": "byte", "value": int(tag)}
    if isinstance(tag, Short):
        return {"type": "short", "value": int(tag)}
    if isinstance(tag, Integer):
        return {"type": "int", "value": int(tag)}
    if isinstance(tag, Long):
        return {"type": "long", "value": int(tag)}
    if isinstance(tag, Float):
        return {"type": "float", "value": float(tag)}
    if isinstance(tag, Double):
        return {"type": "double", "value": float(tag)}
    if isinstance(tag, Bool):
        return {"type": "bool", "value": bool(tag)}
    if isinstance(tag, String):
        return {"type": "string", "value": str(tag)}
    raise TypeError(f"Unsupported tag type: {type(tag)}")

# Ensure isolate is torn down on interpreter exit
@atexit.register
def _shutdown_native_backend():
    try:
        if _isolate_thread:
            _graal_tear_down_isolate(_isolate_thread)
    except Exception:
        pass
