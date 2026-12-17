"""Deterministic text handling: filtering, masking and value parsing.

None of this uses a model. Filtering and masking happen BEFORE any text is
sent to Param 2, so OTPs, personal chats, balances, account numbers, PAN,
Aadhaar, phone numbers, email addresses and coupon codes never leave the device.
"""
import re
from datetime import date, datetime, timedelta

# ------------------------------------------------------------------ filter
OTP_RE = re.compile(r"\bOTP\b|one[- ]time password|ओटीपी|ஓடிபி", re.I)
DLT_RE = re.compile(r"^[A-Z]{2}-[A-Z0-9]{3,9}$")


def filter_reason(msg):
    """Return why a message is dropped on the phone, or None to keep it."""
    sender = msg.get("sender", "")
    text = msg.get("text", "")
    if msg["source"] == "sms":
        if not DLT_RE.match(sender):
            return "personal"          # from a phone number, not a registered business sender
        if OTP_RE.search(text):
            return "otp"
    if msg["source"] == "notif" and OTP_RE.search(text):
        return "otp"
    return None


# ------------------------------------------------------------------ mask
CODE_RE = re.compile(r"((?:gift card |claim |voucher |coupon )?code|कोड|குறியீடு|Use code)\s*[:\-]?\s*([A-Z0-9][A-Z0-9\-]{3,})", re.I)
BAL_RE = re.compile(r"(Avl\.? Bal\.?|Available balance|उपलब्ध शेष|शिल्लक|இருப்பு)\s*(?:Rs\.?|INR|₹)?\s*[\d,]+(?:\.\d+)?", re.I)
PAN_RE = re.compile(r"\b[A-Z]{5}\d{4}[A-Z]\b")
AADHAAR_RE = re.compile(r"\b\d{4}\s\d{4}\s\d{4}\b")
PHONE_RE = re.compile(r"(?:\+91[\-\s]?)?\b[6-9]\d{9}\b")
EMAIL_RE = re.compile(r"[\w.+-]+@[\w-]+\.[\w.-]+")
LONGNUM_RE = re.compile(r"\b\d{9,18}\b")
REF_RE = re.compile(r"(UPI )?Ref\.?\s*\d+", re.I)


def extract_codes(text):
    return [m.group(2) for m in CODE_RE.finditer(text)]


DEMO_LINE = re.compile(r"\n?This is a fictional demo email\.")


def mask(text):
    t = DEMO_LINE.sub("", text)
    t = CODE_RE.sub(lambda m: m.group(1) + ": [CODE]", t)
    t = BAL_RE.sub(lambda m: m.group(1) + " [BALANCE]", t)
    t = PAN_RE.sub("[PAN]", t)
    t = AADHAAR_RE.sub("[AADHAAR]", t)
    t = EMAIL_RE.sub("[EMAIL]", t)
    t = PHONE_RE.sub("[PHONE]", t)
    t = REF_RE.sub("", t)
    t = LONGNUM_RE.sub("[NUMBER]", t)
    return re.sub(r"[ \t]+", " ", t).strip()


# ------------------------------------------------------------------ digits, amounts
_DIGITS = str.maketrans("०१२३४५६७८९૦૧૨૩૪૫૬૭૮૯௦௧௨௩௪௫௬௭௮௯", "0123456789" * 3)
AMT_RE = re.compile(r"(?:Rs\.?|INR|₹)\s*([\d,]+(?:\.\d+)?)", re.I)


def norm_digits(s):
    return s.translate(_DIGITS)


def amounts(text):
    return [float(a.replace(",", "")) for a in AMT_RE.findall(norm_digits(text)) if a.replace(",", "").replace(".", "")]


def first_amount(text):
    a = amounts(text)
    return a[0] if a else None


# ------------------------------------------------------------------ dates
MONTHS = {
    1: ["jan", "january", "जनवरी", "जानेवारी", "ஜனவரி", "જાન્યુઆરી"],
    2: ["feb", "february", "फरवरी", "फेब्रुवारी", "பிப்ரவரி", "ફેબ્રુઆરી"],
    3: ["mar", "march", "मार्च", "மார்ச்", "માર્ચ"],
    4: ["apr", "april", "अप्रैल", "एप्रिल", "ஏப்ரல்", "એપ્રિલ"],
    5: ["may", "मई", "मे", "மே", "મે"],
    6: ["jun", "june", "जून", "ஜூன்", "જૂન"],
    7: ["jul", "july", "जुलाई", "जुलै", "ஜூலை", "જુલાઈ"],
    8: ["aug", "august", "अगस्त", "ऑगस्ट", "ஆகஸ்ட்", "ઓગસ્ટ"],
    9: ["sep", "sept", "september", "सितंबर", "सप्टेंबर", "செப்டம்பர்", "સપ્ટેમ્બર"],
    10: ["oct", "october", "अक्टूबर", "ऑक्टोबर", "அக்டோபர்", "ઓક્ટોબર"],
    11: ["nov", "november", "नवंबर", "नोव्हेंबर", "நவம்பர்", "નવેમ્બર"],
    12: ["dec", "december", "दिसंबर", "डिसेंबर", "டிசம்பர்", "ડિસેમ્બર"],
}
_MON = {w: m for m, ws in MONTHS.items() for w in ws}
_MON_RE = "|".join(sorted((re.escape(w) for w in _MON), key=len, reverse=True))
DATE_WORD_RE = re.compile(r"(\d{1,2})\s*(" + _MON_RE + r")[a-z]*\.?,?\s*(\d{4})?", re.I)
DATE_NUM_RE = re.compile(r"\b(\d{1,2})[-/](\d{1,2})[-/](\d{2,4})\b")


