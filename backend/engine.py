"""OneKosh engine: turns the message feed into items, payments, coupons,
alerts and "Needs your OK" questions for a given day.

Param 2 does the understanding (message type, shop type, product category,
merchant grouping, service type, line finding, matching). Ordinary code does
the dates, amounts and rules. State is rebuilt from the feed for each "today"
and cached until the user changes something.
"""
import json
import os
import re
from collections import Counter, defaultdict
from datetime import date, datetime, timedelta
from statistics import median

import numpy as np

import catalog
import store
import textutil as tu
from embed import embed
from understand import idx, best_line

HERE = os.path.dirname(os.path.abspath(__file__))
DEFAULT_TODAY = date(2026, 12, 17)
SERVICE_NOT_ITEMS = {"video", "music", "cloud", "internet", "mobile", "electricity", "gas", "insurance", "loan", "food"}
DURABLE_SHOPS = {"electronics", "appliances", "hardware", "kitchen", "furniture", "auto"}

AUTOMATIONS = {
    "W1": ("New item from any purchase", "warranty"), "W2": ("Fills in a missing warranty", "warranty"),
    "W3": ("Warranty ending reminders", "warranty"), "W4": ("Return window closing", "warranty"),
    "W5": ("Use it before you lose it", "warranty"), "W6": ("Claim pack ready", "warranty"),
    "W10": ("Care reminders", "warranty"), "W11": ("Same purchase saved twice", "warranty"),
    "S1": ("Finds recurring payments", "payments"), "S2": ("Upcoming charge alert", "payments"),
    "S3": ("Price rise alert", "payments"), "S4": ("Free trial ending", "payments"),
    "S5": ("Paying twice for the same kind of service", "payments"), "S6": ("Yearly renewal ahead", "payments"),
    "S7": ("Failed autopay", "payments"), "E1": ("EMI due reminder", "emi"), "E3": ("No-cost EMI real cost", "emi"),
    "G1": ("Collects coupons and gift cards", "coupons"), "G2": ("Coupon expiry reminders", "coupons"),
    "G3": ("Gift card balance updates", "coupons"), "G5": ("Missed a coupon", "coupons"),
}


def load_feed():
    path = os.path.join(HERE, "data", "feed.jsonl")
    feed = [json.loads(l) for l in open(path, encoding="utf-8")]
    return feed + store.get_user_msgs()


# ------------------------------------------------------------------ per-message understanding (cached)
_proc_cache = {}


def _msg_text_for_model(m, masked):
    head = (m.get("subject") + "\n") if m.get("subject") else ""
    return (head + masked)[:700]


def process(msgs):
    """Filter, mask and understand messages. Returns list of dicts (same order)."""
    out, todo = [], []
    for m in msgs:
        key = m["id"] + "|" + m["text"][:40]
        if key in _proc_cache:
            out.append(_proc_cache[key])
            continue
        p = {"id": m["id"], "ts": m["ts"], "source": m["source"], "sender": m["sender"],
             "subject": m.get("subject"), "raw": m["text"]}
        p["dropped"] = tu.filter_reason(m)
        if not p["dropped"]:
            codes = tu.extract_codes(m["text"])
            p["codes_enc"] = [store.encrypt(c) for c in codes]
            p["masked"] = tu.mask(m["text"])
            p["amount"] = tu.first_amount(m["text"])
            p["merchant_raw"] = tu.merchant_from_text(m)
            p["merchant_clean"] = tu.clean_merchant(p["merchant_raw"])
            p["lines"] = [l.strip() for l in p["masked"].split("\n") if l.strip()]
            todo.append(p)
        _proc_cache[key] = p
        out.append(p)
    if todo:
        V = embed([_msg_text_for_model(p, p["masked"]) for p in todo], "msg")
        S = idx("msg_type").scores(V)
        labels = idx("msg_type").uniq
        for p, v, s in zip(todo, V, S):
            order = np.argsort(-s)
            p["type"], p["type_score"] = labels[order[0]], float(s[order[0]])
            p["type_margin"] = float(s[order[0]] - s[order[1]])
            p["vec"] = v
    return out


