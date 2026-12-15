<div align="center">

# Knowledge base for word prediction

Computes how likely each word is to follow two others, for all of Google Books American English, with MapReduce on Amazon EMR.

[Design](docs/design/knowledge-base-design.md) · [Statistics](docs/reports/statistics.md) · [Analysis](docs/reports/analysis.md)

</div>

Distributed Systems Programming, Ben-Gurion University, assignment 2.

## Team

Our usernames, names and ids are in the README of the submitted zip. <!-- team -->

## What it does

It reads the [Google Books 3-gram corpus](https://registry.opendata.aws/google-ngrams/) (12.4 billion rows, 122 GB compressed) and writes a list of word trigrams with their probabilities. The probabilities use **deleted estimation**: the corpus is split into books from even and odd years, and each half is used to correct the counts of the other.

```
ice cream cones     7.438156792454218E-6
ice cream soda      4.268561136223365E-6
ice cream maker     3.1000217930325817E-6
```

There are two implementations, **pairs** and **stripes**. Both give exactly the same output.

It does not predict words itself, and it does not estimate trigrams that are missing from the corpus.

## Output

The output of the full run is `output.tar.xz` in the submitted zip: 16 text files that form one sorted list when read in order. As plain text they take 250 MB, over the submission's size limit, so they are compressed with xz. On Windows, open it with 7-Zip: first the `.xz`, then the `.tar` inside it. On Linux, macOS or Git Bash, run `tar -xJf output.tar.xz`.

The same list is on S3, once from pairs and once from stripes. Only the borders between the 16 files differ, because the sort job chooses them from a random sample. The bucket is private, so opening these links needs access to our AWS account.

| Version | Location |
|---|---|
| Pairs | `s3://emr-kb-9fa74d1c/full/pairs/output/` |
| Stripes | `s3://emr-kb-9fa74d1c/full/stripes/output/` |

Each line is `w1 w2 w3 <tab> probability`, ordered by `w1 w2` ascending, then by probability descending. There are 5,688,265 lines.

## The MapReduce steps

Each version runs three jobs, and each job is one EMR step. Only the first job differs between pairs and stripes.

```mermaid
flowchart LR
    corpus[(3-gram corpus)] --> pairs[1. Count, pairs]
    corpus --> stripes[1. Count, stripes]
    pairs --> counts[(trigram counts and N)]
    stripes --> counts
    counts --> join[2. Join on r]
    join --> sort[3. Sort]
    sort --> output[(trigram, probability)]
```

| Step | Mapper sends | Reducer does |
|---|---|---|
| **1. Count, pairs** | `w1 w2 w3` → its count in each half | Adds up the counts |
| **1. Count, stripes** | `w1 w2` → a table of next words with their counts | Merges the tables of one word pair |
| **2. Join** | Each trigram to the reducer of its total count `r`, and its share of the sums for `r` | Receives the sums first, so it knows the probability before the trigrams stream through |
| **3. Sort** | `(w1 w2, probability, w3)` | Writes one alphabetical range, already sorted by the shuffle |

How each step works, what it holds in memory and a worked example by hand: [design](docs/design/knowledge-base-design.md).

## How to run

You need Docker. Nothing else has to be installed to build and test.

### Build and test locally

```bash
docker compose run --rm build
```

This compiles the code, runs all tests (including all three jobs on real corpus rows, in Hadoop's local mode) and creates `target/knowledge-base.jar`.

### Run on EMR

The cluster runs EMR 7.14.0, which has Hadoop 3.4.2 and Java 17, on `m4.large` machines. The assignment uses Hadoop 2.6.0 and allows another version if 2.6.0 causes a problem: it is tied to old EMR releases and old Java versions.

> [!WARNING]
> This starts paid machines. Our full run of all four versions used 9 `m4.large` for 3 hours and cost about $3.50.

1. Put your AWS credentials in `~/.aws/credentials`. The account needs the default EMR roles (`EMR_DefaultRole` and `EMR_EC2_DefaultRole`).
2. Create an S3 bucket in `us-east-1`, where the corpus is stored.
3. Start a cluster:

   ```bash
   docker compose run --rm launch <bucket> <run name> <corpus> <workers> <version>...
   ```

   For example, both versions on the whole corpus with 8 workers:

   ```bash
   docker compose run --rm launch my-bucket full \
     s3://datasets.elasticmapreduce/ngrams/books/20090715/eng-us-all/3gram/data \
     8 pairs stripes
   ```

| Argument | Meaning |
|---|---|
| `<bucket>` | A bucket in your own account. The jar, the results and the logs go there |
| `<run name>` | A folder name for this run, such as `full`: letters, digits and hyphens. A name that is already used in the bucket is refused |
| `<corpus>` | The input, as `s3://bucket/key` |
| `<workers>` | 1 to 8 machines, besides the one that coordinates them. The AWS Academy lab allows 9 in total |
| `<version>` | One or more of `pairs`, `stripes`, `pairs-no-aggregation`, `stripes-no-aggregation` |

The command first builds and tests the code, which takes about two minutes. It starts nothing if a test fails, or if the bucket or the corpus does not exist. It uses the `default` AWS profile unless you set `AWS_PROFILE`.

It returns when the cluster is starting. The cluster shuts itself down after the last step, or as soon as a step fails. Check in the EMR console that it did, because a step that hangs would keep the machines running. Results are in `s3://<bucket>/<run name>/<version>/output/`, and the statistics are in the logs under `s3://<bucket>/<run name>/logs/`.

### Run a single job

```bash
hadoop jar knowledge-base.jar dsp.knowledgebase.jobs.KnowledgeBase <job> [-D setting=value ...] <input> <output>
```

`<job>` is `count-pairs`, `count-stripes`, `join` or `sort`. Local aggregation is on unless you pass `-D knowledgebase.local.aggregation=false`.

### Build the submission zip

First create `team.txt`, a Markdown table: the header `| Username | Name | ID |`, then the line `|---|---|---|`, then one row per student. Then:

```bash
bash scripts/package-submission.sh
```

The script needs Git Bash or Linux, and all changes committed. It writes `target/submission.zip` with the sources, the reports, the README with the team's details, and the output as `output.tar.xz`. It needs the 16 `part-r-*` files of the full run in `output/`, and it stops if the zip is over the site's limit of 50 MB. Git ignores `team.txt` and `output/`.

## Notes on the implementation

- **`r` and `N`** are totals over both halves, and trigrams whose probability is 0/0 are left out. Both follow the lecturer's answer to a student's email of 2026-12-02. A trigram whose probability is 0 is kept.
- **An input without a single kept trigram** stops the run with an error, because it is most likely not the 3-gram corpus.
- **The two halves** are the books of even years and the books of odd years. Each book falls in one half, and the halves are almost equal (50.6% and 49.4%).
- **Words** are lower-cased, and only trigrams of three English words are kept. A trigram with a stop word is removed. The list is the provided one with two changes. We added leftovers of contractions and function words it misses: s, t, d, ll, ve, m, didn, doesn, isn, wasn, aren, weren, couldn, wouldn, shouldn, hadn, haven, hasn, did, does, doing, having, shall, just, thou, thee, thy, thine, hath, ye. We removed words that carry meaning: bill, computer, cry, describe, detail, fire, interest, mill, serious, sincere, system, thick, thin.
- **Local aggregation** happens inside the count mapper, which remembers one key at a time, and in a combiner in the join.
- **Memory:** pairs holds nothing that grows with the corpus. Stripes holds the next words of one word pair at a time, at most 7,058 in the full run. No version holds a list of the trigrams with the same `r`.
- **The join and sort jobs are shared**, because pairs and stripes are two ways of counting and the counting is done by then. The join key is the number `r`, so there is no word pair to build a stripe on.

## Results

- [Statistics](docs/reports/statistics.md): records, sizes and distinct keys for pairs and stripes, with and without local aggregation. The [raw counters](docs/reports/full-run-counters.tsv) are from the Hadoop logs.
- [Analysis](docs/reports/analysis.md): 10 word pairs with their top 5 next words, and whether they make sense.
- [Small run](docs/reports/small-run.md): the first test on EMR, with 1% of the corpus.

In short, for the count job on the whole corpus:

| Version | Local aggregation | Records sent | Different keys | Time |
|---|---|---|---|---|
| Pairs | without | 238,855,277 | 5,695,020 | 35:46 |
| Pairs | with | 6,124,712 | 5,695,020 | 34:15 |
| Stripes | without | 238,855,277 | 2,044,212 | 35:22 |
| Stripes | with | 5,652,960 | 2,044,212 | 34:12 |

## Project structure

| Path | Content |
|---|---|
| `src/java/dsp/knowledgebase/core` | Reading rows, filtering words, the formula. No Hadoop |
| `src/java/dsp/knowledgebase/records` | Keys and values sent between mappers and reducers |
| `src/java/dsp/knowledgebase/jobs` | The MapReduce jobs |
| `src/java/dsp/knowledgebase/cloud` | Starting a cluster |
| `src/resources/stop-words.txt` | Our stop-word list |
| `test/` | Tests, and 162,005 real corpus rows with results computed separately in Python |
| `scripts/` | Launching, and packaging the submission |
| `docs/` | The [assignment](docs/assignment2.pdf), the [design](docs/design/knowledge-base-design.md) and the reports |

Code is formatted with `docker compose run --rm format`. The build fails if it is not.

## Known limitations

- **The most frequent trigrams are missing.** The 0/0 rule leaves out `new york city` and `world war ii`, among others. That is 0.12% of the trigrams but 14.4% of all occurrences. The [analysis](docs/reports/analysis.md#why-the-best-word-can-be-missing) explains why.
- **A failed join or sort must be repeated by hand.** The results of the count job stay on S3, but the launcher always starts with counting.
- **There is no CI.** The build and tests run locally.
