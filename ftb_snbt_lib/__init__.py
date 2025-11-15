from .tag import *
# Prefer native backend if available; fallback to pure Python parser/writer
try:
    from .native_backend import loads, dumps
    def load(fp):
        return loads(fp.read())
    def dump(tag, fp, comma_sep: bool = False):
        fp.write(dumps(tag, comma_sep=comma_sep))
except Exception:
    from .parse import *
    from .write import *

__version__ = '0.4.0'
__all__ = ['parse', 'tag', 'write']