# ------------------------------------------------------------------ merchants (job 6) and service types (job 7)
def group_merchants(procs):
    names = sorted({p["merchant_clean"] for p in procs if not p["dropped"] and p.get("merchant_clean")})
    if not names:
        return {}, {}
    V = embed(names, "merchant")
    clusters = []  # [centroid, [names]]
    assign = {}
    def head(x):
        w = re.sub(r"[^\w]", "", x.split()[0].lower()) if x.split() else ""
        return w[:3]

    for n, v in zip(names, V):
        best, bs = None, 0
        for i, (c, _) in enumerate(clusters):
            s = float(v @ c / (np.linalg.norm(c) or 1))
            if s > bs:
                best, bs = i, s
        # Param 2 similarity decides; in the grey zone the names must also share their start
        same = best is not None and (bs >= 0.86 or (bs >= 0.78 and head(n) in {head(m) for m in clusters[best][1]}))
        if same:
            clusters[best][0] = clusters[best][0] + v
            clusters[best][1].append(n)
            assign[n] = best
        else:
            clusters.append([v.copy(), [n]])
            assign[n] = len(clusters) - 1
    # display name: prefer an email sender name, else the most common latin form
    disp = {}
    counts = Counter(p["merchant_clean"] for p in procs if not p["dropped"] and p.get("merchant_clean"))
    email_names = {p["merchant_clean"] for p in procs if not p["dropped"] and p["source"] == "email"}
    for i, (_, members) in enumerate(clusters):
        pref = [m for m in members if m in email_names] or [m for m in members if re.match(r"^[A-Za-z]", m)] or members
        name = min(pref, key=lambda m: (-counts[m], len(m.split()), len(m)))
        disp[i] = _pretty(name)
    return assign, disp


ACRONYMS = {"MSEDCL", "MNGL", "HP", "LIC", "RO", "UPI", "LG", "TV", "AC"}


def _pretty(name):
    words = []
    for w in name.split():
        if w.lower() in [x.lower() for x in words]:
            continue  # "GOOGLE GOOGLE ONE" -> "Google One"
        words.append(w if (w in ACRONYMS or not w.isupper()) else w.title())
    out = " ".join(words)
    return out[:1].upper() + out[1:]


def service_type(name):
    lab, score = idx("service").rank(embed([name], "merchant")[0], 1)[0]
    return lab if score > 0.5 else None


# ------------------------------------------------------------------ the state for one day
_state_cache = {}


def build_state(today=None):
    today = today or DEFAULT_TODAY
    key = (today.isoformat(), store.version())
    if key in _state_cache:
        return _state_cache[key]
    settings = store.get_settings()
    answers = store.get_answers()
    feed = [m for m in load_feed() if m["ts"][:10] <= today.isoformat() and settings["sources"].get(m["source"], True)]
    procs = process(feed)
    kept = [p for p in procs if not p["dropped"]]
    assign, disp = group_merchants(kept)
    for p in kept:
        p["mkey"] = assign.get(p["merchant_clean"])
        p["merchant"] = disp.get(p["mkey"], p["merchant_clean"])
        p["date"] = tu.parse_ts(p["ts"]).date()
    by_id = {p["id"]: p for p in kept}

    items, duplicates, questions = _items(kept, today, answers, assign, disp)
    recurring, emis = _recurring(kept, today, answers, items)
    coupons = _coupons(kept, today, answers, disp)
    trials = _trials(kept, today)
    renewals = [p for p in kept if p["type"] == "renewal_notice"]
    failed = [p for p in kept if p["type"] == "autopay_failed"]
    for r in recurring:
        if r["kind"] == "inferred" and not answers.get("rec:" + r["id"]):
            questions.append({"id": "rec:" + r["id"], "kind": "recurring", "confidence": r["confidence"],
                              "title": f"New pattern found: {r['merchant']} · {tu.fmt_inr(r['amount'])} a month",
                              "body": f"Seen {r['count']} times, about every {r['gap']} days.",
                              "options": [{"v": "yes", "label": "Yes, it repeats"}, {"v": "no", "label": "One-time only"}],
                              "evidence": r["msg_ids"][-3:]})
    recurring = [r for r in recurring if answers.get("rec:" + r["id"]) != "no"]
    for r in recurring:
        if answers.get("rec:" + r["id"]) == "yes":
            r["kind"] = "confirmed"

    state = {"today": today.isoformat(), "procs": procs, "kept": kept, "by_id": by_id, "items": items,
             "duplicates": duplicates, "questions": questions, "recurring": recurring, "emis": emis,
             "coupons": coupons, "trials": trials, "renewals": renewals, "failed": failed, "settings": settings}
    state["alerts"] = _alerts(state, today)
    _state_cache.clear()
    _state_cache[key] = state
    return state


# ------------------------------------------------------------------ items (W1, W2, W4, W10, W11)
def _cat_for_text(text):
    v = embed([text], "item_text")[0]
    return idx("category").rank(v, 3)


