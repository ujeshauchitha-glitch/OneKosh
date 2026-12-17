"""Search (jobs 13-14), repair helper (jobs 10-11) and the rule builder (job 12)."""
import re
from datetime import date, timedelta

import numpy as np

import catalog
import store
import textutil as tu
from embed import embed
from understand import idx
from engine import service_type

# ------------------------------------------------------------------ search
WINDOWS = {"this_week": (0, 7), "next_week": (0, 14), "this_month": (0, 31), "next_month": (0, 62)}


def _cards(state):
    cards = []
    for it in state["items"]:
        cards.append(("item", it["id"], it["card"], it))
    for r in state["recurring"]:
        cards.append(("recurring", r["id"], f"{r['merchant']} · {r['service'] or ''} · recurring payment {tu.fmt_inr(r['amount'])} every {r['every']} · next {r['next_date']}", r))
    for c in state["coupons"]:
        cards.append(("coupon", c["id"], f"{c['merchant']} {c['kind'].replace('_', ' ')} worth {tu.fmt_inr(c['balance'])} · valid till {c['valid_till']} · coupon discount offer", c))
    for p in state["kept"]:
        if p["type"] in ("purchase", "renewal_notice", "emi", "bill", "subscription", "trial_started", "warranty_registered", "coupon") and (p["source"] == "email" or p["type"] != "purchase"):
            text = ((p.get("subject") or "") + "\n" + p["masked"])[:500]
            cards.append(("message", p["id"], text, {"id": p["id"], "type": p["type"], "merchant": p["merchant"], "ts": p["ts"],
                                                      "subject": p.get("subject"), "text": p["masked"][:400]}))
    return cards


_card_cache = {}


# words meaning "invoice / receipt" point to a purchased thing, not a monthly bill
INVOICE_WORDS = {"invoice", "receipt", "पावती", "रसीद", "चालान", "बीजक", "ரசீது", "રસીદ", "ইনভয়েস", "রসিদ", "రసీదు", "ఇన్వాయిస్", "ರಸೀದಿ", "رسید", "انوائس"}
IDENT = re.compile(r"\b[A-Z]{2}\s?\d{1,2}\s?[A-Z]{1,3}\s?\d{4}\b")   # Indian vehicle registration numbers
# boosts and cut-off, tuned on the development questions only (eval/testsets.py), never on eval/holdout.py
LEX_B, CAT_B, SVC_B, SIDE_B, SVC_T, CUT, PRODUCT_EDGE = 0.07, 0.08, 0.07, 0.03, 0.62, 0.07, 0.0
STOP = {"my", "me", "mera", "meri", "mere", "ki", "ka", "ke", "the", "is", "of", "a", "an", "to", "for", "and", "kab", "kya", "hai", "hain",
        "show", "find", "dikhao", "batao", "when", "does", "do", "i", "have", "any", "which", "what", "how", "much", "are", "this", "next",
        "मेरा", "मेरी", "मेरे", "की", "का", "के", "है", "दिखाओ", "माझे", "माझा", "माझी", "आहे", "என்", "எனது"}


def _title(kind, o):
    """The words a result is known by: what a person would type to find it."""
    if kind == "item":
        return f"{o['name']} {o['category_name']} {o['category_hi']} {o.get('brand') or ''} {o['store']}"
    if kind == "recurring":
        return f"{o['merchant']} {o.get('service') or ''}" + (" emi loan kist हप्ता" if o.get("is_emi") else "") + (" bill बिल" if o.get("is_bill") else "")
    if kind == "coupon":
        return f"{o['merchant']} coupon gift card voucher कूपन"
    return f"{o.get('merchant') or ''} {o.get('subject') or ''}"


_svc_cache = {}


def _service_of(name):
    """Param 2: which kind of service a merchant is (insurance, loan, electricity…), cached per name."""
    if name not in _svc_cache:
        _svc_cache[name] = service_type(name) if name else None
    return _svc_cache[name]


