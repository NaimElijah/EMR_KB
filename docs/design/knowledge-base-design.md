# Design: word-prediction knowledge base

**Status:** accepted on 2026-12-13, updated on 2026-12-14 with the results of the full run. How the code is organised: [architecture](../architecture/architecture.md).
What the system must do: [the assignment](../assignment2.pdf). Why each choice was made: [ADRs](../ADRs/).

## 1. What we compute

For every trigram `w1 w2 w3` left after filtering:

```
P(w1w2w3) = (T_r^01 + T_r^10) / (N * (N_r^0 + N_r^1))
```

- `c0`, `c1`: the trigram's occurrences in part 0 and part 1. `r = c0 + c1`.
- `N_r^0`: number of distinct trigrams with `c0 = r`. `T_r^01`: the sum of `c1` over those trigrams.
- `N_r^1`, `T_r^10`: the same with the parts swapped.
- `N`: total occurrences of all kept trigrams in both parts.

`r`, `N` and the 0/0 rule follow the lecturer's answer to a student's email of 2026-12-02. The assignment does not define them.

## 2. What the input looks like

We designed the jobs with estimates from a random sample of 280 places in the file (62.4 million rows, 0.5% of it). The full run later gave the exact values.

| Fact | Estimate from the sample | Full run | What it means for us |
|---|---|---|---|
| Rows in the file | (exact) | 12,368,376,963 | Reading the file is the main cost, so we read it once per run |
| Rows per kept trigram (one per year) | about 39 | 42 | Summing them inside the mapper sends far fewer records |
| Rows of one trigram are next to each other | all but one case | | The mapper can sum them while remembering only one trigram |
| Rows left after filtering | about 255 million | 238,855,277 (1.9%) | Even a run without local aggregation is feasible |
| Distinct trigrams left | about 6.5 million | 5,695,020 | Everything after the count job is small |
| `N` | about 1.4 billion | 1,160,637,002 | |
| Occurrences in even / odd years | 50.5% / 49.5% | 50.6% / 49.4% | Splitting by year gives two almost equal parts |
| Most common single `r` | 1.8% of trigrams | | No reducer of the join job is overloaded |

The file is about 200 alphabetical files joined together, and the trigrams of one word pair are scattered over all of them. A mapper therefore sees only 1.08 trigrams of a word pair in a row, so **stripes sends almost as many records as pairs on this input** (5.7 against 6.1 million in the full run). Lin's large gain for stripes comes from running text, where a pair repeats with many neighbours.

## 3. The jobs

Each implementation runs three jobs. Only the count job differs.

Each job is one command of `dsp.knowledgebase.jobs.KnowledgeBase`, the jar's entry point, and one EMR step. If the join or the sort fails, it can be repeated without reading the corpus again.

```
count-pairs    [-D knowledgebase.local.aggregation=false]  <corpus>  <counts>
count-stripes  [-D knowledgebase.local.aggregation=false]  <corpus>  <counts>
join           [-D knowledgebase.local.aggregation=false]  <counts>  <joined>
sort                                                       <joined>  <output>
```

```mermaid
flowchart LR
    corpus[(3-gram corpus, S3)] --> countPairs[1a. Count, pairs]
    corpus --> countStripes[1b. Count, stripes]
    countPairs --> counts[(trigram, c0, c1 and N)]
    countStripes --> counts
    counts --> join[2. Join on r, compute P]
    join --> sort[3. Sort]
    sort --> output[(trigram, P)]
```

### Row filter (both count jobs)

Lower-case the n-gram. Keep the row only if there are exactly three tokens, each made of the letters a-z, and none is a stop word. Even years go to part 0, odd years to part 1.

### Job 1: count

| | Pairs | Stripes |
|---|---|---|
| Map output | `w1 w2 w3` → `(c0, c1)` | `w1 w2` → `{w3: (c0, c1), ...}` |
| Local aggregation | Sum while the trigram stays the same; send when it changes | Fill one stripe while `w1 w2` stays the same; send when it changes |
| Partition, sort, group | By the whole key (Hadoop default) | By the whole key (Hadoop default) |
| Reducer | Sum the counts | Merge the stripes into one table (`Hsum`) |
| Output | `w1 w2 w3` → `(c0, c1)` | The same records |