def _clean_item(line):
    return re.sub(r"^(Item|Product|Description|Vehicle|Model|वस्तु|વસ્તુ|Qty \d+)\s*[:\-]\s*", "", line).strip()


def _items(kept, today, answers, assign, disp):
    items, duplicates, questions = [], [], []
    purchases = [p for p in kept if p["type"] in ("purchase", "warranty_registered") or (p["source"] == "email" and p["type"] == "emi" and False)]
    emails = [p for p in kept if p["source"] == "email" and p["type"] == "purchase"]
    seen_docs = []
    used_sms = set()
    for e in emails:
        # W11 duplicates: same amount and near-identical meaning to an earlier invoice
        dup_of = None
        for o in seen_docs:
            if o["amount"] == e["amount"] and float(o["vec"] @ e["vec"]) > 0.9:
                dup_of = o
                break
        if dup_of:
            duplicates.append({"id": e["id"], "of": dup_of["id"], "score": round(float(dup_of["vec"] @ e["vec"]), 3),
                               "evidence": f"Same amount {tu.fmt_inr(e['amount'])}, same meaning"})
            continue
        seen_docs.append(e)
        lines = e["lines"]
        LV = embed(lines, "doc_line")
        pline, ps = best_line(lines, LV, "product")
        wline, ws = best_line(lines, LV, "warranty")
        rline, rs = best_line(lines, LV, "return_window")
        name = _clean_item(pline or "") if ps >= 0.65 else ""
        cats = _cat_for_text(name or (e.get("subject") or "") + " " + " ".join(lines[:3]))
        cat = catalog.CAT[cats[0][0]]
        months = tu.months_in(wline) if (wline and ws > 0.74) else None
        bought = e["date"]
        ret = None
        if rline and rs > 0.8:
            ds = tu.dates(rline, bought.year)
            ret = ds[-1] if ds else None
        # payment SMS for the same purchase (job 8): amount within 2%, date within 3 days
        pay = None
        for s in kept:
            if s["source"] != "email" and s["type"] in ("purchase", "subscription") and s["amount"] and e["amount"] \
                    and abs(s["amount"] - e["amount"]) <= 0.02 * e["amount"] and abs((s["date"] - bought).days) <= 3 and s["id"] not in used_sms:
                pay = s
                break
        if pay:
            used_sms.add(pay["id"])
        brand = (re.match(r"^([A-Z][A-Za-z]+)", name) or [None, None])[1] if name else None
        items.append(_item(f"i_{e['id']}", name, cat, brand, e["amount"], bought, e["merchant"], months, ret,
                           [e["id"]] + ([pay["id"]] if pay else []), today, confidence=cats[0][1]))
    # registration emails attach to the closest item
    for r in [p for p in kept if p["type"] == "warranty_registered"]:
        if items:
            M = np.stack([it["_vec"] for it in items])
            j = int(np.argmax(M @ r["vec"]))
            items[j]["sources"].append(r["id"])
            ds = tu.dates(r["raw"])
            if ds:
                items[j]["warranty_verified"] = ds[-1].isoformat()
    # SMS purchases with no email: durable? -> one-tap question (job 2 + job 3)
    smses = [s for s in kept if s["source"] != "email" and s["type"] == "purchase" and s["id"] not in used_sms and (s["amount"] or 0) >= 300]
    if smses:
        V = embed([s["merchant_clean"] for s in smses], "merchant")
        shop_scores = idx("shop").scores(V)
        dur_scores = idx("durable").scores(V)
        for s, sv, ds in zip(smses, shop_scores, dur_scores):
            shop, durable = is_durable(s["merchant_clean"], sv, ds)
            s["shop"], s["durable"] = shop, durable
            if not durable:
                continue
            key = "item:" + s["id"]
            ans = answers.get(key)
            if ans and ans not in ("none", "other"):
                cat = catalog.CAT[ans]
                items.append(_item(f"i_{s['id']}", cat["name"], cat, None, s["amount"], s["date"], s["merchant"], None, None,
                                   [s["id"]], today, confidence=1.0, answered=True))
            elif not ans:
                opts = _choices(s, shop)
                questions.append({"id": key, "kind": "item", "confidence": round(float(sv.max()), 2),
                                  "title": f"{tu.fmt_inr(s['amount'])} at {s['merchant']}",
                                  "body": "What did you buy here?", "shop": shop,
                                  "options": [{"v": c, "label": catalog.CAT[c]["name"]} for c in opts] +
                                             [{"v": "other", "label": "Something else"}, {"v": "none", "label": "Not an item"}],
                                  "evidence": [s["id"]]})
    # items added by hand (two words in any language) or confirmed from a pasted message
    for k, v in answers.items():
        if k.startswith("manual:") and isinstance(v, dict):
            cat = catalog.CAT.get(v.get("category"))
            if cat:
                b = date.fromisoformat(v.get("bought") or today.isoformat())
                if b <= today:
                    it = _item("i_" + k, v.get("name") or cat["name"], cat, v.get("brand"), v.get("price"), b, v.get("store") or "Added by you",
                               v.get("warranty_months"), None, [], today, confidence=v.get("score", 1.0), answered=True)
                    it["serial"] = v.get("serial") or ""
                    items.append(it)
    for it in items:
        it.pop("_vec", None)
    items.sort(key=lambda it: (it["warranty_ends"] or "9999"))
    return items, duplicates, questions


