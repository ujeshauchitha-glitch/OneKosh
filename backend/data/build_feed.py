"""Builds the synthetic message feed for the fictional Kulkarni family (Pune).

Run:  python data/build_feed.py
Writes data/feed.jsonl (what the app reads) and data/truth.json (correct
answers, read ONLY by the evaluation script). Everything here is made up:
names, accounts, codes and shops are fictional. Real brand names appear only
as the products and services an ordinary Indian family uses.
"""
import json
import os
import random
from datetime import date, datetime, timedelta

random.seed(17)
HERE = os.path.dirname(os.path.abspath(__file__))
feed, truth = [], {}


def add(ts, source, sender, text, t_type, lang="en", subject=None, merchant=None, durable=None,
        category=None, shop=None, extra=None):
    mid = f"m{len(feed) + 1:04d}"
    rec = {"id": mid, "ts": ts if isinstance(ts, str) else ts.strftime("%Y-%m-%dT%H:%M"),
           "source": source, "sender": sender, "text": text}
    if subject:
        rec["subject"] = subject
    feed.append(rec)
    truth[mid] = {"type": t_type, "lang": lang, "merchant": merchant, "durable": durable,
                  "category": category, "shop": shop, **(extra or {})}
    return mid


def dt(y, m, d, h=None):
    return datetime(y, m, d, h if h is not None else random.randint(8, 21), random.randint(0, 59))


def money(x):
    s = f"{x:,.0f}"
    # Indian grouping for 1,00,000+
    if x >= 100000:
        n = f"{int(x)}"
        s = n[:-3]
        s = ",".join([s[max(0, i - 2):i] for i in range(len(s), 0, -2)][::-1]) + "," + n[-3:]
    return s


def bal():
    return money(random.randint(8000, 90000)) + f".{random.randint(10, 99)}"


BANK = "VM-KVRBNK"   # fictional Kaveri Bank
CARD = "AD-SUVCRD"   # fictional Suvarna Bank card
UPI = "GPay"

SMS_EN = "Rs {amt} debited from A/c XX4821 on {d} at {m}. Avl Bal Rs {bal}. Not you? Call 1800-000-0000"
SMS_HI = "आपके खाते XX4821 से {d} को {m} पर ₹{amt} डेबिट हुए। उपलब्ध शेष ₹{bal}"
SMS_MR = "तुमच्या खाते XX4821 मधून {d} रोजी {m} येथे ₹{amt} वजा झाले. शिल्लक ₹{bal}"
SMS_TA = "உங்கள் கணக்கு XX4821 இலிருந்து {d} அன்று {m} இல் ₹{amt} பற்று வைக்கப்பட்டது. இருப்பு ₹{bal}"
CARD_EN = "You have spent Rs {amt} on your Suvarna Card XX9012 at {m} on {d}."
UPI_EN = "Paid ₹{amt} to {m} via UPI. UPI Ref 4{ref}"
UPI_HING = "₹{amt} {m} ko bhej diye UPI se. Ref 4{ref}"


def spend(when, merchant_text, canon, amt, lang, durable, shop, category=None, via=None):
    d = when.strftime("%d-%m-%y")
    fmt = {"en": SMS_EN, "hi": SMS_HI, "mr": SMS_MR, "ta": SMS_TA}
    if via == "card":
        text, src, snd = CARD_EN.format(amt=money(amt), m=merchant_text, d=d), "sms", CARD
    elif via == "upi":
        text, src, snd = UPI_EN.format(amt=money(amt), m=merchant_text, ref=random.randint(10**10, 10**11)), "notif", UPI
    elif via == "upi_hing":
        text, src, snd = UPI_HING.format(amt=money(amt), m=merchant_text, ref=random.randint(10**10, 10**11)), "notif", UPI
        lang = "hinglish"
    else:
        text, src, snd = fmt[lang].format(amt=money(amt), m=merchant_text, d=d, bal=bal()), "sms", BANK
    return add(when, src, snd, text, "purchase", lang, merchant=canon, durable=durable, category=category, shop=shop,
               extra={"amount": amt})


