# SANCHAY (संचय) — Embeddathon Build Plan

**BharatGen Embeddathon 2026 · Techfest, IIT Bombay**
Build window: **16 Dec, 6 pm → 17 Dec, 6 pm IST** · Target submission: **17 Dec, 5 pm** (one-hour buffer)

> **One line:** Sanchay reads, links and searches a family's documents (invoices, warranties, bills, policies, land records) in any Indian language, using **Param 2 Embedding as its only model**, and no language model at all.

---

## 0. How this plan scores on every judging criterion

| Judging criterion | What we show |
|---|---|
| **How useful it is** | Two everyday problems people actually lose money to: missed warranty claims and recurring payments nobody remembers. The washing machine in the demo has a warranty that expires in 3 days. |
| **How well it serves India** | Marathi land records, Gujarati shop invoices, Tamil insurance papers, Hindi government letters, Hinglish questions. Indian amounts (₹1,23,456), Indian date formats, Devanagari digits. |
| **Works end to end** | Upload → read → categorise → extract fields → link → search → dashboard, all live. No mock screens, no fake integrations. |
| **Quality of its results** | About 150 hand-checked test questions, 8 measured Param 2 jobs, and a comparison with keyword-only search (BM25) that shows how much Param 2 adds. |
| **How clearly it is explained** | A README listing every model call, an evaluation page in the app, a 3-minute demo video, and "why" labels on every result (similarity score plus the evidence used). |

**The rule that runs through the whole build:**
**Param 2 finds, matches, sorts and groups. Ordinary code only parses values and does arithmetic.**

---

## 1. Before 6 pm (planning only, no building)

The rules allow planning and design sketches before the start. Building, including the dataset, starts at 6 pm.

### 1.1 Ask in the Techfest portal's Doubt section, today
1. **Do judges get their own Param 2 API access after 6 pm on 17 December?** This decides whether a live demo is worth hosting. Either way we plan for it to keep working (see §9).
2. **Are conventional OCR tools such as Tesseract allowed?** They use neural networks. Until we hear yes, **no OCR**: we accept text PDFs, `.txt` and `.json` only.
3. **Can synthetic data be generated with AI tools during the 24 hours?** It's almost certainly fine, since the rule covers what runs inside the product. We'll credit it in the README either way.
4. **API details:** vector size, maximum input length, batch limit, rate limit, and whether queries and documents need different prefixes.

### 1.2 Decide now
- **Team split** (for two people; one person does both in order):
  - **A: Engine.** Backend, Param 2, pipelines, evaluation.
  - **B: Experience + data.** Dataset, test questions, frontend, demo.
- **Stack:** FastAPI + SQLite + numpy on the backend, React + Vite + TypeScript + Tailwind on the frontend. No Postgres, no Docker, no authentication.
- **Hosting:** run locally for the demo video. Optionally host on Render or Railway for the backend and Vercel for the frontend, using only cached embeddings.
- **Repository:** one public GitHub repository, created at 6 pm.

### 1.3 Sketch now (on paper or in Figma)
- 6 screens (§7), the demo story (§8) and the fictional family (§5).
- The visual style: calm, premium, Indian. Use warm off-white or ink backgrounds with one accent colour (deep teal or saffron, not both), the serif "संचय" wordmark and the Inter typeface. Avoid gradients and glow effects.

---

## 2. MVP scope

### In scope
- Upload of text PDFs, `.txt` and `.json` documents, and CSV bank statements
- Automatic document categories (12)
- **Field extraction located by Param 2** (§3, job 1)
- Asset register with warranty status and expiry dates
- Recurring payments: merchant grouping, frequency, next due date, monthly and yearly totals
- Linked documents and duplicates, each with the evidence behind it
- Automatic folders by real-life item (car, flat, laptop, health cover)
- Search across languages: intent, time phrases, matching asset, highlighted answer line, related questions
- Home dashboard with alerts
- Evaluation page (real numbers from the test script)

### Out of scope (stated plainly in the README)
Gmail, Account Aggregator, DigiLocker, OCR (until approved), login, push notifications, cancelling subscriptions or UPI mandates, "unused subscription" detection, native mobile apps, and any model other than Param 2.

---

## 3. Param 2: 18 jobs

Every call goes through `embed(texts, purpose)` in `backend/embed.py`. It is cached on disk and logged to the `model_calls` table.

