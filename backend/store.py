"""Small SQLite store for what the user decides: answers, rules, settings,
consents, pasted messages. Everything else is recomputed from the feed."""
import json
import os
import sqlite3
import threading
import time

from cryptography.fernet import Fernet

HERE = os.path.dirname(os.path.abspath(__file__))
_lock = threading.Lock()
_db = sqlite3.connect(os.path.join(HERE, "onekosh.db"), check_same_thread=False)
_db.executescript("""
CREATE TABLE IF NOT EXISTS answers (k TEXT PRIMARY KEY, v TEXT, ts REAL);
CREATE TABLE IF NOT EXISTS rules (id INTEGER PRIMARY KEY AUTOINCREMENT, sentence TEXT, template TEXT, params TEXT, ts REAL);
CREATE TABLE IF NOT EXISTS settings (k TEXT PRIMARY KEY, v TEXT);
CREATE TABLE IF NOT EXISTS consents (id INTEGER PRIMARY KEY AUTOINCREMENT, item_id TEXT, party TEXT, fields TEXT, purpose TEXT, given_at REAL, withdrawn_at REAL);
CREATE TABLE IF NOT EXISTS user_msgs (id TEXT PRIMARY KEY, ts TEXT, source TEXT, sender TEXT, text TEXT);
""")
_db.commit()
_version = [0]


def version():
    return _version[0]


def _bump():
    _version[0] += 1


def _secret():
    path = os.path.join(HERE, ".secret.key")
    if not os.path.exists(path):
        open(path, "wb").write(Fernet.generate_key())
    return Fernet(open(path, "rb").read())


FERNET = _secret()


def encrypt(text):
    return FERNET.encrypt(text.encode("utf-8")).decode("ascii") if text else None


def decrypt(token):
    return FERNET.decrypt(token.encode("ascii")).decode("utf-8") if token else None


def get_answers():
    return {k: json.loads(v) for k, v in _db.execute("SELECT k, v FROM answers")}


def set_answer(k, v):
    with _lock:
        _db.execute("INSERT OR REPLACE INTO answers VALUES (?,?,?)", (k, json.dumps(v), time.time()))
        _db.commit()
        _bump()


def get_settings():
    s = {"automations": {}, "sources": {"sms": True, "notif": True, "email": True}}
    for k, v in _db.execute("SELECT k, v FROM settings"):
        s[k] = json.loads(v)
    return s


def set_setting(k, v):
    with _lock:
        _db.execute("INSERT OR REPLACE INTO settings VALUES (?,?)", (k, json.dumps(v)))
        _db.commit()
        _bump()


def get_rules():
    return [{"id": i, "sentence": s, "template": t, "params": json.loads(p), "ts": ts}
            for i, s, t, p, ts in _db.execute("SELECT id, sentence, template, params, ts FROM rules ORDER BY id")]


def add_rule(sentence, template, params):
    with _lock:
        _db.execute("INSERT INTO rules (sentence, template, params, ts) VALUES (?,?,?,?)", (sentence, template, json.dumps(params), time.time()))
        _db.commit()
        _bump()


def delete_rule(rid):
    with _lock:
        _db.execute("DELETE FROM rules WHERE id=?", (rid,))
        _db.commit()
        _bump()


def get_consents():
    return [{"id": i, "item_id": it, "party": p, "fields": json.loads(f), "purpose": pu, "given_at": g, "withdrawn_at": w}
            for i, it, p, f, pu, g, w in _db.execute("SELECT id, item_id, party, fields, purpose, given_at, withdrawn_at FROM consents ORDER BY id DESC")]


def add_consent(item_id, party, fields, purpose):
    with _lock:
        _db.execute("INSERT INTO consents (item_id, party, fields, purpose, given_at) VALUES (?,?,?,?,?)", (item_id, party, json.dumps(fields), purpose, time.time()))
        _db.commit()
        _bump()


def withdraw_consent(cid):
    with _lock:
        _db.execute("UPDATE consents SET withdrawn_at=? WHERE id=?", (time.time(), cid))
        _db.commit()
        _bump()


def get_user_msgs():
    return [{"id": i, "ts": ts, "source": s, "sender": snd, "text": t}
            for i, ts, s, snd, t in _db.execute("SELECT id, ts, source, sender, text FROM user_msgs ORDER BY ts")]


def add_user_msg(ts, source, sender, text):
    with _lock:
        n = _db.execute("SELECT COUNT(*) FROM user_msgs").fetchone()[0]
        mid = f"u{n + 1:04d}"
        _db.execute("INSERT INTO user_msgs VALUES (?,?,?,?,?)", (mid, ts, source, sender, text))
        _db.commit()
        _bump()
        return mid


def delete_everything():
    with _lock:
        for t in ("answers", "rules", "settings", "consents", "user_msgs"):
            _db.execute(f"DELETE FROM {t}")
        _db.commit()
        _bump()
