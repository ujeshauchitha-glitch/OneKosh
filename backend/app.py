"""OneKosh API server (FastAPI).

Run:  python -m uvicorn app:app --host 0.0.0.0 --port 8000
The Android app and the web app both talk to this server. The Param 2 API key
stays here (backend/.env) and is never sent to the phone.
"""
import json
import os
import time
from datetime import date, datetime

from fastapi import FastAPI, HTTPException, Query
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import FileResponse, JSONResponse
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel, Field

import catalog
import embed as emb
import engine
import features
import store
import textutil as tu
from understand import warm

HERE = os.path.dirname(os.path.abspath(__file__))
app = FastAPI(title="OneKosh API", docs_url=None, redoc_url=None, openapi_url=None)  # no public API explorer

# ------------------------------------------------------------------ security
# Only the app itself (same origin) and the local dev server may call this API from a browser.
app.add_middleware(CORSMiddleware, allow_origins=["http://localhost:5173", "http://127.0.0.1:5173"],
                   allow_methods=["GET", "POST", "DELETE"], allow_headers=["Content-Type", "X-OneKosh-Token"])

import hmac
import threading as _th
from collections import defaultdict as _dd, deque as _dq
from starlette.requests import Request
from starlette.responses import JSONResponse as _J

TOKEN = emb.ENV.get("ONEKOSH_TOKEN", "")          # shared secret: the phone app sends it, others on the Wi-Fi can't use the API
MAX_BODY = 32 * 1024                               # no request needs more than 32 KB
MAX_TEXT = 600                                     # longest question, problem, rule or pasted message we accept
LIVE = ("/api/search", "/api/repair", "/api/rules/parse", "/api/suggest", "/api/paste")   # calls that may reach Param 2
_hits = _dd(_dq)
_hits_lock = _th.Lock()


def _rate_ok(ip, path):
    """At most 30 Param 2 calls a minute and 240 calls in total a minute per device."""
    now = time.time()
    with _hits_lock:
        for k, limit in ((ip, 240), ((ip, "live"), 30)):
            if k != ip and not path.startswith(LIVE):
                continue
            q = _hits[k]
            while q and now - q[0] > 60:
                q.popleft()
            if len(q) >= limit:
                return False
            q.append(now)
    return True


@app.middleware("http")
async def guard(request: Request, call_next):
    path = request.url.path
    if path.startswith("/api/"):
        local = (request.client.host if request.client else "") in ("127.0.0.1", "::1", "testclient")   # the laptop itself
        if TOKEN and not local and path != "/api/health" and not hmac.compare_digest(request.headers.get("X-OneKosh-Token", ""), TOKEN):
            return _J({"detail": "This device isn't paired with the OneKosh server."}, status_code=401)
        if int(request.headers.get("content-length") or 0) > MAX_BODY:
            return _J({"detail": "Request too large."}, status_code=413)
        if len(str(request.url.query)) > 2 * MAX_TEXT:
            return _J({"detail": "Text too long."}, status_code=413)
        if not local and not _rate_ok(request.client.host if request.client else "?", path):
            return _J({"detail": "Too many requests. Please wait a minute."}, status_code=429)
    resp = await call_next(request)
    resp.headers["X-Content-Type-Options"] = "nosniff"
    resp.headers["X-Frame-Options"] = "DENY"
    resp.headers["Referrer-Policy"] = "no-referrer"
    resp.headers["Cache-Control"] = "no-store" if path.startswith("/api/") else resp.headers.get("Cache-Control", "no-cache")
    resp.headers["Content-Security-Policy"] = ("default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; "
                                               "font-src https://fonts.gstatic.com; connect-src 'self'; frame-ancestors 'none'")
    return resp


def _check_len(*texts):
    for t in texts:
        if t is not None and len(t) > MAX_TEXT:
            raise HTTPException(413, f"Please keep it under {MAX_TEXT} characters.")


@app.on_event("startup")
def _startup():
    try:
        warm()
        engine.build_state()
    except emb.ParamUnavailable as e:
        print("Param 2 not reachable and cache incomplete:", e)