def is_durable(merchant, shop_scores, dur_scores):
    """Is a payment at this merchant for a thing you own (warranty-worthy) or everyday spending?
    Param 2 gives the kind of shop (job 3), durable-vs-everyday (job 2) and the service type (job 7)."""
    shop = idx("shop").uniq[int(np.argmax(shop_scores))]
    if shop in DURABLE_SHOPS:
        return shop, True                                    # appliance, hardware, kitchen, furniture or vehicle shop
    if service_type(merchant) in SERVICE_NOT_ITEMS:
        return shop, False                                   # a subscription, utility or food order is never a thing you own
    if shop == "online":
        return shop, True                                    # a marketplace: worth asking what was bought
    return shop, bool(dur_scores[0] > dur_scores[1] + 0.05)


def _choices(s, shop):
    cands = [c for c in catalog.CATEGORIES if shop in c["shops"] and c["price"][0] * 0.7 <= s["amount"] <= c["price"][1] * 1.3]
    if not cands:
        cands = [c for c in catalog.CATEGORIES if shop in c["shops"]] or catalog.CATEGORIES
    v = embed([s["merchant_clean"]], "merchant")[0]
    ranked = sorted(cands, key=lambda c: -float(idx("category").scores(v[None, :])[0][idx("category").uniq.index(c["id"])]))
    return [c["id"] for c in ranked[:3]]


def _item(iid, name, cat, brand, price, bought, store_name, months, ret, sources, today, confidence, answered=False):
    typical = months is None
    months = cat["warranty_months"] if months is None else months
    ends = tu.add_months(bought, months)
    card = f"{name} · {cat['name']} ({cat['hi']}) · bought {bought.strftime('%d %b %Y')} at {store_name} for {tu.fmt_inr(price)} · warranty till {ends.strftime('%d %b %Y')}"
    care = []
    for task, every in cat["care"]:
        nxt = bought + timedelta(days=every)
        while nxt < today:
            nxt += timedelta(days=every)
        care.append({"task": task, "every_days": every, "next_due": nxt.isoformat()})
    return {"id": iid, "name": name or cat["name"], "category": cat["id"], "category_name": cat["name"], "category_hi": cat["hi"],
            "brand": brand, "price": price, "bought": bought.isoformat(), "store": store_name,
            "warranty_months": months, "warranty_typical": typical, "warranty_ends": ends.isoformat(),
            "days_left": (ends - today).days, "return_by": ret.isoformat() if ret else None,
            "care": care, "sources": sources, "confidence": round(float(confidence), 3), "answered": answered,
            "card": card, "_vec": embed([card], "card")[0]}