# ------------------------------------------------------------------ everyday spending (Jul-Dec 2026)
everyday = [
    ("DMART KOTHRUD", "DMart", "grocery", (900, 3200), "en", None),
    ("SHREE KIRANA STORES", "Shree Kirana", "grocery", (250, 900), "mr", None),
    ("HP PETROL PUMP PAUD RD", "HP Petrol", "fuel", (500, 1500), "en", "card"),
    ("SWIGGY", "Swiggy", "food", (250, 700), "en", "upi"),
    ("ZOMATO", "Zomato", "food", (300, 800), "hi", None),
    ("APOLLO PHARMACY", "Apollo Pharmacy", "pharmacy", (150, 900), "ta", None),
    ("UBER INDIA", "Uber", "food", (120, 450), "en", "upi"),
    ("Ramesh Sabzi Wala", "Sabzi", "grocery", (60, 300), "hinglish", "upi_hing"),
]
start = date(2026, 7, 1)
for week in range(26):
    for (mt, canon, shop, (lo, hi), lang, via) in random.sample(everyday, 3):
        when = datetime.combine(start + timedelta(days=week * 7 + random.randint(0, 6)), datetime.min.time()).replace(hour=random.randint(9, 21), minute=random.randint(0, 59))
        if when > datetime(2026, 12, 31):
            continue
        spend(when, mt, canon, random.randint(lo, hi), lang, False, shop, via=via)
# a Zomato order on 12 Dec while a Zomato coupon was valid (G5)
spend(dt(2026, 12, 12, 20), "ZOMATO", "Zomato", 540, "hi", False, "food")

# ------------------------------------------------------------------ durable purchases WITH an order email
def order_email(when, store, store_canon, sender, item_line, amount, warranty_line, extra_lines=(), lang="en",
                category=None, subject=None, return_line=None):
    lines = [f"Dear Anil,", f"Thank you for your purchase from {store}.", f"Order date: {when.strftime('%d %b %Y')}",
             item_line, f"Order total: ₹{money(amount)}"]
    if warranty_line:
        lines.append(warranty_line)
    if return_line:
        lines.append(return_line)
    lines += list(extra_lines)
    lines.append("This is a fictional demo email.")
    return add(when, "email", sender, "\n".join(lines), "purchase", lang, subject=subject or f"Your {store} order is confirmed",
               merchant=store_canon, durable=True, category=category, shop="online", extra={"amount": amount})


order_email(dt(2024, 12, 20, 18), "ElectroMart Pune", "ElectroMart", "ElectroMart <orders@electromart.example>",
            "Item: LG 7 kg front-load washing machine", 32490, "Warranty: 2 years from date of purchase",
            category="washing_machine")
order_email(dt(2025, 1, 10, 13), "Kaveri Digital", "Kaveri Digital", "Kaveri Digital <billing@kaveridigital.example>",
            "Product: Dell Inspiron 14 laptop", 62990, "Warranty: 2 years (1 year + 1 year extended)",
            category="laptop")
add(dt(2025, 1, 12, 11), "email", "Dell Care <care@dell-care.example>",
    "Your Dell Inspiron 14 has been registered. Extended warranty activated. Warranty valid till 10 Jan 2027.",
    "warranty_registered", subject="Warranty registration successful", merchant="Dell", category="laptop")
# Gujarati invoice for the fridge, emailed twice (duplicate W11)
guj = ["પ્રિય અનિલભાઈ,", "સુરત ઇલેક્ટ્રોનિક્સ માંથી ખરીદી બદલ આભાર.", "બિલ નં. GJ-SRT-20931", "તારીખ: 14 Mar 2026",
       "વસ્તુ: ગોદરેજ 260 લિટર રેફ્રિજરેટર", "કુલ રકમ: ₹28,500", "વોરંટી: 1 વર્ષ, કોમ્પ્રેસર 10 વર્ષ", "This is a fictional demo email."]
add(dt(2026, 3, 14, 17), "email", "Surat Electronics <bill@suratelectronics.example>", "\n".join(guj), "purchase", "gu",
    subject="તમારું બિલ / Your invoice GJ-SRT-20931", merchant="Surat Electronics", durable=True, category="refrigerator", shop="online",
    extra={"amount": 28500, "dup_group": "fridge"})
add(dt(2026, 3, 16, 10), "email", "Anil Kulkarni <anil.k@family.example>", "Fwd: " + "\n".join(guj), "purchase", "gu",
    subject="Fwd: તમારું બિલ / Your invoice GJ-SRT-20931", merchant="Surat Electronics", durable=True, category="refrigerator", shop="online",
    extra={"amount": 28500, "dup_group": "fridge"})
