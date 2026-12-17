# OneKosh (एक कोष): Embeddathon Build Plan

**BharatGen Embeddathon 2026 · Techfest, IIT Bombay**
Build window: **16 Dec, 6 pm → 17 Dec, 6 pm IST** · Target submission: **17 Dec, 5 pm** (one-hour buffer)
This plan replaces `SANCHAY_PLAN.md`.

> **One line:** You never add anything. Buy as usual, and OneKosh notices the purchase in your SMS, payment notifications and email, understands it in any Indian language, and keeps every warranty, subscription, autopay, EMI, coupon and gift card in order, from a ₹299 kettle to a car. **Param 2 Embedding is the only model inside it.**

---

## 0. How this plan scores on every judging criterion

| Judging criterion | What we show |
|---|---|
| **How useful it is** | People lose money to missed warranty claims, forgotten free trials, silent price rises, failed autopays, "no-cost" EMIs that aren't, and gift cards and coupons that expire unused. OneKosh catches all of these **without the user typing anything**. |
| **How well it serves India** | It reads the messages Indians actually get: bank and UPI SMS, GPay/PhonePe notifications, Flipkart/Amazon emails, MSEDCL bills, in English, Hindi, Marathi, Tamil, Gujarati and Hinglish. It covers everyday items (cooker, iron, mixer, fan), not only gadgets. |
| **Works end to end** | A month of messages flows in → items, warranties, subscriptions and EMIs appear → automations fire → the user answers one-tap questions. All live, driven by a date slider. |
| **Quality of its results** | 14 Param 2 jobs, each measured on hand-checked data, plus a keyword-search (BM25) comparison showing what Param 2 adds. |
| **How clearly it is explained** | README listing every model call, an evaluation page in the app, a 3-minute video, and a "why" panel on every automatic decision (confidence plus the evidence used). |

**The rule that runs through the whole build:**
**Param 2 decides what things mean: what a message is, what was bought, which merchant, which rule, which fix. Ordinary code only reads values, does dates and arithmetic, and runs the rules.**

**What OneKosh never does:** pay, cancel, or change anything with the user's money. It reminds, collects and prepares.

---

## 1. Before 6 pm (planning and tools only, no building)

The rules allow planning and design sketches before the start. Code, data and the app project start at 6 pm.

### 1.1 Ask in the Techfest portal's Doubt section, today
1. **Do judges get Param 2 API access after 6 pm on 17 December?** Decides whether a live demo is worth hosting. We plan for it to keep working from cache either way (§10).
2. **Is conventional OCR (Tesseract) allowed?** It uses a neural network. Until we hear yes: **no OCR**, no receipt photos.
3. **Can synthetic data be generated with AI tools during the 24 hours?** We'll credit it in the README either way.
4. **Does the Param 2 API log or keep the text we send?** Our privacy claims depend on the answer.
5. **API details:** vector size, maximum input length, batch limit, rate limit, and whether queries and documents need different prefixes.

### 1.2 Install tools (not building)
- Android Studio or the Android command-line tools, plus **JDK 21** (Android's build tools don't support Java 25/26 yet)
- Check that a throwaway "hello" Android project builds, then delete it
- Python 3.11+ and Node (already installed)

### 1.3 Decide now
- **Team split:**
  - **A: Engine.** Backend, Param 2, capture pipeline, automations, evaluation.
  - **B: Experience + data.** Message feed and documents, test questions, frontend, APK, demo.
- **Stack:** FastAPI + SQLite + numpy · React + Vite + TypeScript + Tailwind · Capacitor for the APK. No Postgres, no Docker.
- **Repository:** one public GitHub repository, created at 6 pm.

### 1.4 Design (already done, counts as sketching)
- The painted screens: Home, Assets, Payments, Vault, Add, and the painted bottom bar.
- Still to sketch: **Needs your OK**, **Automations**, **Sources**, **Repair helper**, **Consents**, **Evaluation** (§8).

---

## 2. The product, feature by feature

### 2.1 Auto-add: nothing typed by hand
- **Bank and UPI SMS:** every purchase leaves one, even a ₹299 bottle. Read on Android with permission.
- **UPI app notifications** (GPay, PhonePe, Paytm): same payments, with the payee's name.
- **Email** (read-only): order confirmations, invoices, warranty registrations, subscription and trial emails, renewal notices.
- **Store e-bills sent by SMS:** many chains text a bill link at checkout; OneKosh fetches the bill.
- **Phase 2 sources:** RBI Account Aggregator (bank statements with consent), DigiLocker, retailer partnerships.
- **Fallback only:** upload a document, forward an email file, or type two words.