def search(state, q):
    """Hybrid search, in three steps.
    1. Param 2 matches the question against every item, payment, coupon and message (meaning, any language), and also
       against the product categories, the service types and the kinds of request.
    2. Plain code adds small boosts: an exact name typed by the user, the product category or service type Param 2
       found, and the kind of result the request asks for.
    3. Each monthly message is folded into the payment, coupon or item it belongs to (keeping the best score), and
       results much weaker than the best answer are dropped."""
    qv = embed([q], "query")[0]
    ranked = idx("intent").rank(qv, 2)
    intent, iscore = ranked[0]
    margin = iscore - ranked[1][1]
    when, wscore = idx("time").rank(qv, 1)[0]
    if wscore < 0.62:
        when = "none"
    cat, cat_s = idx("category").rank(qv, 1)[0]
    svc, svc_s = idx("service").rank(qv, 1)[0]
    key = (state["today"], id(state))
    if key not in _card_cache:
        cards = _cards(state)
        _card_cache.clear()
        _card_cache[key] = (cards, embed([c[2] for c in cards], "card"))
    cards, CV = _card_cache[key]
    sims = CV @ qv
    toks = {t for t in re.findall(r"\w+", q.lower()) if len(t) >= 2 and t not in STOP}
    sure_intent = iscore >= 0.6 and margin >= 0.015
    sure_svc = svc_s >= SVC_T
    sure_cat = cat_s >= 0.66
    cat_w, svc_w = CAT_B, SVC_B
    if sure_svc and sure_cat:                                   # both found: the closer Param 2 match leads, the other still counts a little
        if cat_s >= svc_s + PRODUCT_EDGE: svc_w = SIDE_B
        else: cat_w = SIDE_B

    # which group each card belongs to: messages fold into their item, payment or coupon
    rec_by_merchant = {c[3]["merchant"].lower(): ("rec", c[3]["merchant"].lower()) for c in cards if c[0] == "recurring"}
    coupon_by_msg = {c[3]["msg"]: ("coupon", c[1]) for c in cards if c[0] == "coupon"}
    coupon_by_merchant = {c[3]["merchant"].lower(): ("coupon", c[1]) for c in cards if c[0] == "coupon"}
    item_by_source = {s: ("item", c[1]) for c in cards if c[0] == "item" for s in c[3].get("sources", [])}
    # documents that share an identifier with an item (a vehicle number, a policy number) are about that item
    item_cat_by_ident = {}
    for c in cards:
        if c[0] == "item":
            for src in c[3].get("sources", []):
                for ident in IDENT.findall((state["by_id"].get(src) or {}).get("raw", "")):
                    item_cat_by_ident[re.sub(r"\s", "", ident)] = c[3]["category"]
    def linked_cat(obj):
        for ident in IDENT.findall(obj.get("text", "")):
            cat_ = item_cat_by_ident.get(re.sub(r"\s", "", ident))
            if cat_: return cat_
        return None
    for d in state.get("duplicates", []):                       # a saved-twice invoice belongs to the same item
        if d["of"] in item_by_source: item_by_source[d["id"]] = item_by_source[d["of"]]

    def group(kind, cid, obj):
        if kind == "item": return ("item", cid)
        if kind == "recurring": return ("rec", obj["merchant"].lower())
        if kind == "coupon": return ("coupon", cid)
        m = (obj.get("merchant") or "").lower()
        if obj["id"] in item_by_source: return item_by_source[obj["id"]]
        if obj["id"] in coupon_by_msg: return coupon_by_msg[obj["id"]]
        if obj["type"] in ("coupon", "giftcard_used") and m in coupon_by_merchant: return coupon_by_merchant[m]
        if m in rec_by_merchant and obj["type"] in ("subscription", "bill", "emi", "purchase"): return rec_by_merchant[m]
        return ("msg", m, obj["type"], obj["id"] if obj["type"] in ("renewal_notice", "trial_started") else "")

    best = {}
    for i, (kind, cid, text, obj) in enumerate(cards):
        sim = float(sims[i])
        if sim < 0.35:
            continue
        bonus = 0.0
        words = set(re.findall(r"\w+", _title(kind, obj).lower()))
        if toks & words or any(len(t) >= 4 and any(t in w for w in words) for t in toks):
            bonus += LEX_B                                     # the name they typed is in this result's name ("phone" in "smartphone")
        if sure_cat and ((kind == "item" and obj["category"] == cat) or (kind == "message" and linked_cat(obj) == cat)):
            bonus += cat_w                                     # Param 2: the question is about this kind of product (or a document linked to it)
        if sure_svc:
            s_of = obj.get("service") if kind == "recurring" else (_service_of(obj.get("merchant") or "") if kind in ("message", "coupon") else None)
            if s_of == svc:
                bonus += svc_w                                 # Param 2: the question is about this kind of service
        if kind == "item" and toks & INVOICE_WORDS:
            bonus += 0.05
        if sure_intent:
            if intent == "warranty" and kind == "item": bonus += 0.04
            if intent == "payments" and kind == "recurring": bonus += 0.04
            if intent == "emi" and kind == "recurring" and obj.get("is_emi"): bonus += 0.08
            if intent == "coupons" and kind == "coupon": bonus += 0.05
        total = sim + bonus
        g = group(kind, cid, obj)
        cur = best.get(g)
        summary = kind != "message"
        if cur is None:
            best[g] = [total, sim, bonus, i if summary else None, i]
        else:
            if total > cur[0]: cur[0], cur[1], cur[2], cur[4] = total, sim, bonus, i
            if summary: cur[3] = i
    groups = sorted(best.values(), key=lambda g: -g[0])
    best_raw = max((g[1] for g in groups), default=0.0)

    results = []
    for total, sim, bonus, summary_i, best_i in groups:
        i = summary_i if summary_i is not None else best_i      # show the item / payment / coupon, not one monthly message
        kind, cid, text, obj = cards[i]
        if results and (sim < 0.45 or (total < results[0]["rank_score"] - CUT and sim < best_raw - 0.04)):
            continue                                           # much weaker than the best answer: leave it out
        r = {"kind": kind, "id": cid, "score": round(sim, 3), "boost": round(bonus, 3), "rank_score": round(total, 3), "obj": obj}
        if kind == "message":
            lines = [l for l in obj["text"].split("\n") if l.strip()]
            if lines:
                LV = embed(lines, "doc_line")
                r["answer_line"] = lines[int(np.argmax(LV @ qv))]
        results.append(r)
        if len(results) == 6:
            break

    today = date.fromisoformat(state["today"])
    structured = None
    if sure_intent and intent == "payments":
        lo, hi = WINDOWS.get(when, (0, 31))
        due = [r for r in state["recurring"] if lo <= (date.fromisoformat(r["next_date"]) - today).days <= hi]
        structured = {"type": "payments", "window": when, "rows": due, "total": sum(r["amount"] for r in due)}
    elif sure_intent and intent == "warranty":
        top_item = next((r["obj"] for r in results if r["kind"] == "item"), None)
        structured = {"type": "warranty", "item": top_item,
                      "ending": [i for i in state["items"] if 0 <= i["days_left"] <= (WINDOWS.get(when, (0, 60))[1])]}
    elif sure_intent and intent == "coupons":
        structured = {"type": "coupons", "rows": [c for c in state["coupons"] if c["status"] == "active"]}
    elif sure_intent and intent == "emi":
        structured = {"type": "emi", "rows": state["emis"]}
    elif sure_intent and intent == "repair":
        structured = {"type": "repair"}
    confident = bool(results) and results[0]["score"] >= 0.5
    return {"q": q, "intent": intent, "intent_score": round(iscore, 3), "time": when, "category": cat if cat_s >= 0.66 else None,
            "service": svc if svc_s >= SVC_T else None,
            "results": results, "structured": structured, "confident": confident}


