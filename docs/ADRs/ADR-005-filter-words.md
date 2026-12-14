# ADR-005: Keep only lower-cased words made of letters, and adjust the stop-word list

**Status:** Accepted
**Date:** 2026-12-13

## Context
The corpus treats punctuation and numbers as tokens and keeps upper and lower case apart. The assignment provides a stop-word list and invites a better one.

## Decision
1. Lower-case every token.
2. Keep a trigram only if it has exactly three tokens, each made of the letters a-z.
3. Start from the provided list and change it:
   - **Add** pieces left over from contractions and common function words that it misses: s, t, d, ll, ve, m, didn, doesn, isn, wasn, aren, weren, couldn, wouldn, shouldn, hadn, haven, hasn, did, does, doing, having, shall, just, thou, thee, thy, thine, hath, ye.
   - **Remove** words that carry meaning: bill, computer, cry, describe, detail, fire, interest, mill, serious, sincere, system, thick, thin.

The provided file stays unchanged. Ours is a separate file.

## Consequences
- `United States Government` and `United States government` become one entry, so top-5 lists have no duplicates.
- Names lose their capital letters, and words such as `Polish` and `polish` merge.
- In our sample the added words remove 6% of the kept trigrams (`t want Outlook`, `shall try hard`), and the restored words bring back 1.4% (`American party system`).

## Alternatives considered
- **Keep the case:** closer to the raw text, but it splits counts between spellings of the same trigram.
- **Use the provided list as it is:** simplest, but it leaves fragments such as `t generally happen` and blocks every trigram with `system` or `computer`.

**Revisit if** the top-5 lists still show function words, or the course staff require the provided list.