### 2.2 The one-tap question
A bank SMS says where and how much, but not **what** was bought.
- If an order email or e-bill exists → matched automatically, nothing asked.
- If not → Param 2 works out the type of shop from the merchant name, narrows by amount, and asks once:
  > **₹1,249 at Shree Hardware, Pune.** What did you buy? **[Electric iron] [Ceiling fan] [Mixer] [Something else] [Not an item]**

### 2.3 Everyday items, not just gadgets
- **A built-in list of ~120 product categories** (cooker, iron, mixer-grinder, kettle, fan, geyser, purifier, chimney, LED bulbs, mattress, chair, trimmer, earphones, router, AC, phone, laptop, car…), each with:
  - example phrases in 5 languages
  - a **typical warranty**, always labelled "typical, check your card"
  - a **care schedule** where relevant (purifier filter, AC service, chimney cleaning, geyser descaling)
- **Long-lasting vs everyday spending:** groceries, fuel and food delivery count towards spending but never become items.

### 2.4 Automations
Every automation reminds, collects or prepares. When unsure, it asks in **Needs your OK** with its confidence.

**Warranties (flagship)**
| ID | Automation | Param 2's part |
|---|---|---|
| W1 | New item from any purchase trace | message type, product category, invoice lines |
| W2 | Fills in a missing warranty (typical, marked) | category → typical warranty |
| W3 | Expiry reminders at 30, 7, 1 days | — |
| W4 | Return-window alert for online orders | spotting return-policy lines |
| W5 | "Use it before you lose it": free service before expiry | category → care schedule |
| W6 | Claim pack built automatically | finding the item's related messages and documents |
| W7 | Problem → fix: describe it in any language | problem → manual or FAQ section |
| W8 | Right repair shop (brand centre in warranty, multi-brand outside) | item + city → service centre |
| W9 | Ready-to-send complaint (fixed template, no AI writing) | — |
| W10 | Care reminders on schedule | category → care schedule |
| W11 | Same item twice (PDF + email, two SMS for one purchase) | duplicate check with extra evidence |

**Subscriptions and autopays**
| ID | Automation | Param 2's part |
|---|---|---|
| S1 | Finds recurring payments | merchant grouping across scripts |
| S2 | Upcoming charge alert, 3 days before | — |
| S3 | Price-rise alert ("₹649 → ₹699") | merchant grouping |
| S4 | Free-trial ending alert | spotting trial language |
| S5 | Paying twice for the same kind of service | merchant → service type |
| S6 | Yearly renewal 30 days ahead | — |
| S7 | Failed autopay, urgent | spotting failure messages in any language |
| S8 | How to cancel: official steps and link | merchant → cancel-page list |
| S9 | Monthly summary | — |

**EMIs**
| ID | Automation | Param 2's part |
|---|---|---|
| E1 | Due-date reminders at 5, 2, 0 days | — |
| E2 | Interest paid and still to pay | — |
| E3 | "No-cost EMI" real-cost check | — |
| E4 | Early-repayment estimate | — |
| E5 | Links each EMI to its item | loan → item matching |

**Coupons and gift cards**
| ID | Automation | Param 2's part |
|---|---|---|
| G1 | **Collects every coupon, gift card, voucher and cashback** from emails and SMS: code (hidden), value, balance, merchant, expiry, minimum order | message type; finding the value, expiry and "valid on" lines |
| G2 | **Expiry reminders** at 7, 2 and 0 days ("₹1,000 Myntra gift card expires in 7 days") | — |
| G3 | **Keeps gift-card balances up to date** from "gift card used / balance remaining" messages | message type; matching the message to the right card |
| G4 | **"You have something for this"**: when you're about to buy, or search "Swiggy", "khana order" or "कपड़े", shows usable coupons for that merchant or kind of shop | merchant and service-type matching across languages |
| G5 | **Missed it:** after a purchase at a merchant where an unused coupon was valid, a gentle "Next time, use your ₹150 coupon" | merchant matching |
| G6 | **Same coupon twice** (forwarded email + SMS) | duplicate check with the code as extra evidence |
| G7 | **Reward points and cashback expiring** (stretch): card points, wallet cashback | message type |