def _today(t):
    if not t:
        return engine.DEFAULT_TODAY
    try:
        return date.fromisoformat(t)
    except ValueError:
        raise HTTPException(400, "today must be YYYY-MM-DD")


def _clean(o):
    """Make numpy values JSON-safe and drop internal fields."""
    if isinstance(o, dict):
        return {k: _clean(v) for k, v in o.items() if k not in ("vec", "codes_enc", "_vec") and not k.startswith("_")}
    if isinstance(o, (list, tuple)):
        return [_clean(x) for x in o]
    if hasattr(o, "item") and not isinstance(o, (str, bytes)):
        try:
            return o.item()
        except Exception:
            return str(o)
    if isinstance(o, (date, datetime)):
        return o.isoformat()
    return o


def _state(t):
    try:
        return engine.build_state(_today(t))
    except emb.ParamUnavailable as e:
        raise HTTPException(503, f"Param 2 API is not reachable and this isn't cached yet: {e}")


def _msg_view(p):
    return {"id": p["id"], "ts": p["ts"], "source": p["source"], "sender": p["sender"], "subject": p.get("subject"),
            "text": p["masked"], "type": p["type"], "type_score": round(p["type_score"], 3), "merchant": p.get("merchant"),
            "amount": p.get("amount")}


@app.get("/api/state")
def state(today: str = None):
    st = _state(today)
    monthly = sum(r["monthly"] for r in st["recurring"])
    t = date.fromisoformat(st["today"])
    week = [r for r in st["recurring"] if 0 <= (date.fromisoformat(r["next_date"]) - t).days <= 7]
    dropped = {}
    for p in st["procs"]:
        if p["dropped"]:
            dropped[p["dropped"]] = dropped.get(p["dropped"], 0) + 1
    active = [c for c in st["coupons"] if c["status"] == "active"]
    by_source = {}
    for p in st["procs"]:
        by_source[p["source"]] = by_source.get(p["source"], 0) + 1
    recent = sorted([p for p in st["kept"] if p["type"] in ("purchase", "coupon", "renewal_notice", "trial_started", "bill", "emi")],
                    key=lambda p: p["ts"], reverse=True)[:8]
    return _clean({
        "today": st["today"], "alerts": st["alerts"], "questions": st["questions"], "items": st["items"],
        "recurring": st["recurring"], "emis": st["emis"], "no_cost_emi": engine.no_cost_emi(st["kept"]),
        "coupons": st["coupons"], "trials": st["trials"], "duplicates": st["duplicates"],
        "totals": {"monthly": round(monthly), "yearly": round(monthly * 12), "this_week": sum(r["amount"] for r in week),
                   "this_week_count": len(week), "coupon_value": sum(c["balance"] or 0 for c in active), "coupon_count": len(active)},
        "counts": {"messages": len(st["procs"]), "kept": len(st["kept"]), "dropped": dropped, "items": len(st["items"]),
                   "by_source": by_source, "recurring": len(st["recurring"])},
        "this_week": week, "recent": [_msg_view(p) for p in recent],
        "sources": st["settings"]["sources"],
    })


@app.get("/api/messages")
def messages(today: str = None, type: str = None, q: str = None):
    st = _state(today)
    rows = [_msg_view(p) for p in st["kept"] if (not type or p["type"] == type)]
    rows.sort(key=lambda r: r["ts"], reverse=True)
    dropped = [{"id": p["id"], "ts": p["ts"], "source": p["source"], "reason": p["dropped"]} for p in st["procs"] if p["dropped"]]
    types = {}
    for p in st["kept"]:
        types[p["type"]] = types.get(p["type"], 0) + 1
    return _clean({"rows": rows, "types": types, "dropped": dropped, "duplicates": st["duplicates"]})


@app.get("/api/message/{mid}")
def message(mid: str, today: str = None):
    st = _state(today)
    p = st["by_id"].get(mid)
    if not p:
        raise HTTPException(404)
    return _clean(_msg_view(p))