order_email(dt(2026, 2, 10, 12), "CoolHome Appliances", "CoolHome", "CoolHome <orders@coolhome.example>",
            "Item: Voltas 1.5 ton inverter split AC", 38990, "Warranty: 1 year comprehensive",
            category="air_conditioner")
order_email(dt(2025, 10, 2, 19), "Kaveri Digital", "Kaveri Digital", "Kaveri Digital <billing@kaveridigital.example>",
            "Product: Sony 43 inch LED TV", 38900, "Warranty: 1 year", category="television")
order_email(dt(2026, 6, 22, 15), "Kent RO Store", "Kent RO", "Kent RO <care@kentro.example>",
            "Item: Kent Grand water purifier RO UV", 15500, "Warranty: 1 year. Change the filter every 6 months.",
            category="water_purifier")
# phone with "no-cost EMI" (E3)
order_email(dt(2026, 8, 3, 21), "Flipkart", "Flipkart", "Flipkart <no-reply@flipkart.example>",
            "Item: Samsung Galaxy S24 smartphone", 74999, "Warranty: 1 year manufacturer warranty",
            extra_lines=["Payment: No Cost EMI, 6 months x ₹12,500", "EMI processing fee: ₹1,199"], category="smartphone")
spend(dt(2026, 8, 3, 21), "FLIPKART INTERNET", "Flipkart", 74999, "en", True, "online", "smartphone", via="card")
# mixer in Hindi (Flipkart Hindi email) for the repair demo
hin = ["प्रिय अनिल जी,", "Flipkart से खरीदारी के लिए धन्यवाद।", "ऑर्डर की तारीख: 05 Sep 2026", "वस्तु: बजाज 750 वॉट मिक्सर ग्राइंडर",
       "कुल राशि: ₹3,299", "वारंटी: 2 वर्ष", "This is a fictional demo email."]
add(dt(2026, 9, 5, 20), "email", "Flipkart <no-reply@flipkart.example>", "\n".join(hin), "purchase", "hi",
    subject="आपका ऑर्डर कन्फ़र्म हो गया", merchant="Flipkart", durable=True, category="mixer_grinder", shop="online", extra={"amount": 3299})
spend(dt(2026, 9, 5, 20), "FLIPKART INTERNET", "Flipkart", 3299, "en", True, "online", "mixer_grinder", via="card")
# kettle ordered 12 Dec, 10-day return window (W4)
order_email(dt(2026, 12, 12, 10), "Amazon", "Amazon", "Amazon.in <order-update@amazon.example>",
            "Item: Pigeon electric kettle 1.5 L", 1199, "Warranty: 1 year",
            return_line="Return window closes on 22 Dec 2026", category="kettle")
spend(dt(2026, 12, 12, 10), "AMAZON PAY INDIA", "Amazon", 1199, "en", True, "online", "kettle", via="card")
add(dt(2026, 12, 13, 9), "sms", "AD-AMAZON", "Your Amazon order with Pigeon electric kettle has been shipped and will arrive tomorrow.",
    "order_shipped", merchant="Amazon")
add(dt(2026, 12, 14, 18), "sms", "AD-AMAZON", "Delivered: your Pigeon electric kettle was delivered today.", "order_shipped", merchant="Amazon")

# ------------------------------------------------------------------ durable purchases WITHOUT an email (one-tap question)
spend(dt(2026, 12, 11, 18), "SHREE HARDWARE AND ELECTRICALS", "Shree Hardware", 1249, "en", True, "hardware", "electric_iron")
spend(dt(2026, 11, 28, 12), "ANNAPURNA STEEL AND UTENSILS", "Annapurna Steel", 2150, "mr", True, "kitchen", "pressure_cooker")
spend(dt(2026, 11, 2, 17), "OM SAI ELECTRICALS", "Om Sai Electricals", 1890, "hi", True, "hardware", "ceiling_fan")

# ------------------------------------------------------------------ recurring payments
for i, m in enumerate(range(7, 13)):
    n = 17 + i
    add(dt(2026, m, 5, 9), "sms", BANK, f"EMI {n} of 60 of Rs 14,250 for your car loan A/c XX7710 debited on 05-{m:02d}-26. Avl Bal Rs {bal()}",
        "emi", merchant="Car loan", extra={"amount": 14250})
