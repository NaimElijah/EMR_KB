# ADR-006: Run on EMR 7.14 with Hadoop 3.4.2 and Java 17

**Status:** Accepted
**Date:** 2026-12-13

## Context
The assignment suggests Hadoop 2.6.0 and allows any other version.

## Decision
We use EMR release 7.14.0, which ships Hadoop 3.4.2 and runs it on Java 17 by default, and compile for Java 17. Test runs use `m4.large`, as the assignment recommends.

## Consequences
- A release that AWS supports until September 2028, with a current Java version.
- The assignment's example launch code needs small changes, because it selects Hadoop by version and not by EMR release.

## Alternatives considered
- **Hadoop 2.6.0:** matches the example, but is tied to old EMR releases and old Java versions.

**Revisit if** EMR 7.14 cannot read the corpus's LZO compression or the AWS account does not offer it. Both were checked in the [small run](../reports/small-run.md), and both work.
