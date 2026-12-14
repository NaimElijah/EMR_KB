# Requirements

Source: [assignment 2](../assignment2.pdf) and the lecturer's answer to a student's email of 2026-12-02. Due 2026-12-16.

## Purpose and scope

Build a knowledge base for English word prediction: the probability of every word trigram in the Google Books American English 3-gram corpus, computed with MapReduce on Amazon EMR. Out of scope: an application that uses the knowledge base.

## Functional requirements

1. Compute the deleted-estimation probability of each trigram in the corpus.
2. Provide two implementations, one in pairs style and one in stripes style.
3. Run with or without local aggregation.
4. Write a list of trigrams and probabilities, ordered by `w1 w2` ascending, then by probability descending.
5. Report, for both implementations, with and without local aggregation: the number of key-value records sent from mappers to reducers, their size, and the number of distinct keys.
6. Report 10 interesting word pairs with their top 5 next words, and judge the results.

## Business rules

1. A trigram that contains a stop word is removed and not counted.
2. `r` is the trigram's total count over both parts of the corpus.
3. `N` is the total number of trigram occurrences over both parts, after filtering.
4. A trigram whose probability comes out as 0/0 is left out. A trigram whose probability is 0 is kept.

The assignment leaves the following open, and we decided:

5. Words are lower-cased, and a trigram is kept only if it has exactly three words made of the letters a-z ([ADR-005](../ADRs/ADR-005-filter-words.md)).
6. Trigrams of one word pair with equal probabilities are ordered by `w3` ascending.
7. A run on an input without a single kept trigram fails, because the input is then most likely not the 3-gram corpus.

## Non-functional requirements

1. No redundant key-value pairs.
2. Pairs makes no assumption about memory.
3. Stripes may assume that a reducer can hold the `Hsum` table of one word pair.
4. Neither may hold a table from `r` to its list of trigrams.
5. Every memory assumption is justified.
6. Efficient in time, memory and money. Test on a small file before the full corpus.
7. Every AWS resource is released or deleted at the end. The final output on S3 stays until the assignment is graded.
8. No AWS credentials or student ids in the repository or the logs.

## Where the requirements are enforced

| Requirement | Enforced by |
|---|---|
| Probability formula | `DeletedEstimationTest`, `PipelineTestCases` (worked example and real rows) |
| Two implementations, same result | `PairsPipelineTest`, `StripesPipelineTest` |
| Local aggregation on or off | `PipelineTestCases`, `KnowledgeBaseTest`, `ClusterPlanTest` |
| Output order | `RankedTrigramTest`, `PipelineTestCases` (several reducers) |
| Stop words | `StopWordsTest`, `TrigramFilterTest` |
| `r` and `N` over both parts, 0/0 left out, P = 0 kept | `PipelineTestCases` |
| No redundant key-value pairs | `PipelineTestCases` (records sent by the count and join jobs) |
| An input without kept trigrams is an error | `PipelineTestCases` |
| A count mapper remembers one key, not a table of all keys | `PipelineTestCases` |
| Sums reach the join before the trigrams | `JoinRecordsTest`, `PipelineTestCases` |
| Cluster shuts itself down, within the lab's limits | `ClusterPlanTest` |
| Nothing paid for after a wrong command | `ClusterLauncherTest`, `ClusterPlanTest` |

`PipelineTestCases` holds the tests that both implementations must pass. `PairsPipelineTest` and `StripesPipelineTest` run it.

The remaining memory rules, such as holding no list of trigrams for an `r`, are checked by reading the code. The [design](../design/knowledge-base-design.md) lists what each task holds in memory.

## Submission

A zip with the sources (no jars), the output or an S3 link to it, the statistics and analysis reports, and a README with usernames, names, ids, how to run, and notes on the jobs.

Names and ids are personal data and the repository may be public, so they are kept in the git-ignored `team.txt`. `scripts/package-submission.sh` puts them into the README of the zip.

## Non-goals

- Smoothing or back-off for trigrams that do not appear in the corpus.
- Using the 1-gram and 2-gram datasets. The formula does not need them.

## Open questions

| Question | Owner |
|---|---|
| May the two implementations share the join and sort jobs? | The team, to ask the course staff |