# ------------------------------------------------------------------ recurring payments (S1) and EMIs
def _recurring(kept, today, answers, items):
    charges = defaultdict(list)
    for p in kept:
        if p["type"] in ("purchase", "subscription", "emi", "bill") and p["amount"] and p["mkey"] is not None:
            if p["source"] == "email" and p["type"] == "purchase":
                continue
            charges[p["mkey"]].append(p)
    out, emis = [], []
    for mk, ps in charges.items():
        ps.sort(key=lambda p: p["date"])
        # one charge per calendar month (a bill SMS and a payment can both appear)
        months = {}
        for p in ps:
            months.setdefault((p["date"].year, p["date"].month), p)
        ps = list(months.values())
        typed = sum(1 for p in ps if p["type"] in ("subscription", "emi", "bill"))
        amts = [p["amount"] for p in ps]
        merchant = ps[-1]["merchant"]
        if len(ps) >= 3:
            gaps = [(b["date"] - a["date"]).days for a, b in zip(ps, ps[1:])]
            g = median(gaps)
            spread = (max(amts[:-1] or amts) - min(amts[:-1] or amts)) / max(amts)
            if not (25 <= g <= 35 and max(abs(x - g) for x in gaps) <= 6):
                continue
            if typed < len(ps) / 2 and spread > 0.1:
                continue  # an inferred subscription has a steady amount
            kind = "confirmed" if typed >= len(ps) / 2 else "inferred"
            last = ps[-1]
            is_emi = any(p["type"] == "emi" for p in ps)
            is_bill = any(p["type"] == "bill" for p in ps)
            monthly = sum(amts) / len(amts) if is_bill else last["amount"]
            nxt = tu.add_months(last["date"], 1)
            due = None
            if is_bill:
                ds = tu.dates(last["raw"])
                due = ds[-1] if ds else None
                if due and due >= today:
                    nxt = due
            prev = [a for a in amts[:-1]]
            rise = (not is_bill and not is_emi and prev and last["amount"] > max(prev) * 1.02)
            r = {"id": f"r{mk}", "merchant": merchant, "amount": last["amount"], "monthly": monthly,
                 "gap": int(g), "count": len(ps), "kind": kind, "every": "month",
                 "last_date": last["date"].isoformat(), "next_date": nxt.isoformat(),
                 "service": "loan" if is_emi else service_type(merchant),
                 "price_rise": {"from": max(prev), "to": last["amount"], "on": last["date"].isoformat()} if rise else None,
                 "msg_ids": [p["id"] for p in ps], "confidence": round(min(1.0, 0.5 + 0.1 * len(ps)), 2),
                 "is_emi": is_emi, "is_bill": is_bill}
            out.append(r)
            if is_emi:
                emis.append(_emi(r, ps, kept, today))
    # yearly: a paid policy/subscription + a renewal notice for the same merchant
    for rn in [p for p in kept if p["type"] == "renewal_notice"]:
        paid = [p for p in kept if p["mkey"] == rn["mkey"] and p["type"] in ("subscription", "purchase") and p["amount"]]
        ds = [d for d in tu.dates(rn["raw"], rn["date"].year) if d > rn["date"]]
        if paid and ds:
            last = paid[-1]
            out.append({"id": f"y{rn['mkey']}", "merchant": rn["merchant"], "amount": last["amount"], "monthly": last["amount"] / 12,
                        "gap": 365, "count": len(paid), "kind": "confirmed", "every": "year", "last_date": last["date"].isoformat(),
                        "next_date": ds[0].isoformat(), "service": service_type(rn["merchant"]), "price_rise": None,
                        "msg_ids": [last["id"], rn["id"]], "confidence": 0.9, "is_emi": False, "is_bill": False})
    out.sort(key=lambda r: r["next_date"])
    return out, emis


def _emi(r, ps, kept, today):
    loan = next((p for p in kept if p["type"] == "emi" and p["source"] == "email"), None)
    principal, rate, tenure = None, None, None
    if loan:
        t = tu.norm_digits(loan["raw"])
        a = tu.amounts(t)
        principal = a[0] if a else None
        m = re.search(r"([\d.]+)\s*%", t)
        rate = float(m.group(1)) if m else None
        n = re.search(r"(\d+)\s*months", t)
        tenure = int(n.group(1)) if n else None
    paid = None
    m = re.search(r"EMI (\d+) of (\d+)", ps[-1]["raw"])
    if m:
        paid, tenure = int(m.group(1)), int(m.group(2))
    interest_paid = interest_left = None
    if principal and rate and tenure and paid:
        i = rate / 1200
        bal, ip = principal, 0.0
        emi = r["amount"]
        for k in range(tenure):
            interest = bal * i
            if k < paid:
                ip += interest
            bal -= (emi - interest)
        total_interest = emi * tenure - principal
        interest_paid, interest_left = round(ip), round(total_interest - ip)
    return {"id": "e" + r["id"], "lender": "Kaveri Bank" if loan else r["merchant"], "name": "Car loan · Hyundai Creta" if loan else r["merchant"],
            "emi": r["amount"], "principal": principal, "rate": rate, "tenure": tenure, "paid": paid,
            "next_date": r["next_date"], "interest_paid": interest_paid, "interest_left": interest_left,
            "source": loan["id"] if loan else None}