### Reading documents (on upload)
| # | Job | How it works | Ordinary-code step after it |
|---|---|---|---|
| 1 | **Finding fields** | Embed every line. Compare each line with field descriptions in 5 languages (warranty period, purchase date, total, policy number, premium, due date, EMI, vehicle number, serial number, consumer number). The closest line wins. | A regular expression pulls the value from that one line. |
| 2 | **Product type** | Product name → closest entry in a list of ~25 product types with names in 5 languages | none |
| 3 | **Document category** | Document summary → closest of 12 categories, each described in 5 languages | Keep the top score as confidence |
| 4 | **Line item → product** | Picks which line on an invoice is the main product | none |

### Linking records
| # | Job | How it works | Extra evidence |
|---|---|---|---|
| 5 | **One record per asset** | Group the summaries of invoices, warranty certificates and service bills about the same item | Matching serial number, dates within 30 days |
| 6 | **Linking documents** | Policy ↔ premium receipt, loan ↔ EMI payments, car registration ↔ car insurance, property record ↔ tax receipt | Matching policy, vehicle or account number |
| 7 | **Duplicates** | Similarity ≥ 0.93 | **Also needs** a matching file hash, identifier, or amount and date. Similarity alone is never enough. |
| 8 | **Folders by real-life item** | Group the whole vault by meaning (agglomerative clustering) | Name each folder after its most common identifier or product type |

### Payments
| # | Job | How it works | Ordinary-code step after it |
|---|---|---|---|
| 9 | **Same merchant** | `NETFLIX.COM BLR` = `Netflix Entertainment` = `नेटफ्लिक्स` (cleaned description, similarity ≥ ~0.80, tuned on test data) | Check payment gaps and amounts |
| 10 | **Transaction category** | Compare with examples: OTT, electricity, phone and internet, EMI, insurance, rent, SIP, groceries | none |
| 11 | **New payment candidates** | A transaction with no close merchant group is flagged as a possible new recurring payment | User confirms |

### Search
| # | Job | How it works |
|---|---|---|
| 12 | **What the user wants** | Query → closest of ~10 intents, ~15 examples each in 5 languages, combined with keyword lists |
| 13 | **Time phrases** | Short phrases from the query → closest time examples ("agle mahine / aglay mahine / अगले महीने / पुढच्या महिन्यात / அடுத்த மாதம் / આવતા મહિને") → ordinary code turns that into a date range |
| 14 | **Which asset** | "Mera laptop" → closest asset record |
| 15 | **Answer line** | Within the top document, the line closest to the question is highlighted |
| 16 | **Varied results** | Reorder by similarity (MMR, λ = 0.7) so the top 5 aren't the same bill five times |
| 17 | **Related questions** | 3 closest from a bank of ~300 example questions, shown in the user's language |
| 18 | **Labels in the user's language** | Show category and field names from pre-written translations, in the query's language (detected from the script) |

### Model calls for the README
| Purpose | Input |
|---|---|
| `doc_line` | Each line of a document |
| `doc_chunk` | 300–500 token chunks |
| `doc_card` | Summary text built from a document's extracted fields |
| `asset_card` | Asset name, brand and type |
| `txn_desc` | Cleaned bank transaction descriptions |
| `query` | The user's question and its short phrases |
| `proto_field`, `proto_category`, `proto_intent`, `proto_time`, `proto_product`, `proto_question`, `proto_txn_category` | Fixed example texts |

**Volume:** about 15–20k texts in total. Send them in batches and cache everything.

---

## 4. Architecture

```
frontend/ (React + Vite + TS + Tailwind)
   │  REST (JSON)
backend/ (FastAPI)
   ├── embed.py        ONLY model call · batching · retry · disk cache · call log
   ├── ingest.py       file → text (pdfplumber) → lines/chunks → embed → category → fields → records → links
   ├── extract/        field finder (Param 2) + value parsers (regex): amount, date, duration, ids
   ├── prototypes/     YAML: fields, categories, intents, time phrases, product types, example questions × 5 languages
   ├── search.py       intent + time + asset → semantic / structured / combined → MMR → answer line
   ├── recurring.py    merchant grouping + payment-gap rules
   ├── linking.py      assets, document links, duplicates, folders
   ├── db.py           SQLite; vectors stored as float32 BLOBs, all loaded into numpy at startup
   └── eval/           run_eval.py → eval/results.json (read by the evaluation page)
data/
   ├── docs/           synthetic documents (PDF/TXT/CSV)
   ├── truth.json      correct answers: fields, links, duplicates, assets, merchants
   └── queries.jsonl   ~150 test questions with their correct documents
```

