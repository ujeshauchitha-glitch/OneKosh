"""Exports saved results so the Android app can run with no server.

Run from backend/ while the Param 2 API is reachable (it fills any missing cache):
    python export_bundle.py
Writes ../android/app/src/main/assets/bundle.json. Every answer in it was produced by
the real pipeline (Param 2 + plain code); the app only replays them.
"""
import gzip
import json
import os
import shutil
import sys
import time
from datetime import date, timedelta

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "android", "app", "src", "main", "assets", "bundle.json")

# work on a clean copy of the user-choices database, then put the real one back
DB = os.path.join(HERE, "onekosh.db")
BAK = DB + ".bak"
if os.path.exists(DB):
    shutil.copy(DB, BAK)

try:
    import store
    store.delete_everything()
    from fastapi.testclient import TestClient
    import app as A
    import catalog
    from eval import testsets as T
    from eval import holdout as H

    def norm(s):
        return " ".join(s.lower().strip().rstrip("?.!।").split())

    with TestClient(A.app) as c:
        g = lambda p, **kw: c.get(p, params=kw).json()
        start, end = date(2026, 12, 10), date(2027, 1, 31)
        days = [(start + timedelta(d)).isoformat() for d in range((end - start).days + 1)]
        b = {"version": time.strftime("%Y-%m-%d %H:%M"), "demo_today": "2026-12-17", "states": {}, "automations": {}}
        for d in days:
            b["states"][d] = g("/api/state", today=d)
            b["automations"][d] = g("/api/automations", today=d)["rows"]
            print("state", d, file=sys.stderr)
        last = days[-1]
        allm = g("/api/messages", today=last)
        b["messages"] = {"rows": allm["rows"], "dropped": allm["dropped"]}
        b["message"] = {r["id"]: r for r in allm["rows"]}
        b["codes"] = {}
        for cpn in b["states"][last]["coupons"]:
            r = c.get(f"/api/coupon/{cpn['id']}/code")
            if r.status_code == 200:
                b["codes"][cpn["id"]] = r.json()["code"]

        searches = ["Mere laptop ki warranty?", "அடுத்த மாத கட்டணங்கள்", "khana order coupon", "माझे बिल कधी आहे?", "મારું વીજળી બિલ",
                    "Mere laptop ki warranty kab khatam hogi?", "agle mahine kitne automatic payments hain", "अगले हफ्ते कौन से बिल हैं",
                    "which payments are due this week", "show my subscriptions", "do I have any coupons", "my EMI", "warranties ending soon",
                    "find my invoice", "fridge not cooling", "gas bill", "electricity bill", "car insurance", "my phone", "washing machine", "AC",
                    "coupons", "EMI", "netflix", "health insurance", "laptop", "TV", "fridge", "मेरा मोबाइल", "कूपन दिखाओ", "बिजली का बिल",
                    "गाड़ी का बीमा", "मेरी EMI", "வாஷிங் மெஷின்", "என் கூப்பன்கள்", "माझे कूपन", "warranty", "bills this month"] + [q for q, _ in T.SEARCH] \
                   + [q for q, _ in T.SEARCH_DEV_MULTI] + [q for q, _, _ in H.HOLDOUT]
        b["search"] = {}
        for q in dict.fromkeys(searches):
            b["search"][norm(q)] = g("/api/search", q=q, today="2026-12-17")
        print("searches", len(b["search"]), file=sys.stderr)

        problems = ["ac kaam nahi kar raha", "mixer chalte chalte band ho jata hai", "fridge thanda nahi kar raha",
                    "வாஷிங் மெஷின் தண்ணீர் வெளியேறவில்லை", "phone charge nahi ho raha"] + [p for p, _ in T.PROBLEMS]
        b["repair"] = {}
        for p in dict.fromkeys(problems):
            b["repair"][norm(p)] = c.post("/api/repair", json={"problem": p, "today": "2026-12-17"}).json()
        print("repairs", len(b["repair"]), file=sys.stderr)

        rules = ["Remind me a week before any warranty over ₹10,000 ends", "500 se upar wale subscription ka price badhe to batao",
                 "gift card expire hone se 3 din pehle batao", "बिल की आखिरी तारीख से 2 दिन पहले याद दिलाओ"] + [s for s, _, _ in T.RULES]
        b["rules"] = {norm(s): c.post("/api/rules/parse", json={"sentence": s}).json() for s in dict.fromkeys(rules)}

        words = ["prestige cooker", "पंखा", "மிக்ஸி", "prestige cooker 5 litre", "पंखा उषा वाला"] + [t for t, _ in T.ITEM_PHRASES]
        b["suggest"] = {norm(w): g("/api/suggest", text=w) for w in dict.fromkeys(words)}

        b["categories"] = [{"id": x["id"], "name": x["name"], "hi": x["hi"], "warranty_months": x["warranty_months"],
                            "care": [[t, e] for t, e in x["care"]]} for x in catalog.CATEGORIES]
        b["templates"] = {k: v["label"] for k, v in catalog.RULE_TEMPLATES.items()}
        b["claim_info"] = g("/api/claim_info")
        b["privacy"] = g("/api/privacy")
        b["eval"] = g("/api/eval")

    raw = json.dumps(b, ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "wb") as f:  # the APK compresses assets itself
        f.write(raw)
    print(f"wrote {OUT}: {len(raw) / 1e6:.1f} MB")
finally:
    if os.path.exists(BAK):
        import store as S
        S._db.close()
        shutil.move(BAK, DB)