**Rules in your own words**
| ID | Automation | Param 2's part |
|---|---|---|
| U1 | "Remind me a week before any warranty over ₹10,000 ends" (any language) → OneKosh shows the rule it made → user confirms | sentence → closest of ~25 rule templates; ordinary code pulls out amount, days, category |

### 2.5 Other features
- **Coupons & gift cards:** one list of everything you can redeem, sorted by what expires first, with total value ("₹3,450 in 9 gift cards and coupons"). Tap to reveal the code, copy it, mark as used.
- **Vault:** every message and document sorted, linked and searchable.
- **Search in any language** with intent, time phrases and the highlighted source line.
- **Before you buy (stretch):** describe what you need → matching products from a small sample set, with links to independent reviews.

### 2.6 Privacy and consent
- **Filtering on the phone first:** only registered transaction senders (`VM-HDFCBK`, `AD-AMAZON`…) are considered. OTPs and personal messages never leave the phone.
- **Masking before Param 2:** account numbers, balances, PAN, Aadhaar, phone numbers and email addresses become `[ACCOUNT]`, `[AMOUNT]` and so on.
- **Never stored:** bank balances. Account and card numbers keep only the last 4 digits.
- **Coupon codes and gift-card PINs are treated like cash:** stored encrypted, hidden until tapped, and **masked to `[CODE]` before anything goes to Param 2**. Param 2 only sees "₹1,000 gift card, valid till 24 Dec, on Myntra".
- **Each source switches on and off separately**, and disconnecting one deletes everything that came from it.
- **Consent per purchase** before sharing with a manufacturer for warranty registration: purpose-specific, itemised, withdrawable, in the user's language (as India's DPDP Act, 2023 expects).
- **"What left your phone" log** and **Delete everything**.

---

## 3. MVP scope for the 24 hours

### Real and working
- Capture pipeline over a **message feed** (SMS, notifications, emails) and uploaded documents
- On-phone-style filter and masking (runs in the backend for the demo, same code)
- Message type, long-lasting vs everyday, product category, merchant grouping, purchase matching (SMS ↔ email)
- Items, warranties, recurring payments, EMIs
- Automations W1–W8, W10–W11, S1–S5, S7, E1–E3, G1–G4, U1
- Needs your OK, Automations screen, repair helper, consents page
- **Date slider** that replays the feed and fires automations
- Search across languages
- Evaluation script and page
- Web app + APK from the same code

### Stretch (only if ahead at the 2 am checkpoint)
- **Real SMS and notification reading** in the APK (small native Capacitor plugin, ~2–3 hours)
- **Real Gmail** in test mode with our own account
- S6, S8, S9, E4, E5, W9, G5–G7, before-you-buy

### Clearly labelled simulations
- The partner-store checkout ("give your phone number")
- Service-centre and cancel-page lists are small samples for 2 cities and ~15 services

### Out of scope (said plainly in the README)
Account Aggregator, DigiLocker, real retailer partnerships, OCR (until approved), paying/cancelling/changing anything, loan offers, any model other than Param 2.

---

## 4. Param 2: 14 jobs

Every call goes through `embed(texts, purpose)` in `backend/embed.py`. Cached on disk, logged to `model_calls`.