- A setting turns local aggregation off. The mapper then sends one record per kept row.
- The result is correct even if equal trigrams are not adjacent; only more records are sent.
- The reducers add up `N` in a Hadoop counter. The driver saves it next to the output, and the join job receives it through `Configuration`.

### Job 2: join on r and compute P (shared)

The mapper reads each trigram once and sends up to three records:

| Key | Value | Sent when |
|---|---|---|
| `(c0, SUMS)` | `(1, c1)` | `c0 > 0` |
| `(c1, SUMS)` | `(1, c0)` | `c1 > 0` |
| `(c0 + c1, TRIGRAM)` | the trigram | always |

- **Partition and group** by `r` only. **Sort** by `r`, then `SUMS` before `TRIGRAM`.
- **Combiner:** adds up `SUMS` records and passes `TRIGRAM` records through.
- **Reducer:** adds up the `SUMS` records into `N_r^0 + N_r^1` and `T_r^01 + T_r^10`. The trigrams arrive after them, so it knows P before the first one and writes each trigram as it streams by.
- **0/0:** if no `SUMS` record arrived for this `r`, the trigrams are left out, and two counters record how many trigrams and occurrences were skipped.
- The formula uses only the two sums, so four separate tables would be redundant records.
- **Output:** key `(w1 w2, P, w3)` with no value, ready for sorting.

### Job 3: sort (shared)

- Identity mapper and reducer. Sort order: `w1 w2` ascending, P descending, then `w3` ascending so that ties always come out the same way.
- Hadoop's `TotalOrderPartitioner` gives each reducer one alphabetical range, chosen by sampling the input. Reading the output files in order gives one fully sorted list.
- **Output:** text lines, `w1 w2 w3 <tab> P`.

## 4. What is held in memory

| Job | Mapper | Reducer |
|---|---|---|
| Count, pairs | Stop words (about 340, fixed); one trigram and two numbers | Two numbers |
| Count, stripes | Stop words; one stripe | `Hsum` of one word pair, and one incoming stripe |
| Join | One record | Two sums and one trigram |
| Sort | One record; one split point per reducer | One record |

- **Pairs makes no memory assumption.** Nothing it holds grows with the corpus.
- **Stripes assumes one `Hsum` fits in memory**, which the assignment allows. `Hsum` has one entry per distinct next word. In the full run the largest is `united states`, with 7,058 next words. At roughly 100 bytes each, that is under 1 MB. It grows with the vocabulary and not with the length of the corpus. Each stripes reducer logs its largest stripe. A mapper also holds one stripe, with a part of the same pair's next words, so it needs no more memory than the reducer.
- **No table from `r` to its trigrams exists anywhere.** The join streams them.
- **Starting the sort job** holds a sample of at most 10,000 trigrams, whatever the size of the corpus, to choose the alphabetical ranges.

## 5. Worked example

This is the first case of `PipelineTestCases`, which both versions must pass. "Even" and "odd" are the occurrences in even and odd years.

| Input trigram | Even (c0) | Odd (c1) | r |
|---|---|---|---|
| black coffee cup (the odd one is written `Black Coffee cup`) | 1 | 1 | 2 |
| black coffee table | 2 | 1 | 3 |
| green tea cup | 1 | 2 | 3 |
| green tea garden | 3 | 1 | 4 |
| green tea leaves | 1 | 0 | 1 |
| `the black coffee` (stop word), `black coffee .` (punctuation) | | | dropped |

`N = 2 + 3 + 3 + 4 + 1 = 13`

| r | Part 0 trigrams with this count → sum in part 1 | Part 1 trigrams with this count → sum in part 0 | P |
|---|---|---|---|
| 1 | black cup, tea cup, tea leaves → 1 + 2 + 0 = 3 | black cup, black table, tea garden → 1 + 2 + 3 = 6 | (3 + 6) / (13 · 6) = 0.1154 |
| 2 | black table → 1 | tea cup → 1 | (1 + 1) / (13 · 2) = 0.0769 |
| 3 | tea garden → 1 | none | 1 / (13 · 1) = 0.0769 |
| 4 | none | none | 0/0, left out |

