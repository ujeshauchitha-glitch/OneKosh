# OneKosh evaluation

Generated 17 Dec 2026 09:33 by `python -m eval.run_eval`. Nothing here is typed by hand.

Synthetic data for one fictional family (188 messages). Search was tuned only on the development questions; the 63 held-out questions in 9 languages plus Hinglish (eval/holdout.py, frozen before tuning, SHA-256 in eval/holdout.sha256) were never used to tune. Message-type and merchant numbers are optimistic because their example texts were written on this data. BM25 keyword search is shown only as a comparison.

| Job | Measure | n | Param 2 | Keyword search (BM25) |
|---|---|---|---|---|
| Filter on the phone (OTPs, personal chats) | dropped correctly / kept wrongly | 188 | 18/18 dropped, 0 wrongly dropped | — |
| Message type (job 1) | accuracy % | 170 | 100.0 | 92.9 |
| Long-lasting item or everyday spending (jobs 2-3) | accuracy % | 97 | 95.9 | — |
| One-tap question offers the right item (job 3) | right item among choices | 3 | 3/3 | — |
| Product category from a few words (job 4) | top-1 % (top-3 %) | 52 | 100.0 (100.0) | 88.5 |
| Items from invoice emails (jobs 4-5) | item found / right category | 10 | 10 found, 10 right category | — |
| Same merchant, however it's written (job 6) | adjusted Rand index | 160 | 0.975 | — |
| Recurring payments found (S1) | found / expected (false finds) | 9 | 9/9 (0) | — |
| Same invoice saved twice (W11) | flagged / true | 1 | 1/1, 0 false | — |
| Coupons and gift cards (G1) | value+expiry right / shop right | 8 | 8/8 · 8/8 | — |
| Search, held-out questions (never used for tuning) | right answer first % / in top 5 % | 63 | 100.0 / 100.0 | 11.1 / 15.9 |
| Search in any language (job 13), development questions | right answer first % / in top 5 % | 62 | 100.0 / 100.0 | 22.6 / 40.3 |
| Search across languages (held-out, question and document in different languages) | right answer first % | 56 | 100.0 | 5.4 |
| Problem to manual section (job 10), development questions | top-1 % (top-3 %) | 32 | 96.9 (100.0) | 46.9 |
| Rule sentence to automation (job 12), development questions | right rule % / right rule and numbers % | 16 | 100.0 / 100.0 | 87.5 |
| Automations fire on the right day | stories that fired | 13 | 13/13 | — |
| Money maths (plain code) | monthly total ₹18,312 expected | 1 | ₹18,312 | — |
| Search speed (cached embeddings) | median / 95th percentile ms | 125 | 2 / 4 | — |

## Search by question language (held-out)

| Language | n | Param 2 right first | Keyword search right first |
|---|---|---|---|
| Bengali | 8 | 100.0% | 0.0% |
| English | 7 | 100.0% | 42.9% |
| Gujarati | 4 | 100.0% | 0.0% |
| Hindi | 6 | 100.0% | 16.7% |
| Hinglish | 5 | 100.0% | 60.0% |
| Kannada | 8 | 100.0% | 0.0% |
| Marathi | 4 | 100.0% | 0.0% |
| Tamil | 5 | 100.0% | 0.0% |
| Telugu | 8 | 100.0% | 0.0% |
| Urdu | 8 | 100.0% | 0.0% |

## Question language → document language (held-out)

| Pair | n | Param 2 | Keyword search |
|---|---|---|---|
| bn→en | 5 | 100.0% | 0.0% |
| bn→gu | 1 | 100.0% | 0.0% |
| bn→mr | 1 | 100.0% | 0.0% |
| bn→ta | 1 | 100.0% | 0.0% |
| en→en | 6 | 100.0% | 50.0% |
| en→ta | 1 | 100.0% | 0.0% |
| gu→en | 3 | 100.0% | 0.0% |
| gu→ta | 1 | 100.0% | 0.0% |
| hinglish→en | 3 | 100.0% | 100.0% |
| hinglish→gu | 1 | 100.0% | 0.0% |
| hinglish→mr | 1 | 100.0% | 0.0% |
| hi→en | 4 | 100.0% | 0.0% |
| hi→gu | 1 | 100.0% | 0.0% |
| hi→hi | 1 | 100.0% | 100.0% |
| kn→en | 6 | 100.0% | 0.0% |
| kn→hi | 1 | 100.0% | 0.0% |
| kn→mr | 1 | 100.0% | 0.0% |
| mr→en | 3 | 100.0% | 0.0% |
| mr→hi | 1 | 100.0% | 0.0% |
| ta→en | 4 | 100.0% | 0.0% |
| ta→mr | 1 | 100.0% | 0.0% |
| te→en | 5 | 100.0% | 0.0% |
| te→gu | 1 | 100.0% | 0.0% |
| te→mr | 1 | 100.0% | 0.0% |
| te→ta | 1 | 100.0% | 0.0% |
| ur→en | 5 | 100.0% | 0.0% |
| ur→gu | 1 | 100.0% | 0.0% |
| ur→mr | 1 | 100.0% | 0.0% |
| ur→ta | 1 | 100.0% | 0.0% |

Search mean reciprocal rank (held-out): 1.0

Message type accuracy by language: {"en": "111/111", "gu": "2/2", "hinglish": "10/10", "mr": "17/17", "hi": "22/22", "ta": "8/8"}