add(dt(2025, 3, 2, 11), "email", "Kaveri Bank Loans <loans@kaveribank.example>",
    "Your car loan for Hyundai Creta MH12 AB 1234 is sanctioned.\nLoan amount: ₹6,78,000\nInterest rate: 9.5% p.a.\nTenure: 60 months\nEMI: ₹14,250 on the 5th of every month\nThis is a fictional demo email.",
    "emi", subject="Car loan sanctioned", merchant="Car loan", extra={"amount": 14250})
add(dt(2025, 3, 1, 16), "email", "Kaveri Motors <sales@kaverimotors.example>",
    "Thank you for buying your Hyundai Creta, registration MH12 AB 1234.\nVehicle: Hyundai Creta SX petrol\nOn-road price: ₹15,40,000\nWarranty: 3 years or 1,00,000 km\nThis is a fictional demo email.",
    "purchase", subject="Welcome to the Hyundai family", merchant="Kaveri Motors", durable=True, category="car", shop="auto", extra={"amount": 1540000})

net_forms = [("NETFLIX.COM MUMBAI", "card", "en"), ("नेटफ्लिक्स सदस्यता", "sms_hi", "hi"), ("UPI/Netflix/autopay", "upi", "en")]
for i, m in enumerate(range(7, 13)):
    amt = 699 if m == 12 else 649
    form, via, lang = net_forms[i % 3]
    when = dt(2026, m, 27, 6)
    if via == "card":
        add(when, "sms", CARD, CARD_EN.format(amt=money(amt), m=form, d=when.strftime("%d-%m-%y")), "purchase", merchant="Netflix", durable=False, shop="online", extra={"amount": amt})
    elif via == "sms_hi":
        add(when, "sms", BANK, f"आपके खाते XX4821 से {form} के लिए ₹{amt} का भुगतान हुआ। उपलब्ध शेष ₹{bal()}", "subscription", "hi", merchant="Netflix", extra={"amount": amt})
    else:
        add(when, "notif", UPI, f"Autopay of ₹{amt} to {form} successful.", "subscription", merchant="Netflix", extra={"amount": amt})

for m in range(7, 12):
    add(dt(2026, m, 18, 7), "notif", UPI, f"Autopay of ₹399 to JIO FIBER successful for your broadband plan.", "subscription", merchant="Jio Fiber", extra={"amount": 399})
add(dt(2026, 12, 18, 7), "sms", "JD-JIOINF", "आपका ₹399 का JioFiber ऑटोपे अपर्याप्त शेष राशि के कारण विफल हो गया। कृपया सेवा बाधित होने से पहले भुगतान करें।",
    "autopay_failed", "hi", merchant="Jio Fiber", extra={"amount": 399})

for m in range(7, 13):
    add(dt(2026, m, 21, 8), "sms", CARD, CARD_EN.format(amt="119", m="SPOTIFY INDIA", d=f"21-{m:02d}-26"), "purchase", merchant="Spotify", shop="online", durable=False, extra={"amount": 119})
for m in range(7, 13):
    add(dt(2026, m, 28, 9), "sms", "VM-AIRTEL", f"Thank you! Payment of Rs 299 received for your Airtel postpaid bill for {datetime(2026, m, 1).strftime('%B')}.",
        "subscription", merchant="Airtel", extra={"amount": 299})
for m in range(7, 13):
    add(dt(2026, m, 30 if m != 12 else 30, 10), "sms", "VM-MNGLTD", f"MNGL piped gas bill paid: Rs 226 for consumer no. 4410XXXX. Thank you.",
        "bill", merchant="MNGL", extra={"amount": 226})
for m in range(9, 13):
    add(dt(2026, m, 15, 6), "sms", CARD, CARD_EN.format(amt="130", m="GOOGLE *GOOGLE ONE", d=f"15-{m:02d}-26"), "purchase", merchant="Google One", shop="online", durable=False, extra={"amount": 130})
elec = {7: 980, 8: 1010, 9: 1060, 10: 940, 11: 1010, 12: 1240}
for m, a in elec.items():
    add(dt(2026, m, 8, 11), "sms", "VM-MSEDCL", f"महावितरण: ग्राहक क्र. 1700XXXX चे {datetime(2026, m, 1).strftime('%B')} महिन्याचे वीज बिल ₹{money(a)} आहे. देय तारीख 19-{m:02d}-2026.",
        "bill", "mr", merchant="MSEDCL", extra={"amount": a, "due": f"2026-{m:02d}-19"})