**Why SQLite and numpy:** about 20k vectors × 1–2k dimensions fit in memory, and comparing all of them takes under 10 ms. Postgres with pgvector would add an hour of setup and nothing else.

### Value parsers (ordinary code, deterministic)
- **Amounts:** `₹`, `Rs.`, `INR`, `/-`, Indian comma grouping, Devanagari, Gujarati and Tamil digits
- **Dates:** `DD/MM/YYYY`, `DD-MM-YY`, `10 March 2025`, `10 मार्च 2025`, month names in Marathi, Gujarati and Tamil
- **Durations:** `2 years`, `24 months`, `2 वर्ष`, `२ वर्षे`, `24 மாதங்கள்`
- **Identifiers:** vehicle numbers `[A-Z]{2}\d{1,2}[A-Z]{1,3}\d{4}`, policy, loan and consumer numbers, serial numbers
- **Language:** detected from the Unicode script; Latin script with Hindi word lists counts as Hinglish

---

## 5. Database

```sql
documents(id, filename, sha256, mime, lang, category, category_score, title, text,
          uploaded_at, status)                 -- status: processed | needs_review
lines(id, doc_id, idx, text, embedding BLOB)
chunks(id, doc_id, idx, text, embedding BLOB)
doc_cards(doc_id, card_text, embedding BLOB)
fields(id, doc_id, key, value, raw, line_id, locator_score, confidence)

assets(id, name, brand, product_type, purchase_date, amount, seller, serial_no, card_embedding BLOB)
warranties(id, asset_id, months, start_date, expiry_date, source_doc_id)
asset_docs(asset_id, doc_id, role)             -- invoice | warranty_cert | service | manual

transactions(id, doc_id, date, description, clean_desc, amount, direction, category, embedding BLOB)
merchants(id, canonical_name, category, centroid BLOB)
txn_merchant(txn_id, merchant_id, similarity)
recurring(id, merchant_id, category, amount, frequency_days, last_date, next_date,
          kind)                                -- confirmed | inferred
recurring_docs(recurring_id, doc_id)

doc_links(a_id, b_id, type, score, evidence)   -- related | duplicate ; evidence JSON
folders(id, name, icon, centroid BLOB) ; folder_docs(folder_id, doc_id, score)
prototypes(id, kind, label, lang, text, embedding BLOB)
model_calls(id, ts, purpose, n_texts, cache_hits, ms)
```

Every value on screen can be traced back to its source: **field → line_id → document**. Tapping any value highlights the line it came from.

---

## 6. Pipelines

### 6.1 Upload
1. Calculate the file hash. An identical hash is an exact duplicate: link it and stop.
2. Extract the text, then split it into lines (keeping layout) and chunks (300–500 tokens with overlap).
3. **Embed** the lines and chunks.
4. Detect the language from the script.
5. **Assign a category** (job 3). A score under 0.35 means `needs_review`.
6. **Find each field** (job 1), then parse its value. Missing or low-confidence values go to the review panel.
7. Build the document summary, for example `"Invoice · Dell Inspiron 15 · laptop · ₹62,490 · 10 Mar 2025 · Croma Pune"`, then **embed** it.
8. Create records: an asset and warranty for invoices and warranty certificates, transactions for statements, policy fields for insurance.
9. **Link and group** (jobs 5–8).
10. Send progress updates to the interface over server-sent events: *Reading → Understanding → Extracting → Linking → Done*.

### 6.2 Search
1. Detect the query's language (job 18 labels), intent (job 12), time phrase (job 13) and asset (job 14).
2. Choose a route:
   - **Semantic:** search chunks by similarity, keep each document's best score, then reorder for variety.
   - **Structured:** a database query, such as warranties expiring next month or payments due this week.
   - **Combined:** narrow by category or asset first, then apply the database filter.
3. For the top documents, highlight the **answer line** (job 15).
4. Return results with a "why" panel: intent, similarity score, matched line, and evidence.
5. If the top score is below the cut-off (tuned, about 0.45), say *"No confident match"* and suggest related questions (job 17).

### 6.3 Recurring payments
1. Clean each description: remove reference numbers, UPI IDs and dates, then **embed** it.
2. **Group merchants** (job 9) and **categorise transactions** (job 10).
3. Within each merchant group, sort by date. Check the gaps against 7, 30 (±4), 90 or 365 days, and require amount variation within ±10%.
4. Require at least 3 payments for "inferred". It becomes "confirmed" when a linked subscription confirmation, policy or loan document exists.
5. Next due date = last date + typical gap. Monthly equivalent = amount × 30 ÷ gap in days.