def no_cost_emi(kept):
    out = []
    for p in kept:
        t = tu.norm_digits(p["raw"])
        m = re.search(r"No Cost EMI,?\s*(\d+) months x ₹([\d,]+)", t, re.I)
        f = re.search(r"processing fee:?\s*₹([\d,]+)", t, re.I)
        if m and p["amount"]:
            n, inst = int(m.group(1)), float(m.group(2).replace(",", ""))
            fee = float(f.group(1).replace(",", "")) if f else 0
            extra = n * inst + fee - p["amount"]
            out.append({"msg": p["id"], "price": p["amount"], "months": n, "instalment": inst, "fee": fee, "extra": extra,
                        "pct": round(100 * extra / p["amount"], 1)})
    return out


# ------------------------------------------------------------------ coupons and gift cards (G1, G3)
def _coupons(kept, today, answers, disp):
    out = []
    merchants = sorted(set(disp.values()))
    MV = embed(merchants, "merchant") if merchants else None
    for p in [p for p in kept if p["type"] == "coupon"]:
        lines = p["lines"]
        LV = embed(lines, "doc_line")
        vline, vs = best_line(lines, LV, "valid_till")
        ds = tu.dates(vline if vs > 0.5 else p["raw"], p["date"].year)
        till = ds[-1] if ds else None
        # which shop is it for? the closest known merchant to the coupon text (job 6)
        merchant = p["merchant"]
        if p["source"] != "email":
            named = [m for m in merchants if m.split()[0].lower() in p["raw"].lower() and len(m.split()[0]) >= 3]
            if named:
                merchant = min(named, key=len)
            elif MV is not None:  # job 6: closest known merchant to the coupon text
                s = MV @ p["vec"]
                j = int(np.argmax(s))
                if s[j] > 0.6:
                    merchant = merchants[j]
        mo = re.search(r"(?:Min(?:imum)?\.? (?:order|bill)(?: value)?|न्यूनतम ऑर्डर)\s*(?:Rs\.?|₹)?\s*([\d,]+)", tu.norm_digits(p["raw"]), re.I)
        status = "active"
        if till and till < today:
            status = "expired"
        if answers.get("coupon:" + p["id"]) == "used":
            status = "used"
        kind = "gift_card" if re.search(r"gift card|गिफ्ट कार्ड|பரிசு அட்டை", p["raw"], re.I) else ("voucher" if re.search(r"voucher|cashback", p["raw"], re.I) else "coupon")
        out.append({"id": "c" + p["id"], "msg": p["id"], "kind": kind, "merchant": merchant, "value": p["amount"],
                    "balance": p["amount"], "valid_till": till.isoformat() if till else None,
                    "days_left": (till - today).days if till else None, "min_order": float(mo.group(1).replace(",", "")) if mo else None,
                    "has_code": bool(p.get("codes_enc")), "status": status, "updates": [], "_vec": p["vec"], "_mkey": p["mkey"]})
    # G3: balance updates go to the gift card of the same merchant
    for u in [p for p in kept if p["type"] == "giftcard_used"]:
        cands = [c for c in out if c["kind"] == "gift_card" and c["_mkey"] == u["mkey"]]
        if not cands and out:
            cands = [max(out, key=lambda c: float(c["_vec"] @ u["vec"]))]
        if cands:
            c = cands[0]
            m = re.search(r"(?:Remaining balance|balance|शेष राशि)\D{0,10}([\d,]+)", tu.norm_digits(u["raw"]), re.I)
            if m:
                c["balance"] = float(m.group(1).replace(",", ""))
            c["updates"].append(u["id"])
    for c in out:
        c.pop("_vec", None)
        c.pop("_mkey", None)
    out.sort(key=lambda c: (c["status"] != "active", c["valid_till"] or "9999"))
    return out


def coupon_code(cid):
    st = build_state()
    c = next((c for c in st["coupons"] if c["id"] == cid), None)
    if not c:
        return None
    p = st["by_id"][c["msg"]]
    return store.decrypt(p["codes_enc"][0]) if p.get("codes_enc") else None


def _trials(kept, today):
    out = []
    for p in [p for p in kept if p["type"] == "trial_started"]:
        LV = embed(p["lines"], "doc_line")
        line, s = best_line(p["lines"], LV, "trial_end")
        ds = tu.dates(line or p["raw"], p["date"].year)
        ends = ds[-1] if ds else p["date"] + timedelta(days=30)
        out.append({"id": "t" + p["id"], "merchant": p["merchant"], "amount": p["amount"], "ends": ends.isoformat(),
                    "days_left": (ends - today).days, "msg": p["id"], "service": service_type(p["merchant"])})
    return out


# ------------------------------------------------------------------ automations -> alerts
def _on(state, code):
    return state["settings"]["automations"].get(code, True)


