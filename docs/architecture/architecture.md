# Architecture

What the system must do: [requirements](../requirements/requirements.md). How the method works, with a worked example: [design](../design/knowledge-base-design.md). Why each choice was made: [ADRs](../ADRs/).

## Overview

One Java 17 jar with four Hadoop MapReduce jobs. A run uses three of them in order: one of the two count jobs, then the join, then the sort. Each job reads one folder and writes another. A small launcher, run on our own computer, starts an EMR cluster with these jobs as its steps.

## Components

| Package | Responsibility | May use |
|---|---|---|
| `dsp.knowledgebase.core` | Reading a corpus row, filtering words, splitting by year, the probability formula | Java only |
| `dsp.knowledgebase.records` | The keys and values sent between mappers and reducers, and their sort order | `core`, Hadoop's data types |
| `dsp.knowledgebase.jobs` | The jobs and the command line | `core`, `records`, Hadoop |
| `dsp.knowledgebase.cloud` | Uploading the jar and starting a cluster. Never runs on the cluster | `jobs` (names only), AWS SDK |

Main classes in `jobs`:

- `KnowledgeBase`: the command line. Runs one job per call.
- `KnowledgeBaseJob`: what all jobs share: checking the arguments, the folders, the local-aggregation setting.
- `CountJob` and `CountMapper`: what both count jobs share: reading rows, adding up rows with the same key, saving the corpus total.
- `PairsCountJob` and `StripesCountJob`: the only code that differs between the two implementations.
- `JoinJob` and `SortJob`: shared by both implementations.
- `KnowledgeBaseCounter`: our own counters, printed by Hadoop at the end of each job.

In `cloud`, `ClusterPlan` builds the request for a cluster and `ClusterLauncher` sends it. The cluster shuts itself down after its last step or after a failure.

## Communication

Jobs communicate only through folders on S3. A run named `full` keeps everything under `s3://<bucket>/full/`: the jar, the logs, and one folder per version (`pairs`, `stripes`, `pairs-no-aggregation`, `stripes-no-aggregation`) with the three folders below.

| Folder | Written by | Content |
|---|---|---|
| counts | Count job | Sequence files of trigram and its count in each part, plus the file `_corpus-total` with N |
| joined | Join job | Sequence files of trigram with probability, not sorted |
| output | Sort job | Text files, `w1 w2 w3 <tab> P`, sorted across files |

While it runs, the sort job also keeps the alphabetical ranges of its reducers in `_output-ranges`, next to `output`.

## Data flow

1. The count mapper parses a row, drops it or keeps it, and adds it to the counts of the current key.
2. The count reducer adds up the counts of a trigram (pairs) or of all next words of a word pair (stripes).
3. The count job saves N after all its reducers have finished.
4. The join sends each trigram, and the sums it contributes to, to the reducers by number of occurrences. The reducer computes the probability.
5. The sort gives each reducer one alphabetical range.

## External dependencies

- **Amazon EMR 7.14.0**, which runs the jobs, and **Amazon S3**, which stores their input, output and logs.
- **Hadoop 3.4.2**, supplied by the cluster and not packed into the jar.
- **AWS SDK for Java 2.57.0**, used by the launcher only.
- **The corpus:** `s3://datasets.elasticmapreduce/ngrams/books/20090715/eng-us-all/3gram/data`, a public sequence file with LZO compression. Only the cluster can read it, because the LZO library is not on our build's classpath.
- **Docker**, to build and test.

## Decisions not visible from the file layout

- Trigrams from one mapper arrive together because the corpus is grouped by trigram. The count job is faster because of that order but does not depend on it.
- The reducers of the join rely on the sort order of `JoinKey`: sums before trigrams. Changing that order would make every trigram look like a 0/0 case.
- The text form of `RankedTrigram` is the output format of the knowledge base.
- Files whose name starts with an underscore are ignored by Hadoop as input. `_corpus-total` relies on it.
