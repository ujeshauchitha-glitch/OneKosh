# OneKosh (एक कोष) · Buy · Track · Repair

**BharatGen Embeddathon 2026 · Techfest, IIT Bombay** · Android app

**You never add anything.** Buy as usual. OneKosh reads the bank and UPI SMS, payment notifications and order emails a household already gets, understands them in any Indian language, and keeps every warranty, subscription, autopay, EMI, coupon and gift card in order, from a ₹299 kettle to a car. When something breaks, it prepares the warranty claim for you. It only asks when it isn't sure.

<p>
<img src="docs/screenshots/home.png" width="180" alt="Home"> <img src="docs/screenshots/search.png" width="180" alt="Tamil question, payments next month">
<img src="docs/screenshots/claim.png" width="180" alt="Warranty claim"> <img src="docs/screenshots/payments.png" width="180" alt="Payments">
<img src="docs/screenshots/things.png" width="180" alt="My things">
</p>

**Watch:** [3-minute demo video](docs/OneKosh-demo.mp4) (real screen recordings of the app).

**Try it:** install [`release/OneKosh.apk`](release/OneKosh.apk) on any Android 8+ phone. It runs on its own, with saved Param 2 results for every demo day, so no laptop or network is needed. Brand-new typed text goes to the OneKosh server (see How to run).

> **For judges, after 17 Dec 6 pm:** the APK runs standalone from saved Param 2 results, so no laptop is needed. Live Param 2 is used only for brand-new text while API access is open. Every embedding made during the build is cached in [`backend/cache.db`](backend/cache.db), so `python -m eval.run_eval` reproduces the numbers below after the API closes.

### Headline results (held-out questions, never used for tuning)

| | Param 2 (OneKosh) | Keyword search |
|---|---|---|
| Search: right answer first, 63 questions in 9 languages plus Hinglish | **100%** | 11.1% |
| Search: question and document in different languages (56 questions) | **100%** | 5.4% |
| Bengali, Telugu, Kannada, Urdu, Hindi, Tamil, Marathi, Gujarati, English, Hinglish | **100% in every language** | 0–60% |

The held-out questions ([`backend/eval/holdout.py`](backend/eval/holdout.py)) were written and frozen (SHA-256 in `holdout.sha256`, 17 Dec 09:19 IST) before this round of tuning; tuning used only the development questions. Full tables, including every question-language → document-language pair, are in [EVALUATION.md](EVALUATION.md).

> **This branch adds bill scanning (OCR), which the competition did not allow.** The version entered in the Embeddathon, with Param 2 as its only AI model and no OCR, is on `main` and in `release/OneKosh.apk`.