Output:

```
black coffee cup      0.0769
black coffee table    0.0769
green tea leaves      0.1154
green tea cup         0.0769
```

The count job sends 10 records without local aggregation for both versions. With it, pairs sends 5 and stripes sends 2.

### The example of the assignment

Page 2 of the assignment counts the word pairs of two short texts. `PipelineTestCases` runs the same counts through all three jobs, with one more word added to make trigrams.

| Word pair (translated) | Part 0 | Part 1 | r |
|---|---|---|---|
| child allowed | 2 | 1 | 3 |
| allowed child | 1 | 0 | 1 |
| child forbidden | 1 | 2 | 3 |
| forbidden child | 1 | 2 | 3 |
| child strange | 0 | 1 | 1 |
| strange child | 0 | 1 | 1 |

The assignment gives `N = 12`, `N_1^0 = 3`, `T_1^0 = 4`, `N_1^1 = 3` and `T_1^1 = 2`. So P = (4 + 2) / (12 · (3 + 3)) = 1/12 for the three pairs with r = 1. Nothing occurs 3 times in one part, so the other three are 0/0 and left out.

## 6. Checks done on the design

A throwaway Python simulation of these jobs, run on this example and on 15.6 million real rows, gave exactly the same output as computing the formula directly. This held for pairs and stripes, with and without local aggregation. It used the provided stop-word list. It proves the logic, not the Hadoop code.

The Hadoop jobs are tested in local mode on this example and on 162,005 real rows, against results computed separately in Python. A further local run on 11.2 million real rows gave identical output files for pairs and stripes, with and without local aggregation. Its count job sent:

| Version | Local aggregation | Records to reducers | Map output bytes | Distinct keys |
|---|---|---|---|---|
| Pairs | on | 5,544 | 140,116 | 5,541 |
| Pairs | off | 213,825 | 5,261,959 | 5,541 |
| Stripes | on | 5,133 | 139,431 | 5,059 |
| Stripes | off | 213,825 | 5,475,784 | 5,059 |

## 7. Approaches considered

| Approach | Trade-off | Verdict |
|---|---|---|
| Shared join and sort (this design) | Stripes appear only in the count job | **Chosen.** Four job classes, no extra memory assumption |
| Stripes keeps its own join: load the `r` sums into each mapper's memory | Skips two small shuffles (about 0.2 GB each), but adds a second memory assumption and two more jobs to write | Rejected, [ADR-002](../ADRs/ADR-002-reduce-side-join-on-r.md) |
| Stripes keeps its own sort: merge stripes and sort them in reducer memory | Uses stripes in two jobs, but holds in memory what the shuffle sorts for free | Fallback if the course staff want it, [ADR-003](../ADRs/ADR-003-share-join-and-sort-jobs.md) |

## 8. Known weakness

Leaving out 0/0 removes the most frequent trigrams, because a very high count is rarely matched exactly by another trigram. In the full run:

| r | Trigrams left out |
|---|---|
| under 1,000 | 0% |
| 1,000 to 9,999 | 1.6% |
| 10,000 to 99,999 | 79.4% |
| 100,000 or more | 98.9% |

That is 0.12% of the trigrams, but 14.4% of all occurrences. `new york city` is among them. The lecturer asked for this rule, so we follow it, count what is left out, and discuss the effect in the [analysis](../reports/analysis.md).

## 9. Questions the small cloud run answered

| Question | Answer ([small run](../reports/small-run.md)) |
|---|---|
| Can EMR 7.14 read this file's LZO compression and split it between mappers? | Yes. Every row was read exactly once |
| Do EMR 7.14 and our AWS account accept `m4.large`? | Yes |
| What do a full read's time and cost look like? | About 35 minutes for one count job on 8 workers ([statistics](../reports/statistics.md)) |
| How large is the largest stripe? | 117 next words in 1% of the corpus, and 7,058 in the whole corpus |

Still open: whether the course staff accept the shared jobs.