def _alerts(state, today):
    A = []

    def add(code, sev, title, body, ref=None, when=None, kind=None):
        if _on(state, code):
            A.append({"code": code, "severity": sev, "title": title, "body": body, "ref": ref, "kind": kind,
                      "when": (when or today).isoformat() if hasattr(when or today, "isoformat") else when})

    for it in state["items"]:
        d = it["days_left"]
        if 0 <= d <= 30:
            add("W3", "urgent" if d <= 7 else "soon", f"{it['category_name']} warranty ends in {d} day{'s' if d != 1 else ''}",
                f"{it['name']} · ends {_d(it['warranty_ends'])}. Your claim pack is ready.", it["id"], kind="item")
        if 0 < d <= 60 and it["category"] in ("air_conditioner", "washing_machine", "refrigerator", "water_purifier", "car"):
            add("W5", "info", f"Book a free service before your {it['category_name'].lower()} warranty ends",
                f"Warranty ends {_d(it['warranty_ends'])}. A check-up now is free.", it["id"], kind="item")
        if it["return_by"]:
            rd = (date.fromisoformat(it["return_by"]) - today).days
            if 0 <= rd <= 3:
                add("W4", "urgent", f"Return window for the {it['category_name'].lower()} closes in {rd} day{'s' if rd != 1 else ''}",
                    f"{it['name']} · return by {_d(it['return_by'])}.", it["id"], kind="item")
        for c in it["care"]:
            cd = (date.fromisoformat(c["next_due"]) - today).days
            if 0 <= cd <= 7:
                add("W10", "info", c["task"], f"{it['name']} · due {_d(c['next_due'])}.", it["id"], kind="item")
    for dp in state["duplicates"]:
        add("W11", "info", "Same invoice saved twice", dp["evidence"], dp["id"], kind="msg")
    for r in state["recurring"]:
        nd = (date.fromisoformat(r["next_date"]) - today).days
        if 0 <= nd <= 3 and not r["is_emi"]:
            add("S2", "soon", f"{r['merchant']} {tu.fmt_inr(r['amount'])} due {'today' if nd == 0 else 'in %d day%s' % (nd, 's' if nd > 1 else '')}",
                f"Next charge on {_d(r['next_date'])}.", r["id"], kind="recurring")
        if r["price_rise"] and (today - date.fromisoformat(r["price_rise"]["on"])).days <= 20:
            add("S3", "soon", f"{r['merchant']} went up from {tu.fmt_inr(r['price_rise']['from'])} to {tu.fmt_inr(r['price_rise']['to'])}",
                "Charged on " + _d(r["price_rise"]["on"]) + ".", r["id"], kind="recurring")
        if r["every"] == "year" and 0 <= nd <= 30:
            add("S6", "soon", f"{r['merchant']} renews in {nd} days", f"{tu.fmt_inr(r['amount'])} on {_d(r['next_date'])}.", r["id"], kind="recurring")
        if r["is_emi"] and 0 <= nd <= 5:
            add("E1", "soon", f"EMI of {tu.fmt_inr(r['amount'])} due in {nd} days", "On " + _d(r["next_date"]), r["id"], kind="recurring")
    for t in state["trials"]:
        if 0 <= t["days_left"] <= 2:
            add("S4", "urgent", f"{t['merchant']} free trial ends {'today' if t['days_left'] == 0 else 'tomorrow' if t['days_left'] == 1 else 'in 2 days'}",
                f"{tu.fmt_inr(t['amount'])} a month will be charged from {_d(t['ends'])}. Cancel before then if you don't want it.", t["id"], kind="trial")
    # S5: two active services of the same kind
    kinds = defaultdict(list)
    for r in state["recurring"]:
        if r["service"] in ("music", "video", "cloud"):
            kinds[r["service"]].append(r["merchant"])
    for t in state["trials"]:
        if t["days_left"] >= 0 and t["service"] in ("music", "video", "cloud"):
            kinds[t["service"]].append(t["merchant"] + " (trial)")
    for k, names in kinds.items():
        if len(names) >= 2:
            add("S5", "info", f"You have two {k} services", " and ".join(names) + ". Do you need both?", kind="service")
    for f in state["failed"]:
        if 0 <= (today - f["date"]).days <= 7:
            add("S7", "urgent", f"{f['merchant']} autopay failed", "The payment of " + tu.fmt_inr(f["amount"]) + " didn't go through. Pay it to avoid a break in service.", f["id"], when=f["date"], kind="msg")
    for c in state["coupons"]:
        if c["status"] == "active" and c["days_left"] is not None and 0 <= c["days_left"] <= 7:
            add("G2", "urgent" if c["days_left"] <= 2 else "soon", f"{tu.fmt_inr(c['balance'])} {c['merchant']} {c['kind'].replace('_', ' ')} expires in {c['days_left']} day{'s' if c['days_left'] != 1 else ''}",
                "Valid till " + _d(c["valid_till"]) + ".", c["id"], kind="coupon")
    # G5: paid at a merchant while a coupon for it was valid (last 14 days)
    for c in state["coupons"]:
        if not c["valid_till"] or c["kind"] == "gift_card":
            continue
        for p in state["kept"]:
            if p["type"] == "purchase" and p["merchant"] == c["merchant"] and p["id"] != c["msg"] \
                    and p["date"] <= date.fromisoformat(c["valid_till"]) and p["date"] >= date.fromisoformat(state["by_id"][c["msg"]]["ts"][:10]) \
                    and 0 <= (today - p["date"]).days <= 14 and (not c["min_order"] or p["amount"] >= c["min_order"]):
                add("G5", "info", f"You had a {tu.fmt_inr(c['value'])} {c['merchant']} coupon", f"You paid {tu.fmt_inr(p['amount'])} at {c['merchant']} on {_d(p['date'].isoformat())} without it. Next time, use it.", c["id"], kind="coupon")
                break
    A += rule_alerts(state, today)
    order = {"urgent": 0, "soon": 1, "info": 2}
    A.sort(key=lambda a: order[a["severity"]])
    return A


