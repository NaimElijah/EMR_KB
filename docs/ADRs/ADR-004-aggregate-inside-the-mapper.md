# ADR-004: Aggregate inside the count mapper, with a combiner in the join

**Status:** Accepted
**Date:** 2026-12-13

## Context
A kept trigram has about 39 rows, one per year, next to each other in the file. Sending each row would move about 255 million records instead of about 6.5 million.

## Decision
- **Count job:** the mapper sums rows while the key stays the same and sends the total when the key changes.
- **Join job:** a Hadoop combiner adds up the sums per `r`.
- One setting turns both off, for the statistics report.

## Consequences
- The count mapper remembers one key, so pairs still makes no memory assumption.
- The extra records are never created, sorted or written to disk.
- If Hadoop never runs the combiner, the result is still correct.

## Alternatives considered
- **A combiner in the count job:** gives the same records, but only after creating and sorting all 255 million.
- **A hash map of all keys in the mapper:** grows with the input, and adds nothing while equal rows are adjacent.

**Revisit if** the input is no longer grouped by trigram.