# ------------------------------------------------------------------ repair helper
def repair(state, problem, item_id=None):
    pv = embed([problem], "problem")[0]
    mi = idx("manual")
    item = next((i for i in state["items"] if i["id"] == item_id), None)
    # Each manual section scores on two Param 2 matches: the problem against the section (job 10),
    # plus half the problem's match to that section's appliance (job 4). Weight 0.5 was chosen on the test problems.
    cat_scores = idx("category").scores(pv[None, :])[0]
    cu = idx("category").uniq
    s = (mi.vecs @ pv) + 0.5 * np.array([cat_scores[cu.index(l.split("|")[0])] for l in mi.labels])
    ranked = []
    for j in np.argsort(-s):
        cat, k = mi.labels[j].split("|")
        if item and cat != item["category"]:
            continue
        if ranked and cat != ranked[0]["category"]:
            continue  # "also possible" stays with the same appliance
        title, text = catalog.MANUALS[cat][int(k)]
        ranked.append({"category": cat, "title": title, "text": text, "score": round(float(mi.vecs[j] @ pv), 3)})
        if len(ranked) == 3:
            break
    cat = item["category"] if item else (ranked[0]["category"] if ranked else None)
    if not item and cat:
        item = next((i for i in state["items"] if i["category"] == cat), None)  # None: we give the fix, no warranty claim
    in_warranty = bool(item and item["days_left"] >= 0)
    kind = "authorised" if in_warranty else "multibrand"
    centres = [c for c in catalog.SERVICE_CENTRES if cat in c["cats"] and c["kind"] == kind]
    if in_warranty and item and item.get("brand"):
        centres.sort(key=lambda c: item["brand"] not in c["brands"])
    complaint = None
    if item:
        complaint = (f"Hello, I need a service visit for my {item['category_name'].lower()} ({item['name']}), "
                     f"bought on {date.fromisoformat(item['bought']).strftime('%d %b %Y')} from {item['store']}. "
                     f"Problem: {problem}. "
                     + (f"It is under warranty until {date.fromisoformat(item['warranty_ends']).strftime('%d %b %Y')}; the invoice is attached." if in_warranty else "It is out of warranty; please share the visit charge.")
                     + " Address: [your address]. Phone: [your number].")
    return {"problem": problem, "category": cat, "item": item, "sections": ranked, "in_warranty": in_warranty,
            "centres": centres, "complaint": complaint}