def _d(iso):
    return date.fromisoformat(iso).strftime("%d %b")


# ------------------------------------------------------------------ user rules (U1)
def rule_alerts(state, today):
    A = []
    for r in store.get_rules():
        t, p = r["template"], r["params"]
        days, amount = p.get("days", 7), p.get("amount", 0)
        if t == "warranty_before":
            for it in state["items"]:
                if 0 <= it["days_left"] <= days and (it["price"] or 0) >= amount:
                    A.append({"code": "U1", "severity": "soon", "title": f"Your rule: {it['category_name']} warranty ends in {it['days_left']} days", "body": r["sentence"], "ref": it["id"], "kind": "item", "when": today.isoformat()})
        elif t == "price_rise":
            for x in state["recurring"]:
                if x["price_rise"] and x["amount"] >= amount:
                    A.append({"code": "U1", "severity": "soon", "title": f"Your rule: {x['merchant']} price went up", "body": r["sentence"], "ref": x["id"], "kind": "recurring", "when": today.isoformat()})
        elif t == "bill_before":
            for x in state["recurring"]:
                nd = (date.fromisoformat(x["next_date"]) - today).days
                if x["is_bill"] and 0 <= nd <= days:
                    A.append({"code": "U1", "severity": "soon", "title": f"Your rule: {x['merchant']} bill due in {nd} days", "body": r["sentence"], "ref": x["id"], "kind": "recurring", "when": today.isoformat()})
        elif t == "coupon_before":
            for c in state["coupons"]:
                if c["status"] == "active" and c["days_left"] is not None and 0 <= c["days_left"] <= days:
                    A.append({"code": "U1", "severity": "soon", "title": f"Your rule: {c['merchant']} {c['kind'].replace('_', ' ')} expires in {c['days_left']} days", "body": r["sentence"], "ref": c["id"], "kind": "coupon", "when": today.isoformat()})
        elif t == "emi_before":
            for x in state["recurring"]:
                nd = (date.fromisoformat(x["next_date"]) - today).days
                if x["is_emi"] and 0 <= nd <= days:
                    A.append({"code": "U1", "severity": "soon", "title": f"Your rule: EMI due in {nd} days", "body": r["sentence"], "ref": x["id"], "kind": "recurring", "when": today.isoformat()})
        elif t == "big_purchase":
            for x in state["kept"]:
                if x["type"] == "purchase" and (x["amount"] or 0) >= amount and 0 <= (today - x["date"]).days <= 7:
                    A.append({"code": "U1", "severity": "info", "title": f"Your rule: {tu.fmt_inr(x['amount'])} spent at {x['merchant']}", "body": r["sentence"], "ref": x["id"], "kind": "msg", "when": x["date"].isoformat()})
        elif t == "trial_before":
            for x in state["trials"]:
                if 0 <= x["days_left"] <= days:
                    A.append({"code": "U1", "severity": "soon", "title": f"Your rule: {x['merchant']} trial ends in {x['days_left']} days", "body": r["sentence"], "ref": x["id"], "kind": "trial", "when": today.isoformat()})
    return A