def dates(text, ref_year=2026):
    """All dates found in text, in order of appearance."""
    t = norm_digits(text)
    found = []
    for m in DATE_NUM_RE.finditer(t):
        d, mo, y = int(m.group(1)), int(m.group(2)), int(m.group(3))
        y = y + 2000 if y < 100 else y
        try:
            found.append((m.start(), date(y, mo, d)))
        except ValueError:
            pass
    for m in DATE_WORD_RE.finditer(t):
        d = int(m.group(1))
        mo = _MON.get(m.group(2).lower())
        y = int(m.group(3)) if m.group(3) else ref_year
        try:
            found.append((m.start(), date(y, mo, d)))
        except (ValueError, TypeError):
            pass
    return [d for _, d in sorted(found)]


# ------------------------------------------------------------------ durations (warranty)
DUR_RE = re.compile(r"(\d+)\s*(years?|yrs?|months?|वर्ष|वर्षे|साल|महीने|महिने|વર્ષ|மாதங்கள்|ஆண்டு|ஆண்டுகள்)", re.I)


def months_in(text):
    m = DUR_RE.search(norm_digits(text))
    if not m:
        return None
    n, unit = int(m.group(1)), m.group(2).lower()
    if unit.startswith(("month", "महीने", "महिने", "மாத")):
        return n
    return n * 12


# ------------------------------------------------------------------ merchant from SMS / notification text
MERCHANT_PATTERNS = [
    re.compile(r"\bat (.+?) on \d"),
    re.compile(r"\bon \d\d-\d\d-\d\d at (.+?)\."),
    re.compile(r"Paid ₹[\d,.]+ to (.+?) via UPI"),
    re.compile(r"^₹[\d,.]+ (.+?) ko bhej"),
    re.compile(r"Autopay of ₹[\d,.]+ to (.+?) successful"),
    re.compile(r"को (.+?) पर ₹"),
    re.compile(r"से (.+?) के लिए ₹"),
    re.compile(r"रोजी (.+?) येथे"),
    re.compile(r"அன்று (.+?) இல்"),
    re.compile(r"payment of Rs [\d,.]+ received for your (.+?) bill", re.I),
    re.compile(r"for your (car loan|home loan|personal loan)", re.I),
    re.compile(r"^([A-Z]{3,}) "),
    re.compile(r"Your (\w+(?: \w+)?) (?:order|free trial)"),
]
NOISE = re.compile(r"\b(UPI|autopay|\.COM|COM|INDIA|INTERNET|PVT|LTD|सदस्यता|subscription|MUMBAI|PUNE|BLR|BANGALORE|BENGALURU|DELHI|CHENNAI|GURGAON)\b|[/*]", re.I)


def merchant_from_text(msg):
    text = msg["text"]
    if msg["source"] == "email":
        return msg["sender"].split("<")[0].strip()
    for p in MERCHANT_PATTERNS:
        m = p.search(text)
        if m:
            return m.group(1).strip()
    s = msg.get("sender", "")
    return s.split("-", 1)[1] if "-" in s else s


def clean_merchant(name):
    n = NOISE.sub(" ", name or "")
    return re.sub(r"\s+", " ", n).strip() or (name or "")


def parse_ts(ts):
    return datetime.strptime(ts[:16], "%Y-%m-%dT%H:%M")


def add_months(d, n):
    y, m = d.year + (d.month - 1 + n) // 12, (d.month - 1 + n) % 12 + 1
    import calendar
    return date(y, m, min(d.day, calendar.monthrange(y, m)[1]))


def fmt_inr(x):
    if x is None:
        return ""
    x = round(x)
    s = str(int(abs(x)))
    if len(s) > 3:
        head, tail = s[:-3], s[-3:]
        parts = []
        while len(head) > 2:
            parts.insert(0, head[-2:])
            head = head[:-2]
        if head:
            parts.insert(0, head)
        s = ",".join(parts) + "," + tail
    return ("-" if x < 0 else "") + "₹" + s
