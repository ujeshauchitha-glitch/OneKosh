"""Search tuning harness. Prints per-question results for the DEVELOPMENT set only.
The held-out set is reported as one aggregate number, so tuning never looks at its individual questions."""
import sys
from datetime import date

import engine
import features
from eval import holdout as H
from eval import testsets as T


def hit(card_kind, obj, targets):
    for t in targets:
        k, v = t.split(":", 1)
        if k == "item" and card_kind == "item" and obj["category"] == v: return True
        if k == "rec" and card_kind == "recurring" and obj["merchant"] == v: return True
        if k == "coupon" and card_kind == "coupon" and (v == "*" or obj["merchant"] == v): return True
        if k == "msg" and card_kind == "message":
            mt, mm = v.split(":")
            if obj["type"] == mt and obj["merchant"] == mm: return True
    return False


def score(st, qs, show=False):
    r1 = r5 = 0
    for q, targets in qs:
        res = features.search(st, q)["results"]
        hits = [hit(r["kind"], r["obj"], targets) for r in res]
        r1 += bool(hits and hits[0]); r5 += any(hits[:5])
        if show and not (hits and hits[0]):
            got = [(r["kind"], (r["obj"].get("name") or r["obj"].get("merchant") or "")[:22]) for r in res[:3]]
            print(f"  MISS {q!r} want {targets} got {got}")
    return r1 / len(qs), r5 / len(qs)


if __name__ == "__main__":
    st = engine.build_state(date(2026, 12, 17))
    dev = T.SEARCH + T.SEARCH_DEV_MULTI
    a, b = score(st, dev, show=True)
    print(f"DEV  n={len(dev)}  top1={a:.3f}  top5={b:.3f}")
    if "--holdout" in sys.argv:
        a, b = score(st, [(q, t) for q, _, t in H.HOLDOUT])
        print(f"HOLDOUT n={len(H.HOLDOUT)}  top1={a:.3f}  top5={b:.3f}  (aggregate only)")
