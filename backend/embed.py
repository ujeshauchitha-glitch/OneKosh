"""The ONLY place OneKosh calls a model: BharatGen Param 2 Embedding.

embed(texts, purpose) -> L2-normalised numpy array (n, dim)

* batches requests, retries, and caches every vector on disk (cache.db), so
  the app keeps working from cache after the API closes;
* logs every call to the model_calls table (purpose, count, cache hits, ms);
* for user-content purposes, logs a short masked sample to sent_log
  ("What left your phone").
"""
import hashlib
import os
import sqlite3
import threading
import time

import httpx
import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))


def _load_env():
    env = {}
    path = os.path.join(HERE, ".env")
    if os.path.exists(path):
        for line in open(path, encoding="utf-8"):
            line = line.strip()
            if line and not line.startswith("#") and "=" in line:
                k, v = line.split("=", 1)
                env[k.strip()] = v.strip()
    env.update({k: v for k, v in os.environ.items() if k.startswith(("PARAM_", "ONEKOSH_"))})
    return env


ENV = _load_env()
API_URL = ENV.get("PARAM_API_URL", "https://api-3cf4b59f.bharatgen.com/v1/embeddings")
API_KEY = ENV.get("PARAM_API_KEY", "")
MODEL = ENV.get("PARAM_MODEL", "param2-embedding")
BATCH = 64
USER_PURPOSES = {"msg", "merchant", "item_text", "query", "problem", "rule", "card"}

_lock = threading.Lock()
_db = sqlite3.connect(os.path.join(HERE, "cache.db"), check_same_thread=False)
_db.execute("CREATE TABLE IF NOT EXISTS vec (k TEXT PRIMARY KEY, v BLOB)")
_db.execute("CREATE TABLE IF NOT EXISTS model_calls (ts REAL, purpose TEXT, n INT, cache_hits INT, ms INT)")
_db.execute("CREATE TABLE IF NOT EXISTS sent_log (ts REAL, purpose TEXT, n INT, sample TEXT)")
_db.commit()
_mem = {}


class ParamUnavailable(RuntimeError):
    """Raised when a text is not cached and the Param 2 API can't be reached."""


def _key(text):
    return hashlib.sha1((MODEL + "\x00" + text).encode("utf-8")).hexdigest()


def _get_cached(keys):
    out = {}
    missing = [k for k in keys if k not in _mem]
    for i in range(0, len(missing), 500):
        part = missing[i:i + 500]
        q = "SELECT k, v FROM vec WHERE k IN (%s)" % ",".join("?" * len(part))
        for k, v in _db.execute(q, part):
            _mem[k] = np.frombuffer(v, dtype=np.float32)
    for k in keys:
        if k in _mem:
            out[k] = _mem[k]
    return out


def _call_api(texts):
    if not API_KEY:
        raise ParamUnavailable("PARAM_API_KEY is not set")
    last = None
    for attempt in range(4):
        try:
            r = httpx.post(API_URL, headers={"Authorization": "Bearer " + API_KEY},
                           json={"model": MODEL, "input": texts}, timeout=90)
            if r.status_code == 200:
                data = sorted(r.json()["data"], key=lambda d: d["index"])
                return [np.asarray(d["embedding"], dtype=np.float32) for d in data]
            last = f"HTTP {r.status_code}: {r.text[:200]}"
            if r.status_code in (400, 401, 403):
                break
        except httpx.HTTPError as e:  # network problem
            last = str(e)
        time.sleep(1.5 * (attempt + 1))
    raise ParamUnavailable(last or "Param 2 API unavailable")


def embed(texts, purpose):
    """Return an (n, dim) array of unit vectors for `texts`, using the cache first."""
    texts = [t if t.strip() else "(empty)" for t in texts]
    t0 = time.time()
    keys = [_key(t) for t in texts]
    with _lock:
        cached = _get_cached(set(keys))
        todo = []
        seen = set()
        for t, k in zip(texts, keys):
            if k not in cached and k not in seen:
                todo.append((t, k))
                seen.add(k)
        for i in range(0, len(todo), BATCH):
            chunk = todo[i:i + BATCH]
            vecs = _call_api([t for t, _ in chunk])
            for (t, k), v in zip(chunk, vecs):
                v = v / (np.linalg.norm(v) or 1.0)
                cached[k] = v
                _mem[k] = v
                _db.execute("INSERT OR REPLACE INTO vec VALUES (?, ?)", (k, v.astype(np.float32).tobytes()))
        ms = int((time.time() - t0) * 1000)
        _db.execute("INSERT INTO model_calls VALUES (?,?,?,?,?)", (time.time(), purpose, len(texts), len(texts) - len(todo), ms))
        if todo and purpose in USER_PURPOSES:
            _db.execute("INSERT INTO sent_log VALUES (?,?,?,?)", (time.time(), purpose, len(todo), todo[0][0][:160]))
        _db.commit()
    if not texts:
        return np.zeros((0, 2048), dtype=np.float32)
    return np.stack([cached[k] for k in keys])


def embed_one(text, purpose):
    return embed([text], purpose)[0]


def is_cached(text):
    return bool(_get_cached({_key(text)}))


def call_stats():
    rows = _db.execute("SELECT purpose, COUNT(*), SUM(n), SUM(cache_hits), SUM(ms) FROM model_calls GROUP BY purpose").fetchall()
    return [{"purpose": p, "calls": c, "texts": n, "cache_hits": h, "ms": ms} for p, c, n, h, ms in rows]


def sent_log(limit=50):
    rows = _db.execute("SELECT ts, purpose, n, sample FROM sent_log ORDER BY ts DESC LIMIT ?", (limit,)).fetchall()
    return [{"ts": ts, "purpose": p, "n": n, "sample": s} for ts, p, n, s in rows]


def clear_sent_log():
    with _lock:
        _db.execute("DELETE FROM sent_log")
        _db.commit()
