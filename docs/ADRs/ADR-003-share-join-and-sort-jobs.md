# ADR-003: Pairs and stripes share the join and sort jobs

**Status:** Accepted
**Date:** 2026-12-13

## Context
The assignment asks for a pairs and a stripes implementation. The two patterns are ways to count words that appear together, which only the count job does.

## Decision
We write the count job twice. Both versions write the same records, and the join and sort jobs are shared. Each version still runs as a complete pipeline with its own statistics.

## Consequences
- Less code to write, test and explain.
- Equal output from both count jobs is a strong correctness test.
- A grader may expect stripes in more than one job.

## Alternatives considered
- **A stripes join:** the join key is the number `r`, so there is no word pair to build a stripe around.
- **A stripes sort:** possible, with `w1 w2` as key and the stripe sorted in reducer memory. It uses memory for something the shuffle does without it.

**Revisit if** the course staff say that sharing is not enough. The stripes sort is then the one to add.