| # | Job | How it works | Ordinary code after it |
|---|---|---|---|
| 1 | **Message type** | Masked message → closest of ~14 types (purchase, subscription charge, EMI, bill, refund, failed autopay, trial started, renewal notice, warranty registered, order shipped, **coupon or gift card received, gift card used**, OTP-like, other), ~15 examples each in 5 languages | Confidence cut-offs |
| 2 | **Long-lasting or everyday** | Merchant + line text → "durable" vs "consumable" examples | — |
| 3 | **Type of shop** | Merchant name → closest of ~30 shop types (hardware, kitchen, electronics, pharmacy, grocery…) | Amount bands narrow the choices for the one-tap question |
| 4 | **Product category** | Item text ("prestige cooker 5L", "पंखा") → closest of ~120 categories | Look up typical warranty and care schedule |
| 5 | **Finding lines in documents** | Each line vs field descriptions (warranty period, order date, total, serial, policy no., premium, EMI, due date, return window, **coupon value, valid till, valid on, minimum order**) | Regex pulls the value from that line |
| 6 | **Same merchant** | `NETFLIX.COM` = `नेटफ्लिक्स` = `UPI/Netflix/autopay`; also coupon ↔ merchant ("valid on Myntra app" ↔ `MYNTRA DESIGNS`) | Payment gaps and amounts decide "recurring" |
| 7 | **Service type** | Merchant → music, video, cloud, phone, internet, insurance, food delivery, fashion… | Finds "paying twice"; finds coupons for a kind of shop (G4) |
| 8 | **Purchase matching** | Payment SMS ↔ order email ↔ invoice for the same purchase | Must also match amount (±2%) and date (±3 days) |
| 9 | **Linking and duplicates** | Related documents; duplicates need a matching ID, hash or amount+date too | — |
| 10 | **Problem → fix** | User's problem → closest section in manuals/FAQs for that category | In-warranty check decides which repair shop |
| 11 | **Item → service centre** | Item category + brand + city → sample centre list | — |
| 12 | **Rule sentence → rule template** | User's sentence → closest of ~25 templates | Regex pulls amount, days, category; user confirms |
| 13 | **Search** | Question ↔ messages, documents, items, with the answer line highlighted | Structured filters for dates and amounts |
| 14 | **Intent and time phrases** | Question → intent; "agle mahine / पुढच्या महिन्यात / அடுத்த மாதம்" → time range | Date range maths |

### Model calls for the README
| Purpose | Input |
|---|---|
| `msg` | Masked SMS, notification and email text |
| `doc_line`, `doc_chunk` | Document lines and 300–500 token chunks |
| `item_text` | Item phrases from invoices, emails and the one-tap answer |
| `merchant` | Cleaned merchant names |
| `problem` | The user's problem description |
| `rule` | The user's rule sentence |
| `query` | Search questions |
| `proto_*` | Fixed example texts: message types, shop types, categories, fields, intents, time phrases, rule templates, service types, manual sections, service centres |

---

## 5. Architecture

```
frontend/ (React + Vite + TS + Tailwind)  ──►  Capacitor ──► Android APK
   │  REST + server-sent events
backend/ (FastAPI)
   ├── embed.py          ONLY model call · batching · retry · disk cache · call log
   ├── capture/
   │    ├── filter.py    registered-sender filter, OTP/personal drop (deterministic)
   │    ├── mask.py      account, balance, PAN, Aadhaar, phone, email → placeholders
   │    ├── sms.py       amount, merchant, date, card-last-4 parsers
   │    ├── email.py     order/invoice email → lines
   │    └── feed.py      replays data/feed.jsonl up to the slider's "today"
   ├── understand.py     jobs 1–4: message type, durable, shop type, category
   ├── match.py          jobs 6–9: merchant, service type, purchase matching, links
   ├── items.py          items, warranties, care schedules
   ├── recurring.py      recurring payments, EMIs, price changes
   ├── wallet.py         coupons and gift cards: create, balance updates, expiry
   ├── automations/
   │    ├── engine.py    runs every automation for "today"; writes alerts and Needs-your-OK cards
   │    ├── catalog.py   W1–W11, S1–S9, E1–E5 as small functions
   │    └── rules.py     job 12: sentence → template → confirmed rule
   ├── repair.py         jobs 10–11
   ├── search.py         jobs 13–14
   ├── clock.py          the simulated "today" (date slider)
   ├── db.py             SQLite; vectors as float32 BLOBs, loaded into numpy
   └── eval/             run_eval.py → results.json
data/
   ├── feed.jsonl        ~6 months of SMS, notifications, emails for the family
   ├── docs/             invoices, policies, manuals (text PDFs)
   ├── catalog/          categories.yaml, shop_types.yaml, care.yaml, rule_templates.yaml,
   │                     service_centres.yaml, cancel_pages.yaml (samples, credited)
   ├── truth.json        correct answers for every job
   └── queries.jsonl     test questions
```

### Value parsers (ordinary code)
- **Amounts:** `₹`, `Rs.`, `INR`, `/-`, Indian comma grouping, Devanagari, Gujarati and Tamil digits
- **Dates:** `DD/MM/YYYY`, `DD-MM-YY`, `10 March 2025`, month names in 5 languages
- **SMS patterns:** "debited", "spent", "paid to", "डेबिट", card last 4, UPI reference (dropped)
- **Durations:** `2 years`, `24 months`, `2 वर्ष`, `२ वर्षे`, `24 மாதங்கள்`

---

## 6. Database

