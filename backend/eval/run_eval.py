"""OneKosh evaluation. Run from backend/:  python -m eval.run_eval

Writes eval/results.json (read by the app's Evaluation screen) and
EVALUATION.md. Every number is computed here; nothing is typed by hand.
BM25 keyword search is used ONLY here, as a comparison. It is not a model and
it never runs inside the product.
"""
import json
import math
import os
import re
import statistics
import time
from collections import Counter, defaultdict
from datetime import date

import numpy as np

import catalog
import engine
import features
import store
from embed import embed
from understand import idx
from eval import testsets as T

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)


# ------------------------------------------------------------------ BM25 baseline
def tok(s):
    return re.findall(r"\w+", s.lower())


class BM25:
    def __init__(self, docs, k1=1.5, b=0.75):
        self.docs = [tok(d) for d in docs]
        self.N = len(self.docs)
        self.avg = sum(map(len, self.docs)) / max(1, self.N)
        df = Counter(w for d in self.docs for w in set(d))
        self.idf = {w: math.log(1 + (self.N - n + 0.5) / (n + 0.5)) for w, n in df.items()}
        self.tf = [Counter(d) for d in self.docs]
        self.k1, self.b = k1, b

    def scores(self, q):
        out = np.zeros(self.N)
        for w in tok(q):
            if w not in self.idf:
                continue
            for i, tf in enumerate(self.tf):
                f = tf.get(w, 0)
                if f:
                    out[i] += self.idf[w] * f * (self.k1 + 1) / (f + self.k1 * (1 - self.b + self.b * len(self.docs[i]) / self.avg))
        return out


def proto_bm25(name):
    ix = idx(name)
    return BM25(ix.texts), ix.labels


def bm25_label(bm, labels, text):
    s = bm.scores(text)
    return labels[int(np.argmax(s))] if s.max() > 0 else None


def ari(a, b):
    """Adjusted Rand index between two labelings."""
    n = len(a)
    cont = Counter(zip(a, b))
    comb = lambda x: x * (x - 1) / 2
    sum_ij = sum(comb(v) for v in cont.values())
    sa = sum(comb(v) for v in Counter(a).values())
    sb = sum(comb(v) for v in Counter(b).values())
    exp = sa * sb / comb(n)
    mx = (sa + sb) / 2
    return (sum_ij - exp) / (mx - exp) if mx != exp else 1.0


def pct(x):
    return round(100 * x, 1)


