"""Param 2 classifiers built from the fixed examples in catalog.py.

Each classifier embeds its examples once (purpose ``proto_*``) and labels a
text by the closest example (cosine similarity). Scores are returned so the
app can show confidence and send unsure cases to "Needs your OK".
"""
import numpy as np

import catalog
from embed import embed


class ProtoIndex:
    def __init__(self, groups, purpose):
        self.labels, texts = [], []
        for label, examples in groups.items():
            for ex in examples:
                self.labels.append(label)
                texts.append(ex)
        self.texts = texts
        self.purpose = purpose
        self.vecs = embed(texts, purpose)
        self.uniq = list(dict.fromkeys(self.labels))
        self.lab_idx = {l: [i for i, x in enumerate(self.labels) if x == l] for l in self.uniq}

    def scores(self, qvecs):
        """(n, n_labels) best-example similarity for each label."""
        S = qvecs @ self.vecs.T
        return np.stack([S[:, idx].max(axis=1) for idx in self.lab_idx.values()], axis=1)

    def rank(self, qvec, k=3):
        s = self.scores(qvec[None, :])[0]
        order = np.argsort(-s)[:k]
        return [(self.uniq[i], float(s[i])) for i in order]

    def top(self, qvec):
        return self.rank(qvec, 2)


_cache = {}


def idx(name):
    if name in _cache:
        return _cache[name]
    if name == "msg_type":
        g = catalog.MSG_TYPES
    elif name == "durable":
        g = {"durable": catalog.DURABLE, "everyday": catalog.EVERYDAY}
    elif name == "shop":
        g = catalog.SHOP_TYPES
    elif name == "category":
        g = {c["id"]: c["examples"] + [c["name"], c["hi"]] for c in catalog.CATEGORIES}
    elif name == "service":
        g = catalog.SERVICE_TYPES
    elif name == "intent":
        g = catalog.INTENTS
    elif name == "time":
        g = catalog.TIME_PHRASES
    elif name == "rule":
        g = {k: v["examples"] for k, v in catalog.RULE_TEMPLATES.items()}
    elif name.startswith("field_"):
        f = name[6:]
        g = {f: catalog.FIELDS[f]}
    elif name == "manual":
        g = {f"{cat}|{i}": [title + ". " + text] for cat, secs in catalog.MANUALS.items() for i, (title, text) in enumerate(secs)}
    else:
        raise KeyError(name)
    _cache[name] = ProtoIndex(g, "proto_" + name.split("_")[0])
    return _cache[name]


def warm():
    for n in ("msg_type", "durable", "shop", "category", "service", "intent", "time", "rule", "manual"):
        idx(n)
    for f in catalog.FIELDS:
        idx("field_" + f)


def best_line(lines, line_vecs, field):
    """Job 5: which line of a document holds `field`? Returns (line, score)."""
    if not lines:
        return None, 0.0
    fi = idx("field_" + field)
    s = (line_vecs @ fi.vecs.T).max(axis=1)
    i = int(np.argmax(s))
    return lines[i], float(s[i])