---

## 7. Screens

Mobile-first, with bottom navigation: **Home · Assets · Payments · Vault · Search** (search is also fixed at the top of Home).

1. **Home**
   - Greeting and a search bar showing sample questions in several languages
   - Alert cards: warranty expiring in 3 days, 4 payments due this week, 2 new possible subscriptions
   - Monthly recurring total and asset count
   - Folders by real-life item as cards (🚗 🏠 💻 🏥)
2. **Assets**
   - List with status chips (Active, Expiring, Expired) and a 12-month expiry timeline
   - Asset page: product, price, seller, warranty progress bar, linked documents, and a **"Claim pack"** button that opens the invoice and warranty certificate together
3. **Payments**
   - "This month" timeline
   - Groups: subscriptions, EMIs, insurance, utilities
   - Confirmed or inferred badge on each payment, plus monthly and yearly totals
   - Merchant page: matched transactions, showing that `NETFLIX.COM BLR` and `नेटफ्लिक्स` were grouped by Param 2
4. **Vault**
   - Folders and category filters, and upload with a live progress view
   - Document page: preview, extracted fields (tap one to highlight its source line), related documents, duplicates
5. **Search**
   - Labels for detected language, intent and time range
   - Results showing the highlighted answer line in its original language, plus the calculated value ("Expires 10 Jan 2027 · 24 days left")
   - A "why" panel and related questions
6. **Evaluation** ("How well Sanchay works")
   - Live numbers from `eval/results.json`
   - Param 2 compared with BM25
   - A table of results by question language × document language

Also design the empty, loading, error and "no confident match" states. Support light and dark mode only if there's time left in hour 20.

---

## 8. The synthetic dataset: one fictional family

**The Kulkarni household, Pune (entirely fictional).**
- **Anil Kulkarni** has family land in Satara (Marathi records) and an MSEDCL electricity connection (Marathi bills).
- **Meena Kulkarni (née Subramanian)** has parents in Chennai (Tamil insurance and property papers).
- The fridge was bought in Surat (Gujarati invoice).
- A Hindi letter from a central government office and a Hindi LIC premium notice.
- All English invoices come from online and big-box stores (store names should be fictional, such as "ElectroMart" or "Kaveri Digital").

**Dates are set relative to the demo date, 17 December 2026:**
| Item | Key dates | What the demo shows |
|---|---|---|
| Washing machine | Bought 20 Dec 2024, 2-year warranty | **Expires in 3 days** |
| Laptop | Bought 10 Jan 2025, 24 months | Expires in 24 days |
| Phone | Bought 5 Aug 2025, 1 year | Expired |
| Fridge (Gujarati invoice) | Bought 2 Mar 2024, 10 years on compressor, 1 year overall | Mixed warranty periods |
| Car MH12 AB 1234 | Registration, Tamil-language insurance, EMI ₹14,250 on the 7th | Linked documents |
| Subscriptions | Netflix ₹649 (5th), Jio ₹399, Spotify ₹119, MSEDCL bills that vary | Merchant grouping |
| LIC policy (Hindi) | Yearly premium, due January | "Due next month" |

**About 180 documents:** 25 invoices, 20 warranty certificates, 6 bank statement CSVs (about 400 transactions), 20 subscription confirmations, 20 insurance documents, 15 loan or EMI records, 20 utility bills, 15 property or land records, 10 government letters, and 10 other.
- **Languages:** about 50% English, 15% Marathi, 15% Hindi, 10% Tamil, 10% Gujarati.
- **Deliberate challenges:** 8 true duplicates (re-exports with different layouts), 6 near-duplicates that **are not** duplicates (two bills from the same shop), and 5 layouts no parser was written for (to test field finding).
- **Correct answers are written at the same time as the documents** in `truth.json`.
- **A native speaker checks** the Tamil and Gujarati documents, or at least the ones used in the demo.

---

## 9. Evaluation plan

`python -m eval.run_eval` produces `eval/results.json` and `EVALUATION.md`. Never type numbers by hand.