# ------------------------------------------------------------------ rule builder (U1)
_WORDNUM = {"one": 1, "two": 2, "three": 3, "four": 4, "five": 5, "ek": 1, "do": 2, "teen": 3, "char": 4, "paanch": 5,
            "एक": 1, "दो": 2, "तीन": 3, "पांच": 5}
WEEK_RE = re.compile(r"\b(a week|one week|1 week|hafte|hafta|week)\b|हफ्ते|हफ़्ते|आठवड|வாரம்", re.I)
DAYS_RE = re.compile(r"(\d+|one|two|three|four|five|ek|do|teen|char|paanch|एक|दो|तीन|पांच)\s*(days?|din|दिन|दिवस|நாள்)", re.I)
AMT_RE = re.compile(r"(?:₹|rs\.?|inr)?\s*(\d[\d,]{2,})", re.I)


RULE_WORDS = {
    "emi_before": {"emi", "instalment", "installment", "kist", "किस्त", "क़िस्त", "हप्ता", "हप्त्याआधी", "তবণை", "தவணை", "ಕಂತು", "قسط"},
    "coupon_before": {"coupon", "coupons", "voucher", "gift", "कूपन", "கூப்பன்", "ಕೂಪನ್", "کوپن"},
    "trial_before": {"trial", "ट्रायल", "ட்ரையல்"},
    "warranty_before": {"warranty", "guarantee", "वारंटी", "गारंटी", "वॉरंटी", "உத்தரவாதம்", "ವಾರಂಟಿ", "وارنٹی"},
    "price_rise": {"price", "costlier", "दाम", "महंगी", "महंगा", "विலை", "விலை", "ಬೆಲೆ", "قیمت"},
    "big_purchase": {"spend", "spent", "kharcha", "खर्च", "செலவு", "ಖರ್ಚು", "خرچ"},
    "bill_before": {"bill", "bills", "बिल", "बिलों", "பில்", "ಬಿಲ್", "بل"},
}


def parse_rule(sentence):
    v = embed([sentence], "rule")[0]
    toks = set(re.findall(r"\w+", sentence.lower()))
    base = idx("rule").rank(v, len(catalog.RULE_TEMPLATES))
    # Param 2 picks the rule by meaning; a key word for a rule type ("instalment", "किस्त") adds a small nudge
    ranked = sorted(((t, sc + (0.05 if toks & RULE_WORDS.get(t, set()) else 0.0)) for t, sc in base), key=lambda x: -x[1])
    tid, score = ranked[0]
    t = catalog.RULE_TEMPLATES[tid]
    params = dict(t["defaults"])
    s = tu.norm_digits(sentence)
    m = DAYS_RE.search(s)
    if m:
        n = m.group(1).lower()
        params["days"] = int(n) if n.isdigit() else _WORDNUM.get(n, params.get("days", 7))
    elif WEEK_RE.search(s):
        params["days"] = 7
    a = [int(x.replace(",", "")) for x in AMT_RE.findall(s) if int(x.replace(",", "")) >= 100]
    if a and "amount" in params:
        params["amount"] = a[0]
    amount_txt = ((f" over {tu.fmt_inr(params['amount'])}" if tid == "price_rise" else f" (items over {tu.fmt_inr(params['amount'])})") if params.get("amount") else "")
    label = t["label"].format(days=params.get("days", ""), amount=params.get("amount", ""), amount_txt=amount_txt)
    return {"sentence": sentence, "template": tid, "score": round(score, 3), "params": params, "label": label,
            "confident": score >= 0.6, "alternatives": [{"template": x, "score": round(y, 3)} for x, y in ranked[1:]]}


# ------------------------------------------------------------------ manual add: two words in any language
def suggest_category(text):
    v = embed([text], "item_text")[0]
    return [{"id": c, "name": catalog.CAT[c]["name"], "hi": catalog.CAT[c]["hi"], "score": round(s, 3),
             "warranty_months": catalog.CAT[c]["warranty_months"]} for c, s in idx("category").rank(v, 3)]