# yearly health cover
add(dt(2026, 1, 12, 12), "email", "Suraksha Health <renewals@surakshahealth.example>",
    "Your family floater health policy SHI-55102 is renewed.\nPremium paid: ₹14,400\nCover till: 11 Jan 2027\nThis is a fictional demo email.",
    "subscription", subject="Policy renewed", merchant="Suraksha Health", extra={"amount": 14400})
add(dt(2026, 12, 12, 9), "email", "Suraksha Health <renewals@surakshahealth.example>",
    "प्रिय अनिल जी, आपकी फैमिली फ्लोटर पॉलिसी SHI-55102 का नवीनीकरण 12 जनवरी 2027 को देय है।\nप्रीमियम: ₹14,400\nThis is a fictional demo email.",
    "renewal_notice", "hi", subject="पॉलिसी नवीनीकरण अनुस्मारक", merchant="Suraksha Health", extra={"amount": 14400, "due": "2027-01-12"})
# Tamil car-insurance renewal letter (search across languages)
add(dt(2026, 11, 20, 10), "email", "Kaveri General Insurance <motor@kaverigi.example>",
    "அன்புள்ள அனில், உங்கள் வாகன காப்பீடு (MH12 AB 1234) 2 மார்ச் 2027 அன்று புதுப்பிக்கப்பட வேண்டும்.\nபிரீமியம் தொகை: ₹9,850\nபாலிசி எண்: TN-MTR-4471902\nThis is a fictional demo email.",
    "renewal_notice", "ta", subject="வாகன காப்பீடு புதுப்பித்தல்", merchant="Kaveri General Insurance", extra={"amount": 9850, "due": "2027-03-02"})
# free trial (S4) + second music service (S5)
add(dt(2026, 11, 19, 21), "email", "YouTube Music <no-reply@youtube.example>",
    "Your YouTube Music Premium free trial has started.\nFree for 1 month, then ₹119 per month.\nYour trial ends on 19 Dec 2026. Cancel anytime before that to avoid being charged.\nThis is a fictional demo email.",
    "trial_started", subject="Welcome to YouTube Music Premium", merchant="YouTube Music", extra={"amount": 119, "ends": "2026-12-19"})

# ------------------------------------------------------------------ coupons and gift cards
coupons = [
    (dt(2026, 11, 20, 9), "email", "Myntra <gifts@myntra.example>", "Happy Birthday, Anil!\nHere is a Myntra gift card worth ₹1,000.\nGift card code: MYN-GC-7Q2K9\nValid till 24 Dec 2026\nValid on Myntra app and website\nThis is a fictional demo email.", "Myntra", "en", 1000, "2026-12-24", "Myntra gift card for you"),
    (dt(2026, 10, 1, 12), "email", "Amazon Pay <gc@amazon.example>", "You received an Amazon Pay gift card of ₹2,000.\nClaim code: AMZ-9KQ2-TR77\nValid till 30 Sep 2027\nRedeemable on Amazon\nThis is a fictional demo email.", "Amazon", "en", 2000, "2027-09-30", "Your Amazon Pay gift card"),
    (dt(2026, 12, 10, 13), "sms", "AD-SWIGGY", "Swiggy पर आपके लिए ₹150 की छूट! कूपन कोड: SWG150 | न्यूनतम ऑर्डर ₹299 | 31 दिसंबर तक मान्य", "Swiggy", "hi", 150, "2026-12-31", None),
    (dt(2026, 12, 5, 19), "sms", "AD-ZOMATO", "Flat ₹100 off on your next Zomato order. Use code ZOMSAVE100. Min order ₹249. Valid till 15 Dec 2026.", "Zomato", "en", 100, "2026-12-15", None),
    (dt(2026, 11, 25, 18), "email", "BookMyShow <offers@bookmyshow.example>", "Your movie voucher worth ₹200 is here.\nVoucher code: BMS-200-XK4\nValid till 10 Jan 2027 on BookMyShow\nThis is a fictional demo email.", "BookMyShow", "en", 200, "2027-01-10", "A movie on us"),
    (dt(2025, 1, 10, 14), "email", "Kaveri Digital <billing@kaveridigital.example>", "Thank you for shopping with Kaveri Digital. Here is a ₹500 store voucher for your next visit.\nVoucher code: KVD-500-LAP\nValid till 31 Mar 2027\nMinimum bill ₹5,000\nThis is a fictional demo email.", "Kaveri Digital", "en", 500, "2027-03-31", "A thank-you voucher"),
    (dt(2026, 12, 1, 8), "sms", "AD-SUVCRD", "Cashback alert! ₹50 Uber voucher credited for your Suvarna Card spends. Code UBR50SUV. Valid till 20-12-2026.", "Uber", "en", 50, "2026-12-20", None),
    (dt(2026, 12, 3, 11), "email", "Apollo Pharmacy <offers@apollo.example>", "आपके लिए ₹100 की छूट। कूपन कोड: APL100\nन्यूनतम ऑर्डर ₹499\n15 जनवरी 2027 तक मान्य\nThis is a fictional demo email.", "Apollo Pharmacy", "hi", 100, "2027-01-15", "आपका कूपन"),
]
for when, src, snd, text, merch, lang, val, till, subj in coupons:
    add(when, src, snd, text, "coupon", lang, subject=subj, merchant=merch, extra={"value": val, "valid_till": till})