```sql
messages(id, source, sender, received_at, raw_masked, msg_type, type_score,
         status)                                  -- used | ignored | needs_ok
message_vecs(message_id, embedding BLOB)
documents(id, filename, sha256, lang, category, text, uploaded_at)
lines(id, doc_id, idx, text, embedding BLOB)

purchases(id, merchant_id, amount, date, shop_type, durable, confidence)
purchase_sources(purchase_id, message_id | doc_id, role)   -- payment | order | invoice | ebill
items(id, purchase_id, name, brand, category, serial_no, price, bought_on,
      card_embedding BLOB)
warranties(id, item_id, months, starts, ends, source)      -- invoice | email | typical
care_tasks(id, item_id, task, every_days, next_due)

merchants(id, name, service_type, centroid BLOB)
transactions(id, message_id, date, amount, merchant_id, direction)
recurring(id, merchant_id, amount, every_days, next_date, kind, last_amount)  -- confirmed | inferred
emis(id, item_id, lender, emi, rate, tenure, paid, next_date)
coupons(id, kind, merchant_id, service_type, value, balance, min_order, valid_till,
        code_enc, pin_enc, source_message_id, status)   -- kind: coupon | gift_card | voucher | cashback
                                                          -- status: active | used | expired

automations(id, code, enabled, last_run, last_result)
alerts(id, code, item_id | recurring_id | emi_id, fires_on, text_key, data JSON, seen)
needs_ok(id, kind, question_key, options JSON, confidence, evidence JSON, answered)
rules(id, sentence, template, params JSON, confirmed)

consents(id, item_id, party, fields JSON, purpose, given_at, withdrawn_at)
sent_log(id, ts, purpose, n_texts, masked_sample)          -- "What left your phone"
model_calls(id, ts, purpose, n_texts, cache_hits, ms)
prototypes(id, kind, label, lang, text, embedding BLOB)
```

Every automatic decision keeps its **evidence** (which message, which line, which score), shown in the "why" panel.

---

## 7. Pipelines

### 7.1 Capture (every new message)
1. **Filter** (no model): registered transaction senders only; drop OTPs and personal messages.
2. **Mask** (no model): replace account numbers, balances, IDs; log to `sent_log`.
3. **Embed** the masked text.
4. **Message type** (job 1). Below the cut-off → ignored.
5. Parse values: amount, merchant, date, card last 4.
6. **Merchant** (job 6) and **service type** (job 7).
7. For purchases: **durable or everyday** (job 2). Everyday → spending only.
8. **Purchase matching** (job 8): find an order email or e-bill for the same purchase.
   - Found → **product category** from its lines (jobs 4–5) → item created.
   - Not found → **type of shop** (job 3) → one-tap question in Needs your OK.
9. Item → typical warranty, care schedule, return window.
10. Recurring and EMI checks update `recurring` and `emis`; coupon and gift-card messages update `coupons` (the code is pulled out and encrypted **before** masking and embedding).
11. The automation engine runs for "today".

### 7.2 Automation engine (every slider move or new message)
For each enabled automation, check its condition against "today", write alerts and Needs-your-OK cards, and record its last result. All conditions are ordinary code; Param 2 has already done the understanding.

### 7.3 Rule builder (U1)
Sentence → embed → closest template (job 12) → regex fills amount, days, category → "Here's the rule I made" → user confirms → saved in `rules`. Below the cut-off: "I couldn't turn that into a rule. Try one of these:" with examples.

### 7.4 Repair helper (W7–W9)
Problem text → embed → closest manual/FAQ sections for that item's category (job 10) → show steps → in warranty? → brand centre or multi-brand shops (job 11) → fill the complaint template.

### 7.5 Search
As before: intent, time phrase, item → semantic, structured or combined route → answer line → "why" panel. "No confident match" below the cut-off.

---

## 8. Screens

Bottom bar: **Home · Assets · ＋ Add · Payments · Vault** (painted).

1. **Home** (painted hero, search in its frame)
   - **Needs your OK:** one-tap questions ("What did you buy at Shree Hardware?")
   - Alerts: warranty ending, trial ending, failed autopay, price rise
   - Quick Access: Warranties, Autopay, **Coupons**, Search, My Vault, Duplicates
   - Due this week