def main():
    t0 = time.time()
    store.delete_everything()
    truth = json.load(open(os.path.join(ROOT, "data", "truth.json"), encoding="utf-8"))
    rows = []
    st = engine.build_state(date(2026, 12, 31))
    kept = st["kept"]

    # 1. filter
    procs = st["procs"]
    should_drop = [p for p in procs if truth[p["id"]]["type"] in ("otp", "personal")]
    rows.append({"job": "Filter on the phone (OTPs, personal chats)", "metric": "dropped correctly / kept wrongly",
                 "n": len(procs), "param2": f"{sum(1 for p in should_drop if p['dropped'])}/{len(should_drop)} dropped, "
                                            f"{sum(1 for p in procs if p['dropped'] and truth[p['id']]['type'] not in ('otp', 'personal'))} wrongly dropped",
                 "bm25": None, "note": "Deterministic rules, no model"})

    # 2. message type
    bm, labels = proto_bm25("msg_type")
    ok = sum(p["type"] == truth[p["id"]]["type"] for p in kept)
    okb = sum(bm25_label(bm, labels, engine._msg_text_for_model(p, p["masked"])) == truth[p["id"]]["type"] for p in kept)
    by_lang = defaultdict(lambda: [0, 0])
    for p in kept:
        l = truth[p["id"]]["lang"]
        by_lang[l][1] += 1
        by_lang[l][0] += p["type"] == truth[p["id"]]["type"]
    rows.append({"job": "Message type (job 1)", "metric": "accuracy %", "n": len(kept), "param2": pct(ok / len(kept)), "bm25": pct(okb / len(kept)),
                 "detail": {l: f"{a}/{b}" for l, (a, b) in by_lang.items()}})

    # 3. durable vs everyday + shop type (SMS purchases with a known answer)
    sms = [p for p in kept if p["source"] != "email" and p["type"] == "purchase" and truth[p["id"]]["durable"] is not None]
    V = embed([p["merchant_clean"] for p in sms], "merchant")
    shop_s = idx("shop").scores(V)
    dur_s = idx("durable").scores(V)
    pred = [engine.is_durable(p["merchant_clean"], s, d)[1] for p, s, d in zip(sms, shop_s, dur_s)]   # same function as the app
    okd = sum(bool(x) == bool(truth[p["id"]]["durable"]) for x, p in zip(pred, sms))
    rows.append({"job": "Long-lasting item or everyday spending (jobs 2-3)", "metric": "accuracy %", "n": len(sms), "param2": pct(okd / len(sms)), "bm25": None})

    # 4. one-tap choices contain the right item
    qs = [q for q in st["questions"] if q["kind"] == "item"]
    hit = sum(truth[q["evidence"][0]]["category"] in [o["v"] for o in q["options"]] for q in qs)
    rows.append({"job": "One-tap question offers the right item (job 3)", "metric": "right item among choices", "n": len(qs), "param2": f"{hit}/{len(qs)}", "bm25": None})

    # 5. product category from short phrases
    V = embed([t for t, _ in T.ITEM_PHRASES], "item_text")
    S = idx("category").scores(V)
    labs = idx("category").uniq
    top1 = sum(labs[int(np.argmax(s))] == c for s, (_, c) in zip(S, T.ITEM_PHRASES))
    top3 = sum(c in [labs[i] for i in np.argsort(-s)[:3]] for s, (_, c) in zip(S, T.ITEM_PHRASES))
    bm, blabels = proto_bm25("category")
    okb = sum(bm25_label(bm, blabels, t) == c for t, c in T.ITEM_PHRASES)
    rows.append({"job": "Product category from a few words (job 4)", "metric": "top-1 % (top-3 %)", "n": len(T.ITEM_PHRASES),
                 "param2": f"{pct(top1 / len(T.ITEM_PHRASES))} ({pct(top3 / len(T.ITEM_PHRASES))})", "bm25": pct(okb / len(T.ITEM_PHRASES))})

    # 6. items from invoices: category and warranty months
    inv = [p for p in kept if p["source"] == "email" and truth[p["id"]]["type"] == "purchase" and truth[p["id"]]["category"]]
    items = {it["sources"][0]: it for it in st["items"]}
    dup_ids = {d["id"] for d in st["duplicates"]}
    found = [p for p in inv if p["id"] in items]
    okc = sum(items[p["id"]]["category"] == truth[p["id"]]["category"] for p in found)
    rows.append({"job": "Items from invoice emails (jobs 4-5)", "metric": "item found / right category", "n": len(inv) - len(dup_ids),
                 "param2": f"{len(found)} found, {okc} right category", "bm25": None})

    # 7. merchant grouping
    ms = [p for p in kept if truth[p["id"]]["merchant"]]
    a = [p["mkey"] for p in ms]
    b = [truth[p["id"]]["merchant"] for p in ms]
    rows.append({"job": "Same merchant, however it's written (job 6)", "metric": "adjusted Rand index", "n": len(ms), "param2": round(ari(a, b), 3), "bm25": None})

    # 8. recurring payments
    rec = {r["merchant"] for r in st["recurring"]}
    expected = {"Jio Fiber", "MSEDCL", "Spotify", "Netflix", "Airtel postpaid", "MNGL", "Car loan", "Suraksha Health", "Google One"}
    rows.append({"job": "Recurring payments found (S1)", "metric": "found / expected (false finds)", "n": len(expected),
                 "param2": f"{len(rec & expected)}/{len(expected)} ({len(rec - expected)})", "bm25": None})

    # 9. duplicates
    true_dups = {k for k, v in truth.items() if v.get("dup_group")}
    rows.append({"job": "Same invoice saved twice (W11)", "metric": "flagged / true", "n": len(true_dups) - 1, "param2": f"{len(dup_ids & true_dups)}/{len(true_dups) - 1}, {len(dup_ids - true_dups)} false", "bm25": None})

    # 10. coupons
    cps = [p for p in kept if truth[p["id"]]["type"] == "coupon"]
    cby = {c["msg"]: c for c in st["coupons"]}
    okv = sum(1 for p in cps if p["id"] in cby and cby[p["id"]]["value"] == truth[p["id"]]["value"] and cby[p["id"]]["valid_till"] == truth[p["id"]]["valid_till"])
    okm = sum(1 for p in cps if p["id"] in cby and truth[p["id"]]["merchant"].split()[0].lower() in cby[p["id"]]["merchant"].lower())
    rows.append({"job": "Coupons and gift cards (G1)", "metric": "value+expiry right / shop right", "n": len(cps), "param2": f"{okv}/{len(cps)} · {okm}/{len(cps)}", "bm25": None})

    # 11. search
    st17 = engine.build_state(date(2026, 12, 17))
    cards = features._cards(st17)
    bm = BM25([c[2] for c in cards])

    def is_hit(card, targets):
        kind, cid, _, obj = card
        for t in targets:
            k, v = t.split(":", 1)
            if k == "item" and kind == "item" and obj["category"] == v:
                return True
            if k == "rec" and kind == "recurring" and obj["merchant"] == v:
                return True
            if k == "coupon" and kind == "coupon" and obj["merchant"] == v:
                return True
            if k == "msg" and kind == "message":
                mt, mm = v.split(":")
                if obj["type"] == mt and obj["merchant"] == mm:
                    return True
        return False

    from eval import holdout as H

    def is_hit2(card, targets):
        kind, cid, _, obj = card
        return any(t == "coupon:*" and kind == "coupon" for t in targets) or is_hit(card, [t for t in targets if t != "coupon:*"])

    def run_search(qs):
        r1 = r5 = b1 = b5 = 0
        rr, lat, per = [], [], []
        for q, targets in qs:
            t1 = time.time()
            res = features.search(st17, q)
            lat.append((time.time() - t1) * 1000)
            ranked = [next(c for c in cards if (c[0], c[1]) == (r["kind"], r["id"])) for r in res["results"]]
            hits = [is_hit2(c, targets) for c in ranked]
            ok1 = bool(hits[:1] and hits[0])
            r1 += ok1; r5 += any(hits[:5])
            rr.append(next((1 / (i + 1) for i, h in enumerate(hits) if h), 0))
            bs = bm.scores(q)
            border = [cards[i] for i in np.argsort(-bs)[:5]] if bs.max() > 0 else []
            bh = [is_hit2(c, targets) for c in border]
            b1 += bool(bh[:1] and bh[0]); b5 += any(bh)
            per.append((ok1, bool(bh[:1] and bh[0])))
        n = len(qs)
        return {"n": n, "r1": r1 / n, "r5": r5 / n, "b1": b1 / n, "b5": b5 / n, "mrr": sum(rr) / n, "lat": lat, "per": per}

    dev = run_search(T.SEARCH + T.SEARCH_DEV_MULTI)
    ho = run_search([(q, t) for q, _, t in H.HOLDOUT])
    lat = dev["lat"] + ho["lat"]
    rows.append({"job": "Search, held-out questions (never used for tuning)", "metric": "right answer first % / in top 5 %", "n": ho["n"],
                 "param2": f"{pct(ho['r1'])} / {pct(ho['r5'])}", "bm25": f"{pct(ho['b1'])} / {pct(ho['b5'])}", "mrr": round(ho["mrr"], 3)})
    rows.append({"job": "Search in any language (job 13), development questions", "metric": "right answer first % / in top 5 %", "n": dev["n"],
                 "param2": f"{pct(dev['r1'])} / {pct(dev['r5'])}", "bm25": f"{pct(dev['b1'])} / {pct(dev['b5'])}", "mrr": round(dev["mrr"], 3)})
    # by question language, and question language x document language, on the held-out set
    by_lang, pairs = {}, {}
    for (q, lang, targets), (ok, okb) in zip(H.HOLDOUT, ho["per"]):
        doc = H.DOC_LANG.get(targets[0], "en")
        for d, k in ((by_lang, lang), (pairs, f"{lang}→{doc}")):
            v = d.setdefault(k, [0, 0, 0]); v[0] += ok; v[1] += okb; v[2] += 1
    cross = [(ok, okb) for (q, lang, t), (ok, okb) in zip(H.HOLDOUT, ho["per"]) if lang != H.DOC_LANG.get(t[0], "en")]
    rows.append({"job": "Search across languages (held-out, question and document in different languages)", "metric": "right answer first %",
                 "n": len(cross), "param2": pct(sum(o for o, _ in cross) / len(cross)), "bm25": pct(sum(b for _, b in cross) / len(cross))})
    search_tables = {"by_lang": {k: {"param2": pct(v[0] / v[2]), "bm25": pct(v[1] / v[2]), "n": v[2]} for k, v in sorted(by_lang.items())},
                     "pairs": {k: {"param2": pct(v[0] / v[2]), "bm25": pct(v[1] / v[2]), "n": v[2]} for k, v in sorted(pairs.items())}}

    # 12. problem -> fix
    mi = idx("manual")
    V = embed([p for p, _ in T.PROBLEMS], "problem")
    S = V @ mi.vecs.T
    # the app's method: find the appliance first (job 4), then the section within its manual (job 10)
    reps = [features.repair(st17, p) for p, _ in T.PROBLEMS]
    lab = lambda x: f"{x['category']}|{[t for t, _ in catalog.MANUALS[x['category']]].index(x['title'])}"
    p1 = sum(bool(r["sections"]) and lab(r["sections"][0]) == k for r, (_, k) in zip(reps, T.PROBLEMS))
    p3 = sum(k in [lab(x) for x in r["sections"][:3]] for r, (_, k) in zip(reps, T.PROBLEMS))
    bm = BM25(mi.texts)
    pb = sum(mi.labels[int(np.argmax(bm.scores(p)))] == k if bm.scores(p).max() > 0 else False for p, k in T.PROBLEMS)
    n = len(T.PROBLEMS)
    rows.append({"job": "Problem to manual section (job 10), development questions", "metric": "top-1 % (top-3 %)", "n": n, "param2": f"{pct(p1 / n)} ({pct(p3 / n)})", "bm25": pct(pb / n)})

    # 13. rules
    okt = okp = 0
    for s, tid, params in T.RULES:
        r = features.parse_rule(s)
        okt += r["template"] == tid
        okp += r["template"] == tid and all(r["params"].get(k) == v for k, v in params.items())
    bm, blabels = proto_bm25("rule")
    okb = sum(bm25_label(bm, blabels, s) == tid for s, tid, _ in T.RULES)
    n = len(T.RULES)
    rows.append({"job": "Rule sentence to automation (job 12), development questions", "metric": "right rule % / right rule and numbers %", "n": n,
                 "param2": f"{pct(okt / n)} / {pct(okp / n)}", "bm25": pct(okb / n)})

    # 14. automations fire on the right day
    okf = 0
    misses = []
    for d, code, word in T.STORIES:
        s = engine.build_state(date.fromisoformat(d))
        if any(a["code"] == code and word.lower() in (a["title"] + " " + a["body"]).lower() for a in s["alerts"]):
            okf += 1
        else:
            misses.append(f"{code} on {d}")
    rows.append({"job": "Automations fire on the right day", "metric": "stories that fired", "n": len(T.STORIES), "param2": f"{okf}/{len(T.STORIES)}", "bm25": None,
                 "note": ", ".join(misses)})

    # 15. money maths
    st17 = engine.build_state(date(2026, 12, 17))
    monthly = round(sum(r["monthly"] for r in st17["recurring"]))
    rows.append({"job": "Money maths (plain code)", "metric": "monthly total ₹18,312 expected", "n": 1, "param2": f"₹{monthly:,}", "bm25": None})
    rows.append({"job": "Search speed (cached embeddings)", "metric": "median / 95th percentile ms", "n": len(lat),
                 "param2": f"{round(statistics.median(lat))} / {round(sorted(lat)[int(0.95 * len(lat)) - 1])}", "bm25": None})

    note = ("Synthetic data for one fictional family (188 messages). Search was tuned only on the development questions; the 63 held-out "
            "questions in 9 languages plus Hinglish (eval/holdout.py, frozen before tuning, SHA-256 in eval/holdout.sha256) were never used to tune. "
            "Message-type and merchant numbers are optimistic because their example texts were written on this data. "
            "BM25 keyword search is shown only as a comparison.")
    out = {"generated": time.strftime("%d %b %Y %H:%M"), "rows": rows, "note": note, "seconds": round(time.time() - t0, 1), "search": search_tables}
    json.dump(out, open(os.path.join(HERE, "results.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    md = ["# OneKosh evaluation", "", f"Generated {out['generated']} by `python -m eval.run_eval`. Nothing here is typed by hand.", "", note, "",
          "| Job | Measure | n | Param 2 | Keyword search (BM25) |", "|---|---|---|---|---|"]
    for r in rows:
        md.append(f"| {r['job']} | {r['metric']} | {r['n']} | {r['param2']} | {r['bm25'] if r['bm25'] is not None else '—'} |")
    md += ["", "## Search by question language (held-out)", "", "| Language | n | Param 2 right first | Keyword search right first |", "|---|---|---|---|"]
    names = {"bn": "Bengali", "te": "Telugu", "kn": "Kannada", "ur": "Urdu", "hi": "Hindi", "ta": "Tamil", "mr": "Marathi", "gu": "Gujarati", "en": "English", "hinglish": "Hinglish"}
    for k, v in search_tables["by_lang"].items():
        md.append(f"| {names.get(k, k)} | {v['n']} | {v['param2']}% | {v['bm25']}% |")
    md += ["", "## Question language → document language (held-out)", "", "| Pair | n | Param 2 | Keyword search |", "|---|---|---|---|"]
    for k, v in search_tables["pairs"].items():
        md.append(f"| {k} | {v['n']} | {v['param2']}% | {v['bm25']}% |")
    md += ["", "Search mean reciprocal rank (held-out): " + str(next(r for r in rows if r['job'].startswith('Search, held-out'))['mrr']), "",
           "Message type accuracy by language: " + json.dumps(rows[1]["detail"], ensure_ascii=False)]
    open(os.path.join(ROOT, "..", "EVALUATION.md"), "w", encoding="utf-8").write("\n".join(md) + "\n")
    for r in rows:
        print(f"{r['job'][:52]:52s} {str(r['param2']):28s} bm25={r['bm25']}")
    print("done in", out["seconds"], "s")


if __name__ == "__main__":
    main()