| Job | Test data | Measure |
|---|---|---|
| Search | ~150 questions (5 languages × modules; ≥40% where question and document languages differ; 20 Hinglish) | Recall at 1, 5 and 10; average rank; results by language pair |
| Finding fields | Every field in `truth.json` | % where the right line was picked; % of exact values; results by language; the 5 unseen layouts reported separately |
| Document category | All documents | Accuracy; which categories get confused |
| Transaction category | 400 transactions | Accuracy |
| Merchant grouping | Correct merchant for each transaction | How well groups match the truth (ARI) |
| Asset records and links | Correct links | Precision, recall, F1 |
| Duplicates | 8 true + 6 near-duplicates that aren't | Precision and recall (the 6 must **not** be flagged) |
| Intent and time phrases | 120 questions | Accuracy, including Hinglish spellings |
| Answer line | 60 questions with an answer line | % where the highlighted line is correct |
| Warranty and payment maths | Every asset and recurring payment | Exact-match % (should be 100) |
| Speed | All search questions | Median and 95th-percentile time, with and without the cache |

**Comparison:** run BM25 keyword search (`rank_bm25`, not a model) on the same questions, **only inside the evaluation script**. Show Param 2 and BM25 side by side, especially when question and document languages differ, because BM25 will score close to zero there.

**Tuning:** set cut-offs on half the data and report results on the other half, and say so in `EVALUATION.md`.

**Keeping it working after the API closes:** before 5 pm, embed every test question, every demo question and ~300 related questions. `embed.py` reads the cache first. For a question it has never seen, after the API closes, the app says *"Live search needs the Param 2 API (closed after the event). Try one of these questions:"* and offers cached ones. It never quietly switches to another method.

---

## 10. Hour-by-hour plan (A = Engine, B = Experience + data)

| Time (IST) | A: Engine | B: Experience + data | Checkpoint |
|---|---|---|---|
| **6–7 pm** | Test the API: vector size, limits, prefixes, 10 cross-language pairs. Write `embed.py` with the cache. | Set up the repository and the frontend shell, styling and bottom navigation | ✅ First embedding works |
| **7–10 pm** | `ingest.py` basics: text, lines, chunks, embed, store. Semantic search endpoint. | Write the 5-language example texts. Generate the first 60 documents and `truth.json`. | ✅ **A Hindi question finds an English invoice from start to finish** |
| **10 pm–1 am** | Finding fields and value parsers. Category assignment. Asset and warranty records. | Remaining documents and statements. ~150 test questions. | ✅ Assets fill in automatically from upload |
| **1–4 am** | Recurring payments (merchant grouping, transaction category, gap rules). First evaluation run. | Search screen and Assets screen connected to the API | ✅ First real numbers |
| **4–5 am** | **Rest (take turns sleeping 90 minutes each)** | | |
| **5–9 am** | Intent, time phrases, asset lookup, combined route, answer line | Payments and Home screens | ✅ All demo questions return the right answer |
| **9 am–12 pm** | Linking, duplicates, folders, related questions, varied results. Tune cut-offs. | Vault screen, upload progress, document page with highlighted source lines | ✅ Everything connected |
| **12–2 pm** | Final evaluation, `EVALUATION.md`, BM25 comparison, **save every embedding** | Evaluation page, empty and loading states, polish | ✅ Feature freeze at 2 pm |
| **2–4 pm** | README (every model call), cleanup, fresh clone and run test | **Record the 3-minute demo video** while the API is live; optional hosting | ✅ Video done |
| **4–5 pm** | Final check against the submission checklist | Final check | 🚀 **Submit at 5 pm** |
| 5–6 pm | Buffer | Buffer | API closes at 6 pm |

**Rule:** if a checkpoint slips by more than 1 hour, cut from the bottom of §13, never from search or the two flagship features.

---

## 11. The 3-minute demo video

| Time | Scene | What to say |
|---|---|---|
| 0:00–0:15 | Hook: a pile of mixed-language papers next to Home | "Every Indian family has this pile, in four languages." |
| 0:15–0:40 | **Upload** a Gujarati invoice and a Marathi bill. Progress shows; category, fields and asset fill in. Tap a field to highlight its source line. | "Param 2 found the warranty line in Gujarati. No parser was written for this layout." |
| 0:40–1:05 | **"Mere laptop ki warranty kab khatam hogi?"** → laptop record, answer line highlighted, "Expires 10 Jan 2027 · 24 days left", Claim pack | "Hinglish question, English invoice." |
| 1:05–1:30 | **"Agle mahine kitne automatic payments hain?"** → payment timeline and total. Open Netflix: `NETFLIX.COM BLR` + `नेटफ्लिक्स` grouped. | "Same merchant, different text, grouped by meaning." |
| 1:30–1:55 | **"माझ्या जमिनीचे कागदपत्र दाखवा"** → Marathi land record **and** a Tamil property paper from Chennai | "A Marathi question finds Tamil documents." |
| 1:55–2:20 | **Car folder:** registration ↔ Tamil insurance ↔ EMI payments, each link showing its evidence | "Linked automatically, and you can see why." |
| 2:20–2:45 | **Evaluation page:** Param 2 compared with BM25, results by language pair | Real numbers only |
| 2:45–3:00 | Home: "Washing machine warranty expires in 3 days" | "Sanchay keeps track, so you don't have to remember." |