2. **Assets** (elephant painting): every item, everyday ones included, with countdown badges, timeline, claim pack, **"Something wrong?"** → repair helper
3. **Payments** (lotus painting): monthly total, where it goes, upcoming, confirmed/inferred, trial and price-rise alerts, EMIs with real cost, and a **Coupons & gift cards** section: total value, expiring first, tap to reveal and copy the code, mark as used
4. **Vault** (doorway painting): messages and documents, sorted and linked, search
5. **Add** (kolam painting): becomes **Sources**: switches for SMS, notifications, email; "Connected · 214 messages read · 31 items found"; manual upload as fallback
6. **Automations:** every automation with on/off, last result, "+ Write your own rule"
7. **Repair helper:** problem box → steps → repair shop → complaint text to copy
8. **Consents:** every share with a manufacturer, withdraw button; "What left your phone" log
9. **Evaluation:** live numbers, Param 2 vs BM25
10. **Demo date slider:** long-press the logo

---

## 9. The synthetic data: the Kulkarni family, Pune (fictional)

**Demo "today": 17 December 2026.** The feed covers **1 July – 31 December 2026**.

### 9.1 The message feed (`feed.jsonl`, ~700 messages)
- **~450 bank/UPI SMS and notifications** (HDFC-style and SBI-style formats, fictional bank names), ~40% everyday spending
- **~150 emails:** orders, invoices, subscriptions, trials, renewals, warranty registrations
- **~40 coupon, gift-card, voucher and cashback messages**, including balance updates and expiry notices
- **~100 messages to be ignored:** OTPs, promos, personal (to prove the filter)
- Languages: English, Hindi, Marathi, Tamil, Gujarati, Hinglish

### 9.2 Built-in stories (each one triggers an automation on a known date)
| Story | Automation | Fires |
|---|---|---|
| Washing machine bought 20 Dec 2024, 2-year warranty | W3, W6 | 17 Dec: "3 days left" |
| Laptop bought 10 Jan 2025 | W3 | "24 days left" |
| Electric kettle ordered online 12 Dec, 10-day return window | W4 | 20 Dec: "return closes in 2 days" |
| ₹1,249 at "Shree Hardware", no email | one-tap question | on arrival |
| AC bought Feb 2026, warranty ends Feb 2027 | W5 | "book a free service" |
| Water purifier, filter every 6 months | W10 | due 22 Dec |
| Netflix ₹649 → ₹699 | S3 | 27 Dec |
| Music app trial started 19 Nov, 30 days | S4 | 18 Dec: "trial ends tomorrow" |
| Spotify + another music app both paid | S5 | on detection |
| Jio Fiber autopay "mandate failed" SMS in Hindi | S7 | 18 Dec, urgent |
| Car EMI ₹14,250, "no-cost EMI" phone with ₹1,199 fee | E1, E3 | 5 Jan / on view |
| Mixer stops while running (problem typed in Hinglish) | W7, W8 | in demo |
| Refrigerator invoice in Gujarati, emailed twice | W11 | duplicate flagged |
| ₹1,000 Myntra gift card (birthday email), valid till 24 Dec | G1, G2 | 17 Dec: "expires in 7 days" |
| Amazon Pay gift card ₹2,000, then "₹650 used" email | G3 | balance shows ₹1,350 |
| Swiggy ₹150 coupon in a Hindi SMS; user searches "khana order" | G4 | coupon shown in results |
| Zomato order paid while a Zomato coupon sat unused | G5 (stretch) | "Next time, use your coupon" |

Monthly recurring total stays **₹18,312 across 9 payments** to match the screens.

### 9.3 Documents and reference data
- ~60 documents (invoices, warranty cards, policies, loan papers) + **~40 short manual/FAQ sections** for 10 categories
- `categories.yaml`: ~120 categories × examples in 5 languages + typical warranty + care schedule (values marked "typical")
- Sample service centres (Pune, Chennai), ~15 cancel pages, ~25 rule templates
- **Correct answers written alongside** in `truth.json`; a native speaker checks Tamil and Gujarati demo messages

---

## 10. Evaluation

`python -m eval.run_eval` → `eval/results.json` + `EVALUATION.md`. Never type numbers by hand.

