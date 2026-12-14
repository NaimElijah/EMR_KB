# ADR-001: Split the corpus by even and odd years

**Status:** Accepted
**Date:** 2026-12-13

## Context
Deleted estimation needs two parts of the corpus. The input has one row per trigram and year. If a whole trigram goes to one part, its count in the other part is 0, so every T, and every probability, is 0.

## Decision
We put rows of even years in part 0 and rows of odd years in part 1.

## Consequences
- Each book falls entirely in one part, so this is a real split of the text.
- The same row always goes to the same part, also when a task is retried.
- The parts are equal in size: 50.5% and 49.5% of the occurrences in our sample.

## Alternatives considered
- **Odd and even row numbers:** equally balanced, but one book's trigrams would be spread over both parts.
- **Random:** a retried task could place rows differently.
- **First and second half of the file:** whole trigrams land in one part, which breaks the method.

**Revisit if** the full run shows parts that differ by more than 10%.