---

## 12. Risks and what we do about them

| Risk | Likelihood | What we do |
|---|---|---|
| The API is slow or rate-limited | Medium | Batch requests, cache aggressively, embed the dataset early, track the call log |
| API closes before judging | **Certain** | Cache everything, offer cached questions, video, ask the organisers (§1.1) |
| Field finding misses fields on unseen layouts | Medium | Field descriptions in 5 languages, keyword fallback, "Needs review" panel with editable fields; report it honestly |
| Intent is confused ("laptop warranty" vs "laptop invoice") | High | Keyword words that decide intent, plus Param 2; measure intent accuracy |
| Similar documents are flagged as duplicates | Medium | Duplicates need extra evidence beyond similarity; 6 near-duplicates in the test set to catch this |
| Generated Tamil or Gujarati text is poor | Medium | A native speaker checks the demo documents; keep that text simple and formal |
| Too much to build | High | Strict cut list (§13), feature freeze at 2 pm |
| Accused of a hidden model call | Low but fatal | One `embed.py`, call log, README table, no ML packages in `requirements.txt` (no transformers, torch, sentence-transformers or OCR) |
| Exhaustion | High | Planned sleep turns, demo recorded by 4 pm |

---

## 13. Build order and cut list

**Must have:** without these there's nothing to submit
1. `embed.py` with caching
2. Upload with lines and chunks
3. Search across languages with answer lines
4. Finding fields with value parsers
5. Assets and warranties
6. Merchant grouping and recurring payments
7. Search, Assets and Payments screens
8. Evaluation script
9. README

**Should have:** what makes it a 10/10
10. Intent, time phrases and asset lookup (combined route)
11. Linking documents and duplicates with evidence
12. Home dashboard
13. Vault and upload progress
14. Evaluation page
15. BM25 comparison

**Cut first, in this order, if time runs out**
16. Folders by real-life item
17. Related questions
18. Labels in the user's language
19. Varied results
20. Dark mode
21. Hosting

---

## 14. README structure

1. **What Sanchay does**: 3 sentences and a GIF
2. **Who it helps**: Indian families, mixed-language paperwork
3. **How to run it**: `make setup && make dev`; the `PARAM2_API_KEY` environment variable; how to use cached embeddings only
4. **Every model call**: the table from §3, with the file and function name for each, and the statement "Param 2 Embedding is the only model; no OCR, LLM, re-ranker or other embedding model is used"
5. **How it works**: architecture diagram and the three pipelines
6. **Evaluation summary**: copied from `EVALUATION.md` and linked
7. **Data**: synthetic and fictional, how it was generated, languages, credits
8. **Limitations and honest notes**: no OCR, no live integrations, results are on synthetic data, needs API access for new questions
9. **Roadmap**: Gmail, Account Aggregator, DigiLocker (all Phase 2 and later)
10. **Team and credits**: open-source libraries (FastAPI, pdfplumber, numpy, scikit-learn, React, Tailwind, rank_bm25)

---

## 15. Submission checklist (one link, submitted by the team leader)

- [ ] Public repository opens; a fresh clone runs following the README
- [ ] README lists **every** model call; `grep -r "embed(" backend/` matches the table
- [ ] `requirements.txt` has no packages that run machine-learning models
- [ ] `EVALUATION.md` was generated by the script, with the tuning and test split explained
- [ ] Demo video linked (YouTube unlisted or Drive with view access)
- [ ] Live demo link (optional), working with cached embeddings
- [ ] No API key in the repository (`.env` is in `.gitignore`)
- [ ] All data synthetic: no real Aadhaar, PAN, names or account numbers
- [ ] Team ID in the README
- [ ] Submitted by 5 pm, then confirmation checked