| Job | Test data | Measure |
|---|---|---|
| Message type | all ~700 messages | accuracy, confusion; ignored-message precision |
| Durable vs everyday | ~300 purchases | accuracy |
| Shop type / one-tap choices | ~60 SMS without email | correct item in the offered choices (%) |
| Product category | ~200 item phrases, 5 languages | accuracy at 1 and 3 |
| Finding lines | every field in `truth.json` | right line %, exact value % |
| Merchant grouping | all transactions | ARI vs truth |
| Coupons and gift cards | ~40 messages | value, expiry and merchant correct (%); balance updates matched to the right card (%) |
| Purchase matching | SMS ↔ email pairs | precision, recall |
| Duplicates | true + near-duplicates | precision, recall (near-duplicates must not be flagged) |
| Problem → fix | ~60 problems, 5 languages | right section in top 1 / top 3 |
| Rule sentences | ~60 sentences | right template %, right values % |
| Search | ~120 questions, ≥40% cross-language | recall at 1/5, average rank, by language pair |
| Automations | every story in §9.2 | fired on the right date (should be 100%) |
| Speed | all | median and 95th-percentile, with and without cache |

**Comparison:** BM25 keyword search (`rank_bm25`, not a model) on message type, category, problem → fix and search, **only inside the evaluation script**. Cross-language rows will show the gap clearly.

**Tuning:** cut-offs set on half the data, results reported on the other half.

**After the API closes:** every feed message, prototype, demo question and test question is embedded and cached before 5 pm. The date slider and all automations run fully from cache. A new typed question says *"Live search needs the Param 2 API (closed after the event). Try one of these:"*. It never silently switches to another method.

---

## 11. Hour-by-hour plan (A = Engine, B = Experience + data)

| Time (IST) | A: Engine | B: Experience + data | Checkpoint |
|---|---|---|---|
| **6–7 pm** | Test the API (vector size, limits, 10 cross-language pairs). `embed.py` with cache. | Repo, React shell, port Home + bottom bar | ✅ First embedding works |
| **7–10 pm** | `filter`, `mask`, `sms` parsers, `understand.py` (jobs 1–4) | Prototype YAMLs: message types, shop types, ~120 categories in 5 languages. First 200 feed messages + truth. | ✅ **A Hindi bank SMS becomes a purchase** |
| **10 pm–1 am** | `match.py` (jobs 6–9), items, warranties, recurring | Rest of the feed and documents, manual sections, test sets | ✅ Feed replay fills items and payments |
| **1–4 am** | Automation engine + W/S/E catalog, `clock.py`, Needs your OK | Port Assets, Payments, Vault; Needs-your-OK cards; date slider | ✅ **Slider fires the §9.2 stories** |
| **4–5 am** | **Rest (90-minute turns)** | | |
| **5–9 am** | Rules (U1), repair helper (jobs 10–11), search (13–14) | Automations, Repair, Sources, Consents screens | ✅ All demo flows work |
| **9 am–12 pm** | Evaluation script, BM25, tune cut-offs | Capacitor APK; stretch: real SMS plugin if ahead | ✅ APK installs on a phone |
| **12–2 pm** | Final evaluation, `EVALUATION.md`, **cache everything** | Evaluation page, empty/loading states, polish | ✅ Feature freeze at 2 pm |
| **2–4 pm** | README (every model call), fresh-clone test | **Record the demo video** while the API is live | ✅ Video done |
| **4–5 pm** | Submission checklist | Final check | 🚀 **Submit at 5 pm** |
| 5–6 pm | Buffer | Buffer | API closes at 6 pm |

**Rule:** a checkpoint slipping by more than 1 hour → cut from the bottom of §13, never from capture, warranties or the slider.

---

## 12. The 3-minute demo video

| Time | Scene | What to say |
|---|---|---|
| 0:00–0:15 | Phone full of bank SMS, order emails, bills in 4 languages | "Every purchase already leaves a message. Nobody keeps track." |
| 0:15–0:35 | **Sources:** switch on SMS and email. "214 messages read · 31 items found." | "We never typed anything." |
| 0:35–1:00 | **Assets:** cooker, iron, fan next to the laptop and car; tap the kettle → the order email it came from. Then **Coupons**: "₹3,450 in 9 gift cards and coupons", Myntra card expiring first | "Everyday things too, and every coupon you forgot you had." |
| 1:00–1:15 | **Needs your OK:** "₹1,249 at Shree Hardware: what did you buy?" → tap Electric iron | "When it can't know, it asks once." |
| 1:15–1:50 | **Date slider:** drag through the week: return window → trial ending → Netflix price rise → Hindi failed-autopay SMS turns urgent | "A week of automations in 20 seconds." |
| 1:50–2:15 | **Repair:** "mixer chalte chalte band ho jata hai" → manual section → out of warranty → multi-brand shop → complaint text | "Problem in Hinglish, fix from an English manual." |
| 2:15–2:30 | **Write a rule:** "₹500 se upar wale subscription ka price badhe to batao" → rule shown → confirm | "No language model. Param 2 matched it to a rule." |
| 2:30–2:45 | **Evaluation page:** Param 2 vs BM25, cross-language rows | Real numbers only |
| 2:45–3:00 | Home: "Washing machine warranty: 3 days left" + consents page | "You live your life. OneKosh keeps it in order." |