add(dt(2026, 12, 3, 16), "email", "Amazon Pay <gc@amazon.example>",
    "₹650 has been used from your Amazon Pay gift card on your order.\nRemaining balance: ₹1,350\nThis is a fictional demo email.",
    "giftcard_used", subject="Gift card balance updated", merchant="Amazon", extra={"amount": 650, "balance": 1350})

# ------------------------------------------------------------------ refund, promos, OTPs, personal (filter tests)
add(dt(2026, 10, 14, 15), "sms", BANK, "Refund of Rs 499 for your returned order has been credited to A/c XX4821. Avl Bal Rs 41,210.55", "refund", merchant="Amazon", extra={"amount": 499})
promos = ["Mega sale! Get 50% off on all electronics this weekend only. Shop now.",
          "इस दिवाली भारी छूट! अभी खरीदें और पाएं 40% तक की बचत।",
          "Upgrade to our premium plan and get 2 months free.",
          "Your monthly account statement is ready to view in net banking.",
          "Pre-approved personal loan of Rs 5,00,000 waiting for you. Apply now."]
for i, p in enumerate(promos * 2):
    add(dt(2026, 7 + i % 6, 3 + i, 12), "sms", random.choice(["AD-OFFERS", "VM-KVRBNK", "AD-SHOPPY"]), p, "other")
for i in range(12):
    add(dt(2026, 7 + i % 6, 2 + i * 2, 10), "sms", random.choice(["VM-KVRBNK", "AD-AMAZON", "AD-SWIGGY"]),
        random.choice(["{otp} is your OTP for the transaction. Do not share it with anyone.",
                       "आपका OTP {otp} है। इसे किसी के साथ साझा न करें।",
                       "Use OTP {otp} to log in. Valid for 10 minutes."]).format(otp=random.randint(100000, 999999)), "otp")
for i, p in enumerate(["Reached home?", "Dinner at 8 tonight", "आई, मी उद्या येतो", "Call me when free", "Happy birthday bhai!", "அம்மா, நான் நாளை வருவேன்"]):
    add(dt(2026, 8 + i % 4, 5 + i, 20), "sms", f"+9198{random.randint(10000000, 99999999)}", p, "personal")

feed.sort(key=lambda r: r["ts"])
for i, r in enumerate(feed):  # stable ids in time order
    old = r["id"]
    r["id"] = f"m{i + 1:04d}"
    truth[r["id"] + "_new"] = truth.pop(old)
truth = {k[:-4]: v for k, v in truth.items()}

os.makedirs(HERE, exist_ok=True)
with open(os.path.join(HERE, "feed.jsonl"), "w", encoding="utf-8") as f:
    for r in feed:
        f.write(json.dumps(r, ensure_ascii=False) + "\n")
json.dump(truth, open(os.path.join(HERE, "truth.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
print(len(feed), "messages")
from collections import Counter
print(Counter(t["type"] for t in truth.values()))
print(Counter(t["lang"] for t in truth.values()))