**Two AI models:** Param 2 Embedding understands messages and searches, and [Tesseract](https://github.com/tesseract-ocr/tesseract) reads the text on photographed bills. No LLM, no re-ranker, no other embedding model, no face recognition. OneKosh never writes text with AI; it finds, matches, sorts and groups, and ordinary code does dates and arithmetic.

## What it does

- **Auto-add.** Every message goes through: on-phone filter (OTPs and personal chats dropped) → masking (balances, account numbers, PAN, Aadhaar, phone, email, coupon codes) → Param 2 understanding → items, payments, coupons.
- **Scan a bill.** Photograph a bill, invoice or warranty card, or pick a photo or PDF. The phone reads it, in English, Hindi, Marathi, Tamil, Telugu, Kannada, Bengali, Gujarati or Urdu, and fills in the add form: item, date, price, shop, warranty and serial number. Anything hard to read is marked, and nothing is saved until you check it.
- **The one-tap question.** A bank SMS says where and how much, not what. If no order email matches, Param 2 works out the kind of shop and asks once: "₹1,249 at Shree Hardware: Electric iron / LED bulbs / Extension board?"
- **Warranties (W1–W11):** items found from invoice emails in English, Hindi and Gujarati; warranty lines read by meaning; typical warranty filled in when missing (and labelled); countdowns; return windows; "book a free service before it ends"; care reminders; claim pack; duplicate invoices.
- **Subscriptions and autopays (S1–S7):** recurring payments found by grouping merchant names across scripts (`NETFLIX.COM MUMBAI` = `नेटफ्लिक्स सदस्यता` = `UPI/Netflix/autopay`), upcoming charges, price rises, free trials ending, two services of the same kind, yearly renewals, failed autopays (Hindi SMS).
- **EMIs (E1, E3):** due dates, interest paid and left, and a "no-cost EMI" real-cost check.
- **Coupons and gift cards (G1–G5):** collected from messages, codes encrypted and hidden, expiry reminders, gift-card balances updated, "you had a coupon for this".
- **Write your own rule in any language (U1):** "500 se upar wale subscription ka price badhe to batao" → Param 2 matches it to a rule template → numbers read by ordinary code → you confirm.
- **Warranty claim in one place:** status (in or out of warranty, return window still open), tap the problem, and a claim pack is written for you (product, purchase date, store, price, invoice/order number read from the invoice, serial, warranty end date, proof). Share it to WhatsApp or email, show it at the counter in large text, call the service centre, and track the claim from sent to resolved. Works offline; details stay on the phone.
- **Repair helper:** describe the problem in any language → the matching manual section → brand service centre (in warranty) or multi-brand shop (out of warranty) → a ready-to-send complaint (fixed template).
- **Search in any language** with the answer line highlighted. Hybrid ranking: Param 2 matches the question to every item, payment, coupon and message, and to the product category and kind of request; plain code then adds small boosts for exact names, folds repeated monthly messages into one result and drops results much weaker than the best answer.
- **Privacy:** per-source switches, consent per purchase before sharing with a manufacturer (withdrawable), a "what left your phone" log, delete everything.
- **Demo date:** tap the calendar chip and slide "today" from 10 Dec 2026 to 31 Jan 2027 to watch automations fire.

## Security

- **Pairing key:** the phone app sends a secret key with every request; other devices on the same Wi-Fi are refused (`ONEKOSH_TOKEN` in `backend/.env`).
- **Limits:** at most 30 Param 2 calls and 240 requests a minute per device; requests over 32 KB and text over 600 characters are refused.
- **No leaks in logs:** the server runs with access logging off, so typed questions never land in a log file. The API explorer pages are switched off.
- **Browser hardening:** strict Content-Security-Policy, no framing, no-sniff, no-referrer, and `no-store` on every API response; CORS limited to the app itself.
- **On the phone:** everything the user adds (answers, rules, claims, phone number, address, name) is encrypted with AES-256-GCM using an Android Keystore key that never leaves the device; nothing is included in cloud backups or device transfers.
- **App lock:** optional fingerprint or PIN / pattern / password, re-asked after 30 seconds in the background. Face unlock is never used (it is an AI model); on phones with face unlock the lock uses the PIN only.
- **Screens:** optional screenshot blocking and hiding from Recents; coupon codes are always screenshot-protected, and copied codes are marked sensitive and wiped from the clipboard after a minute.
- **Masking before Param 2:** account numbers, balances, PAN, Aadhaar, phone numbers, emails and coupon codes are replaced before any text is embedded.
- **Release build:** shrunk and obfuscated with R8.

**Scanned bills stay on the phone.** The reader and its language files are inside the app. The picture is never uploaded or kept: the camera's file is deleted once it has been read. What you save goes the same way as anything added by hand.

## Every model call

All calls go through one function: `embed(texts, purpose)` in [`backend/embed.py`](backend/embed.py). It calls `POST {PARAM_API_URL}` with `model: param2-embedding`, caches every vector in `backend/cache.db`, and logs each call to the `model_calls` table.

| Purpose | Input text | Called from |
|---|---|---|
| `msg` | Masked SMS / notification / email (subject + body, ≤700 chars) | `engine.process` |
| `merchant` | Cleaned merchant names | `engine.group_merchants`, `engine.service_type` (also used by `engine.is_durable` and `features._service_of`), `engine._items`, `engine._choices`, `engine._coupons` |
| `doc_line` | Individual lines of masked emails | `engine._items`, `engine._coupons`, `engine._trials`, `features.search` |
| `item_text` | Item phrases ("prestige cooker 5 litre") | `engine._cat_for_text`, `features.suggest_category` |
| `card` | Summary text of items, payments, coupons, messages | `engine._item`, `features.search` |
| `query` | The user's search question | `features.search` |
| `problem` | The user's description of a fault | `features.repair` |
| `rule` | The user's rule sentence | `features.parse_rule` |
| `proto_*` | Fixed example texts in [`backend/catalog.py`](backend/catalog.py): message types, durable/everyday, shop types, product categories, service types, field lines, intents, time phrases, rule templates, manual sections | `understand.idx` |

Everything else is plain Python: regular expressions for amounts, dates and durations; date arithmetic; recurring-gap rules; EMI amortisation; BM25 (evaluation only). `backend/requirements.txt` has no machine-learning packages.

### Reading bills
Not a Param 2 call, and nothing leaves the phone.

1. [`BillImage.kt`](android/app/src/main/java/in/onekosh/app/BillImage.kt) evens out shadows, straightens the page and removes table lines (plain arithmetic).
2. Tesseract 5 reads it three or four times with different layouts. For Indian scripts, one pass is English only, because it reads numbers better.
3. [`BillReader.kt`](android/app/src/main/java/in/onekosh/app/BillReader.kt) lets the passes vote and picks out the date, final total, shop, warranty and so on (plain rules). It catches a ₹ sign misread as a digit, and marks values it isn't sure of.

`./gradlew testDebugUnitTest` runs real scans of 18 sample photos on a laptop. On 14 made-up bills the rules had not been tuned on, each as a clean page and as a simulated phone photo (28 scans), the first run got 28 of 28 dates, 25 of 26 prices, 27 of 28 categories, 27 of 28 warranties and 19 of 28 shop names; it also put a price, marked for checking, on a warranty card that had none. Those rules were improved after that. All samples are printed text; it has not yet been measured on real photos or handwriting.

### Param 2's 14 jobs
1. Message type · 2. Long-lasting vs everyday · 3. Type of shop (one-tap choices) · 4. Product category · 5. Finding the right line in a document · 6. Same merchant across spellings and scripts · 7. Service type · 8. Purchase matching (SMS ↔ email) · 9. Linking and duplicates · 10. Problem → manual section · 11. Item → service centre · 12. Rule sentence → rule template · 13. Search · 14. Intent and time phrases.

## How to run

**The app (Android, Kotlin + Jetpack Compose)**
```bash
# needs the Android SDK (compileSdk 37) and Android Studio's JDK
cd android
./gradlew assembleRelease            # app/build/outputs/apk/release/app-release.apk  (a copy is in release/OneKosh.apk)
```
The app works offline from `android/app/src/main/assets/bundle.json` (saved Param 2 results). In Privacy → Settings you can point it at the server below for brand-new questions.

**The server (Python 3.11+, FastAPI)**: holds the Param 2 key, answers new text, and builds the saved results
```bash
cd backend
pip install -r requirements.txt
cp .env.example .env                 # PARAM_API_KEY and ONEKOSH_TOKEN (never commit .env)
python -m uvicorn app:app --host 0.0.0.0 --port 8000 --no-access-log
python -m eval.run_eval              # writes eval/results.json and ../EVALUATION.md
python export_bundle.py              # refreshes the app's saved results (needs the Param 2 API)
```
`http://<laptop>:8000/` shows a download page for the APK. The phone and laptop must be on the same Wi-Fi for live questions. For that, put the same value as `ONEKOSH_TOKEN` in `android/app/src/main/assets/pairing.txt` before building. That file is not in this repo, and the published APK has no pairing key, so it runs standalone only.

The earlier web prototype is kept for reference in `archive/web-prototype` and is not maintained.

## Architecture

```
android/ (Kotlin, Jetpack Compose, painted UI, offline bundle)  ──►  release/OneKosh.apk
     │  HTTP (same Wi-Fi)
backend/ (FastAPI)
  embed.py       the only model call · cache · call log · sent log
  textutil.py    filter, masking, amount/date/duration parsers (no model)
  understand.py  Param 2 classifiers from catalog.py examples
  engine.py      feed → items, payments, EMIs, coupons, trials, alerts, questions
  features.py    search, repair helper, rule builder, manual add
  store.py       answers, rules, settings, consents (SQLite), Fernet encryption for codes
  app.py         REST API, serves the web app
  data/          build_feed.py, feed.jsonl, truth.json (evaluation only)
  eval/          run_eval.py, testsets.py, results.json
```

## Evaluation

See [EVALUATION.md](EVALUATION.md) (generated by `python -m eval.run_eval`) and the in-app "How well it works" section. Highlights, Param 2 vs BM25 keyword search:

- **Search, held-out (63 questions, 9 languages plus Hinglish):** right answer first 100% vs 11.1%; in the top 5 100% vs 15.9%
- **Search across languages (held-out):** 100% vs 5.4%
- **Search, development questions (62):** 100% vs 22.6%
- **Problem → manual section (development):** 96.9% first, 100% in the top 3 (vs 46.9%)
- **Rule sentence → automation (development):** 100% (vs 87.5%)
- **Message type:** 100% (vs 92.9%) · **Product category from a few words:** 100% (vs 88.5%)
- 9/9 recurring payments with no false finds · 10/10 invoice items in the right category · 8/8 coupons read correctly · all 13 automation stories fire on the right day · monthly total exactly ₹18,312

How search gets there: Param 2 matches the question against every item, payment, coupon and message, and against product categories, service types and kinds of request; plain code adds small boosts (an exact name typed, the category or service Param 2 found, documents linked by a vehicle number, "invoice" words), folds each monthly message into its payment, coupon or item, and drops results much weaker than the best answer.

Honest notes: all data is synthetic (one fictional family, 188 messages). Message-type and merchant examples were written on this data, so those numbers are optimistic. The problem and rule test sets were used while building those features, so they are labelled "development". The held-out search set was not.

## Data

Entirely synthetic and fictional: the Kulkarni family of Pune, 188 messages (Jul 2024–Dec 2026) in English, Hindi, Marathi, Hinglish, Tamil and Gujarati. Banks, shops, account numbers, codes and policy numbers are made up. Real brand names appear only as products and services a family uses. Service-centre and cancel-page lists are small samples. Manual sections are general advice written for this project.

**Artwork:** the painted screens (Mithila, Thanjavur and kolam styles) are pre-made design images created before the build. They are static pictures; no model generates anything inside the product.

## Limitations

- The demo reads a synthetic message feed. Reading real SMS and notifications on the phone (and Gmail) uses the same pipeline but is not wired up in this build.
- Bill scanning expects printed text. Handwritten bills mostly won't read, shop names in Indian scripts can be a letter out, and O and 0 can be swapped in serial numbers. PDFs are read up to three pages.
- OneKosh never pays, cancels or changes anything with money.
- Phase 2: RBI Account Aggregator, DigiLocker, retailer partnerships, Play Store release (needs Google's review for SMS access).

## Credits

FastAPI, Uvicorn, NumPy, httpx, cryptography, Tesseract OCR and its `tessdata_fast` language files (Apache 2.0), Tesseract4Android (Apache 2.0), Jetpack Compose, Vite, Capacitor (archived prototype), Google Fonts (Inter, Tiro Devanagari Hindi, Noto Sans Devanagari/Tamil/Gujarati).