---

## 13. Build order and cut list

**Must have**
1. `embed.py` with caching and call log
2. Filter, mask, SMS/email parsers
3. Message type, durable, category, merchant (jobs 1, 2, 4, 6)
4. Items + warranties + recurring payments from the feed
5. Automation engine with W1–W4, S1–S4, S7, E1
6. Needs your OK + date slider
7. Home, Assets, Payments screens
8. Evaluation script
9. README

**Should have**
10. Purchase matching (job 8) and shop-type one-tap (job 3)
11. Repair helper (jobs 10–11)
12. Rule builder (job 12)
13. Search (jobs 13–14)
13a. Coupons & gift cards (G1–G4)
14. Automations, Sources, Consents, Vault screens
15. Evaluation page + BM25
16. APK

**Cut first, in this order**
17. Real SMS plugin
18. Real Gmail
19. W9, S6, S8, S9, E4, E5
20. Before-you-buy
21. Hosting

---

## 14. Risks

| Risk | Likelihood | What we do |
|---|---|---|
| API slow or rate-limited | Medium | Batch, cache, embed the feed early |
| API closes before judging | **Certain** | Everything cached; slider runs from cache; video |
| Scope too big | **High** | Strict cut list, checkpoints, feature freeze at 2 pm |
| Message type wrong on unusual SMS formats | Medium | Examples in 5 languages + regex hints; "needs your OK" below cut-off; report accuracy honestly |
| Everyday items mis-categorised | Medium | Top-3 choices in the one-tap question instead of one guess |
| "Typical warranty" mistaken for fact | Medium | Always labelled "typical, check your card" |
| Privacy concerns about reading SMS/email | High | On-phone filter, masking, per-source switches, sent log, consents, delete everything |
| Play Store SMS policy | Certain for release | Hackathon APK is installed directly; Play release needs Google's review (money-management exception) |
| Accused of a hidden model call | Low but fatal | One `embed.py`, call log, README table, no ML packages in `requirements.txt` |
| Exhaustion | High | Sleep turns, video by 4 pm |

---

## 15. README structure

1. **What OneKosh does:** "You never add anything" + GIF of the slider
2. **Who it helps:** Indian households, every item, every language
3. **How to run it:** `make setup && make dev`, `PARAM2_API_KEY`, cache-only mode, APK install
4. **Every model call:** table from §4 with file and function names; "Param 2 Embedding is the only model; no OCR, LLM, re-ranker or other embedding model"
5. **How it works:** architecture and pipelines
6. **Automations:** the full list, with what's real, stretch and simulated
7. **Evaluation summary:** from `EVALUATION.md`
8. **Privacy:** filter, masking, consents, sent log
9. **Data:** synthetic and fictional, how it was made, credits for sample lists and painted artwork (pre-made design images)
10. **Limitations:** simulated feed in the demo, sample lists, no OCR, no money movement, Phase 2 sources
11. **Roadmap:** Account Aggregator, DigiLocker, retailer partnerships, Play Store release
12. **Team, Team ID and credits**

---

## 16. Submission checklist (one link, by the team leader)

- [ ] Public repository opens; a fresh clone runs following the README
- [ ] README lists **every** model call; `grep -r "embed(" backend/` matches the table
- [ ] `requirements.txt` has no packages that run machine-learning models
- [ ] `EVALUATION.md` generated by the script, with the tuning/test split explained
- [ ] Demo video linked (YouTube unlisted or Drive with view access)
- [ ] APK attached as a release file (optional) and live web link (optional), both working from cache
- [ ] No API key in the repository (`.env` in `.gitignore`)
- [ ] All data synthetic: no real names, numbers, Aadhaar or PAN
- [ ] Simulations clearly labelled in the app and README
- [ ] Team ID in the README
- [ ] Submitted by 5 pm, confirmation checked
