# ADR-002: Join trigrams with their r sums in the reducer

**Status:** Accepted
**Date:** 2026-12-13

## Context
Each trigram needs the sums `N_r^0 + N_r^1` and `T_r^01 + T_r^10` of its own `r`. Pairs may not assume anything about memory, and no version may hold all trigrams of one `r`.

## Decision
One job sends the sums and the trigrams to the reducer of `r`. The key carries a tag that sorts the sums first, so the reducer knows P before the first trigram arrives.

## Consequences
- Constant memory, and the counts are read only once.
- All trigrams go through the shuffle once more: about 6.5 million records, small next to the 12.4 billion input rows.
- It needs a custom key, partitioner and grouping comparator.

## Alternatives considered
- **Load the sums into each mapper's memory:** skips that shuffle. The table would be small, since N occurrences allow at most √(2N), about 53,000, different values of `r` per part. It still breaks the pairs rule and saves almost nothing.
- **A separate job that builds the sums, then a join:** the same result with one more job.

**Revisit if** shuffling the trigrams takes a noticeable share of the total run time.