class Answer(BaseModel):
    key: str
    value: object


@app.post("/api/answer")
def answer(a: Answer):
    store.set_answer(a.key, a.value)
    return {"ok": True}


@app.get("/api/coupon/{cid}/code")
def coupon_code(cid: str):
    code = engine.coupon_code(cid)
    if code is None:
        raise HTTPException(404, "No code saved for this coupon")
    return {"code": code}


@app.get("/api/search")
def search(q: str, today: str = None):
    _check_len(q)
    st = _state(today)
    try:
        return _clean(features.search(st, q))
    except emb.ParamUnavailable:
        raise HTTPException(503, "Live search needs the Param 2 API (closed after the event). Try one of the example questions.")


class RepairReq(BaseModel):
    problem: str
    item_id: str | None = None
    today: str | None = None


@app.post("/api/repair")
def repair(r: RepairReq):
    _check_len(r.problem)
    st = _state(r.today)
    try:
        return _clean(features.repair(st, r.problem, r.item_id))
    except emb.ParamUnavailable:
        raise HTTPException(503, "The repair helper needs the Param 2 API for new problems.")


class RuleReq(BaseModel):
    sentence: str
    template: str | None = None
    params: dict | None = None


@app.post("/api/rules/parse")
def rule_parse(r: RuleReq):
    _check_len(r.sentence)
    try:
        return features.parse_rule(r.sentence)
    except emb.ParamUnavailable:
        raise HTTPException(503, "Writing new rules needs the Param 2 API.")


@app.post("/api/rules")
def rule_add(r: RuleReq):
    if r.template not in catalog.RULE_TEMPLATES:
        raise HTTPException(400, "Unknown rule template")
    store.add_rule(r.sentence, r.template, r.params or {})
    return {"ok": True}


@app.get("/api/rules")
def rules():
    out = []
    for r in store.get_rules():
        t = catalog.RULE_TEMPLATES[r["template"]]
        p = r["params"]
        amount_txt = ((f" over {tu.fmt_inr(p['amount'])}" if r["template"] == "price_rise" else f" (items over {tu.fmt_inr(p['amount'])})") if p.get("amount") else "")
        out.append({**r, "label": t["label"].format(days=p.get("days", ""), amount=p.get("amount", ""), amount_txt=amount_txt)})
    return out


@app.delete("/api/rules/{rid}")
def rule_delete(rid: int):
    store.delete_rule(rid)
    return {"ok": True}


@app.get("/api/automations")
def automations(today: str = None):
    st = _state(today)
    on = st["settings"]["automations"]
    counts = {}
    for a in st["alerts"]:
        counts[a["code"]] = counts.get(a["code"], 0) + 1
    extra = {"W1": len(st["items"]), "S1": len(st["recurring"]), "G1": len(st["coupons"]), "W2": sum(1 for i in st["items"] if i["warranty_typical"]),
             "G3": sum(1 for c in st["coupons"] if c["updates"]), "E3": len(engine.no_cost_emi(st["kept"]))}
    rows = [{"code": k, "name": n, "group": g, "on": on.get(k, True), "fired": counts.get(k, 0) + extra.get(k, 0)}
            for k, (n, g) in engine.AUTOMATIONS.items()]
    return {"rows": rows}


class Toggle(BaseModel):
    code: str
    on: bool


@app.post("/api/automations")
def automation_toggle(t: Toggle):
    s = store.get_settings()["automations"]
    s[t.code] = t.on
    store.set_setting("automations", s)
    return {"ok": True}


class Sources(BaseModel):
    sms: bool = True
    notif: bool = True
    email: bool = True


@app.post("/api/sources")
def set_sources(s: Sources):
    store.set_setting("sources", s.model_dump())
    return {"ok": True}


class Paste(BaseModel):
    text: str
    source: str = "sms"
    sender: str = "VM-PASTED"
    today: str | None = None


