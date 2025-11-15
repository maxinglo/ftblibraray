import ctypes
from pathlib import Path

# 1. 加载 so 文件
# 假定 so 就在同目录下，可按需修改
lib_path = Path(__file__).with_name("libsnbt.so")
lib = ctypes.CDLL(str(lib_path))

# 2. 声明函数签名
# 所有函数都形如:
# CCharPointer f(IsolateThread thread, CCharPointer input);
# 所以我们在 Python 里：restype=ctypes.c_char_p
lib.snbt_canonicalize.argtypes = [ctypes.c_void_p, ctypes.c_char_p]
lib.snbt_canonicalize.restype = ctypes.c_char_p

lib.snbt_to_json.argtypes = [ctypes.c_void_p, ctypes.c_char_p]
lib.snbt_to_json.restype = ctypes.c_char_p

lib.json_to_snbt.argtypes = [ctypes.c_void_p, ctypes.c_char_p]
lib.json_to_snbt.restype = ctypes.c_char_p

# free 函数（你的实现是 no-op，但声明一下更严谨）
lib.snbt_free_string.argtypes = [ctypes.c_void_p, ctypes.c_char_p]
lib.snbt_free_string.restype = None

# 3. GraalVM isolate 的线程参数
# 你没有提供 isolate create 的 CEntryPoint，意味着 isolate 在默认 context 下创建
# 所以传 NULL 即可
NULL = ctypes.c_void_p(0)


def test_canonicalize():
    snbt = '{a:1,b:2}'
    ret = lib.snbt_canonicalize(NULL, snbt.encode("utf-8"))
    out = ctypes.string_at(ret).decode("utf-8")
    print("canonicalize:", out)


def test_snbt_to_json():
    snbt = '{foo:123b, bar:"text"}'
    ret = lib.snbt_to_json(NULL, snbt.encode("utf-8"))
    out = ctypes.string_at(ret).decode("utf-8")
    print("snbt_to_json:", out)


def test_json_to_snbt():
    json_str = '{"type":"compound","value":{"a":{"type":"int","value":5}}}'
    ret = lib.json_to_snbt(NULL, json_str.encode("utf-8"))
    out = ctypes.string_at(ret).decode("utf-8")
    print("json_to_snbt:", out)


if __name__ == "__main__":
    print("=== TEST: canonicalize ===")
    test_canonicalize()
    print("\n=== TEST: snbt_to_json ===")
    test_snbt_to_json()
    print("\n=== TEST: json_to_snbt ===")
    test_json_to_snbt()