@app.post("/api/paste")
def paste(p: Paste):
    _check_len(p.text, p.sender)
    t = _today(p.today)
    mid = store.add_user_msg(t.isoformat() + "T" + datetime.now().strftime("%H:%M"), p.source, p.sender, p.text)
    st = _state(p.today)
    proc = st["by_id"].get(mid)
    q = [x for x in st["questions"] if mid in x.get("evidence", [])]
    return _clean({"id": mid, "message": _msg_view(proc) if proc else None,
                   "dropped": next((x["dropped"] for x in st["procs"] if x["id"] == mid), None), "questions": q})


class Manual(BaseModel):
    name: str
    category: str
    price: float | None = Field(None, gt=0, lt=1e8)
    bought: str | None = None
    store: str | None = Field(None, max_length=60)
    brand: str | None = Field(None, max_length=40)
    warranty_months: int | None = Field(None, ge=0, le=240)
    serial: str | None = Field(None, max_length=40)
    score: float = 1.0


@app.post("/api/manual")
def manual(m: Manual):
    if m.category not in catalog.CAT:
        raise HTTPException(400, "Unknown category")
    try:
        date.fromisoformat(m.bought or date.today().isoformat())
    except ValueError:
        raise HTTPException(400, "Purchase date must look like 2026-12-17")
    m.name = m.name.strip()[:80]
    store.set_answer(f"manual:{int(time.time())}", m.model_dump())
    return {"ok": True}


@app.get("/api/suggest")
def suggest(text: str):
    _check_len(text)
    try:
        return features.suggest_category(text)
    except emb.ParamUnavailable:
        raise HTTPException(503, "Needs the Param 2 API for new text.")


@app.get("/api/categories")
def categories():
    return [{"id": c["id"], "name": c["name"], "hi": c["hi"], "warranty_months": c["warranty_months"]} for c in catalog.CATEGORIES]


class Consent(BaseModel):
    item_id: str
    party: str
    fields: list
    purpose: str


@app.get("/api/consents")
def consents():
    return store.get_consents()


@app.post("/api/consents")
def consent_add(c: Consent):
    store.add_consent(c.item_id, c.party, c.fields, c.purpose)
    return {"ok": True}


@app.post("/api/consents/{cid}/withdraw")
def consent_withdraw(cid: int):
    store.withdraw_consent(cid)
    return {"ok": True}


@app.get("/api/privacy")
def privacy():
    return {"sent_log": emb.sent_log(60), "model_calls": emb.call_stats(), "model": emb.MODEL}


@app.post("/api/delete_everything")
def delete_everything():
    store.delete_everything()
    emb.clear_sent_log()
    return {"ok": True}


@app.get("/api/eval")
def eval_results():
    path = os.path.join(HERE, "eval", "results.json")
    if not os.path.exists(path):
        return {"ready": False}
    return {"ready": True, **json.load(open(path, encoding="utf-8"))}


@app.get("/api/claim_info")
def claim_info():
    """Everything the warranty-claim screen needs besides the item: sample service centres and common problems per appliance."""
    return {"centres": catalog.SERVICE_CENTRES,
            "problems": {cat: [t for t, _ in secs] for cat, secs in catalog.MANUALS.items()}}


@app.get("/api/health")
def health():
    return {"ok": True, "model": emb.MODEL, "has_key": bool(emb.API_KEY)}


# ------------------------------------------------------------------ home page: download the Android app
SITE = os.path.join(HERE, "site")
APK = os.path.join(HERE, "..", "release", "OneKosh.apk")
SHOTS = os.path.join(HERE, "..", "docs", "screenshots")


@app.get("/")
def home():
    return FileResponse(os.path.join(SITE, "index.html"))


@app.get("/download/OneKosh.apk")
def download():
    if not os.path.exists(APK):
        raise HTTPException(404, "The APK hasn't been built yet.")
    return FileResponse(APK, media_type="application/vnd.android.package-archive", filename="OneKosh.apk")


if os.path.isdir(SHOTS):
    app.mount("/screenshots", StaticFiles(directory=SHOTS), name="screenshots")
